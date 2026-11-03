package dev.latvian.apps.mmcbot;

import net.dv8tion.jda.api.components.radiogroup.RadioGroupOption;
import net.dv8tion.jda.api.components.selections.SelectOption;
import net.dv8tion.jda.api.entities.emoji.Emoji;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum VoteType {
	REVOKE("revoke", "Revoke", "I wish to remove my previous vote", DiscordBot.EMOJI_REVOKE),
	ABSTAIN("abstain", "Abstain", "I do not wish to vote on this", DiscordBot.EMOJI_NEUTRAL),
	YES("yes", "Agree", "I agree/approve of this", DiscordBot.EMOJI_YES),
	NO("no", "Disagree", "I disagree/disprove of this", DiscordBot.EMOJI_NO);

	public static final VoteType[] VALUES = values();
	public static final Map<String, VoteType> BY_ID = Arrays.stream(VALUES).collect(Collectors.toMap(e -> e.id, Function.identity()));

	public static VoteType getById(String id) {
		return BY_ID.getOrDefault(id, REVOKE);
	}

	public final String id;
	public final String label;
	public final String description;
	public final Emoji emoji;

	VoteType(String id, String label, String description, Emoji emoji) {
		this.id = id;
		this.label = label;
		this.description = description;
		this.emoji = emoji;
	}

	public SelectOption toSelectOption(boolean def) {
		return SelectOption.of(label, id).withEmoji(emoji).withDescription(description).withDefault(def);
	}

	public RadioGroupOption toRadioGroupOption() {
		return RadioGroupOption.of(label, id, description);
	}
}
