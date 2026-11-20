/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, Font font, long fullyVisibleForMs)
    {
        UiTokens t = UiTheme.tokens();
        int accent = switch(kind)
        {
            case SUCCESS -> t.success();
            case ERROR -> t.danger();
            default -> t.accent();
        };
        UiDraw.box(g, 0, 0, width(), height(), UiTokens.RADIUS_PANEL, t.surfaceRaised(), t.border());
        g.fill(1, 2, 3, height() - 2, accent);
        int textW = width() - 2 * UiTokens.SM - 2;
        g.text(font, UiDraw.truncate(font, title.getString(), textW), UiTokens.SM + 2, 6, t.textPrimary(), false);
        if(body != null)
        {
            g.text(font, UiDraw.truncate(font, body.getString(), textW), UiTokens.SM + 2, 18, t.textSecondary(), false);
        }
    }
}
