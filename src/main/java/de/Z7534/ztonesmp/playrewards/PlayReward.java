package de.Z7534.ztonesmp.playrewards;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.playrewards.command.PlayRewardsCommand;
import de.Z7534.ztonesmp.playrewards.command.PlayRewardsTabCompleter;
import de.Z7534.ztonesmp.playrewards.config.ConfigManager;
import de.Z7534.ztonesmp.playrewards.database.DatabaseManager;
import de.Z7534.ztonesmp.playrewards.hook.GeyserHook;
import de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook;
import de.Z7534.ztonesmp.playrewards.hook.PlaceholderAPIHook;
import de.Z7534.ztonesmp.playrewards.listener.AfkDetectionListener;
import de.Z7534.ztonesmp.playrewards.listener.InventoryClickListener;
import de.Z7534.ztonesmp.playrewards.listener.PlayerConnectionListener;
import de.Z7534.ztonesmp.playrewards.service.PlaytimeService;
import de.Z7534.ztonesmp.playrewards.service.RewardClaimService;
import de.Z7534.ztonesmp.playrewards.service.StreakService;
import de.Z7534.ztonesmp.util.ConfigUtil;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginManager;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

public final class PlayReward {

    private static PlayReward instance;

    private final ZtoneSMP plugin;
    private FileConfiguration config;
    private final List<ScheduledTask> scheduledTasks = new ArrayList<>();

    private ConfigManager configManager;
    private DatabaseManager databaseManager;

    private GeyserHook geyserHook;
    private LuckPermsHook luckPermsHook;
    private PlaceholderAPIHook placeholderAPIHook;

    private PlaytimeService playtimeService;
    private StreakService streakService;
    private RewardClaimService rewardClaimService;

    public PlayReward(ZtoneSMP plugin) {
        this.plugin = plugin;
    }

    public void onEnable() {
        instance = this;

        this.configManager = new ConfigManager(this);
        this.configManager.initialize();

        this.databaseManager = new DatabaseManager(this);
        this.databaseManager.initialize();

        this.geyserHook = new GeyserHook();
        this.luckPermsHook = new LuckPermsHook();
        if (this.luckPermsHook.isAvailable()) {
            getLogger().info("PlayRewards: LuckPerms erfolgreich für wöchentliche Rang-Belohnungen angebunden!");
        }

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.placeholderAPIHook = new PlaceholderAPIHook(this);
            this.placeholderAPIHook.register();
            getLogger().info("PlayRewards: PlaceholderAPI erfolgreich angebunden!");
        }

        this.playtimeService = new PlaytimeService(this);
        this.streakService = new StreakService(this);
        this.rewardClaimService = new RewardClaimService(this);

        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(new PlayerConnectionListener(this), plugin);
        pm.registerEvents(new InventoryClickListener(this), plugin);
        pm.registerEvents(new AfkDetectionListener(this), plugin);

        PluginCommand command = plugin.getCommand("playrewards");
        if (command != null) {
            command.setExecutor(new PlayRewardsCommand(this));
            command.setTabCompleter(new PlayRewardsTabCompleter());
        }

        startScheduledTasks();

        getLogger().info("PlayRewards-Modul erfolgreich aktiviert!");
    }

    public void onDisable() {
        for (ScheduledTask task : scheduledTasks) {
            try {
                task.cancel();
            } catch (Exception ignored) {}
        }
        scheduledTasks.clear();

        if (placeholderAPIHook != null) {
            try {
                placeholderAPIHook.unregister();
            } catch (Throwable ignored) {}
        }

        if (databaseManager != null) {
            databaseManager.close();
        }

        getLogger().info("PlayRewards-Modul wurde deaktiviert.");
    }

    private void startScheduledTasks() {
        scheduledTasks.add(Bukkit.getAsyncScheduler().runAtFixedRate(plugin, task -> {
            if (playtimeService != null) {
                playtimeService.updateAfkAndSessions();
            }
        }, 5L, 10L, TimeUnit.SECONDS));

        scheduledTasks.add(Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, task -> {
            if (streakService != null) {
                streakService.checkMidnightResets();
            }
        }, 200L, 1200L));
    }

    public void saveDefaultConfig() {
        reloadConfig();
    }

    public void saveResource(String resourcePath, boolean replace) {
        if (resourcePath == null || resourcePath.isEmpty()) return;
        resourcePath = resourcePath.replace('\\', '/');
        File outFile = new File(getDataFolder(), resourcePath);
        if (!replace && outFile.exists()) {
            return;
        }
        outFile.getParentFile().mkdirs();
        String embeddedPath = "playrewards/" + resourcePath;
        try (InputStream in = plugin.getResource(embeddedPath)) {
            if (in != null) {
                Files.copy(in, outFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } else {
                getLogger().warning("Resource not found: " + embeddedPath);
            }
        } catch (Exception e) {
            getLogger().severe("Could not save resource " + resourcePath + ": " + e.getMessage());
        }
    }

    public void reloadConfig() {
        File configFile = new File(getDataFolder(), "config.yml");
        this.config = ConfigUtil.loadAndSync(plugin, configFile, "playrewards/config.yml");
    }

    public FileConfiguration getConfig() {
        if (config == null) {
            reloadConfig();
        }
        return config;
    }

    public File getDataFolder() {
        return new File(plugin.getDataFolder(), "playrewards");
    }

    public ZtoneSMP getPlugin() {
        return plugin;
    }

    public Server getServer() {
        return plugin.getServer();
    }

    public Logger getLogger() {
        return plugin.getLogger();
    }

    public PluginDescriptionFile getDescription() {
        return plugin.getDescription();
    }

    public static PlayReward getInstance() {
        return instance;
    }

    public String getPrefix() {
        return getConfig().getString("prefix", "<gradient:#FFAA00:#FF5500><bold>ᴘʟᴀʏʀᴇᴡᴀʀᴅ</bold></gradient> <dark_gray>»</dark_gray> <reset>");
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public GeyserHook getGeyserHook() {
        return geyserHook;
    }

    public LuckPermsHook getLuckPermsHook() {
        return luckPermsHook;
    }

    public PlaytimeService getPlaytimeService() {
        return playtimeService;
    }

    public StreakService getStreakService() {
        return streakService;
    }

    public RewardClaimService getRewardClaimService() {
        return rewardClaimService;
    }
}
