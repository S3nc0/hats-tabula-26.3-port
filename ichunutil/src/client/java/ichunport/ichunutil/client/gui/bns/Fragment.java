package ichunport.ichunutil.client.gui.bns;

import net.minecraft.client.input.MouseButtonEvent;

import ichunport.ichunutil.client.gui.bns.constraint.Constrainable;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class Fragment<P extends Rectangle>
    implements Rectangle, Constrainable, ContainerEventHandler
{
    //TODO convert these two to use TexDef - test with different resource packs
    private static final Identifier VANILLA_HORSE = Identifier.withDefaultNamespace("textures/gui/container/horse.png"); //
    private static final Identifier HORSE = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/horse.png");
    public Identifier resourceHorse() { return renderMinecraftStyle() == 2 ? VANILLA_HORSE : HORSE; }

    private static final Identifier VANILLA_TAB_ITEMS = Identifier.withDefaultNamespace("textures/gui/container/creative_inventory/tab_items.png");
    private static final Identifier TAB_ITEMS = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/tab_items.png");
    public Identifier resourceTabItems() { return renderMinecraftStyle() == 2 ? VANILLA_TAB_ITEMS : TAB_ITEMS; }

    public static final TextureDefinition TEXDEF_SCROLLER = new TextureDefinition(12D, 15D, 0, 12, 0, 15, 2, 2, 2, 10, 2, 13);
    private static final Identifier VANILLA_SCROLLER = Identifier.withDefaultNamespace("textures/gui/sprites/container/creative_inventory/scroller.png");
    private static final Identifier SCROLLER = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/scroller.png");
    public Identifier resourceScroller() { return renderMinecraftStyle() == 2 ? VANILLA_SCROLLER : SCROLLER; }

    public static final TextureDefinition TEXDEF_UP = new TextureDefinition(32D, 32D, 3, 14, 3, 14, 0, 0, 3, 14, 3, 14);
    private static final Identifier VANILLA_UP = Identifier.withDefaultNamespace("textures/gui/sprites/server_list/move_up.png");
    private static final Identifier UP = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/move_up.png");
    public Identifier resourceUp() { return renderMinecraftStyle() == 2 ? VANILLA_UP : UP; }

    public static final TextureDefinition TEXDEF_DOWN = new TextureDefinition(32D, 32D, 3, 14, 18, 29, 0, 0, 3, 14, 18, 29);
    private static final Identifier VANILLA_DOWN = Identifier.withDefaultNamespace("textures/gui/sprites/server_list/move_down.png");
    private static final Identifier DOWN = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/move_down.png");
    public Identifier resourceDown() { return renderMinecraftStyle() == 2 ? VANILLA_DOWN : DOWN; }

    public static final TextureDefinition TEXDEF_BUTTON = new TextureDefinition(200D, 20D, 0, 200, 0, 20, 3, 3, 3, 197, 3, 17);
    private static final Identifier VANILLA_BUTTON = Identifier.withDefaultNamespace("textures/gui/sprites/widget/button.png");
    private static final Identifier VANILLA_BUTTON_DISABLED = Identifier.withDefaultNamespace("textures/gui/sprites/widget/button_disabled.png");
    private static final Identifier VANILLA_BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("textures/gui/sprites/widget/button_highlighted.png");
    private static final Identifier BUTTON = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/button.png");
    private static final Identifier BUTTON_DISABLED = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/button_disabled.png");
    private static final Identifier BUTTON_HIGHLIGHTED = Identifier.fromNamespaceAndPath("ichunutil_port", "textures/gui/bns/vanilla/button_highlighted.png");
    public Identifier resourceButton(Element.ButtonState state)
    {
        if(renderMinecraftStyle() == 1) // Vanilla style
        {
            return switch(state)
            {
                case CLICK -> VANILLA_BUTTON_DISABLED;
                case IDLE -> VANILLA_BUTTON;
                default -> VANILLA_BUTTON_HIGHLIGHTED;
            };
        }
        else //texture pack style
        {
            return switch(state)
            {
                case CLICK -> BUTTON_DISABLED;
                case IDLE -> BUTTON;
                default -> BUTTON_HIGHLIGHTED;
            };
        }
    }

    @NotNull
    public P parent;

    @NotNull
    public Constraint constraint = Constraint.NONE;

    @Nullable
    public String id;

    public Fragment(@NotNull P parent)
    {
        this.parent = parent;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends Fragment<?>> T setPos(int x, int y)
    {
        this.posX = x;
        this.posY = y;
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends Fragment<?>> T setSize(int width, int height)
    {
        this.width = width;
        this.height = height;
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends Fragment<?>> T setConstraint(Constraint constraint)
    {
        this.constraint = constraint;
        return (T)this;
    }

    @NotNull
    public Constraint constraints()
    {
        if(this.constraint == Constraint.NONE)
        {
            this.constraint = new Constraint(this);
        }
        return this.constraint;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends Fragment<?>> T setId(String id)
    {
        this.id = id;
        return (T)this;
    }

    @Nullable
    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends Fragment<?>> T getById(@NotNull String id)
    {
        if(id.equals(this.id))
        {
            return (T)this;
        }
        Fragment<?> o = null;
        for(Fragment<?> child : children())
        {
            if(o == null)
            {
                o = child.getById(id);
            }
        }
        return (T)o;
    }

    @Override
    public abstract List<? extends Fragment<?>> children();

    public void init()
    {
        constraint.apply();
        children().forEach(Fragment::init);
    }

    public void onClose()
    {
        children().forEach(Fragment::onClose);
    }

    @Nullable
    public String tooltip(double mouseX, double mouseY)
    {
        return null;
    }

    public void tick()
    {
        children().forEach(Fragment::tick);
    }

    @Nullable
    public Fragment<?> getTopMostFragment(double mouseX, double mouseY)
    {
        if(isMouseOver(mouseX, mouseY))
        {
            Fragment<?> frag = this;
            for(Fragment<?> fragment : this.children())
            {
                Fragment<?> fragment1 = fragment.getTopMostFragment(mouseX, mouseY);
                if(fragment1 != null)
                {
                    frag = fragment1;
                }
            }
            return frag;
        }
        return null;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY)
    {
        if(parent instanceof Fragment<?> fragment)
        {
            return fragment.isMouseOver(mouseX, mouseY) && isMouseBetween(mouseX, getLeft(), getRight()) && isMouseBetween(mouseY, getTop(), getBottom());
        }
        return false;
    }

    public static boolean isMouseBetween(double mousePos, double p1, double p2)
    {
        return mousePos >= p1 && mousePos < p2;
    }

    public boolean requireScissor()
    {
        return false;
    }

    /**
     * Port: the original treated GL scissor as one global rect and re-applied the parent's rect when done.
     * 26.3 GUI scissor is a stack (nested rects intersect, underflow throws), so ending our scissor is simply a pop.
     * Every setScissor must be paired with exactly one resetScissorToParent/endScissor in the same render pass.
     */
    public void resetScissorToParent(GuiGraphicsExtractor graphics)
    {
        endScissor(graphics);
    }

    public void setScissor(GuiGraphicsExtractor graphics)
    {
        RenderHelper.startGlScissor(graphics, getLeft(), getTop(), width, height);
    }

    public void endScissor(GuiGraphicsExtractor graphics)
    {
        RenderHelper.endGlScissor(graphics);
    }

    protected void drawBatch()
    {
        //because we set/change scissor viewports, some stuff may not get rendered. End the batch rendering before we do something else.
        //it's inefficient, but necessary.
    }

    public void fill(GuiGraphicsExtractor graphics, int[] colours, int border)
    {
        fill(graphics, colours, 255, border);
    }

    public void fill(GuiGraphicsExtractor graphics, int[] colours, int alpha, int border)
    {
        RenderHelper.drawColour(graphics, colours[0], colours[1], colours[2], alpha, getLeft() + border, getTop() + border, width - (border * 2), height - (border * 2), 0);
    }

    public void drawString(GuiGraphicsExtractor graphics, String s, float posX, float posY)
    {
        drawString(graphics, s, posX, posY, renderMinecraftStyle() > 0 ? getMinecraftFontColour() : Theme.getAsHex(getTheme().font));
    }

    public void drawString(GuiGraphicsExtractor graphics, String s, float posX, float posY, int color)
    {
        graphics.text(getFontRenderer(), s, (int)posX, (int)posY, RenderHelper.textColour(color), renderMinecraftStyle() > 0);
    }

    public int getMinecraftFontColour()
    {
        return 0xFFFFFF;
    }

    public String reString(String s, int length) //shortens the string and slaps and ellipsis at the end
    {
        if(getFontRenderer().width(s) > length)
        {
            String s1 = s;
            while(!s1.isEmpty() && getFontRenderer().width(s1 + getWorkspace().ellipsisLength) > length)
            {
                s1 = s1.substring(0, s1.length() - 1);
            }
            return s1 + Workspace.ELLIPSIS;
        }
        return s;
    }

    /**
     * Called when the workspace is resized
     * @param mc Minecraft instance
     * @param width Parent width
     * @param height Parent height
     */
    public void resize(Minecraft mc, int width, int height)
    {
        constraint.apply();
        children().forEach(child -> child.resize(mc, this.width, this.height));
    }

    //ContainerEventHandler
    @Nullable
    private GuiEventListener focused;
    private boolean isDragging;

    @Override
    public boolean isDragging()
    {
        return this.isDragging;
    }

    @Override
    public void setDragging(boolean b)
    {
        this.isDragging = b;
    }

    @Nullable
    @Override
    public GuiEventListener getFocused()
    {
        return focused;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener iGuiEventListener)
    {
        GuiEventListener lastFocused = getFocused();
        if(lastFocused instanceof Fragment && iGuiEventListener != lastFocused)
        {
            ((Fragment<?>)lastFocused).unfocus(iGuiEventListener);
        }
        focused = iGuiEventListener;
    }

    public void unfocus(@Nullable GuiEventListener guiReplacing) // pass the unfocused event down. Unfocus triggers before focus is set
    {
        GuiEventListener lastFocused = getFocused();
        if(lastFocused instanceof Fragment && guiReplacing != lastFocused)
        {
            ((Fragment<?>)lastFocused).unfocus(guiReplacing);
            setFocused(null); //set focus to nothing. MouseClicked will handle the focus of the new object.
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) //pass down the mouse released to the focused event
    {
        this.setDragging(false);
        return getFocused() != null && getFocused().mouseReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double mouseX = event.x(); double mouseY = event.y();
        if(isMouseOver(mouseX, mouseY)) //only return true if we're clicking on us
        {
            boolean hasElement = ContainerEventHandler.super.mouseClicked(event, doubleClick); //this calls setDragging();
            if(!hasElement && getFocused() instanceof Fragment)
            {
                setFocused(null);
            }
            return true;
        }
        return false;
    }

    //Rectangle
    public int posX;
    public int posY;
    public int width;
    public int height;

    @Override
    public int getLeft() //gets true position on screen.
    {
        return parent.getLeft() + posX;
    }

    @Override
    public int getRight() //gets true position on screen.
    {
        return parent.getLeft() + posX + width;
    }

    @Override
    public int getTop() //gets true position on screen.
    {
        return parent.getTop() + posY;
    }

    @Override
    public int getBottom() //gets true position on screen.
    {
        return parent.getTop() + posY + height;
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public ScreenRectangle getRectangle()
    {
        return new ScreenRectangle(getLeft(), getTop(), Math.max(0, width), Math.max(0, height));
    }

    @Override
    @SuppressWarnings("rawtypes") // signature must match Rectangle#getWorkspace (raw Workspace bound, original BNS design)
    public <W extends Workspace> W getWorkspace()
    {
        return parent.getWorkspace();
    }

    @Override
    public Minecraft getMinecraft()
    {
        return parent.getMinecraft();
    }

    @Override
    public Theme getTheme()
    {
        return parent.getTheme();
    }

    @Override
    public Font getFontRenderer()
    {
        return parent.getFontRenderer();
    }

    @Override
    public int renderMinecraftStyle()
    {
        return parent.renderMinecraftStyle();
    }

    //Constrainable
    @Override
    public void setPosX(int x)
    {
        this.posX = x;
    }

    @Override
    public void setPosY(int y)
    {
        this.posY = y;
    }

    @Override
    public void setLeft(int x) // this will be a the new left
    {
        this.posX = x - parent.getLeft();
    }

    @Override
    public void setRight(int x)
    {
        this.width = x - getLeft();
    }

    @Override
    public void setTop(int y)
    {
        this.posY = y - parent.getTop();
    }

    @Override
    public void setBottom(int y)
    {
        this.height = y - getTop();
    }

    @Override
    public void setWidth(int width)
    {
        this.width = width;
    }

    @Override
    public void setHeight(int height)
    {
        this.height = height;
    }

    @Override
    public void expandX(int width) //expands to minimum
    {
        if(this.width < width)
        {
            int lack = width - this.width;
            this.posX -= (lack / 2) + lack % 2;
            this.width = width;
        }
    }

    @Override
    public void expandY(int height)
    {
        if(this.height < height)
        {
            int lack = height - this.height;
            this.posY -= (lack / 2) + lack % 2;
            this.height = height;
        }
    }

    @Override
    public void contractX(int width) //contracts to max
    {
        if(this.width > width)
        {
            int lack = this.width - width;
            this.posX += (lack / 2) + lack % 2;
            this.width = width;
        }
    }

    @Override
    public void contractY(int height)
    {
        if(this.height > height)
        {
            int lack = this.height - height;
            this.posY += (lack / 2) + lack % 2;
            this.height = height;
        }
    }

    @Override
    public int getParentWidth()
    {
        return parent.getWidth();
    }

    @Override
    public int getParentHeight()
    {
        return parent.getHeight();
    }

    @Override
    public int getMinWidth()
    {
        return 1;
    }

    @Override
    public int getMinHeight()
    {
        return 1;
    }

    @Override
    public int getMaxWidth()
    {
        return 1000000;
    }

    @Override
    public int getMaxHeight()
    {
        return 1000000;
    }
}
