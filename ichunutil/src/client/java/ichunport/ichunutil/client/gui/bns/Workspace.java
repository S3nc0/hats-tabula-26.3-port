package ichunport.ichunutil.client.gui.bns;

import net.minecraft.client.input.MouseButtonEvent;

import com.google.common.base.Splitter;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.WindowDock;
import ichunport.ichunutil.client.gui.bns.window.WindowGreyout;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("unchecked") // getWorkspace implements Rectangle's raw generic <W extends Workspace> W getWorkspace(); javac reports that override against the class, so this cannot be narrower. Also covers the self-typed (W)/(T)this casts here (original BNS design)
public abstract class Workspace<W extends Workspace<W>> extends Screen
    implements Rectangle
{
    // Port: GLFW cursors replaced by vanilla CursorTypes, requested once per frame via GuiGraphicsExtractor.
    public static final CursorType CURSOR_ARROW = CursorTypes.ARROW;
    public static final CursorType CURSOR_IBEAM = CursorTypes.IBEAM;
    public static final CursorType CURSOR_CROSSHAIR = CursorTypes.CROSSHAIR;
    public static final CursorType CURSOR_HAND = CursorTypes.POINTING_HAND;
    public static final CursorType CURSOR_HRESIZE = CursorTypes.RESIZE_EW;
    public static final CursorType CURSOR_VRESIZE = CursorTypes.RESIZE_NS;

    public static final String ELLIPSIS = "\u2026";//"…";

    public int ellipsisLength = 0;

    public Screen lastScreen;
    private boolean hasInit;

    public String lastTooltip;
    public int tooltipCooldown;

    public Theme theme;
    public int renderMinecraftStyle;

    public CursorType cursorState = CURSOR_ARROW;

    public ArrayList<Window<W,?>> windows = new ArrayList<>(); //0 = newest

    @SuppressWarnings({"this-escape", "unchecked"}) // the dock window needs its workspace; it only stores the reference here
    protected Workspace(Screen lastScreen, Component title)
    {
        super(title);
        this.lastScreen = lastScreen;
        this.theme = Theme.getInstance();
        this.renderMinecraftStyle = BnsSettings.minecraftStyle;

        if(canDockWindows())
        {
            windows.add(new WindowDock<>((W)this));
        }
    }

    public W setTheme(Theme theme)
    {
        this.theme = theme;
        return (W)this;
    }

    public W setMinecraftStyle(int i)
    {
        this.renderMinecraftStyle = i;
        return (W)this;
    }

    @Override
    protected void init()
    {
        if(!hasInit)
        {
            hasInit = true;
            ellipsisLength = getFontRenderer().width(ELLIPSIS);

            windows.forEach(Fragment::init);
        }

        this.resize(this.width, this.height); //This will resize the window in the event another screen returns to ours
    }

    public boolean hasInit()
    {
        return hasInit;
    }

    @Override
    public void resize(int width, int height) // 26.3: Screen.resize(int, int); minecraft/font are final and set by Screen
    {
        this.width = width;
        this.height = height;
        this.setFocused(null);

        //resize windows
        windows.forEach(window -> window.resize(this.minecraft, width, height));
    }

    @Override
    public void onClose()
    {
        //This is closed when the UI is asked to close itself.
        //We do not trigger our children's onClose, that method is for when they themselves get closed. Overriding classes may override that function
        this.minecraft.gui.setScreen(lastScreen); // 26.3: screen switching moved to Minecraft.gui
    }

    @Override
    public void removed()
    {
        //This is called when the screen is removed/unset from MC's main screen.
        // Port: drop focus so any focused text field reports focus loss to SDL3 (ADR-002); the cursor needs no reset,
        // vanilla falls back to the default cursor when nothing requests one.
        this.setFocused(null);
    }

    @Override
    public List<Window<W,?>> children()
    {
        if(canDockWindows())
        {
            ArrayList<Window<W,?>> winds = new ArrayList<>();
            for(int i = 0; i < windows.size(); i++)
            {
                Window<W,?> window = windows.get(i);
                if(window instanceof WindowDock)
                {
                    ((WindowDock<W>)window).docked.keySet().forEach(h -> winds.addAll(h.windows()));
                }
                else
                {
                    winds.add(window);
                }
            }
            winds.remove(getDock());
            return winds;
        }
        return windows;
    }

    @Override
    public void tick()
    {
        children().forEach(Fragment::tick);
        tooltipCooldown--;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        cursorState = CURSOR_ARROW;

        // The background is drawn by Screen#extractBackground in its own stratum before this (26.3 screen flow).
        renderWindows(graphics, mouseX, mouseY, partialTick);

        renderTooltip(graphics, mouseX, mouseY, partialTick);

        resetBackground();

        graphics.requestCursor(cursorState);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        if(renderMinecraftStyle > 0)
        {
            super.extractBackground(graphics, mouseX, mouseY, partialTick);
        }
        else
        {
            // Port: the original cleared the framebuffer directly; GUI code now only records elements, so fill instead.
            int[] bg = getTheme().workspaceBackground;
            graphics.fill(0, 0, width, height, ARGB.color(255, bg[0], bg[1], bg[2]));
        }
    }

    public void resetBackground()
    {
    }

    public void renderWindows(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        for(int i = windows.size() - 1; i >= 0; i--)
        {
            Window<W,?> window = windows.get(i);
            // Port: was a z translate per window. 26.3's GUI renderer draws text after shapes within a stratum, so
            // overlapping windows need their own stratum or a back window's text would show through.
            graphics.nextStratum();
            window.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    public void renderTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        //render tooltip
        Fragment<?> topMost = getTopMostFragment(mouseX, mouseY);
        if(topMost != null)
        {
            String tooltip = topMost.tooltip(mouseX, mouseY);
            if(tooltip != null)
            {
                if(!tooltip.equals(lastTooltip))
                {
                    lastTooltip = tooltip;
                    tooltipCooldown = BnsSettings.tooltipCooldown;
                }
            }
            else
            {
                lastTooltip = null;
            }
        }

        if(lastTooltip != null && tooltipCooldown < 0)
        {
            renderTooltip(graphics, lastTooltip, mouseX, mouseY);
        }
    }

    public void renderTooltip(GuiGraphicsExtractor graphics, @NotNull String tooltip, int mouseX, int mouseY)
    {
        List<String> textStrings = Splitter.on("\n").splitToList(tooltip);
        if(renderMinecraftStyle > 0)
        {
            List<Component> textLines = new ArrayList<>();
            for(String s : textStrings)
            {
                textLines.add(Component.literal(s));
            }
            graphics.setComponentTooltipForNextFrame(font, textLines, mouseX, mouseY);
        }
        else //Mostly taken from GuiUtils
        {
            List<FormattedText> textLines = new ArrayList<>();
            for(String s : textStrings)
            {
                textLines.add(Component.literal(s));
            }

            int screenWidth = width;
            int screenHeight = height;
            int maxTextWidth = -1;
            Font font = getFontRenderer();

            int tooltipTextWidth = 0;

            for (FormattedText textLine : textLines)
            {
                int textLineWidth = font.width(textLine);

                if (textLineWidth > tooltipTextWidth)
                {
                    tooltipTextWidth = textLineWidth;
                }
            }

            boolean needsWrap = false;

            int titleLinesCount = 1;
            int tooltipX = mouseX + 12;
            if (tooltipX + tooltipTextWidth + 4 > screenWidth)
            {
                tooltipX = mouseX - 16 - tooltipTextWidth;
                if (tooltipX < 4) // if the tooltip doesn't fit on the screen
                {
                    if (mouseX > screenWidth / 2)
                    {
                        tooltipTextWidth = mouseX - 12 - 8;
                    }
                    else
                    {
                        tooltipTextWidth = screenWidth - 16 - mouseX;
                    }
                    needsWrap = true;
                }
            }

            if (maxTextWidth > 0 && tooltipTextWidth > maxTextWidth)
            {
                tooltipTextWidth = maxTextWidth;
                needsWrap = true;
            }

            if (needsWrap)
            {
                int wrappedTooltipWidth = 0;
                List<FormattedText> wrappedTextLines = new ArrayList<>();
                for (int i = 0; i < textLines.size(); i++)
                {
                    FormattedText textLine = textLines.get(i);
                    List<FormattedText> wrappedLine = font.getSplitter().splitLines(textLine, tooltipTextWidth, Style.EMPTY);
                    if (i == 0)
                    {
                        titleLinesCount = wrappedLine.size();
                    }

                    for (FormattedText line : wrappedLine)
                    {
                        int lineWidth = font.width(line);
                        if (lineWidth > wrappedTooltipWidth)
                        {
                            wrappedTooltipWidth = lineWidth;
                        }
                        wrappedTextLines.add(line);
                    }
                }
                tooltipTextWidth = wrappedTooltipWidth;
                textLines = wrappedTextLines;

                if (mouseX > screenWidth / 2)
                {
                    tooltipX = mouseX - 16 - tooltipTextWidth;
                }
                else
                {
                    tooltipX = mouseX + 12;
                }
            }

            int tooltipY = mouseY - 12;
            int tooltipHeight = 8;

            if (textLines.size() > 1)
            {
                tooltipHeight += (textLines.size() - 1) * 10;
                if (textLines.size() > titleLinesCount) {
                    tooltipHeight += 2; // gap between title lines and next lines
                }
            }

            if (tooltipY < 4)
            {
                tooltipY = 4;
            }
            else if (tooltipY + tooltipHeight + 4 > screenHeight)
            {
                tooltipY = screenHeight - tooltipHeight - 4;
            }

            // Port: tooltips draw in their own stratum on top of every window (was z = 400).
            graphics.nextStratum();
            final int zLevel = 0;

            RenderHelper.drawColour(graphics, getTheme().windowBorderActive, 255, tooltipX - 3, tooltipY - 3, tooltipTextWidth + 6, tooltipHeight + 6, zLevel);
            RenderHelper.drawColour(graphics, getTheme().windowBackground, 255, tooltipX - 2, tooltipY - 2, tooltipTextWidth + 4, tooltipHeight + 4, zLevel);

            int tooltipTop = tooltipY;

            for (int lineNumber = 0; lineNumber < textLines.size(); ++lineNumber)
            {
                FormattedText line = textLines.get(lineNumber);
                if(line != null)
                {
                    graphics.text(font, Language.getInstance().getVisualOrder(line), tooltipX, tooltipY, -1, true);
                }

                if (lineNumber + 1 == titleLinesCount)
                {
                    tooltipY += 2;
                }

                tooltipY += 10;
            }

        }
    }

    @Nullable
    public <T extends Fragment<?>> T getById(@NotNull String id)
    {
        Fragment<?> o = null;
        for(GuiEventListener child : children())
        {
            if(o == null && child instanceof Fragment<?> fragment)
            {
                o = fragment.getById(id);
            }
        }
        return (T)o;
    }

    @Nullable
    public <T extends View<?>> T getByViewType(Class<T> clz)
    {
        List<Window<W,?>> windows = children();
        for(Window<W,?> window : windows)
        {
            if(clz.isAssignableFrom(window.getCurrentView().getClass()))
            {
                return (T)window.getCurrentView();
            }
        }
        return null;
    }

    @Nullable
    public <T extends Window<W,?>> T getByWindowType(Class<T> clz)
    {
        List<Window<W,?>> windows = children();
        for(Window<W,?> window : windows)
        {
            if(clz.isAssignableFrom(window.getClass()))
            {
                return (T)window;
            }
        }
        return null;
    }

    @Nullable
    public Fragment<?> getTopMostFragment(double mouseX, double mouseY)
    {
        List<Window<W,?>> children = children();
        for(Window<W,?> child : children)
        {
            Fragment<?> frag = child.getTopMostFragment(mouseX, mouseY);
            if(frag != null)
            {
                return frag;
            }
        }
        return null;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double distX, double distY)
    {
        return super.mouseDragged(event, distX, distY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        this.setDragging(false);
        return getFocused() != null && getFocused().mouseReleased(event);
    }

    public boolean isObstructed(Window<W,?> window, double mouseX, double mouseY)
    {
        for(Window<W,?> window1 : children())
        {
            if(Fragment.isMouseBetween(mouseX, window1.getLeft(), window1.getLeft() + window1.width) && Fragment.isMouseBetween(mouseY, window1.getTop(), window1.getTop() + window1.height))
            {
                return window != window1;
            }
        }
        return true; //our window isn't even here! pretend we're obstructed
    }

    //Window management
    public Window<W,?> addWindow(Window<W,?> window)
    {
        if(window.isUnique()) // aw how cute
        {
            List<Window<W,?>> allWindows = children();
            for(int i = allWindows.size() - 1; i >= 0; i--)
            {
                Window<W,?> window1 = allWindows.get(i);
                if(window1.getClass() == window.getClass()) //we're unique. Kill the old one
                {
                    if(isDocked(window1))
                    {
                        window1.onClose();
                        getDock().removeFromDock(window1); //Don't call our own removeFromDock, that readds it back into our list.
                    }
                    else
                    {
                        removeWindow(window1);
                    }
                }
            }
        }
        windows.addFirst(window); //MC's iterator starts from first element of list
        return window;
    }

    public void removeWindow(Window<W,?> window)
    {
        if(getFocused() == window)
        {
            setFocused(null);
        }
        window.onClose();
        windows.remove(window);
    }

    public void bringToFront(Window<W,?> window)
    {
        if(window.canBringToFront() && windows.remove(window))
        {
            addWindow(window);
        }
    }

    public void putInCenter(Window<W,?> window)
    {
        if(!isDocked(window))
        {
            window.pos((int)((getWidth() - window.getWidth()) / 2D), (int)((getHeight() - window.getHeight()) / 2D));
        }
    }

    public void openWindowInCenter(Window<W,?> window, double widthRatio, double heightRatio, boolean greyout)
    {
        if(widthRatio <= 1D)
        {
            window.setWidth((int)(window.getParentWidth() * widthRatio));
        }
        else
        {
            window.setWidth((int)widthRatio);
        }
        if(heightRatio <= 1D)
        {
            window.setHeight((int)(window.getParentHeight() * heightRatio));
        }
        else
        {
            window.setHeight((int)heightRatio);
        }

        if(greyout)
        {
            addGreyout(window);
        }
        addWindow(window);
        putInCenter(window);
        setFocused(window);

        window.init();
    }

    public void openWindowInCenter(Window<W,?> window, double widthRatio, double heightRatio)
    {
        openWindowInCenter(window, widthRatio, heightRatio, false);
    }

    public void openWindowInCenter(Window<W,?> window, boolean greyout)
    {
        openWindowInCenter(window, 0.5D, 0.5D, greyout);
    }

    public void openWindowInCenter(Window<W,?> window)
    {
        openWindowInCenter(window, false);
    }

    public WindowGreyout<?> addGreyout(Window<W, ?> window)
    {
        WindowGreyout<W> greyout = new WindowGreyout<>((W)this, window);
        addWindow(greyout);
        greyout.init();

        return greyout;
    }

    //Dock management
    public boolean canDockWindows()
    {
        return true;
    }

    public WindowDock<W> getDock()
    {
        return (WindowDock<W>)windows.getLast();
    }

    public WindowDock.DockInfo<W> getDockInfo(double mouseX, double mouseY, boolean dockStack)
    {
        if(canDockWindows())
        {
            return getDock().getDockInfo(mouseX, mouseY, dockStack);
        }
        return null;
    }

    public void addToDocked(Window<W,?> docked, Window<W,?> window)
    {
        if(canDockWindows() && getDock().addToDocked(docked, window))
        {
            removeWindow(window);
        }
    }

    public void addToDock(Window<W,?> window, Constraint.Property.Type type)
    {
        if(canDockWindows())
        {
            getDock().addToDock(window, type);
            removeWindow(window);
        }
    }

    public void removeFromDock(Window<W,?> window, boolean addWindow)
    {
        if(canDockWindows())
        {
            getDock().removeFromDock(window);
            if(addWindow)
            {
                addWindow(window);
            }
            else
            {
                removeWindow(window); //calls the close window functions
            }
        }
    }

    public void removeFromDock(Window<W,?> window)
    {
        removeFromDock(window, true);
    }

    public boolean isDocked(Window<W,?> window)
    {
        if(canDockWindows())
        {
            return getDock().isDocked(window);
        }
        return false;
    }

    public boolean sameDockStack(Rectangle window, Rectangle window1)
    {
        if(canDockWindows())
        {
            return getDock().sameDockStack(window, window1);
        }
        return false;
    }

    //Rectangle
    @Override
    public int getLeft()
    {
        return 0;
    }

    @Override
    public int getRight()
    {
        return width;
    }

    @Override
    public int getTop()
    {
        return 0;
    }

    @Override
    public int getBottom()
    {
        return height;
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
    public W getWorkspace()
    {
        return (W)this;
    }

    @Override
    public Minecraft getMinecraft()
    {
        return this.minecraft;
    }

    @Override
    public Theme getTheme()
    {
        return theme;
    }

    @Override
    public Font getFontRenderer()
    {
        return font;
    }

    @Override
    public int renderMinecraftStyle()
    {
        return renderMinecraftStyle;
    }

    //ContainerEventHandler
    @Override
    public void setFocused(@Nullable GuiEventListener gui)
    {
        GuiEventListener lastFocused = getFocused();
        if(lastFocused instanceof Fragment && gui != lastFocused)
        {
            ((Fragment<?>)lastFocused).unfocus(gui);
        }
        if(gui instanceof Window)
        {
            bringToFront((Window<W,?>)gui);
        }
        super.setFocused(gui);
    }
}
