package de.Z7534.ztonesmp.playrewards.config;

import de.Z7534.ztonesmp.playrewards.PlayReward;

import java.io.File;

public class ConfigManager {

    private final PlayReward plugin;
    private final DailyConfig dailyConfig;
    private final StreakConfig streakConfig;
    private final PlaytimeConfig playtimeConfig;
    private final RankConfig rankConfig;

    public ConfigManager(PlayReward plugin) {
        this.plugin = plugin;
        this.dailyConfig = new DailyConfig(plugin.getDataFolder());
        this.streakConfig = new StreakConfig(plugin.getDataFolder());
        this.playtimeConfig = new PlaytimeConfig(plugin.getDataFolder());
        this.rankConfig = new RankConfig(plugin.getDataFolder());
    }

    public void initialize() {
        saveResourceIfNotExists("rewards/daily.yml");
        saveResourceIfNotExists("rewards/streak.yml");
        saveResourceIfNotExists("rewards/playtime.yml");
        saveResourceIfNotExists("rewards/ranks.yml");

        reloadAll();
    }

    private void saveResourceIfNotExists(String resourcePath) {
        File file = new File(plugin.getDataFolder(), resourcePath);
        if (!file.exists()) {
            plugin.saveResource(resourcePath, false);
        }
    }

    public void reloadAll() {
        plugin.reloadConfig();
        dailyConfig.load();
        streakConfig.load();
        playtimeConfig.load();
        rankConfig.load();
    }

    public DailyConfig getDailyConfig() {
        return dailyConfig;
    }

    public StreakConfig getStreakConfig() {
        return streakConfig;
    }

    public PlaytimeConfig getPlaytimeConfig() {
        return playtimeConfig;
    }

    public RankConfig getRankConfig() {
        return rankConfig;
    }
}
