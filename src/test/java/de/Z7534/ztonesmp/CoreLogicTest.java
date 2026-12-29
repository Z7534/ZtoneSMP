package de.Z7534.ztonesmp;

import de.Z7534.ztonesmp.util.GitHubUpdateChecker;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoreLogicTest {

    @Test
    void updateCheckerSemverComparison() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.3.0", "1.2.0"));
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.2.1", "1.2.0"));
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.2.0", "1.2.0"));
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.1.9", "1.2.0"));
    }

    @Test
    void smallCapsPreservesFormattingCodes() {
        String converted = SmallCapsUtil.toSmallCaps("§bZtoneSMP <green>Aktiv</green>");
        assertTrue(converted.startsWith("§b"));
        assertTrue(converted.contains("<green>"));
        assertTrue(converted.contains("</green>"));
        assertNotEquals("§bZtoneSMP <green>Aktiv</green>", converted);
    }

    @Test
    void colorUtilsPreservesHexAndStripsAllFormats() {
        String grad = de.Z7534.ztonesmp.clansystem.utils.ColorUtils.applyGradient("Clan", "#FF0000", "#0000FF");
        String translated = de.Z7534.ztonesmp.clansystem.utils.ColorUtils.translateColors(grad);
        assertFalse(translated.contains("&x"), "translateColors must translate &x to §x");
        assertTrue(translated.contains("§x"));
        assertEquals("Test", de.Z7534.ztonesmp.clansystem.utils.ColorUtils.stripColors("§a&B&#FF00AATest"));
    }

    @Test
    void economyParseAmountHandlesSuffixesAndDecimals() {
        assertEquals(10_000.0, de.Z7534.ztonesmp.clansystem.managers.EconomyManager.parseAmount("10k"));
        assertEquals(1_500_000.0, de.Z7534.ztonesmp.clansystem.managers.EconomyManager.parseAmount("1,5m"));
        assertNull(de.Z7534.ztonesmp.clansystem.managers.EconomyManager.parseAmount("-50"));
    }

    @Test
    void deathChestDataLockAndExpiryCalculations() {
        long now = System.currentTimeMillis();
        var victim = java.util.UUID.randomUUID();
        var killer = java.util.UUID.randomUUID();

        var active = new de.Z7534.ztonesmp.deathchest.model.DeathChestData(
                null, victim, "Victim", killer, "Killer",
                null, null, now, 30, 300, null, null, null);
        assertTrue(active.isKillerLocked());
        assertFalse(active.isExpired());
        assertTrue(active.getRemainingDespawnSeconds() > 0);

        var pve = new de.Z7534.ztonesmp.deathchest.model.DeathChestData(
                null, victim, "Victim", null, null,
                null, null, now, 30, 300, null, null, null);
        assertFalse(pve.isKillerLocked());

        var expired = new de.Z7534.ztonesmp.deathchest.model.DeathChestData(
                null, victim, "Victim", killer, "Killer",
                null, null, now - 400_000L, 30, 300, null, null, null);
        assertTrue(expired.isExpired());
        assertFalse(expired.isKillerLocked());
        assertEquals(0L, expired.getRemainingDespawnSeconds());
    }

    @Test
    void itemStackerConfigAndFormattingWorkAsExpected() throws Exception {
        try (var in = getClass().getClassLoader().getResourceAsStream("itemstacker/config.yml")) {
            assertNotNull(in, "itemstacker/config.yml missing from resources");
            var yml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(-1, yml.getInt("max-stack-size", 0),
                    "itemstacker/config.yml must default to unlimited (-1)");
            assertEquals(de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig.CURRENT_CONFIG_VERSION,
                    yml.getInt("config-version", 0),
                    "itemstacker/config.yml must define current config-version");
            assertTrue(yml.getBoolean("reset-despawn-timer-on-merge", false),
                    "itemstacker/config.yml must reset vanilla despawn timer on merge by default");
            assertTrue(yml.getBoolean("reset-despawn-timer-on-pickup", false),
                    "itemstacker/config.yml must reset vanilla despawn timer on partial pickup by default");
            assertTrue(yml.getBoolean("display.enabled", false),
                    "itemstacker/config.yml must enable display by default");
            assertEquals(2, yml.getInt("display.min-amount", 0));
            assertTrue(yml.getStringList("blacklist").contains("DRAGON_EGG"),
                    "itemstacker/config.yml must blacklist DRAGON_EGG by default");
            assertEquals(60, yml.getInt("merge-interval-ticks", 0),
                    "itemstacker/config.yml should default to 60 ticks with active-chunk tracking");
        }

        assertEquals("1.250",
                de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.formatAmount(1250));

        var comp = de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.formatDisplay(
                "<gold><bold>{amount}x</bold></gold> <white>{item}</white>",
                250, "Ender Pearl", true);
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(comp);
        assertTrue(plain.contains("250"), "Display must contain formatted amount");
    }

    @Test
    void itemStackerConfigMigrationAndDespawnTimerReset() {
        var legacy = new org.bukkit.configuration.file.YamlConfiguration();
        legacy.set("reset-despawn-timer-on-merge", false);
        assertTrue(de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig.migrateConfig(legacy));
        assertTrue(legacy.getBoolean("reset-despawn-timer-on-merge"));
        assertTrue(legacy.getBoolean("reset-despawn-timer-on-pickup"));
        assertEquals(de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig.CURRENT_CONFIG_VERSION,
                legacy.getInt("config-version"));

        assertFalse(de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig.migrateConfig(legacy));

        legacy.set("reset-despawn-timer-on-merge", false);
        assertFalse(de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig.migrateConfig(legacy));
        assertFalse(legacy.getBoolean("reset-despawn-timer-on-merge"));
        assertFalse(de.Z7534.ztonesmp.itemstacker.config.ItemStackerConfig.migrateConfig(null));

        var ticks = new java.util.concurrent.atomic.AtomicInteger(5500);
        var normalItem = mockItem(true, false, false, true, ticks);
        assertTrue(de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.resetDespawnTimer(normalItem));
        assertEquals(1, ticks.get());

        var unlimitedTicks = new java.util.concurrent.atomic.AtomicInteger(5500);
        assertFalse(de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.resetDespawnTimer(
                mockItem(true, false, true, true, unlimitedTicks)));
        assertEquals(5500, unlimitedTicks.get());

        var nonAgingTicks = new java.util.concurrent.atomic.AtomicInteger(5500);
        assertFalse(de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.resetDespawnTimer(
                mockItem(true, false, false, false, nonAgingTicks)));
        assertEquals(5500, nonAgingTicks.get());

        var invalidTicks = new java.util.concurrent.atomic.AtomicInteger(5500);
        assertFalse(de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.resetDespawnTimer(
                mockItem(false, false, false, true, invalidTicks)));
        assertFalse(de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.resetDespawnTimer(
                mockItem(true, true, false, true, invalidTicks)));
        assertFalse(de.Z7534.ztonesmp.itemstacker.manager.ItemStackerManager.resetDespawnTimer(null));
        assertEquals(5500, invalidTicks.get());
    }

    private static org.bukkit.entity.Item mockItem(
            boolean valid,
            boolean dead,
            boolean unlimitedLifetime,
            boolean willAge,
            java.util.concurrent.atomic.AtomicInteger ticksLived
    ) {
        return (org.bukkit.entity.Item) java.lang.reflect.Proxy.newProxyInstance(
                org.bukkit.entity.Item.class.getClassLoader(),
                new Class<?>[]{org.bukkit.entity.Item.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isValid" -> valid;
                    case "isDead" -> dead;
                    case "isUnlimitedLifetime" -> unlimitedLifetime;
                    case "willAge" -> willAge;
                    case "getTicksLived" -> ticksLived.get();
                    case "setTicksLived" -> {
                        if (args != null && args.length == 1 && args[0] instanceof Integer v) {
                            ticksLived.set(v);
                        }
                        yield null;
                    }
                    default -> null;
                }
        );
    }

    @Test
    void clanInactivitySelectsLastOnlineMemberAndComputesPayoutSafely() {
        var leader = java.util.UUID.randomUUID();
        var olderMember = java.util.UUID.randomUUID();
        var latestMember = java.util.UUID.randomUUID();

        var seen = new java.util.LinkedHashMap<java.util.UUID, Long>();
        seen.put(leader, 1_700_000_000_000L);
        seen.put(olderMember, 1_699_000_000_000L);
        seen.put(latestMember, 1_705_000_000_000L);

        var picked = de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.selectMostRecentMember(seen, leader);
        assertNotNull(picked);
        assertEquals(latestMember, picked.uuid());
        assertEquals(1_705_000_000_000L, picked.lastSeen());

        // Tie-breaker prefers leader
        var tied = new java.util.LinkedHashMap<java.util.UUID, Long>();
        tied.put(olderMember, 1_705_000_000_000L);
        tied.put(leader, 1_705_000_000_000L);
        var tiedPicked = de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.selectMostRecentMember(tied, leader);
        assertNotNull(tiedPicked);
        assertEquals(leader, tiedPicked.uuid());

        // Empty member map falls back to leader
        var fallback = de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.selectMostRecentMember(java.util.Map.of(), leader);
        assertNotNull(fallback);
        assertEquals(leader, fallback.uuid());

        // Payout computation handles positive, rounding, zero, debt, NaN/Infinity
        assertEquals(1234.57, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(1234.567));
        assertEquals(500.0, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(500.0));
        assertEquals(0.0, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(0.0));
        assertEquals(0.0, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(0.001));
        assertEquals(0.0, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(-2500.0));
        assertEquals(0.0, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(Double.NaN));
        assertEquals(0.0, de.Z7534.ztonesmp.clansystem.managers.ClanInactivityManager.computePayoutAmount(Double.POSITIVE_INFINITY));
    }

    @Test
    void clearLagConfigHasAutoClearToggleDefaultTrue() throws Exception {
        try (var in = getClass().getClassLoader().getResourceAsStream("clearlag/config.yml")) {
            assertNotNull(in, "clearlag/config.yml missing from resources");
            var yml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            assertTrue(yml.contains("auto-clear-enabled"), "clearlag/config.yml must define auto-clear-enabled");
            assertTrue(yml.getBoolean("auto-clear-enabled", false),
                    "clearlag/config.yml must default auto-clear-enabled to true");
        }
    }

    @Test
    void clanLeaveCooldownDurationParserHandlesSecondsAndUnits() {
        assertEquals(300L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds(300, 86400L));
        assertEquals(86400L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("24h", 300L));
        assertEquals(5400L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("1.5h", 300L));
        assertEquals(5400L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("1,5h", 300L));
        assertEquals(129600L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("1d 12h", 300L));
        assertEquals(1800L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("30m", 300L));
        assertEquals(0L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds(0, 300L));
        assertEquals(0L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("0", 300L));
        assertEquals(86400L, de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds("invalid", 86400L));
    }

    @Test
    void clanPvpAndMutualAllyPvpRulesWorkStrictly() {
        var clanA = new de.Z7534.ztonesmp.clansystem.models.Clan(1, "Alpha", java.util.UUID.randomUUID());
        var clanB = new de.Z7534.ztonesmp.clansystem.models.Clan(2, "Beta", java.util.UUID.randomUUID());
        var clanC = new de.Z7534.ztonesmp.clansystem.models.Clan(3, "Gamma", java.util.UUID.randomUUID());
        clanA.addAlly(clanB.getId());
        clanB.addAlly(clanA.getId());

        assertFalse(clanA.isClanPvpEnabled());
        assertFalse(clanA.isAllyPvpEnabled());
        assertTrue(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockClanFriendlyFire(true, clanA));
        assertTrue(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanA, clanB));

        clanA.setClanPvpEnabled(true);
        assertFalse(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockClanFriendlyFire(true, clanA));
        assertTrue(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanA, clanB));

        clanA.setAllyPvpEnabled(true);
        assertTrue(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanA, clanB));
        assertTrue(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanB, clanA));

        clanB.setAllyPvpEnabled(true);
        assertFalse(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanA, clanB));
        assertFalse(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanB, clanA));

        clanA.setAllyPvpEnabled(false);
        assertTrue(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanA, clanB));

        assertFalse(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(true, clanA, clanC));
        assertFalse(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockClanFriendlyFire(false, clanB));
        assertFalse(de.Z7534.ztonesmp.clansystem.models.Clan.shouldBlockAllyFriendlyFire(false, clanA, clanB));
    }

    @Test
    void clanViewLogsPermissionAndAllCategoriesAndConfigKeysExist() throws Exception {
        var viewLogs = de.Z7534.ztonesmp.clansystem.models.Permission.fromString("VIEW_LOGS");
        assertEquals(de.Z7534.ztonesmp.clansystem.models.Permission.VIEW_LOGS, viewLogs);

        var rank = new de.Z7534.ztonesmp.clansystem.models.ClanRank(1, 1, "Member", 5);
        var member = new de.Z7534.ztonesmp.clansystem.models.ClanMember(java.util.UUID.randomUUID(), 1, 1);
        member.setRank(rank);
        assertFalse(member.hasPermission(viewLogs));

        rank.addPermission(viewLogs);
        assertTrue(member.hasPermission(viewLogs));

        var leader = new de.Z7534.ztonesmp.clansystem.models.ClanMember(java.util.UUID.randomUUID(), 1, 1);
        leader.setLeader(true);
        assertTrue(leader.hasPermission(viewLogs));

        var visited = new java.util.LinkedHashSet<de.Z7534.ztonesmp.clansystem.models.ClanActivityLog.Category>();
        var cur = de.Z7534.ztonesmp.clansystem.gui.ClanLogGUI.nextFilter(null);
        while (cur != null) {
            assertTrue(visited.add(cur), "Duplicate category in filter cycle: " + cur);
            cur = de.Z7534.ztonesmp.clansystem.gui.ClanLogGUI.nextFilter(cur);
        }
        assertEquals(java.util.Set.of(de.Z7534.ztonesmp.clansystem.models.ClanActivityLog.Category.values()), visited);

        try (var in = getClass().getClassLoader().getResourceAsStream("clansystem/config.yml")) {
            assertNotNull(in, "clansystem/config.yml missing");
            var yml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            assertTrue(de.Z7534.ztonesmp.clansystem.managers.ConfigManager.parseDurationSeconds(
                    yml.get("clan.leave-cooldown"), 0L) > 0L);
            var ranks = yml.getMapList("default-ranks");
            boolean coOwnerHasViewLogs = false;
            boolean memberHasViewLogs = false;
            for (var map : ranks) {
                String name = String.valueOf(map.get("name"));
                var perms = (java.util.List<?>) map.get("permissions");
                if ("Co. Owner".equalsIgnoreCase(name) && perms != null && perms.contains("VIEW_LOGS")) {
                    coOwnerHasViewLogs = true;
                }
                if ("Member".equalsIgnoreCase(name) && perms != null && perms.contains("VIEW_LOGS")) {
                    memberHasViewLogs = true;
                }
            }
            assertTrue(coOwnerHasViewLogs, "Co. Owner default rank must include VIEW_LOGS");
            assertFalse(memberHasViewLogs, "Member default rank must NOT include VIEW_LOGS");
        }

        try (var in = getClass().getClassLoader().getResourceAsStream("clansystem/messages.yml")) {
            assertNotNull(in, "clansystem/messages.yml missing");
            var yml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            for (String key : java.util.List.of(
                    "clan.create-cooldown",
                    "clan.join-cooldown",
                    "clan.target-join-cooldown",
                    "clan.leave-cooldown-applied",
                    "clan.log-no-permission",
                    "settings.clan-pvp-enabled",
                    "settings.clan-pvp-disabled",
                    "settings.ally-pvp-enabled",
                    "settings.ally-pvp-disabled",
                    "admin.cooldown-cleared",
                    "admin.cooldown-none",
                    "admin.cooldown-info"
            )) {
                assertNotNull(yml.getString(key), "Missing clansystem message key: " + key);
            }
        }
    }

    @Test
    void testPlayRewardsRankDirectGroupMatchingNoHierarchy() {
        assertTrue(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup("vip", "vip", java.util.List.of()));
        assertTrue(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup("VIP", "vip", java.util.List.of()));
        assertTrue(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup("mvp", "default", java.util.List.of("mvp")));
        // Keine Hierarchie: admin hat nicht direkt vip
        assertFalse(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup("vip", "admin", java.util.List.of("admin")));
        assertFalse(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup("default", "vip", java.util.List.of("vip")));
        assertFalse(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup("", "vip", java.util.List.of("vip")));
        assertFalse(de.Z7534.ztonesmp.playrewards.hook.LuckPermsHook.matchesDirectGroup(null, "vip", java.util.List.of("vip")));
    }

    @Test
    void testPlayRewardsWeeklyResetMondayCalculation() {
        java.time.LocalDate monday = java.time.LocalDate.of(2026, 12, 28);
        java.time.LocalDate tuesday = java.time.LocalDate.of(2026, 12, 29);
        java.time.LocalDate sunday = java.time.LocalDate.of(2027, 1, 3);
        java.time.LocalDate nextMonday = java.time.LocalDate.of(2027, 1, 4);

        assertEquals(monday, de.Z7534.ztonesmp.playrewards.util.TimeUtil.getCurrentWeekStartMonday(monday));
        assertEquals(monday, de.Z7534.ztonesmp.playrewards.util.TimeUtil.getCurrentWeekStartMonday(tuesday));
        assertEquals(monday, de.Z7534.ztonesmp.playrewards.util.TimeUtil.getCurrentWeekStartMonday(sunday));
        assertEquals(nextMonday, de.Z7534.ztonesmp.playrewards.util.TimeUtil.getCurrentWeekStartMonday(nextMonday));
        assertNotEquals(
                de.Z7534.ztonesmp.playrewards.util.TimeUtil.getCurrentWeekStartMonday(sunday),
                de.Z7534.ztonesmp.playrewards.util.TimeUtil.getCurrentWeekStartMonday(nextMonday)
        );
    }

    @Test
    void testPlayRewardsRanksYmlAndConfigParsing(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tempDir) throws Exception {
        try (var in = getClass().getClassLoader().getResourceAsStream("playrewards/rewards/ranks.yml")) {
            assertNotNull(in, "playrewards/rewards/ranks.yml missing");
            java.nio.file.Path rewardsDir = tempDir.resolve("rewards");
            java.nio.file.Files.createDirectories(rewardsDir);
            java.nio.file.Files.copy(in, rewardsDir.resolve("ranks.yml"));
        }

        var rankConfig = new de.Z7534.ztonesmp.playrewards.config.RankConfig(tempDir.toFile());
        rankConfig.load();
        assertFalse(rankConfig.getRewards().isEmpty(), "ranks.yml should define default rank rewards");
        var vip = rankConfig.getReward("vip");
        assertNotNull(vip, "vip reward should exist");
        assertEquals("vip", vip.getRequiredLuckPermsGroup());
        assertTrue(vip.hasRequiredLuckPermsGroup());
        assertFalse(vip.getCommands().isEmpty());
    }
}
