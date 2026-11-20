/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: Opus's GUI architecture for Phase 5. This first version has the data flow
 * (selectable hats -> preview -> wear request) and the options entry point; the full 1.16 layout (hat grid,
 * search, sorters, colouriser, accessory window) is built on top of it.
 */
package ichunport.hats.client.gui;

import ichunport.hats.HatsMod;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.element.ElementHatPreview;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatPools;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("unchecked") // inherits getWorkspace, which implements Rectangle's raw generic <W extends Workspace> W getWorkspace() (original BNS design)
public class WorkspaceHats extends Workspace<WorkspaceHats>
{
    public static final String ID_HAT_LIST = "hats_list";
    public static final String ID_PREVIEW = "hats_preview";
    public static final String ID_WEAR = "hats_wear";
    public static final String ID_TAKE_OFF = "hats_take_off";
    public static final String ID_OPTIONS = "hats_options";

    /** The hat shown in the preview; starts as the worn hat. */
    public HatPart selected;

    private final WindowGeneric<WorkspaceHats, ViewHatList> listWindow;
    private final WindowGeneric<WorkspaceHats, ViewPreview> previewWindow;

    @SuppressWarnings("this-escape") // BNS builds child windows in the constructor (original design)
    public WorkspaceHats(@Nullable Screen lastScreen)
    {
        super(lastScreen, Component.translatable("hats.gui.title"));
        selected = ClientHatHandler.wornHat();

        listWindow = WindowGeneric.create(this, ViewHatList::new);
        addToDock(listWindow, Constraint.Property.Type.LEFT);

        previewWindow = WindowGeneric.create(this, ViewPreview::new);
        addWindow(previewWindow);
    }

    /** The preview fills the space right of the docked list, so its buttons stay on screen at every size and GUI scale. */
    @Override
    public void resize(int width, int height)
    {
        super.resize(width, height);
        int left = listWindow.getRight() + 10;
        previewWindow.pos(left, 10);
        previewWindow.size(Math.max(160, width - left - 10), Math.max(120, height - 20));
        previewWindow.resize(minecraft, width, height);
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** Rarity-coloured name, as 1.16 HatInfo.getDisplayName (contributor hats are aqua). */
    public static String displayName(HatPart part)
    {
        HatInfo info = HatResourceHandler.snapshot().get(part.name());
        if(info == null)
        {
            return part.name();
        }
        String colour = info.contributorUuid() != null ? "§b" : HatPools.get(HatsMod.configServer).rarity(info).getColour().toString();
        return colour + part.name() + (part.count() > 1 ? " §7x" + part.count() : "");
    }

    public static class ViewHatList extends View<WindowGeneric<WorkspaceHats, ViewHatList>>
    {
        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewHatList(@NotNull WindowGeneric<WorkspaceHats, ViewHatList> parent)
        {
            super(parent, "hats.gui.window.hats");

            ElementScrollBar sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            sv.setConstraint(new Constraint(sv).top(this, Constraint.Property.Type.TOP, 0).bottom(this, Constraint.Property.Type.BOTTOM, 0).right(this, Constraint.Property.Type.RIGHT, 0));
            elements.add(sv);

            ElementList<ViewHatList, HatPart> list = new ElementList<>(this);
            list.setId(ID_HAT_LIST);
            list.setScrollVertical(sv).setConstraint(new Constraint(list).left(this, Constraint.Property.Type.LEFT, 0).bottom(this, Constraint.Property.Type.BOTTOM, 0).top(this, Constraint.Property.Type.TOP, 0).right(sv, Constraint.Property.Type.LEFT, 0));
            for(HatPart part : ClientHatHandler.selectableHats())
            {
                list.addItem(part).addTextWrapper(displayName(part)).setSelectionHandler(item -> {
                    if(item.selected)
                    {
                        parent.parent.selected = item.getObject();
                    }
                });
            }
            elements.add(list);
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.size(150, 300);
            window.disableUndocking();
            window.disableDrag();
            window.disableBringToFront();
        }
    }

    public static class ViewPreview extends View<WindowGeneric<WorkspaceHats, ViewPreview>>
    {
        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewPreview(@NotNull WindowGeneric<WorkspaceHats, ViewPreview> parent)
        {
            super(parent, "hats.gui.window.preview");
            WorkspaceHats workspace = parent.parent;

            ElementButton wear = new ElementButton(this, "hats.gui.button.wear", (btn, mouseX, mouseY) -> {
                if(workspace.selected.isAHat())
                {
                    ClientHatHandler.requestWear(workspace.selected.mapTree(p -> p.withShowing(true)));
                }
            });
            wear.setId(ID_WEAR);
            wear.setSize(70, 20);
            wear.setConstraint(new Constraint(wear).left(this, Constraint.Property.Type.LEFT, 5).bottom(this, Constraint.Property.Type.BOTTOM, 5));
            elements.add(wear);

            ElementButton takeOff = new ElementButton(this, "hats.gui.button.takeOff", (btn, mouseX, mouseY) -> {
                ClientHatHandler.requestTakeOff();
                workspace.selected = HatPart.EMPTY;
            });
            takeOff.setId(ID_TAKE_OFF);
            takeOff.setSize(70, 20);
            takeOff.setConstraint(new Constraint(takeOff).left(wear, Constraint.Property.Type.RIGHT, 5).bottom(this, Constraint.Property.Type.BOTTOM, 5));
            elements.add(takeOff);

            ElementButton options = new ElementButton(this, "hats.gui.button.options", (btn, mouseX, mouseY) ->
                    Minecraft.getInstance().gui.setScreen(new WorkspaceConfigs(workspace, HatsMod.MOD_ID)));
            options.setId(ID_OPTIONS);
            options.setSize(60, 20);
            options.setConstraint(new Constraint(options).right(this, Constraint.Property.Type.RIGHT, 5).bottom(this, Constraint.Property.Type.BOTTOM, 5));
            elements.add(options);

            ElementHatPreview<?> preview = new ElementHatPreview<>(this).setHat(() -> workspace.selected);
            preview.setId(ID_PREVIEW);
            preview.setConstraint(new Constraint(preview).left(this, Constraint.Property.Type.LEFT, 5).right(this, Constraint.Property.Type.RIGHT, 5).top(this, Constraint.Property.Type.TOP, 5).bottom(wear, Constraint.Property.Type.TOP, 5));
            elements.add(preview);
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.pos(170, 10);
            window.size(220, 220); //replaced by WorkspaceHats.resize
        }
    }
}
