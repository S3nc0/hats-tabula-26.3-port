package ichunport.hats.client.gui.window;

import ichunport.hats.HatsMod;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.client.gui.element.ElementColourSlider;
import ichunport.hats.client.gui.element.ElementHatPreview;
import ichunport.hats.common.hats.HatPart;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButtonTextured;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

@SuppressWarnings("unchecked")
public class WindowSetColouriser extends Window<WorkspaceHats, WindowSetColouriser.ViewSetColouriser>
{
    public static final String ID_SLIDER_R = "colouriserR";
    public static final String ID_SLIDER_G = "colouriserG";
    public static final String ID_SLIDER_B = "colouriserB";
    public static final String ID_SLIDER_A = "colouriserA";
    public static final String ID_SLIDER_H = "hsbiserH";
    public static final String ID_SLIDER_S = "hsbiserS";
    public static final String ID_SLIDER_V = "hsbiserB";
    public static final String ID_TOGGLE_GLINT = "toggleEnchant";
    public static final String ID_TOGGLE_MODE = "colouriser_mode";
    public static final String ID_RESET = "colouriser_reset";
    public static final String ID_SAVE = "colouriser_save";
    public static final String ID_CANCEL = "colouriser_cancel";

    private final HatPart originalSelected;
    private final @Nullable Consumer<HatPart> onSaved;
    private boolean saved;

    public WindowSetColouriser(@NotNull WorkspaceHats parent, HatPart hatOrigin, HatPart hatLevel)
    {
        this(parent, hatOrigin, hatLevel, null);
    }

    @SuppressWarnings("this-escape")
    public WindowSetColouriser(@NotNull WorkspaceHats parent, HatPart hatOrigin, HatPart hatLevel, @Nullable Consumer<HatPart> onSaved)
    {
        super(parent);
        this.originalSelected = parent.selected;
        this.onSaved = onSaved;

        disableDockingEntirely();
        disableDrag();
        disableTitle();

        setView(new ViewSetColouriser(this, hatOrigin, hatLevel));
    }

    @Override
    public void onClose()
    {
        if(!saved)
        {
            parent.selected = originalSelected;
        }
        super.onClose();
    }

    @Override
    public void resize(Minecraft mc, int parentW, int parentH)
    {
        int targetW = Math.min(Math.max(120, parentW - 6), Math.min(340, Math.max(208, (int)(parentW * 0.56F))));
        int targetH = Math.min(Math.max(80, parentH - 6), Math.min(180, Math.max(114, (int)(parentH * 0.54F))));
        setWidth(targetW);
        setHeight(targetH);
        setPos((parentW - targetW) / 2, (parentH - targetH) / 2);
        super.resize(mc, parentW, parentH);
    }

    public static class ViewSetColouriser extends View<WindowSetColouriser>
    {
        private static final Identifier TEX_COLOURISE = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/colourise.png");
        private static final Identifier TEX_RESET = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/reset.png");

        private final HatPart hatOrigin;
        private HatPart workingLevel;
        private final boolean owned;
        private boolean updatingSliders;
        public boolean showRGB = false;

        private final ElementHatPreview<ViewSetColouriser> preview;
        public final ElementColourSlider svR;
        public final ElementColourSlider svG;
        public final ElementColourSlider svB;
        public final ElementColourSlider svA;
        public final ElementColourSlider svH;
        public final ElementColourSlider svS;
        public final ElementColourSlider svV;
        private final ElementTextWrapper textR;
        private final ElementTextWrapper textG;
        private final ElementTextWrapper textB;
        private final ElementTextWrapper textA;
        private final ElementTextWrapper textH;
        private final ElementTextWrapper textS;
        private final ElementTextWrapper textV;
        public final ElementToggle togEnchanted;
        public final ElementButtonTextured toggleModeBtn;
        public final ElementButtonTextured resetBtn;
        public final ElementButton saveBtn;
        public final ElementButton cancelBtn;

        @SuppressWarnings("this-escape")
        public ViewSetColouriser(@NotNull WindowSetColouriser parent, HatPart hatOrigin, HatPart hatLevel)
        {
            super(parent, "hats.gui.window.hat.colorizer");
            this.hatOrigin = hatOrigin;
            this.workingLevel = hatLevel;
            this.owned = parent.parent.isOwnedInInventory(hatOrigin.name());

            preview = new ElementHatPreview<>(this).setHat(this::buildPreviewTree);
            preview.invisible = HatsClient.configClient.invisibleEntityInHatSelector;

            svR = makeSlider(ID_SLIDER_R, val -> {
                HatPart.Colour c = workingLevel.colour();
                updateColour(new HatPart.Colour(1F - val, c.g(), c.b(), c.a()), workingLevel.hsb(), workingLevel.enchanted());
            });
            svR.setScrollProg(1F - workingLevel.colour().r());
            textR = makeLabel("R");

            svG = makeSlider(ID_SLIDER_G, val -> {
                HatPart.Colour c = workingLevel.colour();
                updateColour(new HatPart.Colour(c.r(), 1F - val, c.b(), c.a()), workingLevel.hsb(), workingLevel.enchanted());
            });
            svG.setScrollProg(1F - workingLevel.colour().g());
            textG = makeLabel("G");

            svB = makeSlider(ID_SLIDER_B, val -> {
                HatPart.Colour c = workingLevel.colour();
                updateColour(new HatPart.Colour(c.r(), c.g(), 1F - val, c.a()), workingLevel.hsb(), workingLevel.enchanted());
            });
            svB.setScrollProg(1F - workingLevel.colour().b());
            textB = makeLabel("B");

            svA = makeSlider(ID_SLIDER_A, val -> {
                HatPart.Colour c = workingLevel.colour();
                updateColour(new HatPart.Colour(c.r(), c.g(), c.b(), 1F - val), workingLevel.hsb(), workingLevel.enchanted());
            });
            svA.setScrollProg(1F - workingLevel.colour().a());
            textA = makeLabel("A");

            svH = makeSlider(ID_SLIDER_H, val -> {
                HatPart.Hsb h = workingLevel.hsb();
                updateColour(workingLevel.colour(), new HatPart.Hsb(1F - val, h.s(), h.b()), workingLevel.enchanted());
            });
            svH.setScrollProg(1F - workingLevel.hsb().h());
            textH = makeLabel("H");

            svS = makeSlider(ID_SLIDER_S, val -> {
                HatPart.Hsb h = workingLevel.hsb();
                updateColour(workingLevel.colour(), new HatPart.Hsb(h.h(), 1F - val, h.b()), workingLevel.enchanted());
            });
            svS.setScrollProg(1F - workingLevel.hsb().s());
            textS = makeLabel("S");

            svV = makeSlider(ID_SLIDER_V, val -> {
                HatPart.Hsb h = workingLevel.hsb();
                updateColour(workingLevel.colour(), new HatPart.Hsb(h.h(), h.s(), 1F - val), workingLevel.enchanted());
            });
            svV.setScrollProg(1F - workingLevel.hsb().b());
            textV = makeLabel("B"); // Matches 1.16 (H/S/B)

            togEnchanted = new ElementToggle(this, "hats.gui.button.glint", (btn, mx, my) -> {
                if(!updatingSliders && owned)
                {
                    updateColour(workingLevel.colour(), workingLevel.hsb(), btn.toggleState);
                }
            });
            togEnchanted.setId(ID_TOGGLE_GLINT);
            togEnchanted.setToggled(workingLevel.enchanted());
            togEnchanted.disabled = !owned;

            toggleModeBtn = new ElementButtonTextured(this, TEX_COLOURISE, (btn, mx, my) -> {
                showRGB = !showRGB;
                btn.setTooltip(I18n.get(showRGB ? "hats.gui.button.hsb" : "hats.gui.button.rgb"));
                rebuildElements();
            });
            toggleModeBtn.setId(ID_TOGGLE_MODE);
            toggleModeBtn.setTooltip(I18n.get("hats.gui.button.rgb"));

            resetBtn = new ElementButtonTextured(this, TEX_RESET, (btn, mx, my) -> resetValues());
            resetBtn.setId(ID_RESET);
            resetBtn.setTooltip(I18n.get("hats.gui.button.reset"));
            resetBtn.disabled = !owned;

            saveBtn = new ElementButton(this, "hats.gui.button.save", (btn, mx, my) -> saveAndClose());
            saveBtn.setId(ID_SAVE);
            if(!owned)
            {
                saveBtn.disabled = true;
                saveBtn.setTooltip(I18n.get("hats.gui.tooltip.notOwned"));
            }

            cancelBtn = new ElementButton(this, "gui.cancel", (btn, mx, my) -> parent.parent.closeModalWindow(parent));
            cancelBtn.setId(ID_CANCEL);

            rebuildElements();
        }

        private ElementColourSlider makeSlider(String id, java.util.function.Consumer<Float> onValue)
        {
            ElementColourSlider slider = new ElementColourSlider(this, 0.1F);
            slider.setId(id);
            slider.disabled = !owned;
            slider.setCallback(bar -> {
                if(!updatingSliders && owned)
                {
                    onValue.accept(bar.scrollProg);
                }
            });
            return slider;
        }

        private ElementTextWrapper makeLabel(String text)
        {
            ElementTextWrapper label = new ElementTextWrapper(this).setNoWrap();
            label.setText(text);
            return label;
        }

        private void updateColour(HatPart.Colour colour, HatPart.Hsb hsb, boolean enchanted)
        {
            workingLevel = workingLevel.withColour(colour, hsb, enchanted);
            HatPart updatedOrigin = HatPartHelper.setModifier(hatOrigin, workingLevel);
            parent.parent.selected = HatPartHelper.forceShowingPath(updatedOrigin, workingLevel.name()).withShowing(true);
        }

        private HatPart buildPreviewTree()
        {
            HatPart updatedOrigin = HatPartHelper.setModifier(hatOrigin, workingLevel);
            return HatPartHelper.forceShowingPath(updatedOrigin, workingLevel.name()).withShowing(true);
        }

        private void resetValues()
        {
            if(!owned)
            {
                return;
            }
            boolean shift = Minecraft.getInstance().hasShiftDown();
            updatingSliders = true;
            try
            {
                HatPart.Colour nextColour = (!shift || showRGB) ? HatPart.Colour.NONE : workingLevel.colour();
                HatPart.Hsb nextHsb = (!shift || !showRGB) ? HatPart.Hsb.NONE : workingLevel.hsb();
                boolean nextEnchanted = (!shift || !showRGB) ? false : workingLevel.enchanted();

                if(!shift || showRGB)
                {
                    svR.scrollProg = 1F;
                    svG.scrollProg = 1F;
                    svB.scrollProg = 1F;
                    svA.scrollProg = 1F;
                }
                if(!shift || !showRGB)
                {
                    svH.scrollProg = 1F;
                    svS.scrollProg = 1F;
                    svV.scrollProg = 1F;
                    togEnchanted.setToggled(false);
                }
                updateColour(nextColour, nextHsb, nextEnchanted);
            }
            finally
            {
                updatingSliders = false;
            }
        }

        private void saveAndClose()
        {
            if(!owned)
            {
                return;
            }
            HatPart updatedOrigin = HatPartHelper.setModifier(hatOrigin, workingLevel);
            parent.saved = true;
            WorkspaceHats workspace = parent.parent;
            workspace.applyCustomisation(updatedOrigin, true);
            if(parent.onSaved != null)
            {
                parent.onSaved.accept(updatedOrigin);
            }
            if(ClientHatHandler.wornHat().isAHat() && ClientHatHandler.wornHat().name().equals(updatedOrigin.name()))
            {
                ClientHatHandler.requestWear(updatedOrigin.withShowing(true));
            }
            workspace.closeModalWindow(parent);
        }

        public void rebuildElements()
        {
            elements.clear();
            elements.add(preview);
            if(showRGB)
            {
                elements.add(textR);
                elements.add(svR);
                elements.add(textG);
                elements.add(svG);
                elements.add(textB);
                elements.add(svB);
                elements.add(textA);
                elements.add(svA);
            }
            else
            {
                elements.add(textH);
                elements.add(svH);
                elements.add(textS);
                elements.add(svS);
                elements.add(textV);
                elements.add(svV);
                elements.add(togEnchanted);
            }
            elements.add(toggleModeBtn);
            elements.add(resetBtn);
            elements.add(saveBtn);
            elements.add(cancelBtn);

            layoutElements();
            if(getWorkspace() != null && getWorkspace().getMinecraft() != null && width > 0 && height > 0)
            {
                resize(getWorkspace().getMinecraft(), parent.width, parent.height);
            }
        }

        private void layoutElements()
        {
            int pad = width < 220 ? 3 : 6;
            int btnH = height < 120 ? 15 : 18;
            int btnW = width < 220 ? 44 : 56;
            int sliderH = height < 120 ? 12 : 14;
            int rowGap = height < 120 ? 2 : 4;
            int previewW = Math.max(42, Math.min(82, (int)(width * 0.28F)));

            toggleModeBtn.setSize(btnH, btnH);
            resetBtn.setSize(btnH, btnH);
            saveBtn.setSize(btnW, btnH);
            cancelBtn.setSize(btnW, btnH);

            toggleModeBtn.setConstraint(new Constraint(toggleModeBtn).left(this, Constraint.Property.Type.LEFT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
            resetBtn.setConstraint(new Constraint(resetBtn).left(toggleModeBtn, Constraint.Property.Type.RIGHT, 3).bottom(this, Constraint.Property.Type.BOTTOM, pad));
            cancelBtn.setConstraint(new Constraint(cancelBtn).right(this, Constraint.Property.Type.RIGHT, pad).bottom(this, Constraint.Property.Type.BOTTOM, pad));
            saveBtn.setConstraint(new Constraint(saveBtn).right(cancelBtn, Constraint.Property.Type.LEFT, 3).bottom(this, Constraint.Property.Type.BOTTOM, pad));

            preview.setSize(previewW, 40);
            preview.setConstraint(new Constraint(preview).left(this, Constraint.Property.Type.LEFT, pad).top(this, Constraint.Property.Type.TOP, pad).bottom(cancelBtn, Constraint.Property.Type.TOP, pad));

            if(showRGB)
            {
                layoutSliderRow(textR, svR, null, pad, sliderH, rowGap);
                layoutSliderRow(textG, svG, svR, pad, sliderH, rowGap);
                layoutSliderRow(textB, svB, svG, pad, sliderH, rowGap);
                layoutSliderRow(textA, svA, svB, pad, sliderH, rowGap);
            }
            else
            {
                layoutSliderRow(textH, svH, null, pad, sliderH, rowGap);
                layoutSliderRow(textS, svS, svH, pad, sliderH, rowGap);
                layoutSliderRow(textV, svV, svS, pad, sliderH, rowGap);
                togEnchanted.setSize(40, sliderH);
                togEnchanted.setConstraint(new Constraint(togEnchanted)
                        .top(svV, Constraint.Property.Type.BOTTOM, rowGap)
                        .left(preview, Constraint.Property.Type.RIGHT, pad)
                        .right(this, Constraint.Property.Type.RIGHT, pad));
            }
        }

        private void layoutSliderRow(ElementTextWrapper label, ElementColourSlider slider, ElementColourSlider above, int pad, int sliderH, int rowGap)
        {
            label.setSize(10, sliderH);
            if(above == null)
            {
                label.setConstraint(new Constraint(label).left(preview, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad));
            }
            else
            {
                label.setConstraint(new Constraint(label).left(preview, Constraint.Property.Type.RIGHT, pad).top(above, Constraint.Property.Type.BOTTOM, rowGap));
            }

            slider.setSize(40, sliderH);
            slider.setConstraint(new Constraint(slider)
                    .left(label, Constraint.Property.Type.RIGHT, 2)
                    .right(this, Constraint.Property.Type.RIGHT, pad)
                    .top(label, Constraint.Property.Type.TOP, 0));
        }

        @Override
        public void init()
        {
            this.constraint.apply();
            layoutElements();
            cancelBtn.constraint.apply();
            saveBtn.constraint.apply();
            toggleModeBtn.constraint.apply();
            resetBtn.constraint.apply();
            preview.constraint.apply();
            super.init();
        }

        @Override
        public void resize(Minecraft mc, int width, int height)
        {
            this.constraint.apply();
            layoutElements();
            cancelBtn.constraint.apply();
            saveBtn.constraint.apply();
            toggleModeBtn.constraint.apply();
            resetBtn.constraint.apply();
            preview.constraint.apply();
            super.resize(mc, width, height);
        }
    }
}
