package dev.latvian.apps.mmcbot;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum CloseTime {
	MANUALLY("manually", "Manually", Duration.ZERO),
	IN_6_HOURS("in_6_hours", "In 6 Hours", Duration.ofHours(6L)),
	IN_1_DAY("in_1_day", "In 1 Day", Duration.ofDays(1L)),
	IN_3_DAYS("in_3_days", "In 3 Days", Duration.ofDays(3L)),
	IN_1_WEEK("in_1_week", "In 1 Week", Duration.ofDays(7L)),
	IN_4_WEEKS("in_4_weeks", "In 4 Weeks", Duration.ofDays(28L));

	public static final CloseTime[] VALUES = values();
	public static final Map<String, CloseTime> BY_ID = Arrays.stream(VALUES).collect(Collectors.toMap(e -> e.id, Function.identity()));

	public static CloseTime getById(String id) {
		return BY_ID.getOrDefault(id, MANUALLY);
	}

	public final String id;
	public final String label;
	public final Duration duration;

	CloseTime(String id, String label, Duration duration) {
		this.id = id;
		this.label = label;
		this.duration = duration;
	}
}
