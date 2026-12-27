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
}
