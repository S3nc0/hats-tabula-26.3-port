/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.resources.Identifier;

/**
 * The Cobble M3 widget tokens that do NOT change with the theme (buttons, fields, tooltips, toasts, the xp bar and the
 * 16 chat formatting colours), as ARGB ints. Theme-dependent roles live in {@link UiTokens}. Values are the design
 * system's, which are vanilla's own.
 */
public final class Cobble
{
    private Cobble() {}

    public static final int BUTTON_FACE = 0xFF6F6F6F;
    public static final int BUTTON_FACE_DISABLED = 0xFF2C2C2C;
    public static final int BUTTON_BORDER = 0xFF000000;
    public static final int BUTTON_OUTLINE_HOVER = 0xFFFFFFFF;
    public static final int BUTTON_LABEL = 0xFFFFFFFF;
    public static final int BUTTON_LABEL_HOVER = 0xFFFFFFA0;
    public static final int BUTTON_LABEL_DISABLED = 0xFFA0A0A0;
    public static final int BUTTON_PRIMARY_FACE = 0xFF3C8527;
    public static final int BUTTON_DANGER_FACE = 0xFF9C1C1C;

    public static final int FIELD_BG = 0xFF000000;
    public static final int FIELD_BORDER = 0xFFA0A0A0;
    public static final int FIELD_BORDER_FOCUS = 0xFFFFFFFF;
    public static final int FIELD_TEXT = 0xFFE0E0E0;
    public static final int FIELD_HINT = 0xFF808080;
    public static final int FIELD_LABEL = 0xFFA0A0A0;

    public static final int TOAST_SURFACE = 0xFF212121;
    public static final int TOAST_BORDER = 0xFF555555;
    public static final int XP = 0xFF80FF20;
    public static final int XP_TRACK = 0xFF1E2A14;
    public static final int LIST_SURFACE = 0x66000000;

    public static final int FMT_BLACK = 0xFF000000;
    public static final int FMT_GRAY = 0xFFAAAAAA;
    public static final int FMT_DARK_GRAY = 0xFF555555;
    public static final int FMT_GREEN = 0xFF55FF55;
    public static final int FMT_AQUA = 0xFF55FFFF;
    public static final int FMT_RED = 0xFFFF5555;
    public static final int FMT_GOLD = 0xFFFFAA00;
    public static final int FMT_YELLOW = 0xFFFFFF55;
    public static final int FMT_WHITE = 0xFFFFFFFF;

    /** Vanilla stone button sprites (resource packs restyle them). */
    public static final WidgetSprites BUTTON = new WidgetSprites(Identifier.withDefaultNamespace("widget/button"),
            Identifier.withDefaultNamespace("widget/button_disabled"), Identifier.withDefaultNamespace("widget/button_highlighted"));
    /** The filled (primary) button: our 9-slice sprites, a recoloured vanilla button; disabled uses vanilla's. */
    public static final WidgetSprites BUTTON_PRIMARY = new WidgetSprites(id("widget/button_primary"),
            Identifier.withDefaultNamespace("widget/button_disabled"), id("widget/button_primary_highlighted"));
    /** The danger button, for confirm screens only. */
    public static final WidgetSprites BUTTON_DANGER = new WidgetSprites(id("widget/button_danger"),
            Identifier.withDefaultNamespace("widget/button_disabled"), id("widget/button_danger_highlighted"));
    /** Vanilla text field (black, gray border, white when focused). */
    public static final WidgetSprites TEXT_FIELD = new WidgetSprites(Identifier.withDefaultNamespace("widget/text_field"),
            Identifier.withDefaultNamespace("widget/text_field_highlighted"));
    /** Vanilla slider track and handle. */
    public static final WidgetSprites SLIDER = new WidgetSprites(Identifier.withDefaultNamespace("widget/slider"),
            Identifier.withDefaultNamespace("widget/slider_highlighted"));
    public static final WidgetSprites SLIDER_HANDLE = new WidgetSprites(Identifier.withDefaultNamespace("widget/slider_handle"),
            Identifier.withDefaultNamespace("widget/slider_handle_highlighted"));
    /** Vanilla tab sprites (the create-world tab bar). */
    public static final WidgetSprites TAB = new WidgetSprites(Identifier.withDefaultNamespace("widget/tab_selected"),
            Identifier.withDefaultNamespace("widget/tab"), Identifier.withDefaultNamespace("widget/tab_selected_highlighted"),
            Identifier.withDefaultNamespace("widget/tab_highlighted"));
    public static final Identifier SCROLLER = Identifier.withDefaultNamespace("widget/scroller");
    public static final Identifier SCROLLER_BACKGROUND = Identifier.withDefaultNamespace("widget/scroller_background");

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("ichunutil_port", path);
    }
}
