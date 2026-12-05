package io.github.nlhomme.coolifymc.plugin;

import org.bukkit.configuration.file.FileConfiguration;

/** Values from config.yml. */
public record Settings(
        String url,
        int pollSeconds,
        int deployCooldownSeconds,
        int powerCooldownSeconds,
        int leverHoldSeconds,
        int chatLogLines,
        int bookLogLines,
        int bookMaxPages,
        boolean tuneWorlds,
        boolean autoBuild) {

    public static Settings load(FileConfiguration c) {
        return new Settings(
                c.getString("coolify.url", "http://coolify:8080"),
                c.getInt("poll-seconds", 10),
                c.getInt("cooldowns.deploy-seconds", 15),
                c.getInt("cooldowns.power-seconds", 10),
                c.getInt("lever-hold-seconds", 120),
                c.getInt("logs.chat-lines", 15),
                c.getInt("logs.book-lines", 300),
                Math.min(100, Math.max(1, c.getInt("logs.book-max-pages", 50))),
                c.getBoolean("tune-worlds", true),
                c.getBoolean("auto-build", true));
    }
}
