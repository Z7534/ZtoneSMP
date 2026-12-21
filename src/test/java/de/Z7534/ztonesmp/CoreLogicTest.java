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
}
