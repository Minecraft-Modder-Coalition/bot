package dev.latvian.apps.mmcbot;

import dev.latvian.apps.json.JSONObject;
import it.unimi.dsi.fastutil.longs.LongArraySet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.time.Instant;

public class ElectionVote {
	public final Election election;
	public Instant createdTime;
	public long userId;
	public String comment;
	public LongSet votedFor;

	public ElectionVote(Election election) {
		this.election = election;
		this.createdTime = Instant.EPOCH;
		this.userId = 0L;
		this.comment = "";
		this.votedFor = new LongArraySet();
	}

	public ElectionVote(Election election, JSONObject json) {
		this.election = election;
		this.createdTime = Instant.parse(json.asString("created_time"));
		this.userId = Long.parseUnsignedLong(json.asString("user_id"));
		this.comment = json.asString("comment");
		this.votedFor = new LongArraySet();

		for (var votedForId : json.asArray("voted_for").ofStrings()) {
			this.votedFor.add(Long.parseUnsignedLong(votedForId));
		}
	}

	public void toJSON(JSONObject json) {
		json.put("created_time", createdTime.toString());
		json.put("user_id", Long.toUnsignedString(userId));

		if (!comment.isEmpty()) {
			json.put("comment", comment);
		}

		var arr = json.addArray("voted_for");

		for (var votedForId : votedFor) {
			arr.add(Long.toUnsignedString(votedForId));
		}
	}
}
