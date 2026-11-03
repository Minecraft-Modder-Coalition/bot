package dev.latvian.apps.mmcbot;

import dev.latvian.apps.ansi.log.Log;
import dev.latvian.apps.json.JSON;
import dev.latvian.apps.json.JSONObject;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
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
import net.dv8tion.jda.api.interactions.callbacks.IMessageEditCallback;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.modals.Modal;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageEditBuilder;
import net.dv8tion.jda.internal.utils.Helpers;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public class Poll extends BasePoll {
	public PollStatus status;
	public String title;
	public String content;
	public boolean allowAbstention;
	public Long2ObjectMap<PollVote> votes;

	public Poll(GuildData guildData) {
		super(guildData);
		this.status = PollStatus.DRAFT;
		this.title = "";
		this.content = "";
		this.allowAbstention = true;
		this.votes = new Long2ObjectLinkedOpenHashMap<>();
	}

	public Poll(GuildData guildData, JSONObject json) {
		super(guildData, json);
		this.status = PollStatus.getById(json.asString("status"));
		this.title = json.asString("title");
		this.content = json.asString("content");
		this.allowAbstention = json.asBoolean("allow_abstention");
		this.votes = new Long2ObjectLinkedOpenHashMap<>();

		for (var obj : json.asArray("votes").ofObjects()) {
			var vote = new PollVote(this, obj);
			votes.put(vote.userId, vote);
		}
	}

	@Override
	public void toJSON(JSONObject json) {
		super.toJSON(json);
		json.put("status", status.id);
		json.put("title", title);
		json.put("content", content);
		json.put("allow_abstention", allowAbstention);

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
				JSON.DEFAULT.write(Files.createDirectories(guildData.getDirectory().resolve("polls")).resolve(uniqueId() + ".json"), json, true);
			} catch (Exception ex) {
				Log.error(ex);
			}
		});
	}

	public PollVote getOrCreateVote(long userId) {
		return votes.computeIfAbsent(userId, u -> {
			var vote = new PollVote(this);
			vote.userId = u;
			vote.type = VoteType.ABSTAIN;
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
				.setPlaceholder("Pineapple on Pizza")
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
			/*Label.of("Attachments", AttachmentUpload.create("attachments")
				.setRequired(false)
				.setMinValues(0)
				.setMaxValues(10)
				.setFileTypes(FileType.IMAGE)
				.build()
			),*/
			Label.of("Closes", StringSelectMenu.create("closes")
				.addOptions(closesOptions)
				.setRequired(true)
				.build()
			),
			Label.of("Options", CheckboxGroup.create("options")
				.addOption("Create a discussion thread", "create-thread", null, createThread)
				.addOption("Ping @everyone", "ping-everyone", null, pingEveryone)
				.addOption("Allow abstention", "allow-abstention", null, allowAbstention)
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
		var options = Optional.ofNullable(event.getValue("options")).map(ModalMapping::getAsStringList).orElse(List.of());
		allowAbstention = options.contains("allow-abstention");
	}

	public void handleVoteButton(ButtonInteractionEvent event, String type) {
		if (status != PollStatus.DRAFT && closes != CloseTime.MANUALLY && Instant.now().isAfter(postedTime.plus(closes.duration))) {
			event.reply("You can no longer vote on this!").setEphemeral(true).queue();
			return;
		}

		switch (type) {
			case "yes" -> {
				handleVote(event, VoteType.YES, null);
				return;
			}
			case "no" -> {
				handleVote(event, VoteType.NO, null);
				return;
			}
			case "abstain" -> {
				handleVote(event, VoteType.ABSTAIN, null);
				return;
			}
		}

		var vote = votes.get(event.getUser().getIdLong());
		var options = new ArrayList<SelectOption>();

		if (vote != null) {
			options.add(VoteType.REVOKE.toSelectOption(false));
		}

		options.add(VoteType.YES.toSelectOption(vote != null && vote.type == VoteType.YES));
		options.add(VoteType.NO.toSelectOption(vote != null && vote.type == VoteType.NO));

		if (allowAbstention) {
			options.add(VoteType.ABSTAIN.toSelectOption(vote != null && vote.type == VoteType.ABSTAIN));
		}

		event.replyModal(Modal.create("poll-vote/" + uniqueId(), "Vote")
			.addComponents(List.of(
				Label.of("Vote:", StringSelectMenu.create("vote")
					.addOptions(options)
					.setRequired(true)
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

	public void handleInfoButton(ButtonInteractionEvent event, Member member) {
		Log.info("Poll " + uniqueId() + " info");
		var uniqueId = uniqueId();
		boolean isAdmin = guildData.isAdmin(member);

		var userVote = votes.get(event.getUser().getIdLong());

		var text = new ArrayList<String>();
		text.add("## Your Vote");

		text.add((userVote == null ? DiscordBot.EMOJI_REVOKE : userVote.type.emoji).getFormatted() + " " + (userVote == null ? "None" : userVote.type.label));

		if (isAdmin) {
			int yesVotes = 0;
			int noVotes = 0;
			int abstainVotes = 0;
			int totalVotes = votes.size();
			boolean comments = false;

			for (var vote : votes.values()) {
				if (vote.type == VoteType.YES) {
					yesVotes++;
				} else if (vote.type == VoteType.NO) {
					noVotes++;
				} else if (vote.type == VoteType.ABSTAIN) {
					abstainVotes++;
				}

				if (!vote.comment.isEmpty()) {
					comments = true;
				}
			}

			text.add("## Info");
			text.add(DiscordBot.EMOJI_YES.getFormatted() + " Agree · " + yesVotes + " · " + (int) (yesVotes * 100F / (float) totalVotes) + "%");
			text.add(DiscordBot.EMOJI_NEUTRAL.getFormatted() + " Abstain · " + abstainVotes + " · " + (int) (abstainVotes * 100F / (float) totalVotes) + "%");
			text.add(DiscordBot.EMOJI_NO.getFormatted() + " Disagree · " + noVotes + " · " + (int) (noVotes * 100F / (float) totalVotes) + "%");

			if (comments) {
				text.add("## Comments");

				for (var vote : votes.values()) {
					if (!vote.comment.isEmpty()) {
						text.add("- " + vote.comment);
					}
				}
			}
		}

		var components = new ArrayList<MessageTopLevelComponent>();
		components.add(TextDisplay.of(String.join("\n", text)));

		if (isAdmin) {
			components.add(ActionRow.of(
				Button.primary("poll-edit/" + uniqueId, "Edit"),
				Button.secondary("poll-set-discussion/" + uniqueId, "Set Discussion Channel")
			));
		}

		event.reply(new MessageCreateBuilder()
			.useComponentsV2()
			.addComponents(components)
			.build()
		).setEphemeral(true).queue();
	}

	public void handlePostButton(ButtonInteractionEvent event) {
		Log.info("Poll " + uniqueId() + " posted");

		var channel = guildData.getPollChannel();

		if (!(channel instanceof GuildMessageChannel || channel instanceof ForumChannel)) {
			event.reply("Poll channel is not configured correctly!").setEphemeral(true).queue();
			return;
		}

		id = ++guildData.lastPollId;
		guildData.saveData();
		postedTime = Instant.now();

		var messageData = new MessageCreateBuilder()
			.useComponentsV2()
			.addComponents(List.of(TextDisplay.of((pingEveryone ? "@everyone " : "") + "New poll #%03d!".formatted(id))))
			.build();

		var hook = event.editMessage(new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(List.of(TextDisplay.of("Posting Poll #%03d...".formatted(id))))
			.build()
		).complete();

		channelId = channel.getIdLong();

		Message message;
		Channel discussionChannel;

		if (channel instanceof GuildMessageChannel guildMessageChannel) {
			message = guildMessageChannel.sendMessage(messageData).complete();
			discussionChannel = createThread && discussionChannelId == 0L ? message.createThreadChannel("Discussion of Poll %03d".formatted(id))
				.setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK)
				.complete() : null;
		} else {
			var post = ((ForumChannel) channel).createForumPost("Discussion of Poll %03d".formatted(id), messageData)
				.setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK)
				.complete();

			message = post.getMessage();
			discussionChannel = discussionChannelId == 0L ? post.getThreadChannel() : null;
		}

		messageId = message.getIdLong();

		if (discussionChannel != null && discussionChannelId == 0L) {
			discussionChannelId = discussionChannel.getIdLong();
		}

		status = PollStatus.VOTING;

		save();

		message.editMessage(editMessage(event.getGuild())).queue();

		hook.editOriginal(new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(List.of(TextDisplay.of("Posted at " + message.getJumpUrl())))
			.build()
		).queue();
	}

	public void handleDeleteButton(ButtonInteractionEvent event) {
		Log.info("Poll " + uniqueId() + " deleted");
		guildData.polls.remove(this);

		App.io(() -> {
			try {
				Files.deleteIfExists(Files.createDirectories(guildData.getDirectory().resolve("polls")).resolve(uniqueId() + ".json"));
			} catch (Exception ex) {
				ex.printStackTrace();
			}
		});

		event.editMessage(new MessageEditBuilder()
			.useComponentsV2()
			.setComponents(List.of(
				TextDisplay.of(DiscordBot.EMOJI_DENIED.getFormatted() + " Poll deleted"))
			).build()
		).queue();
	}

	public void handleEditButton(ButtonInteractionEvent event) {
		Log.info("Poll " + uniqueId() + " edited");

		event.replyModal(Modal.create("poll-edit/" + uniqueId(), "Editing Poll")
			.addComponents(getEditComponents())
			.build()
		).queue();
	}

	public void handleSetDiscussionButton(ButtonInteractionEvent event) {
		event.replyModal(Modal.create("poll-set-discussion/" + uniqueId(), "Poll Discussion")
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
		handleVote(
			event,
			Optional.ofNullable(event.getValue("vote")).map(ModalMapping::getAsStringList).map(List::getFirst).map(VoteType::getById).orElse(VoteType.REVOKE),
			Optional.ofNullable(event.getValue("comment")).map(ModalMapping::getAsString).orElse("")
		);
	}

	public void handleVote(IMessageEditCallback event, VoteType type, @Nullable String comment) {
		// Log.info("Poll " + uniqueId() + " voted on " + type + " by " + event.getUser().getEffectiveName());
		Log.info("Poll " + uniqueId() + " voted on");

		if (!allowAbstention && type == VoteType.ABSTAIN) {
			return;
		}

		if (type == VoteType.REVOKE) {
			votes.remove(event.getUser().getIdLong());
			save();
			event.editMessage(editMessage(event.getGuild())).queue(hook -> App.io(() -> hook.sendMessage("Your vote has been revoked").setEphemeral(true).queue()));
		} else {
			var vote = getOrCreateVote(event.getUser().getIdLong());
			vote.type = type;

			if (comment != null) {
				vote.comment = comment;
			}

			save();
			event.editMessage(editMessage(event.getGuild())).queue(hook -> App.io(() -> hook.sendMessage("Your vote has been saved as: " + type.label).setEphemeral(true).queue()));
		}
	}

	@Override
	public List<MessageTopLevelComponent> buildMessage(Guild guild) {
		var components = new ArrayList<MessageTopLevelComponent>();

		var uniqueId = uniqueId();
		var channel = guildData.getPollChannel();

		int totalVotes = votes.size();
		int totalMembers = 0;

		for (var member : guildData.members.values()) {
			if (member.hasPermission(channel, Permission.VIEW_CHANNEL)) {
				totalMembers++;
			}
		}

		boolean cantVote = status != PollStatus.DRAFT && status != PollStatus.VOTING;

		if (status == PollStatus.DRAFT) {
			components.add(TextDisplay.of(pingEveryone ? "# Draft @everyone" : "# Draft"));
			components.add(Separator.createDivider(Separator.Spacing.SMALL));
		}

		components.add(TextDisplay.of("-# " + status.emoji.getFormatted() + " " + "Proposal No. %03d:".formatted(id == 0 ? (guildData.lastPollId + 1) : id)));

		var lines = new ArrayList<String>();
		lines.add("## " + title);

		if (!content.isEmpty()) {
			lines.add(content);
		}

		components.add(Container.of(TextDisplay.of(String.join("\n", lines))).withAccentColor(status.color));

		if (closes != CloseTime.MANUALLY) {
			components.add(TextDisplay.of("Closes <t:" + (status == PollStatus.DRAFT ? Instant.now() : postedTime).plus(closes.duration).getEpochSecond() + ":R>"));
		}

		components.add(ActionRow.of(
			Button.of(ButtonStyle.SECONDARY, "poll-vote/" + uniqueId + "/modal", "Vote", DiscordBot.EMOJI_VOTE).withDisabled(cantVote),
			Button.link(Helpers.format(GuildChannel.JUMP_URL, guildData.id, discussionChannelId), "Discussion").withDisabled(discussionChannelId == 0L),
			Button.of(ButtonStyle.SECONDARY, "poll-info/" + uniqueId, "Info"),
			Button.of(ButtonStyle.SECONDARY, "poll-info/total", totalVotes + (totalVotes == 1 ? " Vote / " : " Votes / ") + totalMembers + " Members · " + (int) (totalVotes * 100F / (float) totalMembers) + "%").asDisabled()
		));

		components.add(ActionRow.of(
			Button.of(ButtonStyle.SECONDARY, "poll-vote/" + uniqueId + "/yes", "Agree", DiscordBot.EMOJI_YES).withDisabled(cantVote),
			Button.of(ButtonStyle.SECONDARY, "poll-vote/" + uniqueId + "/no", "Disagree", DiscordBot.EMOJI_NO).withDisabled(cantVote),
			Button.of(ButtonStyle.SECONDARY, "poll-vote/" + uniqueId + "/abstain", "Abstain", DiscordBot.EMOJI_NEUTRAL).withDisabled(cantVote || !allowAbstention)
		));

		if (status == PollStatus.DRAFT) {
			if (createThread && discussionChannelId == 0L) {
				components.add(TextDisplay.of("└ Discussion Thread will be created"));
			}

			components.add(Separator.createDivider(Separator.Spacing.SMALL));
			components.add(ActionRow.of(
				Button.success("poll-post/" + uniqueId, "Post"),
				Button.primary("poll-edit/" + uniqueId, "Edit"),
				Button.secondary("poll-set-discussion/" + uniqueId, "Set Discussion Channel"),
				Button.danger("poll-delete/" + uniqueId, "Delete")
			));
		}

		return components;
	}
}
