package ichunport.hats.client.gui.window;

import ichunport.hats.HatsMod;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.client.gui.element.ElementHatRender;
import ichunport.hats.common.hats.HatPart;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggle;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

@SuppressWarnings("unchecked")
public class WindowHatOptions extends Window<WorkspaceHats, WindowHatOptions.ViewHatOptions>
{
    public static final String ID_WEAR = "options_wear";
    public static final String ID_TAKE_OFF = "options_take_off";
    public static final String ID_COLOURISE = "options_colourise";
    public static final String ID_ACCESSORISE = "options_accessorise";
    public static final String ID_FAVOURITE = "options_favourite";
    public static final String ID_OPTIONS = "options_config";

    private final int anchorLeft;
    private final int anchorRight;
    private final int anchorTop;

    @SuppressWarnings("this-escape")
    public WindowHatOptions(@NotNull WorkspaceHats parent, @NotNull ElementHatRender cell, @Nullable Consumer<HatPart> onTreeUpdated)
    {
        super(parent);
        this.anchorLeft = cell.getLeft();
        this.anchorRight = cell.getRight();
        this.anchorTop = cell.getTop();

        disableDockingEntirely();
        disableDrag();
        disableTitle();
        isNotUnique();

        setView(new ViewHatOptions(this, cell, onTreeUpdated));
    }

    @Override
    public void resize(Minecraft mc, int parentW, int parentH)
    {
        boolean compact = parentH < 150 || parentW < 260;
        int w = compact ? Math.min(Math.max(80, parentW - 4), 168) : Math.min(Math.max(80, parentW - 4), 112);
        int h = compact ? Math.min(Math.max(40, parentH - 4), 62) : Math.min(Math.max(40, parentH - 4), 124);

        int x = anchorRight + 2;
        if(x + w > parentW - 2)
        {
            x = anchorLeft - w - 2;
        }
        x = Mth.clamp(x, 2, Math.max(2, parentW - w - 2));
        int y = Mth.clamp(anchorTop, 2, Math.max(2, parentH - h - 2));

        setWidth(w);
        setHeight(h);
        setPos(x, y);
        if(getCurrentView() != null)
        {
            getCurrentView().layoutElements(compact);
        }
        super.resize(mc, parentW, parentH);
    }

    public static class ViewHatOptions extends View<WindowHatOptions>
    {
        public final ElementButton btnWear;
        public final ElementButton btnTakeOff;
        public final ElementButton btnColourise;
        public final ElementButton btnAccessorise;
        public final ElementToggle btnFavourite;
        public final ElementButton btnOptions;

        @SuppressWarnings("this-escape")
        public ViewHatOptions(@NotNull WindowHatOptions parent, @NotNull ElementHatRender cell, @Nullable Consumer<HatPart> onTreeUpdated)
        {
            super(parent, "hats.gui.window.hat.sidebar");
            WorkspaceHats workspace = parent.parent;
            boolean owned = workspace.isOwnedInInventory(cell.hatOrigin.name());
            boolean hasAcc = HatPartHelper.hasUnlockedAccessory(cell.hatLevel) && !cell.hatLevel.children().isEmpty();

            btnWear = new ElementButton(this, "hats.gui.button.wear", (btn, mx, my) -> {
                HatPart toWear = cell.hatOrigin.withShowing(true);
                ClientHatHandler.requestWear(toWear);
                workspace.selected = toWear;
                workspace.closeModalWindow(parent);
            });
            btnWear.setId(ID_WEAR);

            btnTakeOff = new ElementButton(this, "hats.gui.button.takeOff", (btn, mx, my) -> {
                ClientHatHandler.requestTakeOff();
                workspace.selected = HatPart.EMPTY;
                workspace.closeModalWindow(parent);
                workspace.refreshHats();
            });
            btnTakeOff.setId(ID_TAKE_OFF);

            btnColourise = new ElementButton(this, "hats.gui.button.colourise", (btn, mx, my) -> {
                workspace.closeModalWindow(parent);
                workspace.openColouriser(cell.hatOrigin, cell.hatLevel, onTreeUpdated);
            });
            btnColourise.setId(ID_COLOURISE);
            btnColourise.setTooltip(I18n.get(owned ? "hats.gui.button.colourise" : "hats.gui.tooltip.notOwned"));
            btnColourise.disabled = !owned;

            btnAccessorise = new ElementButton(this, "hats.gui.button.personalise", (btn, mx, my) -> {
                workspace.closeModalWindow(parent);
                workspace.openAccessorizer(cell.hatOrigin, cell.hatLevel, onTreeUpdated);
            });
            btnAccessorise.setId(ID_ACCESSORISE);
            btnAccessorise.setTooltip(I18n.get(hasAcc ? "hats.gui.button.personalise" : "hats.gui.tooltip.notUnlocked"));
            btnAccessorise.disabled = !hasAcc;

            btnFavourite = new ElementToggle(this, "hats.gui.button.favouriteHat", (btn, mx, my) -> {
                if(!owned)
                {
                    btn.setToggled(cell.hatLevel.favourite());
                    return;
                }
                HatPart updatedLevel = cell.hatLevel.withFavourite(btn.toggleState);
                HatPart updatedOrigin = HatPartHelper.setModifier(cell.hatOrigin, updatedLevel);
                cell.hatLevel = updatedLevel;
                cell.hatOrigin = updatedOrigin;
                workspace.applyCustomisation(updatedOrigin, true);
                if(onTreeUpdated != null)
                {
                    onTreeUpdated.accept(updatedOrigin);
                }
            });
            btnFavourite.setId(ID_FAVOURITE);
            btnFavourite.setToggled(cell.hatLevel.favourite());
            btnFavourite.setTooltip(I18n.get(owned ? "hats.gui.button.favouriteHat" : "hats.gui.tooltip.notOwned"));
            btnFavourite.disabled = !owned;

            btnOptions = new ElementButton(this, "hats.gui.button.options", (btn, mx, my) -> {
                workspace.closeModalWindow(parent);
                Minecraft.getInstance().gui.setScreen(new WorkspaceConfigs(workspace, HatsMod.MOD_ID));
            });
            btnOptions.setId(ID_OPTIONS);

            elements.add(btnWear);
            elements.add(btnTakeOff);
            elements.add(btnColourise);
            elements.add(btnAccessorise);
            elements.add(btnFavourite);
            elements.add(btnOptions);

            layoutElements(false);
        }

        public void layoutElements(boolean compact)
        {
            int pad = 3;
            int gap = 2;
            if(compact)
            {
                int colW = Math.max(30, (Math.max(70, width) - pad * 2 - gap) / 2);
                int rowH = 16;

                sizeRowBtn(btnWear, colW, rowH);
                sizeRowBtn(btnTakeOff, colW, rowH);
                sizeRowBtn(btnColourise, colW, rowH);
                sizeRowBtn(btnAccessorise, colW, rowH);
                sizeRowBtn(btnFavourite, colW, rowH);
                sizeRowBtn(btnOptions, colW, rowH);

                btnWear.setConstraint(new Constraint(btnWear).left(this, Constraint.Property.Type.LEFT, pad).top(this, Constraint.Property.Type.TOP, pad));
                btnTakeOff.setConstraint(new Constraint(btnTakeOff).right(this, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad));

                btnColourise.setConstraint(new Constraint(btnColourise).left(this, Constraint.Property.Type.LEFT, pad).top(btnWear, Constraint.Property.Type.BOTTOM, gap));
                btnAccessorise.setConstraint(new Constraint(btnAccessorise).right(this, Constraint.Property.Type.RIGHT, pad).top(btnTakeOff, Constraint.Property.Type.BOTTOM, gap));

                btnFavourite.setConstraint(new Constraint(btnFavourite).left(this, Constraint.Property.Type.LEFT, pad).top(btnColourise, Constraint.Property.Type.BOTTOM, gap));
                btnOptions.setConstraint(new Constraint(btnOptions).right(this, Constraint.Property.Type.RIGHT, pad).top(btnAccessorise, Constraint.Property.Type.BOTTOM, gap));
            }
            else
            {
                int btnW = Math.max(40, width - pad * 2);
                int rowH = 17;

                sizeRowBtn(btnWear, btnW, rowH);
                sizeRowBtn(btnTakeOff, btnW, rowH);
                sizeRowBtn(btnColourise, btnW, rowH);
                sizeRowBtn(btnAccessorise, btnW, rowH);
                sizeRowBtn(btnFavourite, btnW, rowH);
                sizeRowBtn(btnOptions, btnW, rowH);

                btnWear.setConstraint(new Constraint(btnWear).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(this, Constraint.Property.Type.TOP, pad));
                btnTakeOff.setConstraint(new Constraint(btnTakeOff).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(btnWear, Constraint.Property.Type.BOTTOM, gap));
                btnColourise.setConstraint(new Constraint(btnColourise).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(btnTakeOff, Constraint.Property.Type.BOTTOM, gap));
                btnAccessorise.setConstraint(new Constraint(btnAccessorise).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(btnColourise, Constraint.Property.Type.BOTTOM, gap));
                btnFavourite.setConstraint(new Constraint(btnFavourite).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(btnAccessorise, Constraint.Property.Type.BOTTOM, gap));
                btnOptions.setConstraint(new Constraint(btnOptions).left(this, Constraint.Property.Type.LEFT, pad).right(this, Constraint.Property.Type.RIGHT, pad).top(btnFavourite, Constraint.Property.Type.BOTTOM, gap));
            }
        }

        private static void sizeRowBtn(ElementButton button, int w, int h)
        {
            button.setSize(w, h);
        }

        private static void sizeRowBtn(ElementToggle button, int w, int h)
        {
            button.setSize(w, h);
        }
    }
}
