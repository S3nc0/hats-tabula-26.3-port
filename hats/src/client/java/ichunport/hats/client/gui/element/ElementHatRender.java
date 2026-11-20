package ichunport.hats.client.gui.element;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.hats.HatsMod;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.client.gui.HatPreview;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.common.hats.EnumRarity;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatPools;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Theme;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementClickable;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.apache.commons.lang3.function.TriConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;

import java.text.DecimalFormat;

public class ElementHatRender extends ElementClickable<ElementHatRender>
{
    public static final String HAMBURGER = "\u2261";
    public static final DecimalFormat FORMATTER = new DecimalFormat("#,###,###");
    public static final Identifier TEX_FAVOURITE = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/favourite.png");

    public final WorkspaceHats workspace;
    public HatPart hatOrigin;
    public HatPart hatLevel;
    public boolean toggleState;
    public boolean hasConflict;
    public boolean isViewAllHats;
    public boolean isAccessoryCell;

    public ElementHatRender(@NotNull Fragment<?> parent, WorkspaceHats workspace, HatPart hatOrigin, HatPart hatLevel,
                            TriConsumer<ElementHatRender, Double, Double> callback, boolean isViewAllHats)
    {
        super(parent, callback);
        this.workspace = workspace;
        this.hatOrigin = hatOrigin;
        this.hatLevel = hatLevel;
        this.isViewAllHats = isViewAllHats;

        if(workspace.usePlayerInventory() && this.hatLevel.count() <= 0 && !isViewAllHats)
        {
            this.disabled = true;
        }
    }

    public ElementHatRender(@NotNull Fragment<?> parent, WorkspaceHats workspace, HatPart hatOrigin, HatPart hatLevel,
                            TriConsumer<ElementHatRender, Double, Double> callback)
    {
        this(parent, workspace, hatOrigin, hatLevel, callback, false);
    }

    public ElementHatRender setToggled(boolean flag)
    {
        this.toggleState = flag;
        return this;
    }

    public ElementHatRender setAccessoryCell(boolean flag)
    {
        this.isAccessoryCell = flag;
        return this;
    }

    @Override
    public void onClickRelease()
    {
        if(!toggleState)
        {
            toggleState = true;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        this.setDragging(false);
        boolean flag = getFocused() != null && getFocused().mouseReleased(event);
        parent.setFocused(null);
        if(!(disabled || hasConflict) && isMouseOver(mouseX, mouseY))
        {
            if(button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT)
            {
                trigger(mouseX, mouseY);
                if(button == InputConstants.MOUSE_BUTTON_RIGHT || isOverHamburger(mouseX, mouseY))
                {
                    spawnOptionsButtons();
                }
            }
        }
        return flag;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(!(disabled || hasConflict) && event.isSelection())
        {
            if(event.hasControlDown())
            {
                trigger(getCenterX(), getCenterY());
                spawnOptionsButtons();
            }
            else
            {
                trigger(getCenterX(), getCenterY());
            }
            return true;
        }
        return false;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event)
    {
        return !(disabled || hasConflict) && !isFocused() ? ComponentPath.leaf(this) : null;
    }

    public boolean isOverHamburger(double mouseX, double mouseY)
    {
        return !isViewAllHats && parent instanceof ElementHatsScrollView
                && isMouseBetween(mouseX, getLeft(), getLeft() + 3 + getFontRenderer().width(HAMBURGER) + 2)
                && isMouseBetween(mouseY, getTop(), getTop() + getFontRenderer().lineHeight + 2)
                && !(disabled || hasConflict);
    }

    public void spawnOptionsButtons()
    {
        if(isViewAllHats)
        {
            return;
        }
        if(Minecraft.getInstance().hasControlDown() && HatPartHelper.hasUnlockedAccessory(hatLevel))
        {
            workspace.openAccessorizer(this);
        }
        else if(Minecraft.getInstance().hasShiftDown() && workspace.isOwnedInInventory(hatOrigin.name()))
        {
            workspace.openColouriser(this);
        }
        else
        {
            workspace.openHatOptions(this);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        boolean focused = parent.getFocused() == this;
        hover = !(disabled || hasConflict) && (isMouseOver(mouseX, mouseY) || focused);

        if(renderMinecraftStyle() > 0)
        {
            ButtonState state = (disabled || hasConflict) || (parent.isDragging() && focused) || toggleState
                    ? ButtonState.CLICK
                    : hover ? ButtonState.HOVER : ButtonState.IDLE;
            renderMinecraftStyleButton(graphics, getLeft(), getTop(), width, height, state);
        }
        else
        {
            int[] borderColour = focused ? getTheme().windowBorderActive : getTheme().elementButtonBorder;
            fill(graphics, borderColour, 0);
            int[] colour;
            if(disabled || hasConflict)
            {
                colour = getTheme().elementButtonBackgroundInactive;
            }
            else if(parent.isDragging() && focused)
            {
                colour = getTheme().elementButtonClick;
            }
            else if(toggleState && hover)
            {
                colour = getTheme().elementButtonToggleHover;
            }
            else if(hover)
            {
                colour = getTheme().elementButtonBackgroundHover;
            }
            else if(toggleState)
            {
                colour = getTheme().elementButtonToggle;
            }
            else
            {
                colour = getTheme().elementButtonBackgroundInactive;
            }
            fill(graphics, colour, 1);
        }

        int top = Math.max(getTop() + 1, parent.getTop());
        int bottom = Math.min(getBottom() - 1, parent.getBottom());

        HatPart partForRender = buildRenderTree();
        LivingEntity livingEnt = Minecraft.getInstance().player;
        if(livingEnt != null && bottom - top > 0 && width > 2)
        {
            int left = Math.max(getLeft() + 1, parent.getLeft());
            int right = Math.min(getRight() - 1, parent.getRight());
            if(right - left > 0)
            {
                graphics.enableScissor(left, top, right, bottom);
                try
                {
                    float size = (height - 4) / Math.max(0.1F, livingEnt.getBbHeight() * 1.15F) * 0.92F;
                    HatPreview.extract(graphics, getLeft() + 1, getTop() + 2, getRight() - 1, getBottom() - 1,
                            size, livingEnt, partForRender, -20F, 10F, HatsClient.configClient.invisibleEntityInHatSelector);
                }
                finally
                {
                    graphics.disableScissor();
                }
            }
        }

        if(hasConflict)
        {
            RenderHelper.drawColour(graphics, 255, 0, 0, 45, getLeft() + 1, getTop() + 1, width - 2, height - 2, 0);
        }
        if((!isViewAllHats && workspace.usePlayerInventory() && hatLevel.count() <= 0)
                || (isViewAllHats && HatPartHelper.isUndiscovered(hatLevel)))
        {
            RenderHelper.drawColour(graphics, 0, 0, 0, 120, getLeft() + 1, getTop() + 1, width - 2, height - 2, 0);
        }

        if(!HatsClient.configClient.disableHatNameRenderInHatSelector && width > 12)
        {
            RenderHelper.drawColour(graphics, 0, 0, 0, 150, getRight() - 10, getTop() + 1, 9, height - 2, 0);
        }

        HatInfo info = HatPartHelper.findInfo(hatOrigin, hatLevel);
        String hatName = WorkspaceHats.displayName(info, hatLevel);

        int topDist = height - 6;
        if(parent instanceof ElementHatsScrollView && !isViewAllHats)
        {
            int renderIconX = getRight() - 9;
            if(HatPartHelper.hasFavourite(hatLevel))
            {
                topDist = height - 14;
                int starColour = hatLevel.favourite() ? 0xFFFFFFFF : 0xFF00FFFF;
                graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_FAVOURITE, renderIconX, getTop() + 2, 0F, 0F, 7, 7, 7, 7, starColour);
                renderIconX -= 10;
            }
            if(HatPartHelper.hasNew(hatLevel))
            {
                topDist = height - 14;
                int newCol = renderMinecraftStyle() > 0 ? 0xFFFFFFA0 : RenderHelper.textColour(Theme.getAsHex(getTheme().font));
                graphics.text(getFontRenderer(), "!", renderIconX + 3, getTop() + 2, newCol, renderMinecraftStyle() > 0);
            }
        }

        float scale = 0.5F;
        if(!HatsClient.configClient.disableHatNameRenderInHatSelector && !hatName.isEmpty() && topDist > 6)
        {
            String s = reString(hatName, (int)(topDist / scale));
            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(getRight() - 5, getTop() + (height * scale));
            pose.rotate((float)Math.toRadians(-90F));
            pose.translate(-(height * scale) + 3, -(getFontRenderer().lineHeight) * scale + 2);
            pose.scale(scale, scale);

            int textCol = RenderHelper.textColour(renderMinecraftStyle() > 0 ? getMinecraftFontColour() : Theme.getAsHex(toggleState ? getTheme().font : getTheme().fontDim));
            graphics.text(getFontRenderer(), s, 0, 0, textCol, renderMinecraftStyle() > 0);
            pose.popMatrix();
        }

        if(!isViewAllHats && (workspace.usePlayerInventory() || hatLevel.count() > 1))
        {
            String s = "x" + FORMATTER.format(hatLevel.count());
            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(getLeft() + 3, getBottom() - (getFontRenderer().lineHeight) * scale - 2);
            pose.scale(scale, scale);

            int clr;
            if(hatLevel.count() <= 0)
            {
                clr = 0xFFAA0000;
            }
            else
            {
                clr = RenderHelper.textColour(renderMinecraftStyle() > 0 ? getMinecraftFontColour() : Theme.getAsHex(toggleState ? getTheme().font : getTheme().fontDim));
            }
            graphics.text(getFontRenderer(), s, 0, 0, clr, renderMinecraftStyle() > 0);
            pose.popMatrix();
        }

        if(!isViewAllHats && parent instanceof ElementHatsScrollView && !(disabled || hasConflict))
        {
            if(hover)
            {
                boolean overHamburger = isOverHamburger(mouseX, mouseY);
                int col = RenderHelper.textColour(renderMinecraftStyle() > 0
                        ? (overHamburger ? 0xFFFFA0 : 0xE0E0E0)
                        : Theme.getAsHex(overHamburger ? getTheme().font : getTheme().fontDim));
                graphics.text(getFontRenderer(), HAMBURGER, getLeft() + 3, getTop() + 2, col, renderMinecraftStyle() > 0);
            }
            else if(HatPartHelper.hasUnlockedAccessory(hatLevel))
            {
                int col = RenderHelper.textColour(renderMinecraftStyle() > 0 ? 0xE0E0E0 : Theme.getAsHex(getTheme().fontDim));
                graphics.text(getFontRenderer(), "+", getLeft() + 3, getTop() + 2, col, renderMinecraftStyle() > 0);
            }
        }
    }

    private HatPart buildRenderTree()
    {
        HatPart levelForRender = HatPartHelper.isUndiscovered(hatLevel) ? hatLevel.withCount(1) : hatLevel;
        if(isAccessoryCell)
        {
            levelForRender = levelForRender.withShowing(true);
            HatPart root = hatOrigin.withShowing(true);
            if(root.count() <= 0)
            {
                root = root.withCount(1);
            }
            HatPart updated = HatPartHelper.setModifier(HatPartHelper.clearNew(root.mapTree(p -> p.withFavourite(false))),
                    levelForRender.withNew(false).withFavourite(false));
            return HatPartHelper.forceShowingPath(updated, levelForRender.name());
        }
        return HatPartHelper.clearNew(levelForRender.mapTree(p -> p.withFavourite(false))).withShowing(true);
    }

    @Override
    public @Nullable String tooltip(double mouseX, double mouseY)
    {
        HatInfo info = HatPartHelper.findInfo(hatOrigin, hatLevel);
        if(info != null)
        {
            HatPools pools = HatPools.get(HatsMod.configServer);
            EnumRarity rarity = pools.rarity(info);
            StringBuilder sb = new StringBuilder();
            sb.append(WorkspaceHats.displayName(info, hatLevel)).append("\n");
            if(!info.project().author().isEmpty())
            {
                sb.append(I18n.get("hats.gui.tooltip.author", info.project().author())).append("\n");
            }
            sb.append(I18n.get("hats.gui.tooltip.rarity", rarity.getColour().toString() + rarity.name())).append("\n");
            if(HatPartHelper.isUndiscovered(hatLevel))
            {
                sb.append(I18n.get("hats.gui.tooltip.notUnlocked")).append("\n");
            }
            if(info.notes().description() != null && !info.notes().description().isEmpty())
            {
                sb.append("\n").append(info.notes().description()).append("\n");
            }
            if(ClientHatHandler.serverHasMod())
            {
                sb.append("\n").append(I18n.get("hats.gui.tooltip.worth", pools.worth(info)));
            }
            return sb.toString();
        }
        return super.tooltip(mouseX, mouseY);
    }

    @Override
    public int getMinWidth()
    {
        return 50;
    }

    @Override
    public int getMinHeight()
    {
        return 70;
    }
}
