/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.demo;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.Card;
import ichunport.ichunutil.client.gui.ui.widget.ColorPicker;
import ichunport.ichunutil.client.gui.ui.widget.ConfirmDialog;
import ichunport.ichunutil.client.gui.ui.widget.Dropdown;
import ichunport.ichunutil.client.gui.ui.widget.IconButton;
import ichunport.ichunutil.client.gui.ui.widget.ModelPreview;
import ichunport.ichunutil.client.gui.ui.widget.NumberField;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.ScrubLabel;
import ichunport.ichunutil.client.gui.ui.widget.SearchBox;
import ichunport.ichunutil.client.gui.ui.widget.Slider;
import ichunport.ichunutil.client.gui.ui.widget.Tabs;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.ichunutil.client.gui.ui.widget.Toggle;
import ichunport.ichunutil.client.gui.ui.widget.UiToast;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Every UI kit component on one screen (ADR-010), for the UI gate: three tabs that each fit 320x240 GUI px. State lives
 * in fields so {@code init()} can rebuild the widgets after a resize or a dialog. Opened by {@code UiKitClientGameTest}.
 */
public class UiKitDemoScreen extends Screen
{
    public static final int ITEMS = 500;
    private static final String K = "ichunutil_port.ui.demo.";

    private final @Nullable Screen parent;
    // state
    private int page;
    private boolean accessories = true;
    private double opacity = 75;
    private String name = "";
    private double widthValue = 8;
    private int sort;
    private int colour = 0xFF4F8DFF;
    private String query = "";
    private boolean autoRotate = true;
    private int gridSelected = -1;
    private @Nullable Boolean lastDialogResult;
    // widgets the gametest reads
    private @Nullable TextField nameField;
    private @Nullable NumberField widthField;
    private @Nullable VirtualGrid<Integer> grid;
    private @Nullable Tabs tabs;
    private final List<Panel> panels = new ArrayList<>();

    public UiKitDemoScreen(@Nullable Screen parent)
    {
        super(Component.translatable(K + "title"));
        this.parent = parent;
    }

    private static Component t(String key)
    {
        return Component.translatable(K + key);
    }

    @Override
    protected void init()
    {
        panels.clear();
        nameField = null;
        widthField = null;
        grid = null;
        int m = UiTokens.SM;
        tabs = addRenderableWidget(new Tabs(m, 6, width - 2 * m, t("tabs"),
                List.of(t("tab.controls"), t("tab.lists"), t("tab.colour")), page, i -> {
                    page = i;
                    rebuildWidgets();
                }));
        int top = tabs.getBottom() + m;
        int contentW = width - 2 * m, contentH = height - top - m;
        int colW = (contentW - m) / 2;
        switch(page)
        {
            case 1 -> initLists(m, top, contentW, contentH);
            case 2 -> initColour(m, top, colW, contentH);
            default -> initControls(m, top, colW, contentH);
        }
    }

    private Panel panel(int x, int y, int w, int h, Component title)
    {
        Panel p = new Panel(x, y, w, h, title);
        panels.add(p);
        addRenderableOnly(p);
        return p;
    }

    private void initControls(int x, int y, int colW, int h)
    {
        int row = UiTokens.CONTROL_HEIGHT + UiTokens.XS;
        ScreenRectangle c = panel(x, y, colW, h, t("buttons")).content();
        int half = (c.width() - UiTokens.XS) / 2;
        int cy = c.top();
        addRenderableWidget(new TextButton(c.left(), cy, half, UiTokens.CONTROL_HEIGHT, t("primary"), TextButton.Variant.PRIMARY,
                b -> UiToast.show(UiToast.Kind.SUCCESS, t("toast.title"), t("toast.body"))));
        addRenderableWidget(new TextButton(c.left() + half + UiTokens.XS, cy, half, UiTokens.CONTROL_HEIGHT, t("secondary"), TextButton.Variant.SECONDARY, b -> {}));
        cy += row;
        addRenderableWidget(new TextButton(c.left(), cy, half, UiTokens.CONTROL_HEIGHT, t("ghost"), TextButton.Variant.GHOST, b -> {}));
        TextButton disabled = addRenderableWidget(new TextButton(c.left() + half + UiTokens.XS, cy, half, UiTokens.CONTROL_HEIGHT, t("danger"),
                TextButton.Variant.DANGER, b -> openDialog()));
        disabled.active = true;
        cy += row;
        int ix = c.left();
        for(UiIcon icon : new UiIcon[] { UiIcon.SEARCH, UiIcon.PLUS, UiIcon.STAR, UiIcon.GEAR })
        {
            String key = switch(icon)
            {
                case SEARCH -> "icon.search";
                case PLUS -> "icon.add";
                case STAR -> "icon.favourite";
                default -> "icon.settings";
            };
            addRenderableWidget(new IconButton(ix, cy, UiTokens.CONTROL_HEIGHT, icon, t(key), b -> b.setSelected(!b.selected())));
            ix += UiTokens.CONTROL_HEIGHT + UiTokens.XS;
        }
        cy += row;
        addRenderableWidget(new Toggle(c.left(), cy, c.width(), t("toggle"), accessories, (tg, v) -> accessories = v));
        cy += row;
        addRenderableWidget(new Slider(c.left(), cy, c.width(), t("slider"), 0, 100, 5, opacity,
                v -> String.format(Locale.ROOT, "%.0f%%", v), v -> opacity = v));

        c = panel(x + colW + UiTokens.SM, y, colW, h, t("inputs")).content();
        cy = c.top();
        nameField = addRenderableWidget(new TextField(c.left(), cy, c.width(), UiTokens.CONTROL_HEIGHT, t("name")));
        nameField.hint(t("name.hint"));
        nameField.setText(name);
        nameField.onChange(v -> name = v);
        cy += row;
        int labelW = 36;
        widthField = new NumberField(c.left() + labelW, cy, c.width() - labelW, t("width"), 0, 64, 0.5, 2, widthValue, v -> widthValue = v);
        addRenderableWidget(new ScrubLabel(c.left(), cy, labelW - UiTokens.XS, t("width"), widthField));
        addRenderableWidget(widthField);
        cy += row;
        addRenderableWidget(new SearchBox(c.left(), cy, c.width(), t("search"), q -> query = q)).setText(query);
        cy += row;
        addRenderableWidget(new Dropdown<>(c.left(), cy, c.width(), t("sort"), List.of("sort.name", "sort.tier", "sort.newest"), sort,
                UiKitDemoScreen::t, (i, v) -> sort = i));
        cy += row;
        addRenderableWidget(new TextButton(c.left(), cy, half, UiTokens.CONTROL_HEIGHT, t("dialog"), TextButton.Variant.SECONDARY, b -> openDialog()));
        addRenderableWidget(new TextButton(c.left() + half + UiTokens.XS, cy, half, UiTokens.CONTROL_HEIGHT, t("toast"), TextButton.Variant.SECONDARY,
                b -> UiToast.show(UiToast.Kind.INFO, t("toast.title"), t("toast.body"))));
    }

    private void initLists(int x, int y, int w, int h)
    {
        int gridW = Math.max(120, (w - UiTokens.SM) * 3 / 5);
        ScreenRectangle c = panel(x, y, gridW, h, t("grid")).content();
        SearchBox search = addRenderableWidget(new SearchBox(c.left(), c.top(), c.width(), t("search"), q -> {
            query = q;
            if(grid != null)
            {
                grid.setItems(filtered());
            }
        }));
        search.setText(query);
        int gy = c.top() + UiTokens.CONTROL_HEIGHT + UiTokens.XS;
        grid = addRenderableWidget(VirtualGrid.<Integer>grid(c.left(), gy, c.width(), c.bottom() - gy, t("grid"), 40, 40, UiTokens.XS,
                (g, item, i, cx, cy, cw, ch, hovered, selected, mx, my) -> {
                    int rarity = UiTheme.tokens().rarityColor(item % 5);
                    Card.draw(g, cx, cy, cw, ch, hovered, selected, rarity);
                    g.fill(cx + 3, cy + 3, cx + 7, cy + 7, rarity);
                    String label = String.valueOf(item + 1);
                    g.text(UiDraw.font(), label, cx + (cw - UiDraw.font().width(label)) / 2, cy + (ch - 8) / 2, UiTheme.tokens().textPrimary(), false);
                }, item -> Component.translatable(K + "item", item + 1)).emptyText(t("empty")).onSelect((i, item) -> gridSelected = item));
        grid.setItems(filtered());
        if(gridSelected >= 0 && grid.items().contains(gridSelected))
        {
            grid.select(grid.items().indexOf(gridSelected));
        }
        int lx = x + gridW + UiTokens.SM;
        c = panel(lx, y, w - gridW - UiTokens.SM, h, t("list")).content();
        VirtualGrid<Integer> list = addRenderableWidget(VirtualGrid.<Integer>list(c.left(), c.top(), c.width(), c.height(), t("list"), 14,
                (g, item, i, cx, cy, cw, ch, hovered, selected, mx, my) -> {
                    UiTokens tk = UiTheme.tokens();
                    if(selected || hovered)
                    {
                        UiDraw.rect(g, cx, cy, cw, ch, UiTokens.RADIUS_CONTROL, selected ? tk.surfacePressed() : tk.surfaceHover());
                    }
                    UiDraw.label(g, Component.translatable(K + "item", item + 1), cx + UiTokens.XS, cy + 3, cw - 2 * UiTokens.XS, tk.textPrimary(), mx, my);
                }, item -> Component.translatable(K + "item", item + 1)));
        list.setItems(IntStream.range(0, ITEMS).boxed().toList());
    }

    private List<Integer> filtered()
    {
        String q = query.trim();
        return IntStream.range(0, ITEMS).boxed().filter(i -> q.isEmpty() || String.valueOf(i + 1).contains(q)).toList();
    }

    private void initColour(int x, int y, int colW, int h)
    {
        ScreenRectangle c = panel(x, y, colW, h, t("colour")).content();
        ColorPicker picker = new ColorPicker(colour, true, v -> colour = v);
        picker.setPosition(c.left(), c.top());
        picker.widgets().forEach(this::addRenderableWidget);
        c = panel(x + colW + UiTokens.SM, y, colW, h, t("preview")).content();
        Toggle rotate = addRenderableWidget(new Toggle(c.left(), c.top(), c.width(), t("autorotate"), autoRotate, (tg, v) -> autoRotate = v));
        int py = rotate.getBottom() + UiTokens.XS;
        ModelPreview preview = new ModelPreview(c.left(), py, c.width(), c.bottom() - py, t("preview"),
                ModelPreview.entity(() -> minecraft.player));
        preview.setAutoRotate(autoRotate);
        addRenderableWidget(preview);
    }

    private void openDialog()
    {
        minecraft.gui.setScreen(new ConfirmDialog(this, t("dialog.title"), t("dialog.message"), t("danger"), true, ok -> lastDialogResult = ok));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(0, 0, width, height, ARGB.color(0xD8, UiTheme.tokens().background() & 0xFFFFFF));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(g, mouseX, mouseY, a);
        if(page == 2)
        {
            Panel p = panels.getFirst();
            ScreenRectangle c = p.content();
            int sy = c.top() + ColorPicker.HEIGHT + UiTokens.SM;
            if(sy + 16 <= c.bottom())
            {
                UiDraw.box(g, c.left(), sy, 32, 16, UiTokens.RADIUS_CONTROL, colour, UiTheme.tokens().border());
            }
        }
    }

    @Override
    public void onClose()
    {
        minecraft.gui.setScreen(parent);
    }

    // ---- for the gametest ----

    public int page()
    {
        return page;
    }

    public @Nullable Tabs tabs()
    {
        return tabs;
    }

    public @Nullable TextField nameField()
    {
        return nameField;
    }

    public @Nullable NumberField widthField()
    {
        return widthField;
    }

    public @Nullable VirtualGrid<Integer> grid()
    {
        return grid;
    }

    public String name()
    {
        return name;
    }

    public double widthValue()
    {
        return widthValue;
    }

    public @Nullable Boolean lastDialogResult()
    {
        return lastDialogResult;
    }

    public int sort()
    {
        return sort;
    }
}
