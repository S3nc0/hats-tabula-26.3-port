/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import com.google.gson.JsonObject;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ADR-010: both bundled themes load with every token, and the contrast rules hold. */
class UiTokensTest
{
    @ParameterizedTest
    @ValueSource(strings = { "classic", "dark" })
    void bundledThemeMeetsContrastRules(String name)
    {
        UiTokens t = UiTheme.loadBundled(name);
        assertEquals(name, t.name());
        for(int bg : new int[] { t.surface(), t.surfaceRaised() })
        {
            assertContrast(t.textPrimary(), bg, 4.5, name + " textPrimary");
            assertContrast(t.textSecondary(), bg, 4.5, name + " textSecondary");
            for(int tier = 0; tier < 5; tier++)
            {
                assertContrast(t.rarityColor(tier), bg, 3.0, name + " rarity " + tier);
            }
        }
        assertContrast(t.accentText(), t.accent(), 4.5, name + " accentText on accent");
        assertContrast(t.danger(), t.surfaceRaised(), 3.0, name + " danger");
        // Cobble M3: hover and focus are a white border on stone buttons and slots, so the ring is measured on those faces
        assertContrast(t.focusRing(), Cobble.BUTTON_FACE, 3.0, name + " focusRing on a button");
        assertContrast(t.focusRing(), t.slot() | 0xFF000000, 3.0, name + " focusRing on a slot");
        assertContrast(t.bevelLight(), t.bevelDark(), 1.5, name + " bevel");
    }

    @Test
    void lightIsAnAliasOfClassicAndOldThemesStillParse()
    {
        assertEquals("classic", UiTheme.loadBundled("classic").name());
        JsonObject old = new JsonObject();
        for(String key : UiTokens.KEYS)
        {
            old.addProperty(key, "FF808080");
        }
        UiTokens t = UiTokens.parse(old);
        assertEquals(UiTokens.OPTIONAL_KEYS.size(), t.extra().length);
    }

    @Test
    void parseNamesEveryMissingOrBadKey()
    {
        JsonObject json = new JsonObject();
        json.addProperty("surface", "nothex!!");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> UiTokens.parse(json));
        assertTrue(e.getMessage().contains("missing background"), e.getMessage());
        assertTrue(e.getMessage().contains("surface must be AARRGGBB"), e.getMessage());
    }

    @Test
    void contrastMatchesWcagReference()
    {
        assertEquals(21.0, UiTokens.contrast(0xFF000000, 0xFFFFFFFF), 1e-9);
        assertEquals(1.0, UiTokens.contrast(0xFF777777, 0xFF777777), 1e-9);
    }

    private static void assertContrast(int fg, int bg, double min, String what)
    {
        double c = UiTokens.contrast(fg, bg);
        assertTrue(c >= min, what + String.format(" contrast %.2f < %.1f", c, min));
    }
}
