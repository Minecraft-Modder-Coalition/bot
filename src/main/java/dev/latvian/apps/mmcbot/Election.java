package dev.latvian.apps.mmcbot;

import dev.latvian.apps.ansi.log.Log;
import dev.latvian.apps.json.JSON;
import dev.latvian.apps.json.JSONObject;
import it.unimi.dsi.fastutil.longs.Long2IntArrayMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongArraySet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.MessageTopLevelComponent;
import net.dv8tion.jda.api.components.ModalTopLevelComponent;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.buttons.ButtonStyle;
import net.dv8tion.jda.api.components.checkboxgroup.CheckboxGroup;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.components.selections.SelectOption;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.Channel;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.modals.Modal;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageEditBuilder;
import net.dv8tion.jda.internal.utils.Helpers;

import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public class Election extends BasePoll {
	public ElectionStatus status;
	public String title;
	public String content;
	public int maxVotes;
	public final LongSet users;
	public final LongSet roles;
	public Long2ObjectMap<ElectionVote> votes;

	public Election(GuildData guildData) {
		super(guildData);
		this.status = ElectionStatus.DRAFT;
		this.title = "";
		this.content = "";
		this.maxVotes = 25;
		this.users = new LongArraySet(5);
		this.roles = new LongArraySet(1);
		this.votes = new Long2ObjectLinkedOpenHashMap<>();
	}

	public Election(GuildData guildData, JSONObject json) {
		super(guildData, json);
		this.id = json.asInt("id");
		this.status = ElectionStatus.getById(json.asString("status"));
		this.title = json.asString("title");
		this.content = json.asString("content");
		this.maxVotes = json.asInt("max_votes");
		this.users = new LongArraySet(5);
		this.roles = new LongArraySet(1);

		for (var id : json.asArray("users").ofStrings()) {
			this.users.add(Long.parseUnsignedLong(id));
		}

		for (var id : json.asArray("roles").ofStrings()) {
			this.roles.add(Long.parseUnsignedLong(id));
		}

		this.votes = new Long2ObjectLinkedOpenHashMap<>();

		for (var obj : json.asArray("votes").ofObjects()) {
			var vote = new ElectionVote(this, obj);
			votes.put(vote.userId, vote);
		}
	}

	@Override
	public void toJSON(JSONObject json) {
		super.toJSON(json);
		json.put("status", status.id);
		json.put("title", title);
		json.put("content", content);
		json.put("max_votes", maxVotes);

		var usersJson = json.addArray("users");

		for (var id : users) {
			usersJson.add(Long.toUnsignedString(id));
		}

		var rolesJson = json.addArray("roles");

		for (var id : roles) {
			rolesJson.add(Long.toUnsignedString(id));
		}

		var votesJson = json.addArray("votes");

		for (var vote : votes.values()) {
			vote.toJSON(votesJson.addObject());
		}
	}

	@Override
	public void save() {
		App.io(() -> {
			try {
				var json = JSONObject.of();
				toJSON(json);
				JSON.DEFAULT.write(Files.createDirectories(guildData.getDirectory().resolve("elections")).resolve(uniqueId() + ".json"), json, true);
			} catch (Exception ex) {
				Log.error(ex);
			}
		});
	}

	public ElectionVote getOrCreateVote(long userId) {
		return votes.computeIfAbsent(userId, u -> {
			var vote = new ElectionVote(this);
			vote.userId = u;
			return vote;
		});
	}

	public Collection<? extends ModalTopLevelComponent> getEditComponents() {
		var closesOptions = new ArrayList<SelectOption>();

		for (var value : CloseTime.VALUES) {
			closesOptions.add(SelectOption.of(value.label, value.id).withDefault(closes == value));
		}

		return List.of(
			Label.of("Title", TextInput.create("title", TextInputStyle.SHORT)
				.setRequired(true)
				.setMinLength(1)
				.setPlaceholder("King of Modded Minecraft")
				.setValue(title.isEmpty() ? null : title)
				.build()
			),
			Label.of("Content", TextInput.create("content", TextInputStyle.PARAGRAPH)
				.setRequired(false)
				.setMinLength(0)
				.setPlaceholder("Expand your suggestion, if necessary. Supports markdown.")
				.setValue(content.isEmpty() ? null : content)
				.build()
			),
			Label.of("Users", EntitySelectMenu.create("users", EntitySelectMenu.SelectTarget.USER, EntitySelectMenu.SelectTarget.ROLE)
				.setRequired(true)
				.setMinValues(1)
				.setMaxValues(maxVotes)
				.setDefaultValues(Stream.concat(
					users.longStream().mapToObj(EntitySelectMenu.DefaultValue::user),
					roles.longStream().mapToObj(EntitySelectMenu.DefaultValue::role)
				).toList())
				.build()
			),
			Label.of("Closes", StringSelectMenu.create("closes")
				.addOptions(closesOptions)
				.setRequired(true)
				.build()
			),
			Label.of("Options", CheckboxGroup.create("options")
				.addOption("Create a discussion thread", "create-thread", null, createThread)
				.addOption("Ping @everyone", "ping-everyone", null, pingEveryone)
				.setRequired(false)
				.build()
			)
		);
	}

	@Override
	public void handleEditModal(ModalInteractionEvent event) {
		super.handleEditModal(event);
		title = Optional.ofNullable(event.getValue("title")).map(ModalMapping::getAsString).orElse("");
		content = Optional.ofNullable(event.getValue("content")).map(ModalMapping::getAsString).orElse("");
		users.clear();
		roles.clear();

		var mentions = event.getValue("users").getAsMentions();

		for (var user : mentions.getUsers()) {
			users.add(user.getIdLong());
		}

		for (var role : mentions.getRoles()) {
			roles.add(role.getIdLong());
		}
	}

	public List<Member> getActualUsers(Guild guild) {
		var all = guildData.members;

		return (users.isEmpty() && roles.isEmpty() ? all.values().stream() : Stream.concat(
			users.longStream().mapToObj(all::get).filter(Objects::nonNull),
			roles.longStream().mapToObj(guild::getRoleById).filter(Objects::nonNull).flatMap(r -> all.values().stream().filter(m -> m.getRoles().contains(r)))
		)).limit(25L).sorted((o1, o2) -> o1.getEffectiveName().compareToIgnoreCase(o2.getEffectiveName())).toList();
	}

	public void handleVoteButton(ButtonInteractionEvent event) {
		if (status != ElectionStatus.DRAFT && closes != CloseTime.MANUALLY && Instant.now().isAfter(postedTime.plus(closes.duration))) {
			event.reply("You can no longer vote on this!").setEphemeral(true).queue();
			return;
		}

		var vote = votes.get(event.getUser().getIdLong());

		var options = new ArrayList<SelectOption>();

		var actualUsers = getActualUsers(event.getGuild());

		for (var user : actualUsers) {
			options.add(SelectOption.of(user.getEffectiveName(), user.getId())
				.withDescription("@" + user.getUser().getName())
				.withDefault(vote != null && vote.votedFor.contains(user.getIdLong()))
			);
		}

		event.replyModal(Modal.create("election-vote/" + uniqueId(), "Vote")
			.addComponents(List.of(
				Label.of("Vote For:", StringSelectMenu.create("vote-for")
					.addOptions(options)
					.setRequired(false)
					.setMinValues(0)
					.setMaxValues(25)
					.build()
				),
				Label.of("Comment", TextInput.create("comment", TextInputStyle.PARAGRAPH)
					.setRequired(false)
					.setMinLength(0)
					.setPlaceholder("Optional")
					.setValue(vote == null || vote.comment.isEmpty() ? null : vote.comment)
					.build()
				)
			))
			.build()
		).queue();
	}

	public void handleInfoButton(ButtonInteractionEvent event) {
		Log.info("Election " + uniqueId() + " info");
		event.reply("WIP").setEphemeral(true).queue();
	}

	public void handlePostButton(ButtonInteractionEvent event) {
		Log.info("Election " + uniqueId() + " posted");

		var channel = guildData.getPollChannel();

		if (!(channel instanceof GuildMessageChannel || channel instanceof ForumChannel)) {
			event.reply("Poll channel is not configured correctly!").setEphemeral(true).queue();
			return;
		}

		id = ++guildData.lastElectionId;
		guildData.saveData();
		postedTime = Instant.now();

		var messageData = new MessageCreateBuilder()
			.useComponentsV2()
			.addComponents(List.of(TextDisplay.of((pingEveryone ? "@everyone " : "") + "New Election #%03d!".formatted(id))))
			.build();

		var hook = event.editMessage(new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(List.of(TextDisplay.of("Posting Election #%03d...".formatted(id))))
			.build()
		).complete();

		channelId = channel.getIdLong();

		Message message;
		Channel discussionChannel;

		if (channel instanceof GuildMessageChannel guildMessageChannel) {
			message = guildMessageChannel.sendMessage(messageData).complete();
			discussionChannel = discussionChannelId == 0L && createThread ? message.createThreadChannel("Discussion of Election %03d".formatted(id))
				.setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK)
				.complete() : null;
		} else {
			var post = ((ForumChannel) channel).createForumPost("Discussion of Election %03d".formatted(id), messageData)
				.setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK)
				.complete();

			message = post.getMessage();
			discussionChannel = discussionChannelId == 0L ? post.getThreadChannel() : null;
		}

		messageId = message.getIdLong();

		if (discussionChannel != null && discussionChannelId == 0L) {
			discussionChannelId = discussionChannel.getIdLong();
		}

		status = ElectionStatus.VOTING;

		save();

		message.editMessage(editMessage(event.getGuild())).queue();

		hook.editOriginal(new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(List.of(TextDisplay.of("Posted at " + message.getJumpUrl())))
			.build()
		).queue();
	}

	public void handleDeleteButton(ButtonInteractionEvent event) {
		Log.info("Election " + uniqueId() + " deleted");
		guildData.elections.remove(this);

		App.io(() -> {
			try {
				Files.deleteIfExists(Files.createDirectories(guildData.getDirectory().resolve("elections")).resolve(uniqueId() + ".json"));
			} catch (Exception ex) {
				ex.printStackTrace();
			}
		});

		event.editMessage(new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(List.of(
				TextDisplay.of(DiscordBot.EMOJI_DENIED.getFormatted() + " Election deleted"))
			).build()
		).queue();
	}

	public void handleEditButton(ButtonInteractionEvent event) {
		Log.info("Election " + uniqueId() + " edited");

		event.replyModal(Modal.create("election-edit/" + uniqueId(), "Editing Election")
			.addComponents(getEditComponents())
			.build()
		).queue();
	}

	public void handleSetDiscussionButton(ButtonInteractionEvent event) {
		event.replyModal(Modal.create("election-set-discussion/" + uniqueId(), "Election Discussion")
			.addComponents(List.of(
				Label.of("Channel", EntitySelectMenu.create("channel", EntitySelectMenu.SelectTarget.CHANNEL)
					.setRequired(false)
					.setDefaultValues(discussionChannelId == 0L ? List.of() : List.of(EntitySelectMenu.DefaultValue.channel(discussionChannelId)))
					.build()
				)
			))
			.build()
		).queue();
	}

	@Override
	public void handleVoteModal(ModalInteractionEvent event) {
		var votedFor = Optional.ofNullable(event.getValue("vote-for")).map(ModalMapping::getAsStringList).orElse(List.of()).stream().map(Long::parseUnsignedLong).toList();
		var comment = Optional.ofNullable(event.getValue("comment")).map(ModalMapping::getAsString).orElse("");

		Log.info("Election " + uniqueId() + " voted on " + votedFor + " by " + event.getUser().getEffectiveName());

		var vote = getOrCreateVote(event.getUser().getIdLong());
		vote.comment = comment;
		vote.votedFor = new LongArraySet(votedFor);
		event.editMessage(editMessage(event.getGuild())).queue();

		save();
	}

	@Override
	public List<MessageTopLevelComponent> buildMessage(Guild guild) {
		var components = new ArrayList<MessageTopLevelComponent>();

		var uniqueId = uniqueId();
		var channel = guildData.getPollChannel();

		var actualUsers = getActualUsers(guild);

		var actualVotes = new Long2IntArrayMap();

		for (var vote : votes.values()) {
			for (var user : vote.votedFor) {
				actualVotes.put(user.longValue(), actualVotes.get(user.longValue()) + 1);
			}
		}

		var totalVoters = votes.size();
		int totalMembers = 0;

		for (var member : guildData.members.values()) {
			if (member.hasPermission(channel, Permission.VIEW_CHANNEL)) {
				totalMembers++;
			}
		}

		if (status == ElectionStatus.DRAFT) {
			components.add(TextDisplay.of(pingEveryone ? "# Draft @everyone" : "# Draft"));
			components.add(Separator.createDivider(Separator.Spacing.SMALL));
		}

		components.add(TextDisplay.of("-# " + status.emoji.getFormatted() + " " + "Elections No. %03d:".formatted(id == 0 ? (guildData.lastElectionId + 1) : id)));

		var lines = new ArrayList<String>();
		lines.add("## " + title);

		if (!content.isEmpty()) {
			lines.add(content);
		}

		lines.add("");

		/*
		for (var user : actualUsers) {
			int v = actualVotes.get(user.getIdLong());
			lines.add(user.getAsMention() + " · " + v + (v == 1 ? " Vote · " : " Votes · ") + (int) (v * 100F / (float) totalVoters) + "%");
		}
		 */

		for (var user : actualUsers) {
			lines.add(user.getAsMention());
		}

		components.add(Container.of(TextDisplay.of(String.join("\n", lines))).withAccentColor(status.color));


		if (closes != CloseTime.MANUALLY) {
			components.add(TextDisplay.of("Closes <t:" + (status == ElectionStatus.DRAFT ? Instant.now() : postedTime).plus(closes.duration).getEpochSecond() + ":R>"));
		}

		int totalVotes = votes.size();

		boolean cantVote = status != ElectionStatus.DRAFT && status != ElectionStatus.VOTING;

		components.add(ActionRow.of(
			Button.of(ButtonStyle.SECONDARY, "election-vote/" + uniqueId, "Vote", DiscordBot.EMOJI_VOTE).withDisabled(cantVote),
			Button.link(Helpers.format(GuildChannel.JUMP_URL, guildData.id, discussionChannelId), "Discussion").withDisabled(discussionChannelId == 0L),
			Button.of(ButtonStyle.SECONDARY, "election-info/" + uniqueId, "Info"),
			Button.of(ButtonStyle.SECONDARY, "election-info/total", totalVotes + (totalVotes == 1 ? " Vote / " : " Votes / ") + totalMembers + " Members · " + (int) (totalVotes * 100F / (float) totalMembers) + "%").asDisabled()
		));

		if (status == ElectionStatus.DRAFT) {
			if (createThread && discussionChannelId == 0L) {
				components.add(TextDisplay.of("└ Discussion Thread will be created"));
			}

			components.add(Separator.createDivider(Separator.Spacing.SMALL));
			components.add(ActionRow.of(
				Button.success("election-post/" + uniqueId, "Post"),
				Button.primary("election-edit/" + uniqueId, "Edit"),
				Button.secondary("election-set-discussion/" + uniqueId, "Set Discussion Channel"),
				Button.danger("election-delete/" + uniqueId, "Delete")
			));
		}

		return components;
	}
}
