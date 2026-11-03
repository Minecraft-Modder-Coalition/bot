package dev.latvian.apps.mmcbot;

import dev.latvian.apps.ansi.log.Log;
import dev.latvian.apps.json.JSONObject;
import net.dv8tion.jda.api.components.MessageTopLevelComponent;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import net.dv8tion.jda.api.utils.messages.MessageEditBuilder;
import net.dv8tion.jda.api.utils.messages.MessageEditData;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class BasePoll {
	public final GuildData guildData;
	public int id;
	public Instant createdTime;
	public Instant postedTime;
	public long createdTimeMillis;
	public long channelId;
	public long messageId;
	public long discussionChannelId;
	public long userId;
	public CloseTime closes;
	public boolean createThread;
	public boolean pingEveryone;

	public BasePoll(GuildData guildData) {
		this.guildData = guildData;
		this.id = 0;
		this.createdTime = Instant.EPOCH;
		this.postedTime = Instant.EPOCH;
		this.createdTimeMillis = 0L;
		this.channelId = 0L;
		this.messageId = 0L;
		this.discussionChannelId = 0L;
		this.userId = 0L;
		this.closes = CloseTime.MANUALLY;
		this.createThread = false;
		this.pingEveryone = true;
	}

	public BasePoll(GuildData guildData, JSONObject json) {
		this.guildData = guildData;
		this.id = json.asInt("id");
		this.createdTime = Instant.parse(json.asString("created_time"));
		this.createdTimeMillis = createdTime.toEpochMilli();
		this.postedTime = Instant.parse(json.asString("posted_time"));
		this.channelId = Long.parseUnsignedLong(json.asString("channel_id", "0"));
		this.messageId = Long.parseUnsignedLong(json.asString("message_id", "0"));
		this.discussionChannelId = Long.parseUnsignedLong(json.asString("discussion_channel_id", "0"));
		this.userId = Long.parseUnsignedLong(json.asString("user_id", "0"));
		this.closes = CloseTime.getById(json.asString("closes"));
		this.createThread = json.asBoolean("create_thread");
		this.pingEveryone = json.asBoolean("ping_everyone");
	}

	public void toJSON(JSONObject json) {
		json.put("id", id);
		json.put("created_time", createdTime.toString());
		json.put("posted_time", postedTime.toString());
		json.put("channel_id", Long.toUnsignedString(channelId));
		json.put("message_id", Long.toUnsignedString(messageId));
		json.put("discussion_channel_id", Long.toUnsignedString(discussionChannelId));
		json.put("user_id", Long.toUnsignedString(userId));
		json.put("closes", closes.id);
		json.put("create_thread", createThread);
		json.put("ping_everyone", pingEveryone);
	}

	public String uniqueId() {
		return Long.toUnsignedString(createdTimeMillis);
	}

	public void save() {
	}

	public void handleEditModal(ModalInteractionEvent event) {
		closes = Optional.ofNullable(event.getValue("closes")).map(ModalMapping::getAsStringList).map(List::getFirst).map(CloseTime::getById).orElse(CloseTime.MANUALLY);
		var options = Optional.ofNullable(event.getValue("options")).map(ModalMapping::getAsStringList).orElse(List.of());
		createThread = options.contains("create-thread");
		pingEveryone = options.contains("ping-everyone");
	}

	public void handleSetDiscussionModal(ModalInteractionEvent event) {
		var channels = event.getValue("channel").getAsMentions().getChannels();
		discussionChannelId = channels.isEmpty() ? 0L : channels.getFirst().getIdLong();
		Log.info("Set discussion channel to " + discussionChannelId);
		event.editMessage(editMessage(event.getGuild())).queue();
		save();
	}

	public MessageCreateData createMessage(Guild guild) {
		return new MessageCreateBuilder()
			.useComponentsV2()
			.setComponents(buildMessage(guild))
			.build();
	}

	public MessageEditData editMessage(Guild guild) {
		return new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(buildMessage(guild))
			.build();
	}

	public List<MessageTopLevelComponent> buildMessage(Guild guild) {
		return List.of();
	}

	public void fix(GuildChannel guildChannel) {
		try {
			var msg = guildChannel instanceof GuildMessageChannel gmc ? gmc.retrieveMessageById(messageId).complete() : null;

			if (msg != null) {
				msg.editMessage(editMessage(guildChannel.getGuild())).queue();
			}
		} catch (Exception ignored) {
		}
	}

	public void handleVoteModal(ModalInteractionEvent event) {
	}

	public void checkExpiration() {
		// TODO
	}
}
