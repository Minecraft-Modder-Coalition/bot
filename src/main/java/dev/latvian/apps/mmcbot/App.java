package dev.latvian.apps.mmcbot;

import dev.latvian.apps.ansi.ANSI;
import dev.latvian.apps.ansi.command.CLI;
import dev.latvian.apps.ansi.command.CommandManager;
import dev.latvian.apps.ansi.log.Log;
import dev.latvian.apps.ansi.terminal.Terminal;
import dev.latvian.apps.json.JSON;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class App {
	public static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor();
	public static final ScheduledExecutorService BACKGROUND_TASKS = Executors.newSingleThreadScheduledExecutor();

	public static void io(Runnable runnable) {
		IO_EXECUTOR.execute(runnable);
	}

	public static App instance;

	public static void main(String[] args) throws Exception {
		instance = new App();
	}

	public boolean running;
	public final Path dataPath;
	public final Config config;
	public final Long2ObjectMap<GuildData> guildData;
	public final DiscordBot discordBot;

	public App() throws Exception {
		instance = this;
		running = true;
		Locale.setDefault(Locale.US);
		TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
		System.setProperty("java.awt.headless", "true");
		System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "WARN");
		// Security.addProvider(new EdDSASecurityProvider());

		Terminal.replaceSystemLog();

		this.dataPath = Files.createDirectories(Path.of("data")).toAbsolutePath();

		Log.info("Path: " + dataPath);

		var commands = new CommandManager();
		commands.add("rebuild", this::rebuild);
		commands.add("restart", this::restart);
		CLI.start(commands);

		var configPath = dataPath.resolve("config.json");
		config = Files.exists(configPath) ? JSON.DEFAULT.read(configPath).adapt(Config.class) : new Config();
		JSON.DEFAULT.write(configPath, config, true);

		this.guildData = new Long2ObjectOpenHashMap<>();

		var guildsPath = Files.createDirectories(dataPath.resolve("guilds"));

		try (var stream = Files.list(guildsPath)) {
			for (var directory : stream.filter(Files::isDirectory).toList()) {
				var data = getGuildData(Long.parseUnsignedLong(directory.getFileName().toString()));
				data.load(directory);
				guildData.put(data.id, data);
			}
		}

		discordBot = new DiscordBot(this);

		commands.add("update-commands", discordBot::updateCommands);
		commands.add("fix-messages", discordBot::fixMessages);

		BACKGROUND_TASKS.scheduleAtFixedRate(this::checkExpiration, 5L, 15L, TimeUnit.SECONDS);
	}

	public void rebuild() throws Exception {
		Log.error(ANSI.of("Building...").white().orangeBG());

		var process = new ProcessBuilder("./gradlew", "shadowJar").start();
		int result = process.waitFor();

		if (result == 0) {
			Log.info(ANSI.of("Building finished with no errors!").white().greenBG());
			restart();
		} else {
			Log.error("Building finished with error code " + result);

			try (var err = process.getErrorStream()) {
				Log.error(new String(err.readAllBytes()));
			}
		}
	}

	public void restart() {
		IO_EXECUTOR.shutdownNow().forEach(Runnable::run);
		BACKGROUND_TASKS.shutdownNow().forEach(Runnable::run);

		try {
			try {
				discordBot.jda.shutdownNow();
			} catch (Throwable ignored) {
			}
		} catch (Throwable ignored) {
		}

		System.exit(0);
	}

	public GuildData getGuildData(long guildId) {
		return guildData.computeIfAbsent(guildId, id -> new GuildData(this, id));
	}

	private void checkExpiration() {
		for (var guild : guildData.values()) {
			for (var poll : guild.polls) {
				poll.checkExpiration();
			}

			for (var election : guild.elections) {
				election.checkExpiration();
			}
		}
	}
}
