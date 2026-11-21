/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Dropdown-style popup menu for the Tabula editor toolbar (File, Edit, View, Tools).
 */
package ichunport.tabula.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.OverlayScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntConsumer;

public final class MenuPopup extends OverlayScreen
{
    public sealed interface Entry permits Entry.Item, Entry.Separator
    {
        record Item(Component label, @Nullable String shortcut, @Nullable Boolean checked, boolean enabled, Runnable action) implements Entry {}

        record Separator() implements Entry {}
    }

    private static final int ROW_H = 16;
    private static final int SEP_H = 5;
    private static final int PAD = 3;

    private final int anchorX;
    private final int anchorY;
    private final List<Entry> entries;
    private final @Nullable IntConsumer onSwitchMenu;
    private int boxX, boxY, boxW, boxH;
    private int[] rowY = new int[0];
    private int[] rowH = new int[0];
    private int selectedIndex = -1;

    public MenuPopup(Screen parent, Component title, int anchorX, int anchorY, List<Entry> entries, @Nullable IntConsumer onSwitchMenu)
    {
        super(parent, title, false);
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.entries = List.copyOf(entries);
        this.onSwitchMenu = onSwitchMenu;
    }

    @Override
    protected void init()
    {
        Font font = UiDraw.font();
        boolean hasChecks = entries.stream().anyMatch(e -> e instanceof Entry.Item item && item.checked() != null);
        int checkW = hasChecks ? 12 : 0;
        int maxLabelW = 60;
        int maxShortcutW = 0;
        for(Entry entry : entries)
        {
            if(entry instanceof Entry.Item item)
            {
                maxLabelW = Math.max(maxLabelW, font.width(item.label()));
                if(item.shortcut() != null && !item.shortcut().isEmpty())
                {
                    maxShortcutW = Math.max(maxShortcutW, font.width(item.shortcut()) + 12);
                }
            }
        }
        boxW = Math.min(width - 2 * UiTokens.XS, PAD * 2 + UiTokens.XS * 2 + checkW + maxLabelW + maxShortcutW);
        rowY = new int[entries.size()];
        rowH = new int[entries.size()];
        int curY = PAD;
        for(int i = 0; i < entries.size(); i++)
        {
            rowY[i] = curY;
            int h = entries.get(i) instanceof Entry.Separator ? SEP_H : ROW_H;
            rowH[i] = h;
            curY += h;
        }
        boxH = curY + PAD;
        boxX = Math.max(UiTokens.XS, Math.min(anchorX, width - boxW - UiTokens.XS));
        boxY = anchorY;
        if(boxY + boxH > height - UiTokens.XS)
        {
            boxY = Math.max(UiTokens.XS, height - boxH - UiTokens.XS);
        }
        selectedIndex = firstEnabled();
    }

    public int @Nullable [] rowBounds(String labelText)
    {
        for(int i = 0; i < entries.size(); i++)
        {
            if(entries.get(i) instanceof Entry.Item item && item.label().getString().equals(labelText))
            {
                return new int[] { boxX + PAD, boxY + rowY[i], boxW - 2 * PAD, rowH[i] };
            }
        }
        return null;
    }

    private int firstEnabled()
    {
        for(int i = 0; i < entries.size(); i++)
        {
            if(entries.get(i) instanceof Entry.Item item && item.enabled())
            {
                return i;
            }
        }
        return -1;
    }

    private int indexAt(double mx, double my)
    {
        if(mx < boxX + PAD || mx >= boxX + boxW - PAD || my < boxY + PAD || my >= boxY + boxH - PAD)
        {
            return -1;
        }
        int ly = (int)my - boxY;
        for(int i = 0; i < entries.size(); i++)
        {
            if(ly >= rowY[i] && ly < rowY[i] + rowH[i])
            {
                return i;
            }
        }
        return -1;
    }

    private void activate(int index)
    {
        if(index < 0 || index >= entries.size())
        {
            return;
        }
        if(entries.get(index) instanceof Entry.Item item && item.enabled())
        {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.gui.setScreen(parent);
            item.action().run();
        }
    }

    private void moveSelection(int delta)
    {
        if(entries.isEmpty())
        {
            return;
        }
        int start = selectedIndex < 0 ? 0 : selectedIndex;
        for(int step = 1; step <= entries.size(); step++)
        {
            int idx = Math.floorMod(start + delta * step, entries.size());
            if(entries.get(idx) instanceof Entry.Item item && item.enabled())
            {
                selectedIndex = idx;
                triggerImmediateNarration(false);
                return;
            }
        }
    }

    @Override
    public Component getNarrationMessage()
    {
        if(selectedIndex >= 0 && selectedIndex < entries.size() && entries.get(selectedIndex) instanceof Entry.Item item)
        {
            return CommonComponents.joinForNarration(getTitle(), item.label());
        }
        return super.getNarrationMessage();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        int idx = indexAt(event.x(), event.y());
        if(idx < 0)
        {
            if(event.x() < boxX || event.x() >= boxX + boxW || event.y() < boxY || event.y() >= boxY + boxH)
            {
                onClose();
                return true;
            }
            return true;
        }
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT && entries.get(idx) instanceof Entry.Item item && item.enabled())
        {
            activate(idx);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(event.isUp())
        {
            moveSelection(-1);
            return true;
        }
        if(event.isDown())
        {
            moveSelection(1);
            return true;
        }
        if(event.isLeft() && onSwitchMenu != null)
        {
            onClose();
            onSwitchMenu.accept(-1);
            return true;
        }
        if(event.isRight() && onSwitchMenu != null)
        {
            onClose();
            onSwitchMenu.accept(1);
            return true;
        }
        if(event.isConfirmation() || event.key() == InputConstants.KEY_SPACE)
        {
            activate(selectedIndex);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        UiDraw.raised(g, boxX, boxY, boxW, boxH, t.surface());
        Font font = UiDraw.font();
        int hovered = indexAt(mouseX, mouseY);
        boolean hasChecks = entries.stream().anyMatch(e -> e instanceof Entry.Item item && item.checked() != null);
        int checkW = hasChecks ? 12 : 0;
        int mutedOnSurface = ensureContrast(t.textMuted(), t.surface(), t.textPrimary(), 4.6D);

        for(int i = 0; i < entries.size(); i++)
        {
            int ry = boxY + rowY[i];
            int rh = rowH[i];
            Entry entry = entries.get(i);
            if(entry instanceof Entry.Separator)
            {
                int lineY = ry + rh / 2;
                g.fill(boxX + PAD + 2, lineY, boxX + boxW - PAD - 2, lineY + 1, t.outlineVariant());
                continue;
            }
            Entry.Item item = (Entry.Item)entry;
            boolean isHover = i == hovered && item.enabled();
            boolean isKeySel = i == selectedIndex && item.enabled() && minecraft.getLastInputType().isKeyboard();
            int rowText = UiDraw.listRow(g, boxX + PAD, ry, boxW - 2 * PAD, rh, isHover, isKeySel);
            int textColor = item.enabled() ? rowText : mutedOnSurface;
            int textX = boxX + PAD + UiTokens.XS;
            if(Boolean.TRUE.equals(item.checked()))
            {
                int checkColor = !item.enabled() ? mutedOnSurface : (isKeySel ? Cobble.FMT_GREEN : ensureContrast(t.accent(), t.surface(), t.textPrimary(), 4.6D));
                UiIcon.CHECK.draw(g, textX, ry + (rh - 8) / 2, 8, 8, checkColor);
            }
            textX += checkW;
            int shortcutW = item.shortcut() != null ? font.width(item.shortcut()) + 6 : 0;
            int labelRoom = Math.max(10, boxX + boxW - PAD - UiTokens.XS - shortcutW - textX);
            UiDraw.label(g, item.label(), textX, ry + (rh - 8) / 2, labelRoom, textColor, mouseX, mouseY);
            if(item.shortcut() != null && !item.shortcut().isEmpty())
            {
                int sx = boxX + boxW - PAD - UiTokens.XS - font.width(item.shortcut());
                int shortcutColor = !item.enabled() ? mutedOnSurface : (isKeySel ? Cobble.FMT_GRAY : mutedOnSurface);
                g.text(font, item.shortcut(), sx, ry + (rh - 8) / 2, shortcutColor, false);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, a);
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
