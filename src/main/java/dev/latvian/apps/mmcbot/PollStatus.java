package dev.latvian.apps.mmcbot;

import net.dv8tion.jda.api.entities.emoji.Emoji;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum PollStatus {
	DRAFT("draft", "Draft", 0x0095FF, DiscordBot.EMOJI_DRAFT),
	VOTING("voting", "Voting", 0x0095FF, DiscordBot.EMOJI_VOTING),
	APPROVED("approved", "Approved", 0x68FF7A, DiscordBot.EMOJI_APPROVED),
	DENIED("denied", "Denied", 0x68FF7A, DiscordBot.EMOJI_DENIED),
	IMPLEMENTED("implemented", "Implemented", 0x68DBFF, DiscordBot.EMOJI_IMPLEMENTED);

	public static final PollStatus[] VALUES = values();
	public static final Map<String, PollStatus> BY_ID = Arrays.stream(VALUES).collect(Collectors.toMap(e -> e.id, Function.identity()));

	public static PollStatus getById(String id) {
		return BY_ID.getOrDefault(id, DRAFT);
	}

	public final String id;
	public final String label;
	public final int color;
	public final Emoji emoji;

	PollStatus(String id, String label, int color, Emoji emoji) {
		this.id = id;
		this.label = label;
		this.color = color;
		this.emoji = emoji;
	}
}
