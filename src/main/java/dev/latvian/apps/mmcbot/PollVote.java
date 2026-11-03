package dev.latvian.apps.mmcbot;

import dev.latvian.apps.json.JSONObject;

import java.time.Instant;

public class PollVote {
	public final Poll poll;
	public Instant createdTime;
	public long userId;
	public String comment;
	public VoteType type;

	public PollVote(Poll poll) {
		this.poll = poll;
		this.createdTime = Instant.EPOCH;
		this.userId = 0L;
		this.comment = "";
		this.type = VoteType.ABSTAIN;
	}

	public PollVote(Poll poll, JSONObject json) {
		this.poll = poll;
		this.createdTime = Instant.parse(json.asString("created_time"));
		this.userId = Long.parseUnsignedLong(json.asString("user_id"));
		this.comment = json.asString("comment");
		this.type = VoteType.getById(json.asString("type"));
	}

	public void toJSON(JSONObject json) {
		json.put("created_time", createdTime.toString());
		json.put("user_id", Long.toUnsignedString(userId));

		if (!comment.isEmpty()) {
			json.put("comment", comment);
		}

		json.put("type", type.id);
	}
}
