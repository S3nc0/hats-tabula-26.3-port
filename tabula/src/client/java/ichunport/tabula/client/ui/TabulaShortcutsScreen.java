/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Keyboard shortcuts cheat-sheet OverlayScreen (opened with ? or Tools -> Shortcuts...; Esc closes).
 */
package ichunport.tabula.client.ui;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.OverlayScreen;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class TabulaShortcutsScreen extends OverlayScreen
{
    public record ShortcutEntry(String keys, Component description) {}

    private static final List<ShortcutEntry> ENTRIES = List.of(
            new ShortcutEntry("Ctrl+Z", Component.translatable("tabula.editor.shortcut.undo")),
            new ShortcutEntry("Ctrl+Y", Component.translatable("tabula.editor.shortcut.redo")),
            new ShortcutEntry("Ctrl+C", Component.translatable("tabula.editor.shortcut.copy")),
            new ShortcutEntry("Ctrl+V", Component.translatable("tabula.editor.shortcut.paste")),
            new ShortcutEntry("Ctrl+D", Component.translatable("tabula.editor.shortcut.duplicate")),
            new ShortcutEntry("Delete", Component.translatable("tabula.editor.shortcut.delete")),
            new ShortcutEntry("F2", Component.translatable("tabula.editor.shortcut.rename")),
            new ShortcutEntry("Ctrl+N", Component.translatable("tabula.editor.shortcut.new")),
            new ShortcutEntry("Ctrl+O", Component.translatable("tabula.editor.shortcut.open")),
            new ShortcutEntry("Ctrl+S", Component.translatable("tabula.editor.shortcut.save")),
            new ShortcutEntry("G", Component.translatable("tabula.editor.shortcut.gizmoMove")),
            new ShortcutEntry("R", Component.translatable("tabula.editor.shortcut.gizmoRotate")),
            new ShortcutEntry("S", Component.translatable("tabula.editor.shortcut.gizmoScale")),
            new ShortcutEntry("F", Component.translatable("tabula.editor.shortcut.focus")),
            new ShortcutEntry("1 / 2 / 3 / 4", Component.translatable("tabula.editor.shortcut.views")),
            new ShortcutEntry("?", Component.translatable("tabula.editor.shortcut.help"))
    );

    public TabulaShortcutsScreen(Screen parent)
    {
        super(parent, Component.translatable("tabula.editor.shortcuts.title"), true);
    }

    @Override
    protected void init()
    {
        int boxW = Math.min(340, width - 2 * UiTokens.SM);
        int boxH = Math.min(278, height - 2 * UiTokens.SM);
        int boxX = (width - boxW) / 2;
        int boxY = (height - boxH) / 2;

        Panel panel = new Panel(boxX, boxY, boxW, boxH, getTitle());
        addRenderableOnly(panel);
        ScreenRectangle c = panel.content();

        int rowH = 14;
        int rawListH = Math.max(rowH * 2, c.height() - UiTokens.CONTROL_HEIGHT - UiTokens.SM);
        int listH = Math.max(rowH, (rawListH / rowH) * rowH);
        VirtualGrid<ShortcutEntry> list = VirtualGrid.list(
                c.left(), c.top(), c.width(), listH,
                getTitle(), rowH,
                this::drawEntry,
                entry -> Component.literal(entry.keys() + " " + entry.description().getString())
        );
        list.setItems(ENTRIES);
        addRenderableWidget(list);

        TextButton close = new TextButton(CommonComponents.GUI_DONE, TextButton.Variant.PRIMARY, b -> onClose());
        close.setPosition(c.right() - close.getWidth(), c.bottom() - UiTokens.CONTROL_HEIGHT);
        addRenderableWidget(close);
        setInitialFocus(close);
    }

    private void drawEntry(GuiGraphicsExtractor g, ShortcutEntry entry, int index, int x, int y, int w, int h,
            boolean hovered, boolean selected, int mouseX, int mouseY)
    {
        UiTokens t = UiTheme.tokens();
        int rowText = UiDraw.listRow(g, x, y, w, h, hovered, selected);
        if(index > 0 && !hovered && !selected)
        {
            g.fill(x + UiTokens.XS, y, x + w - UiTokens.XS, y + 1, t.outlineVariant());
        }
        int keyColW = Math.min(92, w / 3);
        int keyColor = selected ? Cobble.FMT_GREEN : ensureContrast(t.accent(), t.surface(), t.textPrimary(), 4.6D);
        UiDraw.label(g, Component.literal(entry.keys()), x + UiTokens.XS, y + (h - 8) / 2, keyColW - UiTokens.XS, keyColor, mouseX, mouseY);
        UiDraw.label(g, entry.description(), x + keyColW + UiTokens.XS, y + (h - 8) / 2, w - keyColW - 2 * UiTokens.XS, rowText, mouseX, mouseY);
    }

    private static int ensureContrast(int fg, int bg, int target, double minRatio)
    {
        if(UiTokens.contrast(fg, bg) >= minRatio)
        {
            return fg;
        }
        for(int step = 1; step <= 20; step++)
        {
            int mixed = UiDraw.mix(fg, target, step / 20F);
            if(UiTokens.contrast(mixed, bg) >= minRatio)
            {
                return mixed;
            }
        }
        return target;
    }
}
