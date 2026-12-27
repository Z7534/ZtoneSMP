package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanRank;
import de.Z7534.ztonesmp.clansystem.models.Permission;
import de.Z7534.ztonesmp.clansystem.storage.StorageType;
import de.Z7534.ztonesmp.util.ConfigUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.util.*;
import java.util.regex.Pattern;

public class ConfigManager {

    public static final double MAX_TAX_LIMIT = 300_000_000.0;

    private static final List<String> DEFAULT_ICONS = List.of(
            "SHIELD", "COAL_BLOCK", "COPPER_BLOCK", "IRON_BLOCK", "GOLD_BLOCK",
            "EMERALD_BLOCK", "AMETHYST_BLOCK", "DIAMOND_BLOCK", "NETHERITE_BLOCK",
            "TOTEM_OF_UNDYING", "DIAMOND_SWORD", "NETHERITE_SWORD", "GOLDEN_APPLE",
            "NETHER_STAR", "DRAGON_HEAD", "BEACON", "END_CRYSTAL", "TRIDENT"
    );

    public static class TaxBracket {
        private final double min;
        private final double max;
        private final double multiplier;
        private final double flatTax;

        public TaxBracket(double min, double max, double multiplier, double flatTax) {
            this.min = min;
            this.max = max;
            this.multiplier = multiplier;
            this.flatTax = flatTax;
        }

        public double getMin() {
            return min;
        }

        public double getMax() {
            return max;
        }

        public double getMultiplier() {
            return multiplier;
        }

        public double getFlatTax() {
            return flatTax;
        }

        public boolean matches(double balance) {
            if (balance < min) {
                return false;
            }
            if (max >= 0 && balance > max) {
                return false;
            }
            return true;
        }

        public double calculate(double balance) {
            double effectiveBalance = Math.max(0.0, balance);
            return (effectiveBalance * multiplier) + flatTax;
        }
    }

    private final ZtoneSMP plugin;
    private FileConfiguration globalConfig;
    private FileConfiguration config;

    // Module-Schalter (aus globaler config.yml)
    private boolean clansystemEnabled = true;
    private boolean clearlagEnabled = true;
    private boolean deathchestEnabled = true;
    private boolean dragoneggEnabled = true;
    private boolean itemstackerEnabled = true;
    private boolean playrewardsEnabled = true;

    // Datenbank-Backups (aus globaler config.yml)
    private boolean backupEnabled = true;
    private int backupIntervalMinutes = 5;
    private int backupMaxCount = 50;

    // Clankasse
    private boolean clankasseEnabled = true;

    // Datenbank-Einstellungen
    private StorageType storageType = StorageType.SQLITE;
    private String dbFile = "clans.db";
    private String dbTablePrefix = "clan_";
    private String mariaDbHost = "localhost";
    private int mariaDbPort = 3306;
    private String mariaDbDatabase = "ztonesmp";
    private String mariaDbUsername = "root";
    private String mariaDbPassword = "";
    private boolean mariaDbUseSsl = false;
    private int mariaDbPoolSize = 10;

    // Clan-Einstellungen & Limits (alle Features ab Erstellung freigeschaltet)
    private int clanNameMinLength = 3;
    private int clanNameMaxLength = 16;
    private Pattern clanNamePattern = Pattern.compile("^[a-zA-ZÄÜÖäüö0-9_]+$");
    private int maxMembers = 100;
    private int maxWarps = 17;
    private int maxHomes = 1;
    private int chestRows = 6;
    private String defaultIcon = "SHIELD";
    private List<String> availableIcons = new ArrayList<>(DEFAULT_ICONS);
    private long leaveCooldownSeconds = 86400L;
    private Clan.JoinType defaultJoinType = Clan.JoinType.INVITE;

    // Suffix
    private int suffixMaxLength = 10;
    private boolean allowMagic = false;
    private List<String> suffixBlacklist = new ArrayList<>();

    // Teleport
    private int teleportWarmup = 3;
    private int teleportCooldown = 60;
    private boolean cancelOnMove = true;
    private boolean cancelOnDamage = true;

    // PvP & Kill-Counter
    private boolean countKills = true;
    private boolean countClanlessKills = true;
    private boolean disableFriendlyFire = true;
    private boolean disableAllyFire = true;

    // Broadcasts
    private boolean broadcastClanCreated = true;
    private boolean broadcastClanDisbanded = true;
    private boolean broadcastMemberJoined = true;
    private boolean broadcastMemberLeft = true;
    private boolean broadcastMemberKicked = true;
    private boolean broadcastAllianceFormed = true;
    private boolean broadcastAllianceBroken = true;

    private final List<ClanRank> defaultRanks = new ArrayList<>();
    private boolean chestLogging = true;

    private boolean questsEnabled = true;
    private double questRewardMoney = 2500.0;
    private double questTaxDiscountPerQuest = 10.0;
    private double questMaxTaxDiscount = 30.0;
    private final Map<de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType, Long> questTargets = new EnumMap<>(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType.class);

    private boolean pingEnabled = true;
    private int pingDurationSeconds = 25;
    private int pingCooldownSeconds = 10;

    private boolean activityLogEnabled = true;
    private int activityLogMaxEntries = 200;

    private boolean clanInactivityCleanupEnabled = true;
    private int clanInactivityCleanupDays = 40;
    private int clanInactivityCheckIntervalMinutes = 60;

    // Steuern (Taxes)
    private boolean taxesEnabled = true;
    private int taxesIntervalDays = 7;
    private int taxesGracePeriodDays = 14;
    private double taxesBaseTax = 500.0;
    private List<TaxBracket> taxesBrackets = new ArrayList<>();

    public ConfigManager(ZtoneSMP plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File globalFile = new File(plugin.getDataFolder(), "config.yml");
        this.globalConfig = ConfigUtil.loadAndSync(plugin, globalFile, "config.yml");

        this.clansystemEnabled = globalConfig.getBoolean("modules.clansystem", true);
        this.clearlagEnabled = globalConfig.getBoolean("modules.clearlag", true);
        this.deathchestEnabled = globalConfig.getBoolean("modules.deathchest", true);
        this.dragoneggEnabled = globalConfig.getBoolean("modules.dragonegg", true);
        this.itemstackerEnabled = globalConfig.getBoolean("modules.itemstacker", true);
        this.playrewardsEnabled = globalConfig.getBoolean("modules.playrewards", true);

        this.backupEnabled = globalConfig.getBoolean("database-backup.enabled", true);
        this.backupIntervalMinutes = Math.max(1, globalConfig.getInt("database-backup.interval-minutes", 5));
        this.backupMaxCount = Math.max(5, globalConfig.getInt("database-backup.max-backups", 50));

        loadDatabaseSettings();

        File clanConfigFile = new File(plugin.getDataFolder(), "clansystem/config.yml");
        this.config = ConfigUtil.loadAndSync(plugin, clanConfigFile, "clansystem/config.yml");

        this.clankasseEnabled = config.getBoolean("clankasse.enabled", true);
        loadClanSettings();
        loadSuffixSettings();
        loadTeleportSettings();
        loadPvPSettings();
        loadBroadcastSettings();
        loadDefaultRanks();
        loadTaxesSettings();
        loadExtraClanSettings();
        this.chestLogging = config.getBoolean("chest-logging", true);
    }

    private void loadDatabaseSettings() {
        ConfigurationSection db = globalConfig.getConfigurationSection("database");
        if (db != null) {
            String typeStr = db.getString("type", "SQLITE");
            try {
                this.storageType = StorageType.valueOf(typeStr.toUpperCase());
            } catch (IllegalArgumentException e) {
                this.storageType = StorageType.SQLITE;
            }

            String file = db.getString("file");
            if (file == null || file.isBlank()) {
                file = db.getString("sqlite.file", "clans.db");
            }
            this.dbFile = file;

            String prefix = db.getString("table-prefix");
            if (prefix == null || prefix.isBlank()) {
                prefix = db.getString("prefix", "clan_");
            }
            this.dbTablePrefix = prefix;

            this.mariaDbHost = db.getString("mariadb.host", "localhost");
            this.mariaDbPort = db.getInt("mariadb.port", 3306);
            this.mariaDbDatabase = db.getString("mariadb.database", "ztonesmp");
            this.mariaDbUsername = db.getString("mariadb.username", "root");
            this.mariaDbPassword = db.getString("mariadb.password", "");
            this.mariaDbUseSsl = db.getBoolean("mariadb.use-ssl", false);
            this.mariaDbPoolSize = db.getInt("mariadb.pool-size", 10);
        } else {
            this.storageType = StorageType.SQLITE;
            this.dbFile = "clans.db";
            this.dbTablePrefix = "clan_";
            this.mariaDbHost = "localhost";
            this.mariaDbPort = 3306;
            this.mariaDbDatabase = "ztonesmp";
            this.mariaDbUsername = "root";
            this.mariaDbPassword = "";
            this.mariaDbUseSsl = false;
            this.mariaDbPoolSize = 10;
        }
    }

    private void loadClanSettings() {
        ConfigurationSection clan = config.getConfigurationSection("clan");
        if (clan != null) {
            clanNameMinLength = clan.getInt("name.min-length", 3);
            clanNameMaxLength = clan.getInt("name.max-length", 16);
            clanNamePattern = Pattern.compile(clan.getString("name.allowed-characters", "^[a-zA-ZÄÜÖäüö0-9_]+$"));
            maxMembers = Math.max(1, clan.getInt("max-members", 100));
            maxWarps = Math.max(0, clan.getInt("max-warps", 17));
            maxHomes = Math.max(0, clan.getInt("max-homes", 1));
            chestRows = Math.max(1, Math.min(6, clan.getInt("chest-rows", 6)));
            defaultIcon = clan.getString("default-icon", "SHIELD");

            List<String> configuredIcons = clan.getStringList("icons");
            if (configuredIcons != null && !configuredIcons.isEmpty()) {
                availableIcons = new ArrayList<>(configuredIcons);
            } else {
                availableIcons = new ArrayList<>(DEFAULT_ICONS);
            }

            if (clan.contains("leave-cooldown-hours")) {
                double hours = clan.getDouble("leave-cooldown-hours", -1.0);
                if (hours >= 0.0) {
                    leaveCooldownSeconds = Math.max(0L, Math.round(hours * 3600.0));
                } else {
                    leaveCooldownSeconds = parseDurationSeconds(clan.get("leave-cooldown"), 86400L);
                }
            } else {
                leaveCooldownSeconds = parseDurationSeconds(clan.get("leave-cooldown"), 86400L);
            }

            try {
                defaultJoinType = Clan.JoinType.valueOf(clan.getString("default-join-type", "INVITE").toUpperCase());
            } catch (IllegalArgumentException e) {
                defaultJoinType = Clan.JoinType.INVITE;
            }
        }
    }

    private void loadSuffixSettings() {
        ConfigurationSection suffix = config.getConfigurationSection("suffix");
        if (suffix != null) {
            suffixMaxLength = suffix.getInt("max-length", 10);
            allowMagic = suffix.getBoolean("allow-magic", false);
            suffixBlacklist = suffix.getStringList("blacklist");
        }
    }

    private void loadTeleportSettings() {
        ConfigurationSection tp = config.getConfigurationSection("teleport");
        if (tp != null) {
            teleportWarmup = tp.getInt("warmup", 3);
            teleportCooldown = tp.getInt("cooldown", 60);
            cancelOnMove = tp.getBoolean("cancel-on-move", true);
            cancelOnDamage = tp.getBoolean("cancel-on-damage", true);
        }
    }

    private void loadPvPSettings() {
        ConfigurationSection pvp = config.getConfigurationSection("pvp");
        if (pvp != null) {
            countKills = pvp.getBoolean("count-kills", true);
            countClanlessKills = pvp.getBoolean("count-clanless-kills", true);
            disableFriendlyFire = pvp.getBoolean("disable-friendly-fire", true);
            disableAllyFire = pvp.getBoolean("disable-ally-fire", true);
        }
    }

    private void loadBroadcastSettings() {
        ConfigurationSection bc = config.getConfigurationSection("broadcasts");
        if (bc == null) {
            bc = config.getConfigurationSection("broadcast");
        }
        if (bc != null) {
            broadcastClanCreated = bc.getBoolean("clan-created", true);
            broadcastClanDisbanded = bc.getBoolean("clan-disbanded", true);
            broadcastMemberJoined = bc.getBoolean("member-joined", true);
            broadcastMemberLeft = bc.getBoolean("member-left", true);
            broadcastMemberKicked = bc.getBoolean("member-kicked", true);
            broadcastAllianceFormed = bc.getBoolean("alliance-formed", true);
            broadcastAllianceBroken = bc.getBoolean("alliance-broken", true);
        }
    }

    private void loadDefaultRanks() {
        defaultRanks.clear();

        List<Map<?, ?>> rankList = config.getMapList("default-ranks");
        if (rankList != null && !rankList.isEmpty()) {
            for (Map<?, ?> map : rankList) {
                Object nameObj = map.get("name");
                if (nameObj == null) continue;
                String name = String.valueOf(nameObj);
                int priority = map.get("priority") instanceof Number n ? n.intValue() : 0;
                ClanRank rankObj = new ClanRank(name, priority);
                Object permsObj = map.get("permissions");
                if (permsObj instanceof List<?> permList) {
                    for (Object p : permList) {
                        if (p == null) continue;
                        Permission perm = Permission.fromString(String.valueOf(p));
                        if (perm != null) {
                            rankObj.getPermissions().add(perm);
                        }
                    }
                }
                defaultRanks.add(rankObj);
            }
        } else {
            ConfigurationSection ranks = config.getConfigurationSection("default-ranks");
            if (ranks != null) {
                for (String key : ranks.getKeys(false)) {
                    ConfigurationSection rank = ranks.getConfigurationSection(key);
                    if (rank != null) {
                        String name = rank.getString("name", key);
                        int priority = rank.getInt("priority", 0);
                        List<String> permStrings = rank.getStringList("permissions");
                        ClanRank rankObj = new ClanRank(name, priority);
                        for (String permStr : permStrings) {
                            Permission perm = Permission.fromString(permStr);
                            if (perm != null) {
                                rankObj.getPermissions().add(perm);
                            }
                        }
                        defaultRanks.add(rankObj);
                    }
                }
            }
        }

        if (defaultRanks.isEmpty()) {
            ClanRank coOwner = new ClanRank("Co. Owner", 100);
            coOwner.getPermissions().addAll(Arrays.asList(Permission.values()));
            coOwner.getPermissions().remove(Permission.DISBAND);
            defaultRanks.add(coOwner);

            ClanRank member = new ClanRank("Member", 5);
            member.getPermissions().addAll(List.of(
                    Permission.CHEST_ACCESS, Permission.CHEST_WITHDRAW,
                    Permission.BANK_DEPOSIT, Permission.BANK_VIEW_TRANSACTIONS
            ));
            defaultRanks.add(member);
        }
    }

    private void loadTaxesSettings() {
        ConfigurationSection taxes = config.getConfigurationSection("taxes");
        if (taxes == null) {
            this.taxesEnabled = true;
            this.taxesIntervalDays = 7;
            this.taxesGracePeriodDays = 14;
            this.taxesBaseTax = 500.0;
            this.taxesBrackets = new ArrayList<>();
            return;
        }

        this.taxesEnabled = taxes.getBoolean("enabled", true);
        this.taxesIntervalDays = Math.max(1, taxes.getInt("interval-days", 7));
        this.taxesGracePeriodDays = Math.max(0, taxes.getInt("grace-period-days", 14));
        this.taxesBaseTax = Math.min(MAX_TAX_LIMIT, Math.max(0.0, taxes.getDouble("base-tax", 500.0)));

        this.taxesBrackets = new ArrayList<>();
        List<Map<?, ?>> list = taxes.getMapList("balance-brackets");
        if (list != null && !list.isEmpty()) {
            for (Map<?, ?> map : list) {
                try {
                    double min = map.containsKey("min") ? ((Number) map.get("min")).doubleValue() : 0.0;
                    double max = map.containsKey("max") ? ((Number) map.get("max")).doubleValue() : -1.0;
                    double mul = map.containsKey("multiplier") ? ((Number) map.get("multiplier")).doubleValue() : 0.0;
                    double flat = map.containsKey("flat-tax") ? ((Number) map.get("flat-tax")).doubleValue() : 0.0;
                    taxesBrackets.add(new TaxBracket(min, max, mul, Math.min(MAX_TAX_LIMIT, flat)));
                } catch (Exception ignored) {
                }
            }
        }
    }

    public boolean isClansystemEnabled() { return clansystemEnabled; }
    public boolean isClearlagEnabled() { return clearlagEnabled; }
    public boolean isDeathchestEnabled() { return deathchestEnabled; }
    public boolean isDragoneggEnabled() { return dragoneggEnabled; }
    public boolean isItemstackerEnabled() { return itemstackerEnabled; }
    public boolean isPlayrewardsEnabled() { return playrewardsEnabled; }

    public boolean isBackupEnabled() { return backupEnabled; }
    public int getBackupIntervalMinutes() { return backupIntervalMinutes; }
    public int getBackupMaxCount() { return backupMaxCount; }

    public boolean isClankasseEnabled() {
        return clankasseEnabled;
    }

    public StorageType getStorageType() { return storageType; }
    public String getDbFile() { return dbFile; }
    public String getDbTablePrefix() { return dbTablePrefix; }
    public String getMariaDbHost() { return mariaDbHost; }
    public int getMariaDbPort() { return mariaDbPort; }
    public String getMariaDbDatabase() { return mariaDbDatabase; }
    public String getMariaDbUsername() { return mariaDbUsername; }
    public String getMariaDbPassword() { return mariaDbPassword; }
    public boolean isMariaDbUseSsl() { return mariaDbUseSsl; }
    public int getMariaDbPoolSize() { return mariaDbPoolSize; }

    public int getClanNameMinLength() { return clanNameMinLength; }
    public int getClanNameMaxLength() { return clanNameMaxLength; }
    public Pattern getClanNamePattern() { return clanNamePattern; }
    public int getMaxMembers() { return maxMembers; }
    public int getMaxWarps() { return maxWarps; }
    public int getMaxHomes() { return maxHomes; }
    public int getChestRows() { return chestRows; }
    public int getChestSize() { return chestRows * 9; }
    public String getDefaultIcon() { return defaultIcon; }
    public List<String> getAvailableIcons() { return Collections.unmodifiableList(availableIcons); }
    public int getLeaveCooldown() { return (int) Math.min(Integer.MAX_VALUE, leaveCooldownSeconds); }
    public long getLeaveCooldownSeconds() { return leaveCooldownSeconds; }
    public Clan.JoinType getDefaultJoinType() { return defaultJoinType; }

    /**
     * Parst eine Cooldown-Dauer in Sekunden. Unterstützt reine Zahlen (Sekunden) sowie
     * Zeitangaben mit Einheiten wie "24h", "1.5h", "30m", "1d 12h", "300s" (Komma oder Punkt).
     */
    public static long parseDurationSeconds(Object raw, long defaultSeconds) {
        if (raw == null) {
            return Math.max(0L, defaultSeconds);
        }
        if (raw instanceof Number n) {
            double val = n.doubleValue();
            if (!Double.isFinite(val)) return Math.max(0L, defaultSeconds);
            return Math.max(0L, Math.round(val));
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT).replace(',', '.');
        if (text.isEmpty()) {
            return Math.max(0L, defaultSeconds);
        }
        java.util.regex.Matcher singleNum = Pattern.compile("^(\\d+(?:\\.\\d+)?)$").matcher(text);
        if (singleNum.matches()) {
            try {
                return Math.max(0L, Math.round(Double.parseDouble(singleNum.group(1))));
            } catch (NumberFormatException ignored) {
                return Math.max(0L, defaultSeconds);
            }
        }
        java.util.regex.Matcher tokenMatcher = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*([dhms])").matcher(text);
        double totalSeconds = 0.0;
        int matchedChars = 0;
        boolean foundAny = false;
        while (tokenMatcher.find()) {
            foundAny = true;
            matchedChars += tokenMatcher.end() - tokenMatcher.start();
            double amount;
            try {
                amount = Double.parseDouble(tokenMatcher.group(1));
            } catch (NumberFormatException e) {
                return Math.max(0L, defaultSeconds);
            }
            String unit = tokenMatcher.group(2);
            double factor = switch (unit) {
                case "d" -> 86400.0;
                case "h" -> 3600.0;
                case "m" -> 60.0;
                default -> 1.0;
            };
            totalSeconds += amount * factor;
        }
        String strippedSpaces = text.replaceAll("\\s+", "");
        if (!foundAny || matchedChars < strippedSpaces.length()) {
            return Math.max(0L, defaultSeconds);
        }
        return Math.max(0L, Math.round(totalSeconds));
    }

    public int getSuffixMaxLength() { return suffixMaxLength; }
    public boolean isAllowMagic() { return allowMagic; }
    public List<String> getSuffixBlacklist() { return suffixBlacklist; }

    public int getTeleportWarmup() { return teleportWarmup; }
    public int getTeleportCooldown() { return teleportCooldown; }
    public boolean isCancelOnMove() { return cancelOnMove; }
    public boolean isCancelOnDamage() { return cancelOnDamage; }

    public boolean isCountKills() { return countKills; }
    public boolean isCountClanlessKills() { return countClanlessKills; }
    public boolean isDisableFriendlyFire() { return disableFriendlyFire; }
    public boolean isDisableAllyFire() { return disableAllyFire; }

    public boolean isBroadcastClanCreated() { return broadcastClanCreated; }
    public boolean isBroadcastClanDisbanded() { return broadcastClanDisbanded; }
    public boolean isBroadcastMemberJoined() { return broadcastMemberJoined; }
    public boolean isBroadcastMemberLeft() { return broadcastMemberLeft; }
    public boolean isBroadcastMemberKicked() { return broadcastMemberKicked; }
    public boolean isBroadcastAllianceFormed() { return broadcastAllianceFormed; }
    public boolean isBroadcastAllianceBroken() { return broadcastAllianceBroken; }

    public List<ClanRank> getDefaultRanks() { return defaultRanks; }
    public boolean isChestLogging() { return chestLogging; }

    private void loadExtraClanSettings() {
        this.questsEnabled = config.getBoolean("quests.enabled", true);
        this.questRewardMoney = Math.max(0.0, config.getDouble("quests.rewards.money", 2500.0));
        this.questTaxDiscountPerQuest = Math.max(0.0, Math.min(100.0, config.getDouble("quests.rewards.tax-discount-percent-per-quest", 10.0)));
        this.questMaxTaxDiscount = Math.max(0.0, Math.min(90.0, config.getDouble("quests.rewards.max-tax-discount-percent", 30.0)));

        questTargets.clear();
        questTargets.put(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType.BREAK_BLOCKS, Math.max(1L, config.getLong("quests.targets.break-blocks", 5000L)));
        questTargets.put(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType.KILL_MOBS, Math.max(1L, config.getLong("quests.targets.kill-mobs", 350L)));
        questTargets.put(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType.PLAYTIME_MINUTES, Math.max(1L, config.getLong("quests.targets.playtime-minutes", 600L)));
        questTargets.put(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType.MINE_ORES, Math.max(1L, config.getLong("quests.targets.mine-ores", 400L)));
        questTargets.put(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType.FISH_ITEMS, Math.max(1L, config.getLong("quests.targets.fish-items", 75L)));

        this.pingEnabled = config.getBoolean("ping.enabled", true);
        this.pingDurationSeconds = Math.max(5, Math.min(120, config.getInt("ping.duration-seconds", 25)));
        this.pingCooldownSeconds = Math.max(1, config.getInt("ping.cooldown-seconds", 10));

        this.activityLogEnabled = config.getBoolean("activity-log.enabled", true);
        this.activityLogMaxEntries = Math.max(20, Math.min(1000, config.getInt("activity-log.max-entries-per-clan", 200)));

        this.clanInactivityCleanupEnabled = config.getBoolean("inactivity-cleanup.enabled", true);
        this.clanInactivityCleanupDays = Math.max(1, config.getInt("inactivity-cleanup.days", 40));
        this.clanInactivityCheckIntervalMinutes = Math.max(5, config.getInt("inactivity-cleanup.check-interval-minutes", 60));
    }

    public boolean isQuestsEnabled() { return questsEnabled; }
    public double getQuestRewardMoney() { return questRewardMoney; }
    public double getQuestTaxDiscountPerQuest() { return questTaxDiscountPerQuest; }
    public double getQuestMaxTaxDiscount() { return questMaxTaxDiscount; }
    public long getQuestTarget(de.Z7534.ztonesmp.clansystem.models.ClanQuestProgress.QuestType type) {
        return questTargets.getOrDefault(type, 500L);
    }

    public boolean isPingEnabled() { return pingEnabled; }
    public int getPingDurationSeconds() { return pingDurationSeconds; }
    public int getPingCooldownSeconds() { return pingCooldownSeconds; }

    public boolean isActivityLogEnabled() { return activityLogEnabled; }
    public int getActivityLogMaxEntries() { return activityLogMaxEntries; }

    public boolean isClanInactivityCleanupEnabled() { return clanInactivityCleanupEnabled; }
    public int getClanInactivityCleanupDays() { return clanInactivityCleanupDays; }
    public int getClanInactivityCheckIntervalMinutes() { return clanInactivityCheckIntervalMinutes; }

    public boolean isTaxesEnabled() {
        return taxesEnabled && isClankasseEnabled();
    }

    public int getTaxesIntervalDays() { return taxesIntervalDays; }
    public int getTaxesGracePeriodDays() { return taxesGracePeriodDays; }
    public double getTaxesBaseTax() { return taxesBaseTax; }
    public List<TaxBracket> getTaxesBrackets() { return Collections.unmodifiableList(taxesBrackets); }

    public TaxBracket getMatchingTaxBracket(double balance) {
        for (TaxBracket bracket : taxesBrackets) {
            if (bracket.matches(balance)) {
                return bracket;
            }
        }
        return null;
    }

    public double calculateTotalTax(double balance) {
        double bracketTax = 0.0;
        TaxBracket bracket = getMatchingTaxBracket(balance);
        if (bracket != null) {
            bracketTax = bracket.calculate(balance);
        }
        double total = taxesBaseTax + bracketTax;
        total = Math.min(MAX_TAX_LIMIT, total);
        return Math.max(0.0, Math.round(total * 100.0) / 100.0);
    }

    public void setBaseTax(double amount) {
        double clamped = Math.min(MAX_TAX_LIMIT, Math.max(0.0, amount));
        this.taxesBaseTax = clamped;
        if (config != null) {
            config.set("taxes.base-tax", clamped);
            try {
                File configFile = new File(plugin.getDataFolder(), "clansystem/config.yml");
                config.save(configFile);
            } catch (Exception ignored) {
            }
        }
    }

    public FileConfiguration getConfig() {
        return config;
    }
}
