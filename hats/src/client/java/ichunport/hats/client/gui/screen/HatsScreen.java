/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.client.gui.screen;

import ichunport.hats.HatsMod;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.client.gui.HatPreview;
import ichunport.hats.common.hats.EnumRarity;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiScreen;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.Card;
import ichunport.ichunutil.client.gui.ui.widget.ColorPicker;
import ichunport.ichunutil.client.gui.ui.widget.Dropdown;
import ichunport.ichunutil.client.gui.ui.widget.IconButton;
import ichunport.ichunutil.client.gui.ui.widget.ModelPreview;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.Progress;
import ichunport.ichunutil.client.gui.ui.widget.SearchBox;
import ichunport.ichunutil.client.gui.ui.widget.Slider;
import ichunport.ichunutil.client.gui.ui.widget.Tabs;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.Toggle;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Redesigned Hats selection screen built on the iChunUtil UI kit ({@link UiScreen}).
 */
public final class HatsScreen extends UiScreen
{
    private final @Nullable Screen parent;
    private final HatsMenuModel model;

    // Persistent UI state across resize / rebuildWidgets
    private int sectionTab; // 0 = Hats, 1 = Filters, 2 = Details (narrow widths < 420)
    private int detailTab;  // 0 = Preview, 1 = Info, 2 = Style (compact heights)
    private boolean autoRotate = true;
    private int accessoryPage;
    private boolean compactSections;
    private boolean compactDetails;

    // Panels & layout rects for custom draw
    private @Nullable Panel filtersPanel;
    private @Nullable Panel hatsPanel;
    private @Nullable Panel detailsPanel;
    private ScreenRectangle footerRect = new ScreenRectangle(0, 0, 0, 0);
    private ScreenRectangle progressPanelRect = new ScreenRectangle(0, 0, 0, 0);
    private ScreenRectangle detailInfoRect = new ScreenRectangle(0, 0, 0, 0);
    private ScreenRectangle detailAccessoriesRect = new ScreenRectangle(0, 0, 0, 0);
    private int accessoryPageSize;
    private int totalAccessoryPages = 1;
    private int hatCellH = 74;

    // Widgets referenced by interactions and gametests
    private @Nullable Tabs sectionTabs;
    private @Nullable Tabs detailTabs;
    private final List<Toggle> tierToggles = new ArrayList<>();
    private final List<Progress> tierProgressBars = new ArrayList<>();
    private @Nullable Dropdown<HatsMenuModel.PoolOption> poolDropdown;
    private @Nullable Dropdown<HatsMenuModel.OwnershipFilter> ownershipDropdown;
    private @Nullable Toggle favouritesToggle;
    private @Nullable Toggle accessoriesFilterToggle;
    private @Nullable SearchBox searchBox;
    private @Nullable Dropdown<HatsMenuModel.SortMode> sortDropdown;
    private @Nullable VirtualGrid<HatPart> hatGrid;
    private @Nullable ModelPreview modelPreview;
    private @Nullable Toggle autoRotateToggle;
    private final List<AbstractWidget> accessoryWidgets = new ArrayList<>();
    private final List<String> accessoryWidgetNames = new ArrayList<>();
    private @Nullable AbstractWidget accessoryPrevButton;
    private @Nullable AbstractWidget accessoryNextButton;
    private final List<AbstractWidget> trailingWidgets = new ArrayList<>();
    private @Nullable ColorPicker colorPicker;
    private @Nullable Slider opacitySlider;
    private @Nullable Toggle glintToggle;
    private @Nullable TextButton resetStyleButton;
    private @Nullable TextButton wearButton;
    private @Nullable TextButton takeOffButton;
    private @Nullable TextButton randomOwnedButton;
    private @Nullable IconButton favouriteButton;
    private @Nullable TextButton optionsButton;

    private boolean syncingStyle;
    private boolean suppressingGridSelect;

    public HatsScreen(@Nullable Screen parent)
    {
        super(Component.translatable("hats.gui.title"));
        this.parent = parent;
        this.model = new HatsMenuModel(this::refreshAll);
        normalizeInitialSelection();
    }

    private void normalizeInitialSelection()
    {
        HatPart worn = model.selected();
        if(worn.isAHat())
        {
            for(HatPart sourcePart : model.getHatPartSource())
            {
                if(sourcePart.name().equals(worn.name()))
                {
                    model.setSelected(HatPartHelper.copyPersonalisation(sourcePart, worn));
                    break;
                }
            }
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public void onClose()
    {
        if(minecraft != null)
        {
            minecraft.gui.setScreen(parent);
        }
    }

    public HatsMenuModel model()
    {
        return model;
    }

    @Override
    protected void init()
    {
        filtersPanel = null;
        hatsPanel = null;
        detailsPanel = null;
        sectionTabs = null;
        detailTabs = null;
        tierToggles.clear();
        tierProgressBars.clear();
        poolDropdown = null;
        ownershipDropdown = null;
        favouritesToggle = null;
        accessoriesFilterToggle = null;
        searchBox = null;
        sortDropdown = null;
        hatGrid = null;
        modelPreview = null;
        autoRotateToggle = null;
        accessoryWidgets.clear();
        accessoryWidgetNames.clear();
        accessoryPrevButton = null;
        accessoryNextButton = null;
        trailingWidgets.clear();
        colorPicker = null;
        opacitySlider = null;
        glintToggle = null;
        resetStyleButton = null;
        wearButton = null;
        takeOffButton = null;
        randomOwnedButton = null;
        favouriteButton = null;
        optionsButton = null;
        progressPanelRect = new ScreenRectangle(0, 0, 0, 0);
        detailInfoRect = new ScreenRectangle(0, 0, 0, 0);
        detailAccessoriesRect = new ScreenRectangle(0, 0, 0, 0);

        int m = width < 520 || height < 280 ? UiTokens.XS : UiTokens.SM;
        int gap = width < 520 || height < 280 ? 3 : UiTokens.SM;
        int footerH = 22;
        int footerY = height - m - footerH;
        footerRect = new ScreenRectangle(m, footerY, Math.max(0, width - 2 * m), footerH);

        compactSections = width < 420;
        int topY = m;
        if(compactSections)
        {
            sectionTabs = addRenderableWidget(new Tabs(m, topY, width - 2 * m,
                    Component.translatable("hats.gui.screen.tabs"),
                    List.of(Component.translatable("hats.gui.screen.hats"),
                            Component.translatable("hats.gui.screen.filters"),
                            Component.translatable("hats.gui.screen.details")),
                    sectionTab, i -> {
                        sectionTab = i;
                        rebuildWidgets();
                    }));
            topY = sectionTabs.getBottom() + gap;
        }

        int mainH = Math.max(80, footerY - gap - topY);

        if(compactSections)
        {
            int panelW = width - 2 * m;
            switch(sectionTab)
            {
                case 1 -> initFiltersPanel(m, topY, panelW, mainH, true);
                case 2 -> initDetailsPanel(m, topY, panelW, mainH);
                default -> initHatsPanel(m, topY, panelW, mainH);
            }
        }
        else
        {
            int availW = Math.max(120, width - 2 * m - 2 * gap);
            int leftW = Math.max(122, Math.min(168, availW * 22 / 100));
            int rightW = Math.max(154, Math.min(276, availW * 35 / 100));
            int centerW = availW - leftW - rightW;
            if(centerW < 130)
            {
                int deficit = 130 - centerW;
                int takeLeft = Math.min(deficit / 2, Math.max(0, leftW - 116));
                int takeRight = Math.min(deficit - takeLeft, Math.max(0, rightW - 148));
                leftW -= takeLeft;
                rightW -= takeRight;
                centerW = availW - leftW - rightW;
            }

            initFiltersPanel(m, topY, leftW, mainH, false);
            initHatsPanel(m + leftW + gap, topY, centerW, mainH);
            initDetailsPanel(m + leftW + gap + centerW + gap, topY, rightW, mainH);
        }

        initFooter(footerRect);
        syncDetailControls();
        refreshTierProgress();
    }

    private Panel addPanel(int x, int y, int w, int h, Component title)
    {
        Panel p = new Panel(x, y, w, h, title);
        addRenderableOnly(p);
        return p;
    }

    private void initFiltersPanel(int x, int y, int w, int h, boolean twoColTiers)
    {
        filtersPanel = addPanel(x, y, w, h, Component.translatable("hats.gui.screen.filters"));
        ScreenRectangle c = filtersPanel.content();
        int rowStep = UiTokens.CONTROL_HEIGHT + 2;
        int cy = c.top();
        int fullRowsH = 9 * UiTokens.CONTROL_HEIGHT + 8 * 2;
        boolean useTwoCols = (twoColTiers && c.width() >= 180) || c.height() < fullRowsH;

        if(useTwoCols)
        {
            int colW = (c.width() - UiTokens.XS) / 2;
            boolean shortLabel = colW < 78;
            EnumRarity[] rarities = EnumRarity.values();
            for(int i = 0; i < rarities.length; i++)
            {
                EnumRarity rarity = rarities[i];
                int col = i % 2;
                int row = i / 2;
                int tx = c.left() + col * (colW + UiTokens.XS);
                int ty = cy + row * rowStep;
                Component label = shortLabel ? HatsMenuModel.shortTierLabel(rarity) : HatsMenuModel.tierLabel(rarity);
                Toggle toggle = addRenderableWidget(new Toggle(tx, ty, colW, label,
                        model.isTierEnabled(rarity), (tg, val) -> {
                            model.setTierEnabled(rarity, val);
                            refreshGrid();
                        }));
                tierToggles.add(toggle);
            }
            cy += ((rarities.length + 1) / 2) * rowStep;
        }
        else
        {
            for(EnumRarity rarity : EnumRarity.values())
            {
                Toggle toggle = addRenderableWidget(new Toggle(c.left(), cy, c.width(), HatsMenuModel.tierLabel(rarity),
                        model.isTierEnabled(rarity), (tg, val) -> {
                            model.setTierEnabled(rarity, val);
                            refreshGrid();
                        }));
                tierToggles.add(toggle);
                cy += rowStep;
            }
        }

        List<HatsMenuModel.PoolOption> pools = model.availablePools();
        int poolIdx = 0;
        for(int i = 0; i < pools.size(); i++)
        {
            if(pools.get(i).id().equals(model.poolFilter()))
            {
                poolIdx = i;
                break;
            }
        }
        poolDropdown = addRenderableWidget(new Dropdown<>(c.left(), cy, c.width(),
                Component.translatable("hats.gui.filter.pool"), pools, poolIdx,
                HatsMenuModel.PoolOption::label, (i, opt) -> {
                    model.setPoolFilter(opt.id());
                    refreshGrid();
                }));
        cy += rowStep;

        List<HatsMenuModel.OwnershipFilter> ownerships = Arrays.asList(HatsMenuModel.OwnershipFilter.values());
        ownershipDropdown = addRenderableWidget(new Dropdown<>(c.left(), cy, c.width(),
                Component.translatable("hats.gui.filter.ownership"), ownerships, model.ownershipFilter().ordinal(),
                HatsMenuModel.OwnershipFilter::label, (i, opt) -> {
                    model.setOwnershipFilter(opt);
                    refreshGrid();
                }));
        cy += rowStep;

        if(useTwoCols && c.width() >= 180 && c.height() < 164)
        {
            int colW = (c.width() - UiTokens.XS) / 2;
            favouritesToggle = addRenderableWidget(new Toggle(c.left(), cy, colW,
                    Component.translatable("hats.gui.filter.favouritesOnly"), model.favouritesOnly(), (tg, val) -> {
                        model.setFavouritesOnly(val);
                        refreshGrid();
                    }));
            accessoriesFilterToggle = addRenderableWidget(new Toggle(c.left() + colW + UiTokens.XS, cy, c.width() - colW - UiTokens.XS,
                    Component.translatable("hats.gui.filter.hasAccessories"), model.hasAccessoriesOnly(), (tg, val) -> {
                        model.setHasAccessoriesOnly(val);
                        refreshGrid();
                    }));
        }
        else
        {
            favouritesToggle = addRenderableWidget(new Toggle(c.left(), cy, c.width(),
                    Component.translatable("hats.gui.filter.favouritesOnly"), model.favouritesOnly(), (tg, val) -> {
                        model.setFavouritesOnly(val);
                        refreshGrid();
                    }));
            cy += rowStep;

            accessoriesFilterToggle = addRenderableWidget(new Toggle(c.left(), cy, c.width(),
                    Component.translatable("hats.gui.filter.hasAccessories"), model.hasAccessoriesOnly(), (tg, val) -> {
                        model.setHasAccessoriesOnly(val);
                        refreshGrid();
                    }));
        }
    }

    private void initHatsPanel(int x, int y, int w, int h)
    {
        hatsPanel = addPanel(x, y, w, h, Component.translatable("hats.gui.screen.hats"));
        ScreenRectangle c = hatsPanel.content();
        int topGap = UiTokens.XS;
        boolean stackTop = c.width() < 164;

        List<HatsMenuModel.SortMode> sortModes = Arrays.asList(HatsMenuModel.SortMode.values());
        int gridY;
        if(stackTop)
        {
            searchBox = addRenderableWidget(new SearchBox(c.left(), c.top(), c.width(),
                    Component.translatable("hats.gui.search.label"), q -> {
                        model.setQuery(q);
                        refreshGrid();
                    }));
            searchBox.hint(Component.translatable("hats.gui.search.hint"));
            searchBox.setText(model.query());

            sortDropdown = addRenderableWidget(new Dropdown<>(c.left(), c.top() + UiTokens.CONTROL_HEIGHT + topGap, c.width(),
                    Component.translatable("hats.gui.sort.label"), sortModes, model.sortMode().ordinal(),
                    HatsMenuModel.SortMode::label, (i, mode) -> {
                        model.setSortMode(mode);
                        refreshGrid();
                    }));
            gridY = sortDropdown.getBottom() + topGap;
        }
        else
        {
            int sortW = Math.max(76, Math.min(96, c.width() * 44 / 100));
            int searchW = Math.max(50, c.width() - topGap - sortW);
            searchBox = addRenderableWidget(new SearchBox(c.left(), c.top(), searchW,
                    Component.translatable("hats.gui.search.label"), q -> {
                        model.setQuery(q);
                        refreshGrid();
                    }));
            searchBox.hint(Component.translatable("hats.gui.search.hint"));
            searchBox.setText(model.query());

            sortDropdown = addRenderableWidget(new Dropdown<>(c.left() + searchW + topGap, c.top(), sortW,
                    Component.translatable("hats.gui.sort.label"), sortModes, model.sortMode().ordinal(),
                    HatsMenuModel.SortMode::label, (i, mode) -> {
                        model.setSortMode(mode);
                        refreshGrid();
                    }));
            gridY = c.top() + UiTokens.CONTROL_HEIGHT + topGap;
        }

        int gridH = Math.max(40, c.bottom() - gridY);
        int cellGap = UiTokens.XS;
        int availGridW = Math.max(48, c.width() - VirtualGrid.SCROLLBAR_W - 2);
        int cols = Math.max(1, (availGridW + cellGap) / (60 + cellGap));
        int cellW = Math.max(48, availWOrCenter(availGridW, cols, cellGap));
        hatCellH = stackTop ? 64 : 74;

        hatGrid = addRenderableWidget(VirtualGrid.<HatPart>grid(c.left(), gridY, c.width(), gridH,
                Component.translatable("hats.gui.screen.hats"), cellW, hatCellH, cellGap,
                this::renderHatCell,
                hat -> {
                    HatInfo info = HatPartHelper.findInfo(null, hat);
                    return HatsMenuModel.displayName(info, hat);
                })
                .emptyText(Component.translatable("hats.gui.window.hat.noHat"))
                .onSelect((i, hat) -> onGridSelect(hat))
                .onActivate((i, hat) -> wearSelected()));

        refreshGrid();
    }

    private static int availWOrCenter(int availGridW, int cols, int cellGap)
    {
        return (availGridW - (cols - 1) * cellGap) / cols;
    }

    private void initDetailsPanel(int x, int y, int w, int h)
    {
        detailsPanel = addPanel(x, y, w, h, Component.translatable("hats.gui.screen.details"));
        ScreenRectangle c = detailsPanel.content();

        // Pinned footer buttons at bottom of details panel
        int btnGap = 3;
        boolean singleFooterRow = c.width() >= 250;
        int footerRowsH = singleFooterRow ? UiTokens.CONTROL_HEIGHT : (UiTokens.CONTROL_HEIGHT * 2 + btnGap);
        int row1Y = c.bottom() - footerRowsH;
        int row2Y = row1Y + UiTokens.CONTROL_HEIGHT + btnGap;

        // Above-the-footer body height decides whether we stack everything or use sub-tabs
        int availBodyH = row1Y - UiTokens.XS - c.top();
        compactDetails = availBodyH < 290;

        int bodyGap = height < 280 ? 3 : UiTokens.XS;
        int bodyTop = c.top();
        if(compactDetails)
        {
            detailTabs = addRenderableWidget(new Tabs(c.left(), bodyTop, c.width(),
                    Component.translatable("hats.gui.screen.detailTabs"),
                    List.of(Component.translatable("hats.gui.screen.tab.preview"),
                            Component.translatable("hats.gui.screen.tab.details"),
                            Component.translatable("hats.gui.screen.tab.style")),
                    detailTab, i -> {
                        detailTab = i;
                        rebuildWidgets();
                    }));
            bodyTop = detailTabs.getBottom() + bodyGap;
        }
        int bodyBottom = row1Y - bodyGap;
        int bodyH = Math.max(0, bodyBottom - bodyTop);

        if(!compactDetails)
        {
            initDetailsFull(c.left(), bodyTop, c.width(), bodyH);
        }
        else
        {
            switch(detailTab)
            {
                case 1 -> initDetailsInfoTab(c.left(), bodyTop, c.width(), bodyH);
                case 2 -> initDetailsStyleTab(c.left(), bodyTop, c.width(), bodyH);
                default -> initDetailsPreviewTab(c.left(), bodyTop, c.width(), bodyH);
            }
        }

        // Only PRIMARY button on the screen: Wear
        int favSize = UiTokens.CONTROL_HEIGHT;
        if(singleFooterRow)
        {
            int rem = c.width() - favSize - btnGap * 3;
            int wearW = Math.max(46, Math.min(68, rem * 24 / 100));
            int takeW = Math.max(54, Math.min(78, rem * 28 / 100));
            int randW = Math.max(70, rem - wearW - takeW);
            int bx = c.left();
            wearButton = addRenderableWidget(new TextButton(bx, row1Y, wearW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.wear"), TextButton.Variant.PRIMARY, b -> wearSelected()));
            bx += wearW + btnGap;
            takeOffButton = addRenderableWidget(new TextButton(bx, row1Y, takeW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.takeOff.title"), TextButton.Variant.SECONDARY, b -> {
                        model.takeOff();
                        syncDetailControls();
                    }));
            bx += takeW + btnGap;
            randomOwnedButton = addRenderableWidget(new TextButton(bx, row1Y, randW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.randomOwned"), TextButton.Variant.SECONDARY, b -> pickRandomOwned()));
            bx += randW + btnGap;
            favouriteButton = addRenderableWidget(new IconButton(bx, row1Y, favSize, UiIcon.STAR,
                    Component.translatable("hats.gui.button.favourite"), b -> toggleFavourite()));
        }
        else
        {
            int halfW = (c.width() - btnGap) / 2;
            wearButton = addRenderableWidget(new TextButton(c.left(), row1Y, halfW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.wear"), TextButton.Variant.PRIMARY, b -> wearSelected()));
            takeOffButton = addRenderableWidget(new TextButton(c.left() + halfW + btnGap, row1Y, c.width() - halfW - btnGap, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.takeOff.title"), TextButton.Variant.SECONDARY, b -> {
                        model.takeOff();
                        syncDetailControls();
                    }));

            int randW = Math.max(40, c.width() - favSize - btnGap);
            randomOwnedButton = addRenderableWidget(new TextButton(c.left(), row2Y, randW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.randomOwned"), TextButton.Variant.SECONDARY, b -> pickRandomOwned()));
            favouriteButton = addRenderableWidget(new IconButton(c.left() + randW + btnGap, row2Y, favSize, UiIcon.STAR,
                    Component.translatable("hats.gui.button.favourite"), b -> toggleFavourite()));
        }
        trailingWidgets.add(wearButton);
        trailingWidgets.add(takeOffButton);
        trailingWidgets.add(randomOwnedButton);
        trailingWidgets.add(favouriteButton);
    }

    private void initDetailsFull(int x, int y, int w, int h)
    {
        int infoH = h >= 340 ? 58 : 44;
        detailInfoRect = new ScreenRectangle(x, y, w, infoH);
        int py = y + infoH + UiTokens.XS;
        int previewH = Math.max(76, Math.min(116, h * 28 / 100));
        autoRotateToggle = addRenderableWidget(new Toggle(x, py, w,
                Component.translatable("hats.gui.preview.autoRotate"), autoRotate, (tg, v) -> {
                    autoRotate = v;
                    if(modelPreview != null)
                    {
                        modelPreview.setAutoRotate(v);
                    }
                }));
        int modelY = autoRotateToggle.getBottom() + 2;
        modelPreview = addRenderableWidget(new ModelPreview(x, modelY, w, previewH - UiTokens.CONTROL_HEIGHT - 2,
                Component.translatable("hats.gui.preview.label"), this::renderPlayerPreview));
        modelPreview.setAutoRotate(autoRotate);

        int styleY = modelPreview.getBottom() + UiTokens.XS;
        int styleH = ColorPicker.HEIGHT;
        initStyleControls(x, styleY, w, styleH, false);

        int accY = styleY + styleH + UiTokens.XS;
        int accH = Math.max(0, y + h - accY);
        detailAccessoriesRect = new ScreenRectangle(x, accY, w, accH);
        rebuildAccessoryWidgets();
    }

    private void initDetailsPreviewTab(int x, int y, int w, int h)
    {
        int headerH = 26;
        detailInfoRect = new ScreenRectangle(x, y, w, headerH);
        int toggleY = y + headerH + 2;
        autoRotateToggle = addRenderableWidget(new Toggle(x, toggleY, w,
                Component.translatable("hats.gui.preview.autoRotate"), autoRotate, (tg, v) -> {
                    autoRotate = v;
                    if(modelPreview != null)
                    {
                        modelPreview.setAutoRotate(v);
                    }
                }));
        int previewY = autoRotateToggle.getBottom() + 2;
        int previewH = Math.max(36, y + h - previewY);
        modelPreview = addRenderableWidget(new ModelPreview(x, previewY, w, previewH,
                Component.translatable("hats.gui.preview.label"), this::renderPlayerPreview));
        modelPreview.setAutoRotate(autoRotate);
    }

    private void initDetailsInfoTab(int x, int y, int w, int h)
    {
        int infoH = Math.min(62, Math.max(38, h * 46 / 100));
        detailInfoRect = new ScreenRectangle(x, y, w, infoH);
        int accY = y + infoH + 2;
        detailAccessoriesRect = new ScreenRectangle(x, accY, w, Math.max(0, y + h - accY));
        rebuildAccessoryWidgets();
    }

    private void initDetailsStyleTab(int x, int y, int w, int h)
    {
        initStyleControls(x, y, w, h, true);
    }

    private void initStyleControls(int x, int y, int w, int h, boolean allowBelow)
    {
        HatPart sel = model.selected();
        int initialRgb = sel.isAHat() ? (0xFF000000 | (sel.colour().toArgb() & 0xFFFFFF)) : 0xFFFFFFFF;
        double initialOpacity = sel.isAHat() ? Math.round((1F - sel.colour().a()) * 100D) : 100D;

        colorPicker = new ColorPicker(initialRgb, false, this::onColorPicked);
        colorPicker.setPosition(x, y);
        colorPicker.widgets().forEach(this::addRenderableWidget);

        int rightX = x + ColorPicker.WIDTH + UiTokens.XS;
        int rightW = x + w - rightX;

        if(!allowBelow || rightW >= 78)
        {
            int sy = y;
            opacitySlider = addRenderableWidget(new Slider(rightX, sy, Math.max(40, rightW),
                    Component.translatable("hats.gui.details.opacity"), 0, 100, 5, initialOpacity,
                    v -> String.format(Locale.ROOT, "%.0f%%", v), this::onOpacityChanged));
            sy += UiTokens.CONTROL_HEIGHT + 3;
            glintToggle = addRenderableWidget(new Toggle(rightX, sy, Math.max(40, rightW),
                    Component.translatable("hats.gui.button.glint"), sel.enchanted(), (tg, v) -> onGlintToggled(v)));
            sy += UiTokens.CONTROL_HEIGHT + 3;
            resetStyleButton = addRenderableWidget(new TextButton(rightX, sy, Math.max(40, rightW), UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.reset"), TextButton.Variant.SECONDARY, b -> resetStyle()));
        }
        else
        {
            // Compact width (e.g. 427x240): Square + hue strip are 78px wide; place Glint + Reset beside Square, Opacity Slider below ColorPicker
            int sideX = x + ColorPicker.SQUARE + ColorPicker.STRIP + 2 * UiTokens.XS;
            int sideW = Math.max(36, x + w - sideX);
            glintToggle = addRenderableWidget(new Toggle(sideX, y, sideW,
                    Component.translatable("hats.gui.button.glint"), sel.enchanted(), (tg, v) -> onGlintToggled(v)));
            resetStyleButton = addRenderableWidget(new TextButton(sideX, y + UiTokens.CONTROL_HEIGHT + 3, sideW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("hats.gui.button.reset"), TextButton.Variant.SECONDARY, b -> resetStyle()));
            int sliderY = y + ColorPicker.HEIGHT + 2;
            opacitySlider = addRenderableWidget(new Slider(x, sliderY, w,
                    Component.translatable("hats.gui.details.opacity"), 0, 100, 5, initialOpacity,
                    v -> String.format(Locale.ROOT, "%.0f%%", v), this::onOpacityChanged));
        }
    }

    private void initFooter(ScreenRectangle footer)
    {
        int optW = Math.min(72, Math.max(54, UiDraw.font().width(Component.translatable("hats.gui.button.optionsScreen")) + UiTokens.SM));
        optionsButton = addRenderableWidget(new TextButton(footer.right() - optW, footer.top() + (footer.height() - UiTokens.CONTROL_HEIGHT) / 2,
                optW, UiTokens.CONTROL_HEIGHT, Component.translatable("hats.gui.button.optionsScreen"), TextButton.Variant.GHOST,
                b -> {
                    if(minecraft != null)
                    {
                        minecraft.gui.setScreen(new WorkspaceConfigs(this, HatsMod.MOD_ID));
                    }
                }).onBackdrop(true));
        trailingWidgets.add(optionsButton);

        int progW = Math.max(0, optionsButton.getX() - UiTokens.XS - footer.left());
        progressPanelRect = new ScreenRectangle(footer.left(), footer.top(), progW, footer.height());
        if(progW < 60)
        {
            return;
        }
        int padX = UiTokens.XS + 1;
        int innerW = progW - 2 * padX;
        EnumRarity[] rarities = EnumRarity.values();
        int count = rarities.length;
        int slotGap = UiTokens.SM + 1;
        int perBarW = Math.max(16, (innerW - (count - 1) * slotGap) / count);
        boolean useFull = perBarW >= 82;
        int barY = footer.top() + (footer.height() - (UiTokens.LINE_HEIGHT + 2 + Progress.BAR_H)) / 2;
        for(int i = 0; i < count; i++)
        {
            EnumRarity r = rarities[i];
            int bx = footer.left() + padX + i * (perBarW + slotGap);
            Component label = useFull ? HatsMenuModel.tierLabel(r) : HatsMenuModel.shortTierLabel(r);
            Progress bar = addRenderableWidget(new Progress(bx, barY, perBarW, label, Progress.Style.XP));
            tierProgressBars.add(bar);
            trailingWidgets.add(bar);
        }
    }

    private void rebuildAccessoryWidgets()
    {
        GuiEventListener prevFocus = getFocused();
        String focusAccName = null;
        boolean focusPrev = prevFocus != null && prevFocus == accessoryPrevButton;
        boolean focusNext = prevFocus != null && prevFocus == accessoryNextButton;
        if(!focusPrev && !focusNext && prevFocus != null)
        {
            for(int i = 0; i < accessoryWidgets.size() && i < accessoryWidgetNames.size(); i++)
            {
                if(accessoryWidgets.get(i) == prevFocus)
                {
                    focusAccName = accessoryWidgetNames.get(i);
                    break;
                }
            }
        }
        boolean focusTrailing = prevFocus instanceof AbstractWidget w && trailingWidgets.contains(w);

        for(AbstractWidget w : accessoryWidgets)
        {
            removeWidget(w);
        }
        accessoryWidgets.clear();
        accessoryWidgetNames.clear();
        accessoryPrevButton = null;
        accessoryNextButton = null;

        int headerH = UiTokens.LINE_HEIGHT + 3;
        if(detailAccessoriesRect.height() < headerH + UiTokens.CONTROL_HEIGHT)
        {
            accessoryPageSize = 0;
            totalAccessoryPages = 1;
            restoreTrailingWidgets(focusTrailing ? (AbstractWidget)prevFocus : null);
            return;
        }

        HatPart sel = model.selected();
        List<HatsMenuModel.AccessoryEntry> entries = HatsMenuModel.flattenedAccessories(sel);
        int listTop = detailAccessoriesRect.top() + headerH;
        int availH = detailAccessoriesRect.bottom() - listTop;
        int rowStep = UiTokens.CONTROL_HEIGHT + 2;

        if(entries.isEmpty())
        {
            accessoryPageSize = 0;
            totalAccessoryPages = 1;
            restoreTrailingWidgets(focusTrailing ? (AbstractWidget)prevFocus : null);
            return;
        }

        int maxRowsNoPager = Math.max(1, (availH + 2) / rowStep);
        boolean canShowPager = availH >= UiTokens.CONTROL_HEIGHT * 2 + 2;
        boolean needsPager = canShowPager && entries.size() > maxRowsNoPager;
        int pagerH = needsPager ? UiTokens.CONTROL_HEIGHT + 2 : 0;
        int rowsAvail = Math.max(1, (availH - pagerH + 2) / rowStep);
        accessoryPageSize = rowsAvail;
        totalAccessoryPages = needsPager ? Math.max(1, (entries.size() + rowsAvail - 1) / rowsAvail) : 1;
        accessoryPage = Math.max(0, Math.min(totalAccessoryPages - 1, accessoryPage));

        int start = accessoryPage * accessoryPageSize;
        int end = Math.min(entries.size(), start + accessoryPageSize);
        boolean usable = model.isUsable(sel);

        AbstractWidget focusTarget = null;
        int ry = listTop;
        for(int i = start; i < end; i++)
        {
            HatsMenuModel.AccessoryEntry entry = entries.get(i);
            HatPart acc = entry.part();
            HatInfo accInfo = HatPartHelper.findInfo(sel, acc);
            Component name = HatsMenuModel.displayName(accInfo, acc);
            Component label = entry.depth() > 0 ? Component.literal("  ".repeat(entry.depth())).append(name) : name;
            boolean conflict = HatsMenuModel.hasAccessoryConflict(sel, acc);
            boolean accUsable = usable && (!model.usePlayerInventory() || acc.count() > 0) && !conflict;

            Toggle t = new Toggle(detailAccessoriesRect.left(), ry, detailAccessoriesRect.width(), label,
                    acc.showing(), (tg, val) -> onAccessoryToggled(acc, val));
            t.active = accUsable;
            accessoryWidgets.add(addRenderableWidget(t));
            accessoryWidgetNames.add(acc.name());
            if(acc.name().equals(focusAccName) && t.active)
            {
                focusTarget = t;
            }
            ry += rowStep;
        }

        if(needsPager)
        {
            int py = detailAccessoriesRect.bottom() - UiTokens.CONTROL_HEIGHT;
            int btnW = 20;
            Component prevLabel = Component.translatable("hats.gui.details.prevPage");
            TextButton prev = new TextButton(detailAccessoriesRect.left(), py, btnW, UiTokens.CONTROL_HEIGHT,
                    Component.literal("<"), TextButton.Variant.SECONDARY, b -> {
                        accessoryPage = Math.max(0, accessoryPage - 1);
                        rebuildAccessoryWidgets();
                    })
            {
                @Override
                protected MutableComponent createNarrationMessage()
                {
                    return wrapDefaultNarrationMessage(prevLabel);
                }
            };
            prev.active = accessoryPage > 0;
            prev.setTooltip(Tooltip.create(prevLabel));

            Component nextLabel = Component.translatable("hats.gui.details.nextPage");
            TextButton next = new TextButton(detailAccessoriesRect.right() - btnW, py, btnW, UiTokens.CONTROL_HEIGHT,
                    Component.literal(">"), TextButton.Variant.SECONDARY, b -> {
                        accessoryPage = Math.min(totalAccessoryPages - 1, accessoryPage + 1);
                        rebuildAccessoryWidgets();
                    })
            {
                @Override
                protected MutableComponent createNarrationMessage()
                {
                    return wrapDefaultNarrationMessage(nextLabel);
                }
            };
            next.active = accessoryPage + 1 < totalAccessoryPages;
            next.setTooltip(Tooltip.create(nextLabel));

            accessoryPrevButton = addRenderableWidget(prev);
            accessoryNextButton = addRenderableWidget(next);
            accessoryWidgets.add(accessoryPrevButton);
            accessoryWidgets.add(accessoryNextButton);

            if(focusPrev)
            {
                focusTarget = prev.active ? prev : (next.active ? next : null);
            }
            else if(focusNext)
            {
                focusTarget = next.active ? next : (prev.active ? prev : null);
            }
        }

        restoreTrailingWidgets(focusTrailing ? (AbstractWidget)prevFocus : null);
        if(focusTarget != null)
        {
            setFocused(focusTarget);
        }
    }

    private void restoreTrailingWidgets(@Nullable AbstractWidget refocusTarget)
    {
        if(trailingWidgets.isEmpty())
        {
            return;
        }
        for(AbstractWidget w : trailingWidgets)
        {
            removeWidget(w);
            addRenderableWidget(w);
        }
        if(refocusTarget != null && refocusTarget.active && refocusTarget.visible)
        {
            setFocused(refocusTarget);
        }
    }

    // ---- Model / UI synchronisation ----

    private void refreshAll()
    {
        refreshGrid();
        syncDetailControls();
        rebuildAccessoryWidgets();
        refreshTierProgress();
    }

    private void refreshTierProgress()
    {
        if(tierProgressBars.isEmpty())
        {
            return;
        }
        UiTokens t = UiTheme.tokens();
        Map<EnumRarity, HatsMenuModel.TierCount> progress = model.tierProgress();
        EnumRarity[] rarities = EnumRarity.values();
        for(int i = 0; i < rarities.length && i < tierProgressBars.size(); i++)
        {
            EnumRarity r = rarities[i];
            HatsMenuModel.TierCount tc = progress.get(r);
            tierProgressBars.get(i).setValue(tc.owned(), tc.total()).setFillColor(t.rarityColor(r.ordinal()));
        }
    }

    private void refreshGrid()
    {
        if(hatGrid == null)
        {
            return;
        }
        List<HatPart> filtered = model.filteredAndSorted();
        suppressingGridSelect = true;
        try
        {
            HatPart sel = model.selected();
            if(!sel.isAHat() && hatGrid.selectedIndex() >= 0)
            {
                float prevScroll = hatGrid.scrollAmount();
                hatGrid.setItems(List.of());
                hatGrid.setItems(filtered);
                hatGrid.scrollTo(prevScroll);
            }
            else
            {
                hatGrid.setItems(filtered);
                if(sel.isAHat())
                {
                    for(int i = 0; i < filtered.size(); i++)
                    {
                        if(filtered.get(i).name().equals(sel.name()))
                        {
                            hatGrid.select(i);
                            break;
                        }
                    }
                }
            }
        }
        finally
        {
            suppressingGridSelect = false;
        }
    }

    private void onGridSelect(HatPart hat)
    {
        if(suppressingGridSelect)
        {
            return;
        }
        boolean same = model.selected().isAHat() && model.selected().name().equals(hat.name());
        boolean hadNew = hat.isNew();
        model.selectHat(hat, hat, hadNew);
        if(!same)
        {
            accessoryPage = 0;
        }
        if(hadNew && hatGrid != null)
        {
            refreshGrid();
        }
        syncDetailControls();
        rebuildAccessoryWidgets();
    }

    private void syncDetailControls()
    {
        HatPart sel = model.selected();
        boolean hasHat = sel.isAHat();
        boolean owned = hasHat && model.isOwnedInInventory(sel.name());
        boolean usable = hasHat && model.isUsable(sel);

        if(wearButton != null)
        {
            wearButton.active = usable;
        }
        if(favouriteButton != null)
        {
            favouriteButton.active = owned;
            favouriteButton.setSelected(hasHat && sel.favourite());
            Component favTip = !owned
                    ? Component.translatable("hats.gui.tooltip.notOwned")
                    : Component.translatable(sel.favourite() ? "hats.gui.button.unfavourite" : "hats.gui.button.favourite");
            favouriteButton.setTooltip(Tooltip.create(favTip));
        }

        syncingStyle = true;
        try
        {
            int rgb = hasHat ? (0xFF000000 | (sel.colour().toArgb() & 0xFFFFFF)) : 0xFFFFFFFF;
            double alphaPct = hasHat ? Math.round((1F - sel.colour().a()) * 100D) : 100D;
            Tooltip notOwnedTip = owned ? null : Tooltip.create(Component.translatable("hats.gui.tooltip.notOwned"));
            if(colorPicker != null)
            {
                colorPicker.set(rgb);
                for(AbstractWidget w : colorPicker.widgets())
                {
                    w.active = owned;
                    w.setTooltip(notOwnedTip);
                }
            }
            if(opacitySlider != null)
            {
                opacitySlider.setRealValue(alphaPct);
                opacitySlider.active = owned;
                opacitySlider.setTooltip(notOwnedTip);
            }
            if(glintToggle != null)
            {
                glintToggle.setValue(hasHat && sel.enchanted());
                glintToggle.active = owned;
                glintToggle.setTooltip(notOwnedTip);
            }
            if(resetStyleButton != null)
            {
                resetStyleButton.active = owned;
                resetStyleButton.setTooltip(notOwnedTip);
            }
        }
        finally
        {
            syncingStyle = false;
        }
    }

    private void wearSelected()
    {
        HatPart sel = model.selected();
        if(sel.isAHat() && model.isUsable(sel))
        {
            model.wear(sel);
        }
    }

    private void toggleFavourite()
    {
        if(model.toggleSelectedFavourite())
        {
            syncDetailControls();
            refreshGrid();
        }
    }

    private void pickRandomOwned()
    {
        List<HatPart> current = hatGrid != null ? hatGrid.items() : List.of();
        boolean shiftHue = minecraft != null && minecraft.hasShiftDown();
        HatPart chosen = model.pickRandomOwnedHat(current, shiftHue);
        if(chosen != null)
        {
            accessoryPage = 0;
            refreshGrid();
            syncDetailControls();
            rebuildAccessoryWidgets();
        }
    }

    private void onAccessoryToggled(HatPart accessory, boolean showing)
    {
        HatPart sel = model.selected();
        if(!sel.isAHat())
        {
            return;
        }
        HatPart updated = model.toggleAccessory(sel, accessory, showing);
        boolean persist = model.isOwnedInInventory(updated.name());
        model.applyCustomisation(updated, persist);
        if(ClientHatHandler.wornHat().isAHat() && ClientHatHandler.wornHat().name().equals(updated.name()))
        {
            model.wear(updated);
        }
    }

    private void onColorPicked(int argb)
    {
        if(syncingStyle)
        {
            return;
        }
        HatPart sel = model.selected();
        if(!sel.isAHat() || !model.isOwnedInInventory(sel.name()))
        {
            return;
        }
        float r = 1F - ARGB.red(argb) / 255F;
        float g = 1F - ARGB.green(argb) / 255F;
        float b = 1F - ARGB.blue(argb) / 255F;
        HatPart.Colour nextCol = new HatPart.Colour(r, g, b, sel.colour().a());
        commitStyle(sel.withColour(nextCol, sel.hsb(), sel.enchanted()));
    }

    private void onOpacityChanged(double opacityPercent)
    {
        if(syncingStyle)
        {
            return;
        }
        HatPart sel = model.selected();
        if(!sel.isAHat() || !model.isOwnedInInventory(sel.name()))
        {
            return;
        }
        float a = 1F - (float)(opacityPercent / 100D);
        HatPart.Colour c = sel.colour();
        HatPart.Colour nextCol = new HatPart.Colour(c.r(), c.g(), c.b(), a);
        commitStyle(sel.withColour(nextCol, sel.hsb(), sel.enchanted()));
    }

    private void onGlintToggled(boolean enchanted)
    {
        if(syncingStyle)
        {
            return;
        }
        HatPart sel = model.selected();
        if(!sel.isAHat() || !model.isOwnedInInventory(sel.name()))
        {
            return;
        }
        commitStyle(sel.withColour(sel.colour(), sel.hsb(), enchanted));
    }

    private void resetStyle()
    {
        HatPart sel = model.selected();
        if(!sel.isAHat() || !model.isOwnedInInventory(sel.name()))
        {
            return;
        }
        HatPart updated = sel.withColour(HatPart.Colour.NONE, HatPart.Hsb.NONE, false);
        commitStyle(updated);
        syncDetailControls();
    }

    private void commitStyle(HatPart updated)
    {
        model.applyCustomisation(updated, true);
        if(ClientHatHandler.wornHat().isAHat() && ClientHatHandler.wornHat().name().equals(updated.name()))
        {
            model.wear(updated);
        }
    }

    // ---- Rendering ----

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick)
    {
        UiTokens t = UiTheme.tokens();
        if(progressPanelRect.width() > 0 && progressPanelRect.height() > 0)
        {
            // Raised Cobble M3 panel behind Progress XP bars; Options... sits outside on the backdrop
            UiDraw.panel(g, progressPanelRect.left(), progressPanelRect.top(), progressPanelRect.width(), progressPanelRect.height());
            for(int i = 0; i + 1 < tierProgressBars.size(); i++)
            {
                Progress cur = tierProgressBars.get(i);
                Progress nxt = tierProgressBars.get(i + 1);
                int divX = (cur.getRight() + nxt.getX()) / 2;
                g.fill(divX, progressPanelRect.top() + 3, divX + 1, progressPanelRect.bottom() - 3, t.outlineVariant());
            }
        }
        EnumRarity[] rarities = EnumRarity.values();
        for(int i = 0; i < rarities.length && i < tierProgressBars.size(); i++)
        {
            tierProgressBars.get(i).setFillColor(t.rarityColor(rarities[i].ordinal()));
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        extractDetailInfo(g, mouseX, mouseY);
        extractAccessoryHeaderAndPager(g, mouseX, mouseY);
    }

    private void extractDetailInfo(GuiGraphicsExtractor g, int mouseX, int mouseY)
    {
        if(detailInfoRect.height() <= 0 || detailInfoRect.width() <= 0)
        {
            return;
        }
        UiTokens t = UiTheme.tokens();
        HatPart sel = model.selected();
        if(!sel.isAHat())
        {
            UiDraw.label(g, Component.translatable("hats.gui.details.none"),
                    detailInfoRect.left(), detailInfoRect.top() + 4, detailInfoRect.width(), t.textMuted(), mouseX, mouseY);
            return;
        }

        HatInfo info = HatPartHelper.findInfo(null, sel);
        EnumRarity rarity = HatsMenuModel.rarity(info);
        int rarityColor = t.rarityColor(rarity.ordinal());
        Component nameComp = HatsMenuModel.displayName(info, sel).copy().withStyle(s -> s.withBold(true));
        int y = detailInfoRect.top();

        UiDraw.label(g, nameComp, detailInfoRect.left(), y, detailInfoRect.width(), t.textPrimary(), mouseX, mouseY);
        y += UiTokens.LINE_HEIGHT + 3;

        if(y + UiTokens.LINE_HEIGHT + 4 <= detailInfoRect.bottom())
        {
            Component tierComp = detailInfoRect.width() < 120 ? HatsMenuModel.shortTierLabel(rarity) : HatsMenuModel.tierLabel(rarity);
            int chipW = UiDraw.chip(g, tierComp, detailInfoRect.left(), y, rarityColor);
            int worth = HatsMenuModel.worth(info);
            int wx = detailInfoRect.left() + chipW + UiTokens.XS;
            int ww = detailInfoRect.right() - wx;
            if(ww > 24 && ClientHatHandler.serverHasMod())
            {
                Component worthComp = Component.translatable("hats.gui.details.worth", worth);
                UiDraw.label(g, worthComp, wx, y + 3, ww, t.textSecondary(), mouseX, mouseY);
            }
            y += UiTokens.LINE_HEIGHT + 6;
        }

        Component desc = HatsMenuModel.description(info);
        if(desc != null && y + UiTokens.LINE_HEIGHT <= detailInfoRect.bottom())
        {
            List<FormattedCharSequence> lines = UiDraw.font().split(desc, detailInfoRect.width());
            int lineStep = UiTokens.LINE_HEIGHT + 1;
            for(FormattedCharSequence line : lines)
            {
                if(y + UiTokens.LINE_HEIGHT > detailInfoRect.bottom())
                {
                    break;
                }
                g.text(UiDraw.font(), line, detailInfoRect.left(), y, t.textSecondary(), false);
                y += lineStep;
            }
        }

        if(info != null && !info.project().author().isBlank() && y + UiTokens.LINE_HEIGHT <= detailInfoRect.bottom())
        {
            UiDraw.label(g, Component.translatable("hats.gui.tooltip.author", info.project().author()),
                    detailInfoRect.left(), y, detailInfoRect.width(), t.textMuted(), mouseX, mouseY);
        }
    }

    private void extractAccessoryHeaderAndPager(GuiGraphicsExtractor g, int mouseX, int mouseY)
    {
        if(detailAccessoriesRect.height() < UiTokens.LINE_HEIGHT + 4 || detailAccessoriesRect.width() <= 0)
        {
            return;
        }
        UiTokens t = UiTheme.tokens();
        HatPart sel = model.selected();
        if(!sel.isAHat())
        {
            return;
        }
        UiDraw.label(g, Component.translatable("hats.gui.details.accessories").copy().withStyle(s -> s.withBold(true)),
                detailAccessoriesRect.left(), detailAccessoriesRect.top(), detailAccessoriesRect.width(), t.textPrimary(), mouseX, mouseY);

        List<HatsMenuModel.AccessoryEntry> entries = HatsMenuModel.flattenedAccessories(sel);
        if(entries.isEmpty())
        {
            int emptyY = detailAccessoriesRect.top() + UiTokens.LINE_HEIGHT + 4;
            if(emptyY + UiTokens.LINE_HEIGHT <= detailAccessoriesRect.bottom())
            {
                UiDraw.label(g, Component.translatable("hats.gui.details.noAccessories"),
                        detailAccessoriesRect.left(), emptyY, detailAccessoriesRect.width(), t.textMuted(), mouseX, mouseY);
            }
            return;
        }

        if(totalAccessoryPages > 1)
        {
            Component pageText = Component.translatable("hats.gui.details.page", accessoryPage + 1, totalAccessoryPages);
            int py = detailAccessoriesRect.bottom() - UiTokens.CONTROL_HEIGHT + (UiTokens.CONTROL_HEIGHT - UiTokens.LINE_HEIGHT) / 2;
            int px = detailAccessoriesRect.left() + 24;
            int pw = Math.max(10, detailAccessoriesRect.width() - 48);
            String s = UiDraw.truncate(UiDraw.font(), pageText.getString(), pw);
            g.text(UiDraw.font(), s, px + (pw - UiDraw.font().width(s)) / 2, py, t.textSecondary(), false);
        }
    }

    private void renderHatCell(GuiGraphicsExtractor g, HatPart hat, int index, int cx, int cy, int cw, int ch,
                               boolean hovered, boolean selected, int mouseX, int mouseY)
    {
        UiTokens t = UiTheme.tokens();
        HatInfo info = HatPartHelper.findInfo(null, hat);
        EnumRarity rarity = HatsMenuModel.rarity(info);
        int rarityColor = t.rarityColor(rarity.ordinal());
        Card.draw(g, cx, cy, cw, ch, hovered, selected, rarityColor);

        // Top row: tier chip (with surface backing for Classic contrast) + favourite / new / count badge
        Component tierComp = cw >= 72 ? HatsMenuModel.tierLabel(rarity) : HatsMenuModel.shortTierLabel(rarity);
        int chipW = UiDraw.font().width(tierComp) + 2 * UiTokens.XS;
        int chipH = UiTokens.LINE_HEIGHT + 4;
        g.fill(cx + 2, cy + 2, cx + 2 + chipW, cy + 2 + chipH, t.surface());
        UiDraw.chip(g, tierComp, cx + 2, cy + 2, rarityColor);
        if(HatPartHelper.hasFavourite(hat) && cw - chipW >= 12)
        {
            UiIcon.STAR.draw(g, cx + cw - 11, cy + 4, 8, 8, Cobble.FMT_GOLD);
        }
        else if(HatPartHelper.hasNew(hat) && cw - chipW >= 10)
        {
            g.text(UiDraw.font(), "!", cx + cw - 8, cy + 4, Cobble.FMT_YELLOW, true);
        }
        else if(hat.count() > 1 && cw - chipW >= 18)
        {
            String cnt = "x" + hat.count();
            int cntW = UiDraw.font().width(cnt);
            if(chipW + 4 + cntW <= cw - 4)
            {
                g.text(UiDraw.font(), cnt, cx + cw - cntW - 3, cy + 4, Cobble.FMT_WHITE, true);
            }
        }

        boolean showName = HatsClient.configClient == null || !HatsClient.configClient.disableHatNameRenderInHatSelector;

        // 3D preview of the hat
        int previewTop = cy + 16;
        int previewBottom = showName ? cy + ch - 12 : cy + ch - 3;
        LivingEntity player = minecraft != null ? minecraft.player : null;
        if(player != null && previewBottom > previewTop && cw > 4)
        {
            HatPart renderHat = HatPartHelper.isUndiscovered(hat) ? hat.withCount(1) : hat;
            renderHat = HatPartHelper.clearNew(renderHat.mapTree(p -> p.withFavourite(false))).withShowing(true);
            float size = Math.max(8F, (previewBottom - previewTop) / Math.max(0.1F, player.getBbHeight() * 1.50F));
            boolean invisibleEntity = HatsClient.configClient != null && HatsClient.configClient.invisibleEntityInHatSelector;
            HatPreview.extract(g, cx + 1, previewTop, cx + cw - 1, previewBottom,
                    size, player, renderHat, -20F, 10F, invisibleEntity);
        }

        // Dim locked unowned hats in survival mode
        if(model.usePlayerInventory() && hat.count() <= 0)
        {
            UiDraw.rect(g, cx + 1, cy + 1, cw - 2, ch - 2, UiTokens.RADIUS_CONTROL, ARGB.color(0x55, t.disabledFill() & 0xFFFFFF));
        }

        // Name label on slot: white (or gray when unowned/unusable) with drop shadow, truncated + cell tooltip
        if(showName)
        {
            Component nameComp = HatsMenuModel.displayName(info, hat);
            int nameY = cy + ch - 11;
            int nameCol = !model.isUsable(hat) ? Cobble.FMT_GRAY : Cobble.FMT_WHITE;
            String shown = UiDraw.truncate(UiDraw.font(), nameComp.getString(), cw - 6);
            g.text(UiDraw.font(), shown, cx + 3, nameY, nameCol, true);
        }

        if(hovered)
        {
            g.setComponentTooltipForNextFrame(UiDraw.font(), buildCellTooltip(info, hat, rarity), mouseX, mouseY);
        }
    }

    private List<Component> buildCellTooltip(@Nullable HatInfo info, HatPart hat, EnumRarity rarity)
    {
        List<Component> lines = new ArrayList<>();
        lines.add(HatsMenuModel.displayName(info, hat));
        lines.add(Component.translatable("hats.gui.tooltip.rarity", HatsMenuModel.tierLabel(rarity)));
        if(model.isOwnedInInventory(hat.name()))
        {
            lines.add(Component.translatable("hats.gui.tooltip.count", hat.count()));
        }
        else if(model.usePlayerInventory())
        {
            lines.add(Component.translatable("hats.gui.tooltip.notUnlocked"));
        }
        return lines;
    }

    private void renderPlayerPreview(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float yaw, float pitch, float zoom)
    {
        LivingEntity player = minecraft != null ? minecraft.player : null;
        if(player == null)
        {
            return;
        }
        HatPart sel = model.selected();
        HatPart shown = sel.isAHat()
                ? HatPartHelper.clearNew(sel.mapTree(p -> p.withFavourite(false))).withShowing(true)
                : HatPart.EMPTY;
        float size = Math.min(x1 - x0, y1 - y0) / Math.max(0.1F, player.getBbHeight() * 1.55F) * zoom;
        HatPreview.extract(g, x0, y0, x1, y1, size, player, shown, yaw, pitch, false);
    }

    // ---- Accessors for gametests ----

    public int hatCellHeight()
    {
        return hatCellH;
    }

    public @Nullable SearchBox searchBox()
    {
        return searchBox;
    }

    public @Nullable VirtualGrid<HatPart> hatGrid()
    {
        return hatGrid;
    }

    public @Nullable Dropdown<HatsMenuModel.SortMode> sortDropdown()
    {
        return sortDropdown;
    }

    public @Nullable Dropdown<HatsMenuModel.PoolOption> poolDropdown()
    {
        return poolDropdown;
    }

    public @Nullable Dropdown<HatsMenuModel.OwnershipFilter> ownershipDropdown()
    {
        return ownershipDropdown;
    }

    public List<Toggle> tierToggles()
    {
        return List.copyOf(tierToggles);
    }

    public List<Progress> tierProgressBars()
    {
        return List.copyOf(tierProgressBars);
    }

    public @Nullable TextButton wearButton()
    {
        return wearButton;
    }

    public @Nullable TextButton takeOffButton()
    {
        return takeOffButton;
    }

    public @Nullable TextButton randomOwnedButton()
    {
        return randomOwnedButton;
    }

    public @Nullable IconButton favouriteButton()
    {
        return favouriteButton;
    }

    public @Nullable ColorPicker colorPicker()
    {
        return colorPicker;
    }

    public @Nullable Slider opacitySlider()
    {
        return opacitySlider;
    }

    public @Nullable Tabs detailTabs()
    {
        return detailTabs;
    }

    public @Nullable Tabs sectionTabs()
    {
        return sectionTabs;
    }

    public @Nullable Toggle autoRotateToggle()
    {
        return autoRotateToggle;
    }

    public @Nullable TextButton optionsButton()
    {
        return optionsButton;
    }

    public List<AbstractWidget> accessoryWidgets()
    {
        return List.copyOf(accessoryWidgets);
    }
}
