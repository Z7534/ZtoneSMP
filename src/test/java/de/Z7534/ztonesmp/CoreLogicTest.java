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
}
