/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: full 1.16 hat selection GUI ported onto Phase 5 BNS core
 * (searchable/sortable hat grid, options menu hooks, colouriser/accessorizer integration, responsive scaling).
 */
package ichunport.hats.client.gui;

import ichunport.hats.HatsMod;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.element.ElementHatPreview;
import ichunport.hats.client.gui.element.ElementHatRender;
import ichunport.hats.client.gui.element.ElementHatsScrollView;
import ichunport.hats.client.gui.sort.SortHandler;
import ichunport.hats.client.gui.window.WindowHatOptions;
import ichunport.hats.client.gui.window.WindowHatSorter;
import ichunport.hats.client.gui.window.WindowSetAccessory;
import ichunport.hats.client.gui.window.WindowSetColouriser;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatPools;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.ichunutil.client.gui.bns.Theme;
import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.WindowGreyout;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButtonTextured;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTexture;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;

@SuppressWarnings("unchecked") // inherits getWorkspace, which implements Rectangle's raw generic <W extends Workspace> W getWorkspace() (original BNS design)
public class WorkspaceHats extends Workspace<WorkspaceHats>
{
    public static final String ID_HAT_LIST = "hats_list";
    public static final String ID_SEARCH = "hats_search";
    public static final String ID_RANDOM = "hats_random";
    public static final String ID_SORTER = "hats_sorter";
    public static final String ID_PREVIEW = "hats_preview";
    public static final String ID_WEAR = "hats_wear";
    public static final String ID_TAKE_OFF = "hats_take_off";
    public static final String ID_OPTIONS = "hats_options";

    /** The hat shown in the preview; starts as the worn hat. */
    public HatPart selected;

    /** Local uncommitted/recent customisations (e.g., cleared "new", favourites, colours) reflected before packet sync. */
    public final List<HatPart> changedHats = new ArrayList<>();

    private final WindowGeneric<WorkspaceHats, ViewHatList> listWindow;
    private final WindowGeneric<WorkspaceHats, ViewPreview> previewWindow;

    @SuppressWarnings("this-escape") // BNS builds child windows in the constructor (original design)
    public WorkspaceHats(@Nullable Screen lastScreen)
    {
        super(lastScreen, Component.translatable("hats.gui.title"));
        selected = ClientHatHandler.wornHat();

        previewWindow = WindowGeneric.create(this, ViewPreview::new);
        addWindow(previewWindow);

        listWindow = WindowGeneric.create(this, ViewHatList::new);
        addWindow(listWindow);
    }

    public boolean usePlayerInventory()
    {
        return !ClientHatHandler.allHatsFree();
    }

    public boolean isOwnedInInventory(String hatName)
    {
        return !hatName.isEmpty() && ClientHatHandler.inventory().get(hatName) != null;
    }

    public List<HatPart> getHatPartSource()
    {
        boolean allFree = ClientHatHandler.allHatsFree();
        PlayerHats inventory = ClientHatHandler.inventory();
        List<HatPart> list = new ArrayList<>();
        for(HatInfo info : HatResourceHandler.snapshot().hats().values())
        {
            HatPart owned = inventory.get(info.name());
            HatPart part = HatPartHelper.buildDisplayPart(info, owned, allFree);
            for(HatPart changed : changedHats)
            {
                if(changed.name().equals(part.name()))
                {
                    part = HatPartHelper.copyPersonalisation(part, changed);
                }
            }
            list.add(part);
        }
        return list;
    }

    public void recordChangedHat(HatPart origin)
    {
        if(origin.name().isEmpty())
        {
            return;
        }
        changedHats.removeIf(h -> h.name().equals(origin.name()));
        changedHats.add(origin);
    }

    public void selectHat(HatPart origin, @Nullable HatPart clickedLevel, boolean clearNewFlag)
    {
        HatPart next = origin;
        if(clearNewFlag && clickedLevel != null && clickedLevel.isNew())
        {
            HatPart updatedLevel = clickedLevel.withNew(false);
            next = HatPartHelper.setModifier(origin, updatedLevel);
            recordChangedHat(next);
            if(isOwnedInInventory(next.name()))
            {
                ClientHatHandler.requestCustomise(next);
            }
        }
        this.selected = next;
    }

    public void applyCustomisation(HatPart updatedOrigin, boolean persistToServer)
    {
        if(updatedOrigin.name().isEmpty())
        {
            return;
        }
        recordChangedHat(updatedOrigin);
        if(this.selected.name().equals(updatedOrigin.name()))
        {
            this.selected = updatedOrigin;
        }
        if(persistToServer && isOwnedInInventory(updatedOrigin.name()))
        {
            ClientHatHandler.requestCustomise(updatedOrigin);
        }
        refreshHats();
    }

    public void refreshHats()
    {
        ViewHatList view = listWindow.getCurrentView();
        if(view != null)
        {
            view.updateSearch(view.searchField.getText());
        }
    }

    public void openHatOptions(ElementHatRender cell)
    {
        openHatOptions(cell, null);
    }

    public void openHatOptions(ElementHatRender cell, @Nullable Consumer<HatPart> onTreeUpdated)
    {
        openModalWindow(new WindowHatOptions(this, cell, onTreeUpdated));
    }

    public void openColouriser(ElementHatRender cell)
    {
        openColouriser(cell.hatOrigin, cell.hatLevel, null);
    }

    public void openColouriser(HatPart hatOrigin, HatPart hatLevel, @Nullable Consumer<HatPart> onSaved)
    {
        openModalWindow(new WindowSetColouriser(this, hatOrigin, hatLevel, onSaved));
    }

    public void openAccessorizer(ElementHatRender cell)
    {
        openAccessorizer(cell.hatOrigin, cell.hatLevel, null);
    }

    public void openAccessorizer(HatPart hatOrigin, HatPart hatLevel, @Nullable Consumer<HatPart> onTreeUpdated)
    {
        openModalWindow(new WindowSetAccessory(this, hatOrigin, hatLevel, onTreeUpdated));
    }

    public void openModalWindow(Window<WorkspaceHats, ?> window)
    {
        addGreyout(window);
        addWindow(window);
        if(minecraft != null && width > 0 && height > 0)
        {
            window.resize(minecraft, width, height);
        }
        window.init();
        if(minecraft != null && width > 0 && height > 0)
        {
            window.resize(minecraft, width, height);
        }
        setFocused(window);
    }

    public void closeModalWindow(Window<WorkspaceHats, ?> window)
    {
        removeWindow(window);
        for(int i = windows.size() - 1; i >= 0; i--)
        {
            Window<WorkspaceHats, ?> candidate = windows.get(i);
            if(candidate instanceof WindowGreyout<?> greyout && greyout.attachedWindow == window)
            {
                removeWindow(candidate);
            }
        }
    }

    public void openSorter()
    {
        openModalWindow(new WindowHatSorter(this));
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(event.isEscape())
        {
            for(Window<WorkspaceHats, ?> w : windows)
            {
                if(w != listWindow && w != previewWindow && !(w instanceof WindowGreyout<?>) && (!canDockWindows() || w != getDock()))
                {
                    closeModalWindow(w);
                    return true;
                }
            }
        }
        return super.keyPressed(event);
    }

    /** Lays out both windows proportionally so every control remains on screen from GUI scale 1-4 and small windows. */
    @Override
    public void resize(int width, int height)
    {
        int margin = width < 260 ? 2 : 10;
        int gap = width < 260 ? 2 : 8;
        int availW = Math.max(80, width - margin * 2 - gap);
        int listW = width < 260
                ? Math.max(106, (int)(availW * 0.57F))
                : Math.max(140, Math.min((int)(availW * 0.62F), width - 220));
        int previewW = Math.max(40, availW - listW);
        int winH = Math.max(40, height - margin * 2);

        listWindow.pos(margin, margin);
        listWindow.size(listW, winH);

        previewWindow.pos(margin + listW + gap, margin);
        previewWindow.size(previewW, winH);

        super.resize(width, height);
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** Rarity-coloured name, as 1.16 HatInfo.getDisplayName (contributor hats are aqua). */
    public static String displayName(HatPart part)
    {
        HatInfo info = HatPartHelper.findInfo(null, part);
        String base = displayName(info, part);
        return base + (part.count() > 1 ? " §7x" + part.count() : "");
    }

    public static String displayName(@Nullable HatInfo info, HatPart part)
    {
        if(info == null)
        {
            return part.name();
        }
        String colour = info.contributorUuid() != null
                ? "§b"
                : HatPools.get(HatsMod.configServer).rarity(info).getColour().toString();
        return colour + part.name();
    }

    public static class ViewHatList extends View<WindowGeneric<WorkspaceHats, ViewHatList>>
    {
        private static final Identifier TEX_SEARCH = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/search.png");
        private static final Identifier TEX_RANDOMISE = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/randomise.png");
        private static final Identifier TEX_CATEGORIES = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/categories.png");

        public final ElementHatsScrollView list;
        private final ElementScrollBar sv;
        private final ElementTexture searchIcon;
        public final ElementTextField searchField;
        public final ElementButtonTextured randomBtn;
        public final ElementButtonTextured sorterBtn;

        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewHatList(@NotNull WindowGeneric<WorkspaceHats, ViewHatList> parent)
        {
            super(parent, "hats.gui.window.hats");
            WorkspaceHats workspace = parent.parent;
            int padding = 4;

            searchIcon = new ElementTexture(this, TEX_SEARCH);
            searchIcon.setSize(14, 14);
            searchIcon.setConstraint(new Constraint(searchIcon).left(this, Constraint.Property.Type.LEFT, padding).bottom(this, Constraint.Property.Type.BOTTOM, padding));

            sorterBtn = new ElementButtonTextured(this, TEX_CATEGORIES, (btn, mx, my) -> workspace.openSorter());
            sorterBtn.setId(ID_SORTER);
            sorterBtn.setTooltip(I18n.get("hats.gui.button.sortingOptions"));
            sorterBtn.setSize(14, 14);
            sorterBtn.setConstraint(new Constraint(sorterBtn).right(this, Constraint.Property.Type.RIGHT, padding).bottom(this, Constraint.Property.Type.BOTTOM, padding));

            randomBtn = new ElementButtonTextured(this, TEX_RANDOMISE, (btn, mx, my) -> pickRandomHat(workspace));
            randomBtn.setId(ID_RANDOM);
            randomBtn.setTooltip(I18n.get("hats.gui.button.randomHat"));
            randomBtn.setSize(14, 14);
            randomBtn.setConstraint(new Constraint(randomBtn).right(sorterBtn, Constraint.Property.Type.LEFT, 2).bottom(this, Constraint.Property.Type.BOTTOM, padding));

            searchField = new ElementTextField(this);
            searchField.setId(ID_SEARCH);
            searchField.setTooltip(I18n.get("hats.gui.tooltip.search"));
            searchField.setResponder(this::updateSearch);
            searchField.setSize(50, 14);
            searchField.setConstraint(new Constraint(searchField)
                    .left(searchIcon, Constraint.Property.Type.RIGHT, 2)
                    .right(randomBtn, Constraint.Property.Type.LEFT, 2)
                    .bottom(this, Constraint.Property.Type.BOTTOM, padding));

            sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            sv.setConstraint(new Constraint(sv).top(this, Constraint.Property.Type.TOP, padding).bottom(searchField, Constraint.Property.Type.TOP, padding).right(this, Constraint.Property.Type.RIGHT, padding));

            list = new ElementHatsScrollView(this).setScrollVertical(sv);
            list.setId(ID_HAT_LIST);
            list.setConstraint(new Constraint(list).left(this, Constraint.Property.Type.LEFT, padding).bottom(searchField, Constraint.Property.Type.TOP, padding).top(this, Constraint.Property.Type.TOP, padding).right(sv, Constraint.Property.Type.LEFT, padding));

            // Tab order: grid -> search -> random -> sorter
            elements.add(list);
            elements.add(searchIcon);
            elements.add(searchField);
            elements.add(randomBtn);
            elements.add(sorterBtn);
            elements.add(sv);

            updateSearch("");
        }

        private void applyBottomDependencies()
        {
            searchIcon.constraint.apply();
            sorterBtn.constraint.apply();
            randomBtn.constraint.apply();
            searchField.constraint.apply();
            sv.constraint.apply();
        }

        @Override
        public void init()
        {
            this.constraint.apply();
            applyBottomDependencies();
            super.init();
        }

        @Override
        public void resize(Minecraft mc, int width, int height)
        {
            this.constraint.apply();
            applyBottomDependencies();
            super.resize(mc, width, height);
        }

        private void pickRandomHat(WorkspaceHats workspace)
        {
            List<ElementHatRender> candidates = new ArrayList<>();
            for(Element<?> element : list.elements)
            {
                if(element instanceof ElementHatRender render && !render.disabled && !render.hasConflict)
                {
                    candidates.add(render);
                }
            }
            if(candidates.isEmpty())
            {
                return;
            }
            ElementHatRender chosen = candidates.get(new Random().nextInt(candidates.size()));
            chosen.onClickRelease();
            if(Minecraft.getInstance().hasShiftDown())
            {
                HatPart hueShifted = chosen.hatOrigin.withColour(chosen.hatOrigin.colour(),
                        new HatPart.Hsb(new Random().nextFloat(), chosen.hatOrigin.hsb().s(), chosen.hatOrigin.hsb().b()),
                        chosen.hatOrigin.enchanted());
                chosen.hatOrigin = hueShifted;
                chosen.hatLevel = hueShifted;
            }
            chosen.callback.accept(chosen, 0D, 0D);
            list.scrollToSelectedElement();
            list.alignItems();
            list.updateScrollBarSizes();
        }

        public void updateSearch(String query)
        {
            WorkspaceHats workspace = parent.parent;
            List<HatPart> hatPartSource = workspace.getHatPartSource();
            SortHandler.sort(SortHandler.parse(HatsClient.configClient.filterSorterConfig), hatPartSource, query.isEmpty());
            if(!query.isEmpty())
            {
                String lower = query.toLowerCase(Locale.ROOT);
                hatPartSource = hatPartSource.stream().filter(p -> HatPartHelper.has(p, lower)).toList();
            }

            list.elements.clear();
            list.setFocused(null);

            for(HatPart hatPart : hatPartSource)
            {
                ElementHatRender cell = new ElementHatRender(list, workspace, hatPart, hatPart, (btn, mx, my) -> {
                    if(btn.toggleState)
                    {
                        for(Element<?> element : list.elements)
                        {
                            if(element != btn && element instanceof ElementHatRender other)
                            {
                                other.toggleState = false;
                            }
                        }
                        boolean hadNew = btn.hatLevel.isNew();
                        workspace.selectHat(btn.hatOrigin, btn.hatLevel, hadNew);
                        if(hadNew)
                        {
                            btn.hatOrigin = workspace.selected;
                            btn.hatLevel = workspace.selected;
                        }
                    }
                });
                cell.setToggled(workspace.selected.isAHat() && workspace.selected.name().equals(hatPart.name()));
                cell.setSize(50, 70);
                list.addElement(cell);
            }

            if(list.hasInit)
            {
                list.scrollToSelectedElement();
                list.alignItems();
                list.updateScrollBarSizes();
            }
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
        {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            if(list.elements.isEmpty())
            {
                String emptyMsg = I18n.get("hats.gui.window.hat.noHat");
                String trimmed = reString(emptyMsg, Math.max(20, list.width - 8));
                int tx = list.getLeft() + Math.max(2, (list.width - getFontRenderer().width(trimmed)) / 2);
                int ty = list.getTop() + Math.max(2, (list.height - getFontRenderer().lineHeight) / 2);
                int col = RenderHelper.textColour(renderMinecraftStyle() > 0 ? 0xE0E0E0 : Theme.getAsHex(getTheme().fontDim));
                graphics.text(getFontRenderer(), trimmed, tx, ty, col, renderMinecraftStyle() > 0);
            }
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.size(150, 300);
            window.disableUndocking();
            window.disableDrag();
            window.disableDragResize();
            window.disableBringToFront();
        }
    }

    public static class ViewPreview extends View<WindowGeneric<WorkspaceHats, ViewPreview>>
    {
        private final ElementButton wear;
        private final ElementButton takeOff;
        private final ElementButton options;
        private final ElementHatPreview<?> preview;

        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewPreview(@NotNull WindowGeneric<WorkspaceHats, ViewPreview> parent)
        {
            super(parent, "hats.gui.window.preview");
            WorkspaceHats workspace = parent.parent;

            wear = new ElementButton(this, "hats.gui.button.wear", (btn, mouseX, mouseY) -> {
                if(workspace.selected.isAHat())
                {
                    ClientHatHandler.requestWear(workspace.selected.withShowing(true));
                }
            });
            wear.setId(ID_WEAR);

            takeOff = new ElementButton(this, "hats.gui.button.takeOff", (btn, mouseX, mouseY) -> {
                ClientHatHandler.requestTakeOff();
                workspace.selected = HatPart.EMPTY;
                workspace.refreshHats();
            });
            takeOff.setId(ID_TAKE_OFF);

            options = new ElementButton(this, "hats.gui.button.options", (btn, mouseX, mouseY) ->
                    Minecraft.getInstance().gui.setScreen(new WorkspaceConfigs(workspace, HatsMod.MOD_ID)));
            options.setId(ID_OPTIONS);

            preview = new ElementHatPreview<>(this).setHat(() -> workspace.selected);
            preview.setId(ID_PREVIEW);

            elements.add(preview);
            elements.add(wear);
            elements.add(takeOff);
            elements.add(options);

            layoutButtons();
        }

        private void layoutButtons()
        {
            int pad = width < 130 ? 3 : 5;
            int innerW = Math.max(40, width - pad * 2);

            if(innerW >= 210)
            {
                wear.setSize(70, 20);
                takeOff.setSize(70, 20);
                options.setSize(60, 20);
                wear.setConstraint(new Constraint(wear).left(this, Constraint.Property.Type.LEFT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
                takeOff.setConstraint(new Constraint(takeOff).left(wear, Constraint.Property.Type.RIGHT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
                options.setConstraint(new Constraint(options).right(this, Constraint.Property.Type.RIGHT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
                preview.setConstraint(new Constraint(preview).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad).bottom(wear, Constraint.Property.Type.TOP, pad));
            }
            else if(innerW >= 120)
            {
                int halfW = Math.max(40, (innerW - pad) / 2);
                int btnH = height < 150 ? 15 : 18;
                options.setSize(innerW, btnH);
                wear.setSize(halfW, btnH);
                takeOff.setSize(innerW - halfW - pad, btnH);

                options.setConstraint(new Constraint(options).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
                wear.setConstraint(new Constraint(wear).left(this, Constraint.Property.Type.LEFT, pad).bottom(options, Constraint.Property.Type.TOP, 3));
                takeOff.setConstraint(new Constraint(takeOff).right(this, Constraint.Property.Type.RIGHT, pad).bottom(options, Constraint.Property.Type.TOP, 3));
                preview.setConstraint(new Constraint(preview).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad).bottom(wear, Constraint.Property.Type.TOP, pad));
            }
            else
            {
                int btnH = 14;
                int gap = 2;
                options.setSize(innerW, btnH);
                takeOff.setSize(innerW, btnH);
                wear.setSize(innerW, btnH);

                options.setConstraint(new Constraint(options).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
                takeOff.setConstraint(new Constraint(takeOff).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).bottom(options, Constraint.Property.Type.TOP, gap));
                wear.setConstraint(new Constraint(wear).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).bottom(takeOff, Constraint.Property.Type.TOP, gap));
                preview.setConstraint(new Constraint(preview).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad).bottom(wear, Constraint.Property.Type.TOP, pad));
            }
        }

        @Override
        public void init()
        {
            this.constraint.apply();
            layoutButtons();
            options.constraint.apply();
            wear.constraint.apply();
            takeOff.constraint.apply();
            super.init();
        }

        @Override
        public void resize(Minecraft mc, int width, int height)
        {
            this.constraint.apply();
            layoutButtons();
            options.constraint.apply();
            wear.constraint.apply();
            takeOff.constraint.apply();
            super.resize(mc, width, height);
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.pos(170, 10);
            window.size(220, 220);
            window.disableDrag();
            window.disableDragResize();
            window.disableDockingEntirely();
            window.disableBringToFront();
        }
    }
}
