package ichunport.hats.client.gui.window;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.client.gui.element.ElementHatPreview;
import ichunport.hats.client.gui.element.ElementHatRender;
import ichunport.hats.client.gui.element.ElementHatsScrollView;
import ichunport.hats.client.gui.sort.SortHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.ichunutil.client.gui.bns.Theme;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@SuppressWarnings("unchecked")
public class WindowSetAccessory extends Window<WorkspaceHats, WindowSetAccessory.ViewSetAccessory>
{
    public static final String ID_LIST = "accessory_list";
    public static final String ID_WEAR = "accessory_wear";
    public static final String ID_DONE = "accessory_done";

    public WindowSetAccessory(@NotNull WorkspaceHats parent, HatPart hatOrigin, HatPart hatLevel)
    {
        this(parent, hatOrigin, hatLevel, null);
    }

    @SuppressWarnings("this-escape")
    public WindowSetAccessory(@NotNull WorkspaceHats parent, HatPart hatOrigin, HatPart hatLevel, @Nullable Consumer<HatPart> onTreeUpdated)
    {
        super(parent);

        disableDockingEntirely();
        disableDrag();
        disableTitle();
        isNotUnique();

        setView(new ViewSetAccessory(this, hatOrigin, hatLevel, onTreeUpdated));
    }

    @Override
    public void resize(Minecraft mc, int parentW, int parentH)
    {
        int targetW = Math.min(Math.max(120, parentW - 6), Math.min(380, Math.max(208, (int)(parentW * 0.64F))));
        int targetH = Math.min(Math.max(80, parentH - 6), Math.min(260, Math.max(114, (int)(parentH * 0.72F))));
        setWidth(targetW);
        setHeight(targetH);
        setPos((parentW - targetW) / 2, (parentH - targetH) / 2);
        super.resize(mc, parentW, parentH);
    }

    public static class ViewSetAccessory extends View<WindowSetAccessory>
    {
        private HatPart workingOrigin;
        private HatPart workingLevel;
        private final @Nullable Consumer<HatPart> onTreeUpdated;

        private final ElementHatPreview<ViewSetAccessory> preview;
        public final ElementHatsScrollView list;
        private final ElementScrollBar sv;
        public final ElementButton wearBtn;
        public final ElementButton doneBtn;
        public final Set<String> conflicts = new HashSet<>();

        @SuppressWarnings("this-escape")
        public ViewSetAccessory(@NotNull WindowSetAccessory parent, HatPart hatOrigin, HatPart hatLevel, @Nullable Consumer<HatPart> onTreeUpdated)
        {
            super(parent, "hats.gui.window.hat.personaliser");
            this.workingOrigin = hatOrigin;
            this.workingLevel = hatLevel;
            this.onTreeUpdated = onTreeUpdated;

            preview = new ElementHatPreview<>(this).setHat(this::buildPreviewTree);
            preview.invisible = HatsClient.configClient.invisibleEntityInHatSelector;

            sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            list = new ElementHatsScrollView(this).setScrollVertical(sv);
            list.setId(ID_LIST);

            wearBtn = new ElementButton(this, "hats.gui.button.wear", (btn, mx, my) -> {
                HatPart toWear = workingOrigin.withShowing(true);
                ClientHatHandler.requestWear(toWear);
                parent.parent.applyCustomisation(toWear, true);
            });
            wearBtn.setId(ID_WEAR);

            doneBtn = new ElementButton(this, "gui.done", (btn, mx, my) -> {
                parent.parent.applyCustomisation(workingOrigin, true);
                parent.parent.closeModalWindow(parent);
            });
            doneBtn.setId(ID_DONE);

            elements.add(preview);
            elements.add(list);
            elements.add(sv);
            elements.add(wearBtn);
            elements.add(doneBtn);

            layoutElements();
            populateAccessories();
        }

        private HatPart buildPreviewTree()
        {
            return HatPartHelper.forceShowingPath(workingOrigin, workingLevel.name()).withShowing(true);
        }

        private void populateAccessories()
        {
            list.elements.clear();
            list.setFocused(null);

            List<HatPart> accessories = new ArrayList<>(workingLevel.children());
            SortHandler.sort(SortHandler.parse(HatsClient.configClient.filterSorterConfig), accessories, true);

            for(HatPart acc : accessories)
            {
                ElementHatRender cell = new ElementHatRender(list, parent.parent, workingOrigin, acc, (btn, mx, my) -> onAccessoryToggled(btn))
                {
                    @Override
                    public void onClickRelease()
                    {
                        toggleState = !toggleState;
                    }

                    @Override
                    public boolean mouseReleased(MouseButtonEvent event)
                    {
                        double mouseX = event.x();
                        double mouseY = event.y();
                        int button = event.button();
                        setDragging(false);
                        boolean flag = getFocused() != null && getFocused().mouseReleased(event);
                        parent.setFocused(null);
                        if(!(disabled || hasConflict) && isMouseOver(mouseX, mouseY))
                        {
                            if(button == InputConstants.MOUSE_BUTTON_RIGHT || isOverHamburger(mouseX, mouseY))
                            {
                                spawnOptionsButtons();
                            }
                            else if(button == InputConstants.MOUSE_BUTTON_LEFT)
                            {
                                trigger(mouseX, mouseY);
                            }
                        }
                        return flag;
                    }

                    @Override
                    public void spawnOptionsButtons()
                    {
                        if(Minecraft.getInstance().hasControlDown() && HatPartHelper.hasUnlockedAccessory(hatLevel))
                        {
                            workspace.openAccessorizer(hatOrigin, hatLevel, ViewSetAccessory.this::onNestedUpdated);
                        }
                        else if(Minecraft.getInstance().hasShiftDown() && workspace.isOwnedInInventory(hatOrigin.name()))
                        {
                            workspace.openColouriser(hatOrigin, hatLevel, ViewSetAccessory.this::onNestedUpdated);
                        }
                        else
                        {
                            workspace.openHatOptions(this, ViewSetAccessory.this::onNestedUpdated);
                        }
                    }
                };
                cell.setAccessoryCell(true);
                cell.setToggled(acc.showing());
                cell.setSize(50, 70);
                list.addElement(cell);
            }

            updateConflicts();
            if(list.hasInit)
            {
                list.alignItems();
                list.updateScrollBarSizes();
            }
        }

        private void onAccessoryToggled(ElementHatRender btn)
        {
            HatPart updatedAcc = btn.hatLevel.withShowing(btn.toggleState).withNew(false);
            workingOrigin = HatPartHelper.setModifier(workingOrigin, updatedAcc);
            HatPart updatedParent = HatPartHelper.findPart(workingOrigin, workingLevel.name());
            if(updatedParent != null)
            {
                workingLevel = updatedParent;
            }
            for(Element<?> element : list.elements)
            {
                if(element instanceof ElementHatRender render)
                {
                    render.hatOrigin = workingOrigin;
                    HatPart found = HatPartHelper.findPart(workingOrigin, render.hatLevel.name());
                    if(found != null)
                    {
                        render.hatLevel = found;
                    }
                }
            }
            updateConflicts();
            propagateChange();
        }

        private void onNestedUpdated(HatPart updatedOrigin)
        {
            workingOrigin = updatedOrigin;
            HatPart foundLevel = HatPartHelper.findPart(workingOrigin, workingLevel.name());
            if(foundLevel != null)
            {
                workingLevel = foundLevel;
            }
            populateAccessories();
            propagateChange();
        }

        private void propagateChange()
        {
            parent.parent.recordChangedHat(workingOrigin);
            parent.parent.selected = HatPartHelper.forceShowingPath(workingOrigin, workingLevel.name()).withShowing(true);
            if(onTreeUpdated != null)
            {
                onTreeUpdated.accept(workingOrigin);
            }
        }

        public void updateConflicts()
        {
            conflicts.clear();
            for(Element<?> element : list.elements)
            {
                if(element instanceof ElementHatRender hat && hat.toggleState)
                {
                    HatInfo accInfo = HatPartHelper.findInfo(workingOrigin, hat.hatLevel);
                    if(accInfo != null)
                    {
                        conflicts.addAll(accInfo.accessoryLayers());
                    }
                }
            }
            for(Element<?> element : list.elements)
            {
                if(element instanceof ElementHatRender hat)
                {
                    if(hat.toggleState)
                    {
                        hat.hasConflict = false;
                        continue;
                    }
                    HatInfo accInfo = HatPartHelper.findInfo(workingOrigin, hat.hatLevel);
                    boolean hasConflict = false;
                    if(accInfo != null)
                    {
                        for(String layer : accInfo.accessoryLayers())
                        {
                            if(conflicts.contains(layer))
                            {
                                hasConflict = true;
                                break;
                            }
                        }
                    }
                    hat.hasConflict = hasConflict;
                }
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

        private void layoutElements()
        {
            int pad = width < 220 ? 3 : 6;
            int btnH = height < 120 ? 15 : 18;
            int btnW = width < 220 ? 46 : 58;
            int previewW = Math.max(42, Math.min(82, (int)(width * 0.25F)));

            doneBtn.setSize(btnW, btnH);
            wearBtn.setSize(btnW, btnH);
            doneBtn.setConstraint(new Constraint(doneBtn).right(this, Constraint.Property.Type.RIGHT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
            wearBtn.setConstraint(new Constraint(wearBtn).right(doneBtn, Constraint.Property.Type.LEFT, 4).bottom(this, Constraint.Property.Type.BOTTOM, pad));

            preview.setSize(previewW, 40);
            preview.setConstraint(new Constraint(preview).left(this, Constraint.Property.Type.LEFT, pad).top(this, Constraint.Property.Type.TOP, pad).bottom(doneBtn, Constraint.Property.Type.TOP, pad));

            sv.setConstraint(new Constraint(sv).top(this, Constraint.Property.Type.TOP, pad).bottom(doneBtn, Constraint.Property.Type.TOP, pad).right(this, Constraint.Property.Type.RIGHT, pad));
            list.setConstraint(new Constraint(list).left(preview, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad).bottom(doneBtn, Constraint.Property.Type.TOP, pad).right(sv, Constraint.Property.Type.LEFT, pad));
        }

        @Override
        public void init()
        {
            this.constraint.apply();
            layoutElements();
            doneBtn.constraint.apply();
            wearBtn.constraint.apply();
            preview.constraint.apply();
            sv.constraint.apply();
            super.init();
        }

        @Override
        public void resize(Minecraft mc, int width, int height)
        {
            this.constraint.apply();
            layoutElements();
            doneBtn.constraint.apply();
            wearBtn.constraint.apply();
            preview.constraint.apply();
            sv.constraint.apply();
            super.resize(mc, width, height);
        }
    }
}
