package dev.latvian.apps.mmcbot;

import dev.latvian.apps.ansi.log.Log;
import dev.latvian.apps.json.JSON;
import dev.latvian.apps.json.JSONObject;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectSortedMap;
import it.unimi.dsi.fastutil.longs.LongArraySet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class GuildData {
	public final App app;
	public final long id;
	public String name;
	public long pollChannelId;
	public int lastPollId;
	public int lastElectionId;
	public boolean disabled;
	public LongSet adminRoles;
	public final List<Poll> polls;
	public final List<Election> elections;
	public Long2ObjectSortedMap<Member> members;

	public GuildData(App app, long id) {
		this.app = app;
		this.id = id;
		this.name = "Unknown";
		this.pollChannelId = 0L;
		this.lastPollId = 0;
		this.lastElectionId = 0;
		this.disabled = false;
		this.adminRoles = new LongArraySet();
		this.polls = new ArrayList<>();
		this.elections = new ArrayList<>();
		this.members = new Long2ObjectLinkedOpenHashMap<>(0);
	}

	public void load(Path directory) throws IOException {
		var dataPath = directory.resolve("data.json");

		if (Files.exists(dataPath)) {
			var data = JSON.DEFAULT.read(dataPath).readObject();
			name = data.asString("name");
			pollChannelId = Long.parseUnsignedLong(data.asString("poll_channel_id"));
			lastPollId = data.asInt("last_poll_id");
			lastElectionId = data.asInt("last_election_id");
			disabled = data.asBoolean("disabled");
			adminRoles = new LongArraySet();

			if (data.containsKey("admin_roles")) {

				for (var id : data.asArray("admin_roles").ofStrings()) {
					adminRoles.add(Long.parseUnsignedLong(id));
				}
			}
		} else {
			saveData(dataPath);
		}

		var pollsPath = Files.createDirectories(directory.resolve("polls"));

		try (var stream = Files.list(pollsPath)) {
			for (var file : stream.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().endsWith(".json")).toList()) {
				polls.add(new Poll(this, JSON.DEFAULT.read(file).readObject()));
			}
		}

		var electionsPath = Files.createDirectories(directory.resolve("elections"));

		try (var stream = Files.list(electionsPath)) {
			for (var file : stream.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().endsWith(".json")).toList()) {
				elections.add(new Election(this, JSON.DEFAULT.read(file).readObject()));
			}
		}

		Log.info(name + " loaded " + polls.size() + " polls, " + elections.size() + " elections");
	}

	public Path getDirectory() throws IOException {
		return Files.createDirectories(app.dataPath.resolve("guilds").resolve(Long.toUnsignedString(id)));
	}

	public void saveData(Path path) throws IOException {
		var json = JSONObject.of();
		json.put("name", name);
		json.put("poll_channel_id", Long.toUnsignedString(pollChannelId));
		json.put("last_poll_id", lastPollId);
		json.put("last_election_id", lastElectionId);
		json.put("disabled", disabled);

		var adminRolesJson = json.addArray("admin_roles");

		for (var id : adminRoles) {
			adminRolesJson.add(Long.toUnsignedString(id));
		}

		JSON.DEFAULT.write(path, json, true);
	}

	public void saveData() {
		App.io(() -> {
			try {
				saveData(getDirectory().resolve("data.json"));
			} catch (Exception ex) {
				Log.error(ex);
			}
		});
	}

	@Nullable
	public GuildChannel getPollChannel() {
		return pollChannelId == 0L ? null : app.discordBot.jda.getGuildChannelById(pollChannelId);
	}

	@Nullable
	public Poll getPoll(String uniqueId) {
		long createdTimeMillis = Long.parseUnsignedLong(uniqueId);

		for (var poll : polls) {
			if (poll.createdTimeMillis == createdTimeMillis) {
				return poll;
			}
		}

		return null;
	}

	@Nullable
	public Election getElection(String id) {
		long createdTimeMillis = Long.parseUnsignedLong(id);

		for (var election : elections) {
			if (election.createdTimeMillis == createdTimeMillis) {
				return election;
			}
		}

		return null;
	}

	public void updateMembers(Guild guild) {
		guild.loadMembers().onSuccess(m -> {
			var map = new Long2ObjectLinkedOpenHashMap<Member>(m.size());

			for (var member : m) {
				if (!member.getUser().isBot() && !member.getUser().isSystem()) {
					map.put(member.getIdLong(), member);
				}
			}

			members = map;
			Log.info("Updated members of " + name + ": " + m.size());
		});
	}

	public boolean isAdmin(Member member) {
		for (var role : member.getUnsortedRoles()) {
			if (adminRoles.contains(role.getIdLong())) {
				return true;
			}
		}

		return false;
	}
}
