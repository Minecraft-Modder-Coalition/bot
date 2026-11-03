package dev.latvian.apps.mmcbot;

public class Config {
	public DiscordConfig discord = new DiscordConfig();

	public static class DiscordConfig {
		public String clientId = "";
		public String clientSecret = "";
		public String botToken = "";
	}
}
