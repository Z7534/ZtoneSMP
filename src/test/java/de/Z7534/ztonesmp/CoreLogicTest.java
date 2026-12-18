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
}
