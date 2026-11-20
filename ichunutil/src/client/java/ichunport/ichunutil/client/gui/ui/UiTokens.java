/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.util.ARGB;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The design tokens of one UI theme (docs/ADR-010-ui.md): ARGB colours, spacing and radii. Screens read colours only
 * from here. Pure Java so it can be unit tested without the game.
 */
public record UiTokens(
        String name,
        int background, int surface, int surfaceRaised, int surfaceHover, int surfacePressed, int border,
        int textPrimary, int textSecondary, int textMuted,
        int accent, int accentText, int focusRing, int danger, int success,
        int disabledFill, int disabledText, int scrim,
        int[] rarity, int[] extra)
{
    public static final int XS = 4, SM = 8, MD = 12, LG = 16, XL = 24, XXL = 32;
    /** Cobble M3 has no rounded corners; kept at 0 for API stability. */
    public static final int RADIUS_CONTROL = 0, RADIUS_PANEL = 0;
    public static final int LINE_HEIGHT = 9, LINE_GAP = 2;
    /** Height of a standard control (button, text field, dropdown, toggle row). */
    public static final int CONTROL_HEIGHT = 20; // Cobble M3 size-button-h: vanilla's 20 GUI px

    /** Colour keys in file order; every theme file must define all of them. */
    public static final List<String> KEYS = List.of(
            "background", "surface", "surfaceRaised", "surfaceHover", "surfacePressed", "border",
            "textPrimary", "textSecondary", "textMuted",
            "accent", "accentText", "focusRing", "danger", "success",
            "disabledFill", "disabledText", "scrim",
            "rarityCommon", "rarityUncommon", "rarityRare", "rarityEpic", "rarityLegendary");

    /**
     * Cobble M3 keys a theme file may leave out (older user themes): bevel and slot colours. Missing ones are derived
     * from {@code surface} and {@code border}, so a pre-Cobble theme still loads.
     */
    public static final List<String> OPTIONAL_KEYS = List.of(
            "bevelLight", "bevelDark", "sunkenShade", "sunkenLight", "slot", "slotHighlight", "outlineVariant");

    public UiTokens
    {
        rarity = rarity.clone();
        extra = extra.clone();
    }

    /** Top-left 1px highlight of raised surfaces (panels, tabs). */
    public int bevelLight()
    {
        return extra[0];
    }

    /** Bottom-right 1px shade of raised surfaces. */
    public int bevelDark()
    {
        return extra[1];
    }

    /** Top-left 1px shade of sunken wells (slots, fields, viewports). */
    public int sunkenShade()
    {
        return extra[2];
    }

    /** Bottom-right 1px light of sunken wells. */
    public int sunkenLight()
    {
        return extra[3];
    }

    /** Item-slot fill. */
    public int slot()
    {
        return extra[4];
    }

    /** Hovered-slot overlay, drawn over the item. */
    public int slotHighlight()
    {
        return extra[5];
    }

    /** Dividers inside panels. */
    public int outlineVariant()
    {
        return extra[6];
    }

    @Override
    public int[] extra()
    {
        return extra.clone();
    }

    /** Rarity colour by tier ordinal (0 = common .. 4 = legendary); out-of-range ordinals clamp. */
    public int rarityColor(int tier)
    {
        return rarity[Math.max(0, Math.min(rarity.length - 1, tier))];
    }

    @Override
    public int[] rarity()
    {
        return rarity.clone();
    }

    /**
     * Parses a theme object of {@code "key": "AARRGGBB"} strings.
     *
     * @throws IllegalArgumentException naming every missing or malformed key
     */
    public static UiTokens parse(JsonObject json)
    {
        List<String> problems = new ArrayList<>();
        int[] c = new int[KEYS.size()];
        for(int i = 0; i < KEYS.size(); i++)
        {
            String key = KEYS.get(i);
            JsonElement e = json.get(key);
            if(e == null || !e.isJsonPrimitive())
            {
                problems.add("missing " + key);
                continue;
            }
            String hex = e.getAsString().trim();
            if(hex.startsWith("#"))
            {
                hex = hex.substring(1);
            }
            if(!hex.matches("[0-9a-fA-F]{8}"))
            {
                problems.add(key + " must be AARRGGBB hex, got '" + e.getAsString() + "'");
                continue;
            }
            c[i] = (int)Long.parseLong(hex, 16);
        }
        if(!problems.isEmpty())
        {
            throw new IllegalArgumentException(String.join(", ", problems));
        }
        int surface = c[1];
        int[] fallback = {
                ARGB.srgbLerp(0.6F, surface, 0xFFFFFFFF), ARGB.srgbLerp(0.5F, surface, 0xFF000000),
                ARGB.srgbLerp(0.6F, surface, 0xFF000000), ARGB.srgbLerp(0.5F, surface, 0xFFFFFFFF),
                ARGB.srgbLerp(0.3F, surface, 0xFF000000), 0x80FFFFFF, ARGB.srgbLerp(0.3F, surface, c[5]) };
        int[] extra = new int[OPTIONAL_KEYS.size()];
        for(int i = 0; i < extra.length; i++)
        {
            JsonElement e = json.get(OPTIONAL_KEYS.get(i));
            String hex = e != null && e.isJsonPrimitive() ? e.getAsString().trim().replaceFirst("^#", "") : "";
            if(hex.matches("[0-9a-fA-F]{8}"))
            {
                extra[i] = (int)Long.parseLong(hex, 16);
            }
            else if(!hex.isEmpty())
            {
                throw new IllegalArgumentException(OPTIONAL_KEYS.get(i) + " must be AARRGGBB hex, got '" + hex + "'");
            }
            else
            {
                extra[i] = fallback[i];
            }
        }
        String name = json.has("name") ? json.get("name").getAsString().toLowerCase(Locale.ROOT) : "unnamed";
        return new UiTokens(name, c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], c[9], c[10], c[11], c[12], c[13],
                c[14], c[15], c[16], new int[] { c[17], c[18], c[19], c[20], c[21] }, extra);
    }

    /** WCAG 2 relative luminance of an ARGB colour (alpha ignored). */
    public static double luminance(int argb)
    {
        return 0.2126 * channel(argb >> 16) + 0.7152 * channel(argb >> 8) + 0.0722 * channel(argb);
    }

    private static double channel(int v)
    {
        double c = (v & 0xFF) / 255D;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** WCAG 2 contrast ratio between two opaque colours, 1..21. */
    public static double contrast(int a, int b)
    {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
}
