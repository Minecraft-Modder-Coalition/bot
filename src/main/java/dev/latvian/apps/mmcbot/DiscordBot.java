package dev.latvian.apps.mmcbot;

import dev.latvian.apps.ansi.log.Log;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.guild.GuildAvailableEvent;
import net.dv8tion.jda.api.events.guild.GuildReadyEvent;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;
import net.dv8tion.jda.api.events.guild.member.GuildMemberUpdateEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.thread.member.ThreadMemberJoinEvent;
import net.dv8tion.jda.api.events.thread.member.ThreadMemberLeaveEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.InteractionContextType;
import net.dv8tion.jda.api.interactions.commands.Command;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandGroupData;
import net.dv8tion.jda.api.modals.Modal;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.MemberCachePolicy;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import net.dv8tion.jda.api.utils.messages.MessageEditBuilder;
import net.dv8tion.jda.internal.JDAImpl;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class DiscordBot extends ListenerAdapter {
	public static final Emoji EMOJI_VOTE = Emoji.fromFormatted("<:Vote:1560642589252780032>");
	public static final Emoji EMOJI_YES = Emoji.fromFormatted("<:Yes:1560248245785993256>");
	public static final Emoji EMOJI_NO = Emoji.fromFormatted("<:No:1560248247186882620>");
	public static final Emoji EMOJI_NEUTRAL = Emoji.fromFormatted("<:Neutral:1560248244292952104>");
	public static final Emoji EMOJI_REVOKE = Emoji.fromFormatted("<:Revoke:1560311648282222654>");
	public static final Emoji EMOJI_DRAFT = Emoji.fromFormatted("<:Draft:1563180459867766816>");
	public static final Emoji EMOJI_VOTING = Emoji.fromFormatted("<:Voting:1563180458005626950>");
	public static final Emoji EMOJI_APPROVED = Emoji.fromFormatted("<:Approved:1563180557507104778>");
	public static final Emoji EMOJI_DENIED = Emoji.fromFormatted("<:Denied:1563180666730979449>");
	public static final Emoji EMOJI_IMPLEMENTED = Emoji.fromFormatted("<:Implemented:1563181064787066880>");

	public final App app;

	public JDAImpl jda;

	public DiscordBot(App app) {
		this.app = app;

		var builder = JDABuilder.createDefault(app.config.discord.botToken, List.of(
			GatewayIntent.GUILD_MEMBERS
		));

		builder.disableCache(
			CacheFlag.VOICE_STATE,
			CacheFlag.EMOJI,
			CacheFlag.STICKER,
			CacheFlag.SCHEDULED_EVENTS,
			CacheFlag.SOUNDBOARD_SOUNDS
		);

		builder.setMemberCachePolicy(MemberCachePolicy.ALL);

		builder.addEventListeners(this);
		jda = (JDAImpl) Objects.requireNonNull(builder.build());
	}

	public void updateCommands() {
		var result = jda.updateCommands()
			.addCommands(List.of(
				Commands.slash("coalition", "Minecraft Modder Coalition Commands")
					.setContexts(InteractionContextType.GUILD)
					.addSubcommandGroups(List.of(
						new SubcommandGroupData("poll", "Poll commands").addSubcommands(List.of(
							new SubcommandData("create", "Create a new poll"),
							new SubcommandData("list", "Lists all polls")
						)),
						new SubcommandGroupData("election", "Election commands").addSubcommands(List.of(
							new SubcommandData("create", "Create a new election")
								.addOption(OptionType.NUMBER, "seats", "Seats", true),
							new SubcommandData("list", "Lists all elections")
						))
					))
			))
			.complete();

		Log.success("Done: " + result.stream().flatMap(c -> c.getSubcommands().stream()).map(Command.Subcommand::getName).collect(Collectors.joining(", ")));
	}

	@Override
	public void onGuildReady(GuildReadyEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onGuildAvailable(GuildAvailableEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onGuildMemberJoin(GuildMemberJoinEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onGuildMemberRemove(GuildMemberRemoveEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onGuildMemberUpdate(GuildMemberUpdateEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onThreadMemberLeave(ThreadMemberLeaveEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onThreadMemberJoin(ThreadMemberJoinEvent event) {
		app.getGuildData(event.getGuild().getIdLong()).updateMembers(event.getGuild());
	}

	@Override
	public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
		if (event.getGuild() == null) {
			return;
		}

		var guildData = app.getGuildData(event.getGuild().getIdLong());

		switch (event.getFullCommandName()) {
			case "coalition poll create" -> createPoll(event, guildData);
			case "coalition poll list" -> listPolls(event, guildData);
			case "coalition election create" -> createElection(event, guildData);
			case "coalition election list" -> listElections(event, guildData);
		}
	}

	public void createPoll(SlashCommandInteractionEvent event, GuildData guildData) {
		var userId = event.getUser().getIdLong();

		for (var poll : guildData.polls) {
			if (poll.status == PollStatus.DRAFT && poll.userId == userId) {
				event.reply(poll.createMessage(event.getGuild())).setEphemeral(true).queue();
				return;
			}
		}

		var poll = new Poll(guildData);
		poll.status = PollStatus.DRAFT;
		poll.createdTime = Instant.now();
		poll.createdTimeMillis = poll.createdTime.toEpochMilli();
		poll.postedTime = poll.createdTime;
		poll.userId = event.getUser().getIdLong();

		event.replyModal(Modal.create("poll-create/" + poll.uniqueId(), "Create a Poll")
			.addComponents(poll.getEditComponents())
			.build()
		).queue();
	}

	public void listPolls(SlashCommandInteractionEvent event, GuildData guildData) {
		event.reply("WIP").setEphemeral(true).queue();
	}

	public void createElection(SlashCommandInteractionEvent event, GuildData guildData) {
		var userId = event.getUser().getIdLong();

		for (var election : guildData.elections) {
			if (election.status == ElectionStatus.DRAFT && election.userId == userId) {
				event.reply(election.createMessage(event.getGuild())).setEphemeral(true).queue();
				return;
			}
		}

		var election = new Election(guildData);
		election.status = ElectionStatus.DRAFT;
		election.maxVotes = event.getOption("seats", () -> 1, OptionMapping::getAsInt);
		election.createdTime = Instant.now();
		election.createdTimeMillis = election.createdTime.toEpochMilli();
		election.postedTime = election.createdTime;
		election.userId = event.getUser().getIdLong();

		event.replyModal(Modal.create("election-create/" + election.uniqueId(), "Create an Election")
			.addComponents(election.getEditComponents())
			.build()
		).queue();
	}

	public void listElections(SlashCommandInteractionEvent event, GuildData guildData) {
		event.reply("WIP").setEphemeral(true).queue();
	}

	@Override
	public void onButtonInteraction(ButtonInteractionEvent event) {
		var componentId = event.getComponentId().split("/");

		if (event.getGuild() == null || event.getMember() == null) {
			return;
		}

		var guildData = app.getGuildData(event.getGuild().getIdLong());

		switch (componentId[0]) {
			case "poll-vote", "poll-post", "poll-delete", "poll-edit", "poll-info", "poll-set-discussion" -> {
				var poll = guildData.getPoll(componentId[1]);

				if (poll != null) {
					switch (componentId[0]) {
						case "poll-vote" -> poll.handleVoteButton(event, componentId[2]);
						case "poll-post" -> poll.handlePostButton(event);
						case "poll-delete" -> poll.handleDeleteButton(event);
						case "poll-edit" -> poll.handleEditButton(event);
						case "poll-info" -> poll.handleInfoButton(event, event.getMember());
						case "poll-set-discussion" -> poll.handleSetDiscussionButton(event);
					}
				} else {
					event.reply("Poll not found!").setEphemeral(true).queue();
				}
			}
			case "election-vote", "election-post", "election-delete", "election-edit", "election-info", "election-set-discussion" -> {
				var election = guildData.getElection(componentId[1]);

				if (election != null) {
					switch (componentId[0]) {
						case "election-vote" -> election.handleVoteButton(event);
						case "election-post" -> election.handlePostButton(event);
						case "election-delete" -> election.handleDeleteButton(event);
						case "election-edit" -> election.handleEditButton(event);
						case "election-info" -> election.handleInfoButton(event);
						case "election-set-discussion" -> election.handleSetDiscussionButton(event);
					}
				} else {
					event.reply("Election not found!").setEphemeral(true).queue();
				}
			}
		}
	}

	@Override
	public void onModalInteraction(ModalInteractionEvent event) {
		if (event.getGuild() == null) {
			event.deferEdit().queue();
			return;
		}

		var guildData = app.getGuildData(event.getGuild().getIdLong());

		if (guildData.disabled) {
			event.reply("Currently the bot isn't enabled on this server!").setEphemeral(true).queue();
			return;
		}

		var modalId = event.getModalId().split("/");

		switch (modalId[0]) {
			case "poll-create" -> handlePollCreateModal(event, guildData);
			case "poll-edit" -> handleEditModal(event, guildData.getPoll(modalId[1]));
			case "poll-vote" -> handleVoteModal(event, guildData.getPoll(modalId[1]));
			case "poll-set-discussion" -> handleSetDiscussionModal(event, guildData.getPoll(modalId[1]));
			case "election-create" -> handleElectionCreateModal(event, guildData);
			case "election-edit" -> handleEditModal(event, guildData.getElection(modalId[1]));
			case "election-vote" -> handleVoteModal(event, guildData.getElection(modalId[1]));
			case "election-set-discussion" -> handleSetDiscussionModal(event, guildData.getElection(modalId[1]));
		}
	}

	private void handlePollCreateModal(ModalInteractionEvent event, GuildData guildData) {
		var poll = new Poll(guildData);
		poll.status = PollStatus.DRAFT;
		poll.createdTime = Instant.now();
		poll.createdTimeMillis = poll.createdTime.toEpochMilli();
		poll.postedTime = poll.createdTime;
		poll.userId = event.getUser().getIdLong();
		poll.handleEditModal(event);

		event.reply(poll.createMessage(event.getGuild())).setEphemeral(true).queue();

		var vote = new PollVote(poll);
		vote.createdTime = poll.createdTime;
		vote.userId = poll.userId;
		vote.type = VoteType.YES;
		vote.comment = "";
		poll.votes.put(poll.userId, vote);
		guildData.polls.add(poll);

		poll.save();
	}

	private void handleElectionCreateModal(ModalInteractionEvent event, GuildData guildData) {
		var election = new Election(guildData);
		election.status = ElectionStatus.DRAFT;
		election.createdTime = Instant.now();
		election.createdTimeMillis = election.createdTime.toEpochMilli();
		election.postedTime = election.createdTime;
		election.userId = event.getUser().getIdLong();
		election.handleEditModal(event);

		event.reply(election.createMessage(event.getGuild())).setEphemeral(true).queue();

		guildData.elections.add(election);

		election.save();
	}

	private void handleEditModal(ModalInteractionEvent event, @Nullable BasePoll poll) {
		if (poll != null) {
			poll.handleEditModal(event);

			if (poll.messageId == 0L) {
				event.editMessage(poll.editMessage(event.getGuild())).queue();
			} else {
				event.editMessage(new MessageEditBuilder()
					.useComponentsV2()
					.setComponents(List.of(TextDisplay.of("Edit saved")))
					.build()).queue();

				poll.fix(poll.guildData.getPollChannel());
			}
		} else {
			event.reply("Not found!").setEphemeral(true).queue();
		}
	}

	private void handleVoteModal(ModalInteractionEvent event, @Nullable BasePoll poll) {
		if (poll != null) {
			poll.handleVoteModal(event);
		} else {
			event.reply("Not found!").setEphemeral(true).queue();
		}
	}

	private void handleSetDiscussionModal(ModalInteractionEvent event, @Nullable BasePoll basePoll) {
		if (basePoll != null) {
			basePoll.handleSetDiscussionModal(event);
		} else {
			event.reply("Not found!").setEphemeral(true).queue();
		}
	}

	public void fixMessages() {
		for (var data : app.guildData.values()) {
			var channel = data.getPollChannel();

			for (var poll : data.polls) {
				poll.fix(channel);
			}

			for (var election : data.elections) {
				election.fix(channel);
			}
		}
	}
}
