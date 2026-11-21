/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** A token-styled vanilla toast shown for 3 s (ADR-010). {@link #show} adds one through the vanilla ToastManager. */
public final class UiToast implements Toast
{
    public enum Kind { INFO, SUCCESS, ERROR }

    public static final long DISPLAY_MS = 3000;

    private final Kind kind;
    private final Component title;
    private final @Nullable Component body;
    private Toast.Visibility visibility = Toast.Visibility.SHOW;

    public UiToast(Kind kind, Component title, @Nullable Component body)
    {
        this.kind = kind;
        this.title = title;
        this.body = body;
    }

    public static void show(Kind kind, Component title, @Nullable Component body)
    {
        Minecraft.getInstance().gui.toastManager().addToast(new UiToast(kind, title, body));
    }

    @Override
    public Toast.Visibility getWantedVisibility()
    {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs)
    {
        visibility = fullyVisibleForMs >= DISPLAY_MS * manager.getNotificationDisplayTimeMultiplier() ? Toast.Visibility.HIDE : Toast.Visibility.SHOW;
    }

    @Override
    public int height()
    {
        return body == null ? 20 : 32;
    }

    /**
     * Cobble M3 Toast: toast-surface fill, toast-border, a 1px black inner shade; success toasts read like
     * advancements (yellow title, white body), info like system toasts (white title, gray body), errors in red.
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, Font font, long fullyVisibleForMs)
    {
        int w = width(), h = height();
        g.fill(0, 0, w, h, Cobble.TOAST_SURFACE);
        g.outline(0, 0, w, h, Cobble.TOAST_BORDER);
        g.fill(1, 1, w - 1, 2, Cobble.FMT_BLACK);
        g.fill(1, 2, 2, h - 1, Cobble.FMT_BLACK);
        int titleColor = switch(kind)
        {
            case SUCCESS -> Cobble.FMT_YELLOW;
            case ERROR -> Cobble.FMT_RED;
            default -> Cobble.FMT_WHITE;
        };
        int bodyColor = kind == Kind.SUCCESS ? Cobble.FMT_WHITE : Cobble.FMT_GRAY;
        int textW = w - 2 * UiTokens.SM;
        g.text(font, UiDraw.truncate(font, title.getString(), textW), UiTokens.SM, body == null ? 6 : 7, titleColor, false);
        if(body != null)
        {
            g.text(font, UiDraw.truncate(font, body.getString(), textW), UiTokens.SM, 18, bodyColor, false);
        }
    }
}
