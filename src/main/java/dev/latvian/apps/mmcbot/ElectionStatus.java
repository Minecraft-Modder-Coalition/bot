package dev.latvian.apps.mmcbot;

import net.dv8tion.jda.api.entities.emoji.Emoji;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum ElectionStatus {
	DRAFT("draft", "Draft", 0x0095FF, DiscordBot.EMOJI_DRAFT),
	VOTING("voting", "Voting", 0x0095FF, DiscordBot.EMOJI_VOTING),
	DONE("done", "Done", 0x68FF7A, DiscordBot.EMOJI_APPROVED);

	public static final ElectionStatus[] VALUES = values();
	public static final Map<String, ElectionStatus> BY_ID = Arrays.stream(VALUES).collect(Collectors.toMap(e -> e.id, Function.identity()));

	public static ElectionStatus getById(String id) {
		return BY_ID.getOrDefault(id, DRAFT);
	}

	public final String id;
	public final String label;
	public final int color;
	public final Emoji emoji;

	ElectionStatus(String id, String label, int color, Emoji emoji) {
		this.id = id;
		this.label = label;
		this.color = color;
		this.emoji = emoji;
	}
}
