/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 */
package ichunport.tabula.client.ui;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.tabula.client.editor.EditorSession;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * The centre 3D viewport of the redesigned Tabula editor (grid, axis gizmo, selection highlight, move/rotate/scale
 * gizmos, orbit/pan/zoom, view presets). Owned by Opus; this first version only fixes the API the editor screen
 * builds against and draws a placeholder.
 */
public final class EditorViewport extends AbstractWidget
{
    public enum GizmoMode { MOVE, ROTATE, SCALE }

    public enum View { FRONT, SIDE, TOP, ISO }

    private final EditorSession session;
    private GizmoMode gizmoMode = GizmoMode.MOVE;
    private boolean showGrid = true;
    private boolean showHatReference;

    public EditorViewport(int x, int y, int width, int height, EditorSession session)
    {
        super(x, y, width, height, Component.translatable("tabula_port.editor.viewport"));
        this.session = session;
    }

    public EditorSession session()
    {
        return session;
    }

    public GizmoMode gizmoMode()
    {
        return gizmoMode;
    }

    /** G / R / S in the editor. */
    public void setGizmoMode(GizmoMode mode)
    {
        this.gizmoMode = mode;
    }

    /** View preset buttons and the View menu. */
    public void setView(View view)
    {
    }

    /** F: frame the selected part or box. */
    public void focusSelection()
    {
    }

    public boolean showGrid()
    {
        return showGrid;
    }

    public void setShowGrid(boolean show)
    {
        this.showGrid = show;
    }

    /** Hat mode: draw the player-head reference and the bounds the Hats renderer expects. */
    public void setShowHatReference(boolean show)
    {
        this.showHatReference = show;
    }

    public boolean showHatReference()
    {
        return showHatReference;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        g.fill(getX(), getY(), getRight(), getBottom(), UiTheme.tokens().background());
        g.centeredText(UiDraw.font(), getMessage(), getX() + width / 2, getY() + height / 2 - 4, 0xFFFFFFFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out)
    {
        out.add(NarratedElementType.TITLE, getMessage());
    }
}
