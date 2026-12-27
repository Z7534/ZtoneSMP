package de.Z7534.ztonesmp;

import de.Z7534.ztonesmp.clansystem.commands.ClanAdminCommand;
import de.Z7534.ztonesmp.clansystem.commands.ClanCommand;
import de.Z7534.ztonesmp.clansystem.gui.ClanChestGUI;
import de.Z7534.ztonesmp.clansystem.listeners.ChatListener;
import de.Z7534.ztonesmp.clansystem.listeners.ClanQuestListener;
import de.Z7534.ztonesmp.clansystem.listeners.GUIListener;
import de.Z7534.ztonesmp.clansystem.listeners.PlayerListener;
import de.Z7534.ztonesmp.clansystem.listeners.PvPListener;
import de.Z7534.ztonesmp.clansystem.managers.*;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.placeholders.ClanPlaceholders;
import de.Z7534.ztonesmp.clearlag.ClearLagModule;
import de.Z7534.ztonesmp.commands.ZtoneSMPCommand;
import de.Z7534.ztonesmp.deathchest.Deathchest;
import de.Z7534.ztonesmp.dragonegg.DragonEggModule;
import de.Z7534.ztonesmp.itemstacker.ItemStackerModule;
import de.Z7534.ztonesmp.listeners.ModuleCommandFilterListener;
import de.Z7534.ztonesmp.managers.DatabaseBackupManager;
import de.Z7534.ztonesmp.playrewards.PlayReward;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

public final class ZtoneSMP extends JavaPlugin {

    private static ZtoneSMP instance;

    private ConfigManager configManager;
    private MessageManager messageManager;
    private DatabaseManager databaseManager;
    private DatabaseBackupManager databaseBackupManager;

    private ClanManager clanManager;
    private AllianceManager allianceManager;
    private ChatInputManager chatInputManager;
    private GlowManager glowManager;
    private TeleportManager teleportManager;
    private EconomyManager economyManager;
    private ClanTaxManager taxManager;
    private ClanActivityLogManager activityLogManager;
    private ClanQuestManager clanQuestManager;
    private ClanPingManager clanPingManager;
    private ClanInactivityManager clanInactivityManager;

    private ClearLagModule clearLag;
    private Deathchest deathchest;
    private DragonEggModule dragonEgg;
    private ItemStackerModule itemStacker;
    private PlayReward playReward;

    private ModuleCommandFilterListener moduleCommandFilterListener;
    private final java.util.List<ClanPlaceholders> registeredPlaceholders = new java.util.ArrayList<>();

    @Override
    public void onLoad() {
        instance = this;
    }

    @Override
    public void onEnable() {
        instance = this;

        getLogger().info("========================================");
        getLogger().info("  ZTONESMP v" + getDescription().getVersion() + " (Folia 26.2)");
        getLogger().info("  Autor: Z7534");
        getLogger().info("========================================");

        this.configManager = new ConfigManager(this);

        this.databaseManager = new DatabaseManager(this);
        if (!databaseManager.connect()) {
            getLogger().severe("Konnte keine Verbindung zur zentralen Datenbank herstellen!");
        }

        this.databaseBackupManager = new DatabaseBackupManager(this);
        this.databaseBackupManager.start();

        boolean clansystemEnabled = configManager.isClansystemEnabled();
        boolean clankasseEnabled = configManager.isClankasseEnabled();
        boolean clearlagEnabled = configManager.isClearlagEnabled();
        boolean deathchestEnabled = configManager.isDeathchestEnabled();
        boolean dragoneggEnabled = configManager.isDragoneggEnabled();
        boolean itemstackerEnabled = configManager.isItemstackerEnabled();
        boolean playrewardsEnabled = configManager.isPlayrewardsEnabled();

        getLogger().info("----------------------------------------");
        getLogger().info("  Module Status:");
        getLogger().info("  - Clansystem:  " + (clansystemEnabled ? "Aktiviert" : "Deaktiviert"));
        getLogger().info("  - ClearLag:    " + (clearlagEnabled ? "Aktiviert" : "Deaktiviert"));
        getLogger().info("  - Deathchest:  " + (deathchestEnabled ? "Aktiviert" : "Deaktiviert"));
        getLogger().info("  - DragonEgg:   " + (dragoneggEnabled ? "Aktiviert" : "Deaktiviert"));
        getLogger().info("  - ItemStacker: " + (itemstackerEnabled ? "Aktiviert" : "Deaktiviert"));
        getLogger().info("  - PlayRewards: " + (playrewardsEnabled ? "Aktiviert" : "Deaktiviert"));
        getLogger().info("----------------------------------------");

        if (clansystemEnabled) {
            try {
                if (databaseManager == null || databaseManager.getDataSource() == null) {
                    getLogger().severe("Keine Verbindung zur zentralen Datenbank! Clansystem-Modul wird deaktiviert.");
                } else {
                    databaseManager.createTables();
                    this.messageManager = new MessageManager(this);

                    if (clankasseEnabled) {
                        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
                            getLogger().info("Vault nicht gefunden - Clankasse bleibt deaktiviert.");
                            this.economyManager = null;
                        } else {
                            try {
                                this.economyManager = new EconomyManager(this);
                            } catch (Throwable t) {
                                getLogger().severe("Clankasse konnte nicht initialisiert werden: " + t.getMessage());
                                this.economyManager = null;
                            }
                        }
                    }

                    this.clanManager = new ClanManager(this);
                    this.allianceManager = new AllianceManager(this);
                    this.chatInputManager = new ChatInputManager(this);
                    this.glowManager = new GlowManager(this);
                    this.teleportManager = new TeleportManager(this);
                    this.taxManager = new ClanTaxManager(this);
                    this.activityLogManager = new ClanActivityLogManager(this);
                    this.clanQuestManager = new ClanQuestManager(this);
                    this.clanPingManager = new ClanPingManager(this);
                    this.clanInactivityManager = new ClanInactivityManager(this);

                    clanManager.loadAllClans();
                    glowManager.setupAll();
                    taxManager.start();
                    clanQuestManager.start();
                    clanPingManager.start();
                    clanInactivityManager.start();

                    ClanCommand clanCommand = new ClanCommand(this);
                    PluginCommand clanCmd = getCommand("clan");
                    if (clanCmd != null) {
                        clanCmd.setExecutor(clanCommand);
                        clanCmd.setTabCompleter(clanCommand);
                    }

                    ClanAdminCommand clanAdminCommand = new ClanAdminCommand(this);
                    PluginCommand clanAdminCmd = getCommand("clanadmin");
                    if (clanAdminCmd != null) {
                        clanAdminCmd.setExecutor(clanAdminCommand);
                        clanAdminCmd.setTabCompleter(clanAdminCommand);
                    }

                    Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);
                    Bukkit.getPluginManager().registerEvents(new ChatListener(this), this);
                    Bukkit.getPluginManager().registerEvents(new PvPListener(this), this);
                    Bukkit.getPluginManager().registerEvents(new GUIListener(this), this);
                    Bukkit.getPluginManager().registerEvents(new ClanQuestListener(this), this);
                    Bukkit.getPluginManager().registerEvents(teleportManager, this);

                    if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                        try {
                            ClanPlaceholders p1 = new ClanPlaceholders(this, "clansystem");
                            p1.register();
                            registeredPlaceholders.add(p1);
                            try {
                                ClanPlaceholders p2 = new ClanPlaceholders(this, "ztonesmp");
                                p2.register();
                                registeredPlaceholders.add(p2);
                            } catch (Throwable ignored) {
                            }
                            getLogger().info("PlaceholderAPI gefunden - Clan-Platzhalter registriert!");
                        } catch (Throwable t) {
                            getLogger().warning("Clan-Platzhalter konnten nicht registriert werden: " + t.getMessage());
                        }
                    }
                }
            } catch (Throwable t) {
                handleModuleInitError("ClanSystem", t);
            }
        }

        if (clearlagEnabled) {
            try {
                this.clearLag = new ClearLagModule(this);
                this.clearLag.onEnable();
            } catch (Throwable t) {
                handleModuleInitError("ClearLag", t);
                this.clearLag = null;
            }
        }

        if (deathchestEnabled) {
            try {
                this.deathchest = new Deathchest(this);
                this.deathchest.onEnable();
            } catch (Throwable t) {
                handleModuleInitError("Deathchest", t);
                this.deathchest = null;
            }
        }

        if (dragoneggEnabled) {
            try {
                this.dragonEgg = new DragonEggModule(this);
                this.dragonEgg.onEnable();
            } catch (Throwable t) {
                handleModuleInitError("DragonEgg", t);
                this.dragonEgg = null;
            }
        }

        if (itemstackerEnabled) {
            try {
                this.itemStacker = new ItemStackerModule(this);
                this.itemStacker.onEnable();
            } catch (Throwable t) {
                handleModuleInitError("ItemStacker", t);
                this.itemStacker = null;
            }
        }

        if (playrewardsEnabled) {
            try {
                this.playReward = new PlayReward(this);
                this.playReward.onEnable();
            } catch (Throwable t) {
                handleModuleInitError("PlayRewards", t);
                this.playReward = null;
            }
        }

        PluginCommand mainCmd = getCommand("ztonesmp");
        if (mainCmd != null) {
            ZtoneSMPCommand executor = new ZtoneSMPCommand(this);
            mainCmd.setExecutor(executor);
            mainCmd.setTabCompleter(executor);
        }

        this.moduleCommandFilterListener = new ModuleCommandFilterListener(this);
        Bukkit.getPluginManager().registerEvents(this.moduleCommandFilterListener, this);

        new de.Z7534.ztonesmp.util.GitHubUpdateChecker(this, "Z7534", "ZtoneSMP", "ztonesmp.admin").start();

        getLogger().info("ZtoneSMP erfolgreich aktiviert!");
    }

    private void handleModuleInitError(String moduleName, Throwable t) {
        getLogger().severe("Fehler beim Aktivieren des " + moduleName + "-Moduls: "
                + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
        getLogger().fine(moduleName + " Init-Fehler: " + t);
    }

    @Override
    public void onDisable() {
        if (itemStacker != null) {
            try {
                itemStacker.onDisable();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Deaktivieren von ItemStacker: " + t.getMessage());
            }
        }

        if (dragonEgg != null) {
            try {
                dragonEgg.onDisable();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Deaktivieren von DragonEgg: " + t.getMessage());
            }
        }

        if (clearLag != null) {
            try {
                clearLag.onDisable();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Deaktivieren von ClearLag: " + t.getMessage());
            }
        }

        if (deathchest != null) {
            try {
                deathchest.onDisable();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Deaktivieren von Deathchest: " + t.getMessage());
            }
        }

        if (playReward != null) {
            try {
                playReward.onDisable();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Deaktivieren von PlayRewards: " + t.getMessage());
            }
        }

        if (configManager != null && configManager.isClansystemEnabled()) {
            try {
                ClanChestGUI.closeAllOpenChests(this);
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Schließen der Clan-Truhen: " + t.getMessage());
            }

            if (taxManager != null) {
                try {
                    taxManager.stop();
                } catch (Throwable t) {
                    getLogger().warning("Fehler beim Beenden des TaxManagers: " + t.getMessage());
                }
            }

            if (clanQuestManager != null) {
                try {
                    clanQuestManager.stop();
                } catch (Throwable t) {
                    getLogger().warning("Fehler beim Beenden des ClanQuestManagers: " + t.getMessage());
                }
            }

            if (clanPingManager != null) {
                try {
                    clanPingManager.stop();
                } catch (Throwable t) {
                    getLogger().warning("Fehler beim Beenden des ClanPingManagers: " + t.getMessage());
                }
            }

            if (clanInactivityManager != null) {
                try {
                    clanInactivityManager.touchAllOnlineMembers();
                    clanInactivityManager.stop();
                } catch (Throwable t) {
                    getLogger().warning("Fehler beim Beenden des ClanInactivityManagers: " + t.getMessage());
                }
            }

            if (glowManager != null) {
                try {
                    glowManager.shutdown();
                } catch (Throwable t) {
                    getLogger().warning("Fehler beim Deaktivieren des GlowManagers: " + t.getMessage());
                }
            }

            if (clanManager != null) {
                try {
                    clanManager.saveAllClans();
                } catch (Throwable t) {
                    getLogger().warning("Fehler beim Speichern der Clans: " + t.getMessage());
                }
            }
        }

        // Shutdown-Backup IMMER ausführen bevor Datenbank getrennt wird!
        if (databaseBackupManager != null) {
            try {
                databaseBackupManager.stop();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Shutdown-Backup: " + t.getMessage());
            }
        }

        for (ClanPlaceholders ph : registeredPlaceholders) {
            try {
                ph.unregister();
            } catch (Throwable ignored) {
            }
        }
        registeredPlaceholders.clear();
        de.Z7534.ztonesmp.clansystem.gui.AbstractGUI.clearAll();

        try {
            Bukkit.getAsyncScheduler().cancelTasks(this);
        } catch (Throwable ignored) {
        }
        try {
            Bukkit.getGlobalRegionScheduler().cancelTasks(this);
        } catch (Throwable ignored) {
        }

        if (databaseManager != null) {
            try {
                databaseManager.disconnect();
            } catch (Throwable t) {
                getLogger().warning("Fehler beim Trennen der Datenbank: " + t.getMessage());
            }
        }

        instance = null;
        getLogger().info("ZtoneSMP deaktiviert!");
    }

    public void reload() {
        reloadConfig();
        if (configManager != null) {
            configManager.reload();
        }

        if (databaseBackupManager != null) {
            databaseBackupManager.cancelTask();
            databaseBackupManager.start();
        }

        if (moduleCommandFilterListener != null) {
            moduleCommandFilterListener.recalculateDisabledCommands();
        }

        if (dragonEgg != null && configManager.isDragoneggEnabled()) {
            dragonEgg.reload();
        }
        if (itemStacker != null && configManager.isItemstackerEnabled()) {
            itemStacker.reload();
        }
        if (deathchest != null && configManager.isDeathchestEnabled()) {
            deathchest.reload();
        }
        if (clearLag != null && configManager.isClearlagEnabled()) {
            clearLag.reload();
        }
        if (playReward != null && configManager.isPlayrewardsEnabled()) {
            playReward.getConfigManager().reloadAll();
        }
        if (messageManager != null) {
            messageManager.reload();
        }
        if (configManager.isClansystemEnabled() && clanManager != null) {
            clanManager.saveAllClans();
            clanManager.loadAllClans();
            if (glowManager != null) {
                glowManager.setupAll();
            }
            if (taxManager != null) {
                taxManager.start();
            }
            if (clanQuestManager != null) {
                clanQuestManager.start();
            }
            if (clanPingManager != null) {
                clanPingManager.start();
            }
            if (clanInactivityManager != null) {
                clanInactivityManager.start();
            }
        }
    }

    public boolean isSameClan(UUID a, UUID b) {
        if (clanManager == null || a == null || b == null) return false;
        Clan clanA = clanManager.getClanByPlayer(a);
        Clan clanB = clanManager.getClanByPlayer(b);
        return clanA != null && clanB != null && clanA.getId() == clanB.getId();
    }

    public boolean isAlly(UUID a, UUID b) {
        if (clanManager == null || a == null || b == null) return false;
        Clan clanA = clanManager.getClanByPlayer(a);
        Clan clanB = clanManager.getClanByPlayer(b);
        return clanA != null && clanB != null && clanA.isAlliedWith(clanB.getId());
    }

    public boolean isClanFriendlyFireBlocked(UUID attackerUuid, UUID victimUuid) {
        if (clanManager == null || configManager == null || !configManager.isClansystemEnabled()
                || attackerUuid == null || victimUuid == null) {
            return false;
        }
        Clan clanA = clanManager.getClanByPlayer(attackerUuid);
        Clan clanB = clanManager.getClanByPlayer(victimUuid);
        if (clanA == null || clanB == null) {
            return false;
        }
        if (clanA.getId() == clanB.getId()) {
            return Clan.shouldBlockClanFriendlyFire(configManager.isDisableFriendlyFire(), clanA);
        }
        return Clan.shouldBlockAllyFriendlyFire(configManager.isDisableAllyFire(), clanA, clanB);
    }

    public boolean isDragonEggGlowing(Player player) {
        return dragonEgg != null && dragonEgg.getManager() != null && dragonEgg.getManager().isGlowing(player);
    }

    public boolean hasAnyDragonEggGlowing() {
        return dragonEgg != null && dragonEgg.getManager() != null && dragonEgg.getManager().hasAnyGlowing();
    }

    public static ZtoneSMP getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public DatabaseBackupManager getDatabaseBackupManager() {
        return databaseBackupManager;
    }

    public ClanManager getClanManager() {
        return clanManager;
    }

    public AllianceManager getAllianceManager() {
        return allianceManager;
    }

    public ChatInputManager getChatInputManager() {
        return chatInputManager;
    }

    public GlowManager getGlowManager() {
        return glowManager;
    }

    public TeleportManager getTeleportManager() {
        return teleportManager;
    }

    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    public ClanTaxManager getTaxManager() {
        return taxManager;
    }

    public ClanActivityLogManager getActivityLogManager() {
        return activityLogManager;
    }

    public ClanQuestManager getClanQuestManager() {
        return clanQuestManager;
    }

    public ClanPingManager getClanPingManager() {
        return clanPingManager;
    }

    public ClanInactivityManager getClanInactivityManager() {
        return clanInactivityManager;
    }

    public ClearLagModule getClearLag() {
        return clearLag;
    }

    public Deathchest getDeathchest() {
        return deathchest;
    }

    public DragonEggModule getDragonEgg() {
        return dragonEgg;
    }

    public ItemStackerModule getItemStacker() {
        return itemStacker;
    }

    public PlayReward getPlayReward() {
        return playReward;
    }

    public ModuleCommandFilterListener getModuleCommandFilterListener() {
        return moduleCommandFilterListener;
    }
}
