/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * The 3D editor viewport (TAB-01) as a BNS element. Controls, following 1.16 Tabula where it had them:
 *   left click        select the box under the mouse (empty space clears the selection)
 *   left drag handle  move the selection along that axis (one undo step per drag)
 *   right drag        orbit          middle drag / shift + right drag   pan          wheel   zoom
 * Mouse input arrives through WorkspaceTabula, which captures drags of every button (vanilla containers only pass
 * on left-button drags).
 */
package ichunport.tabula.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.render.TabulaModel;
import ichunport.tabula.client.viewport.Gizmo;
import ichunport.tabula.client.viewport.ModelSpace;
import ichunport.tabula.client.viewport.ViewportCamera;
import ichunport.tabula.client.viewport.ViewportRenderState;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class ElementViewport<P extends Fragment<?>> extends Element<P>
{
    public static final int BUTTON_LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    public static final int BUTTON_MIDDLE = InputConstants.MOUSE_BUTTON_MIDDLE;
    public static final int BUTTON_RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private static final int COLOUR_SELECTED_BOX = 0xFFFFD000;
    private static final int COLOUR_SELECTED_PART = 0xFF40C0FF;
    private static final int COLOUR_HOVER = 0xA0FFFFFF;

    public final ViewportCamera camera = new ViewportCamera();
    public final TabulaModel model = new TabulaModel();
    public boolean showGrid = true;
    public boolean showGhost = true;

    private final Supplier<EditorSession> session;
    /** What the current mouse press is doing. */
    private enum Drag { NONE, ORBIT, PAN, GIZMO }
    private Drag drag = Drag.NONE;
    private double pressX;
    private double pressY;
    private int dragAxis = -1;
    @Nullable
    private Gizmo.Handles dragHandles;
    @Nullable
    private String hovered;

    public ElementViewport(@NotNull P parent, Supplier<EditorSession> session)
    {
        super(parent);
        this.session = session;
    }

    public float centreX()
    {
        return getLeft() + width / 2F;
    }

    public float centreY()
    {
        return getTop() + height / 2F;
    }

    // ---- drawing -----------------------------------------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        EditorSession editor = session.get();
        TblProject project = editor.project();
        model.update(project);
        hovered = drag == Drag.NONE && isMouseOver(mouseX, mouseY) ? pickId(mouseX, mouseY) : null;

        graphics.fill(getLeft(), getTop(), getRight(), getBottom(), 0xFF2B2B2B);
        List<Vector3f> lines = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        if(hovered != null && !hovered.equals(editor.selected()))
        {
            addBoxLines(project, hovered, COLOUR_HOVER, lines, colours);
        }
        if(editor.selected() != null)
        {
            addBoxLines(project, editor.selected(), ProjectEdits.findBox(project, editor.selected()).isPresent() ? COLOUR_SELECTED_BOX : COLOUR_SELECTED_PART, lines, colours);
        }
        int[] colourArray = colours.stream().mapToInt(Integer::intValue).toArray();
        graphics.guiRenderState.addPicturesInPictureState(new ViewportRenderState(model.roots(), model.texture(), camera,
                new float[] { project.scaleX(), project.scaleY(), project.scaleZ() }, List.copyOf(lines), colourArray, showGrid, showGhost,
                getLeft(), getTop(), getRight(), getBottom(), graphics.scissorStack.peek()));

        graphics.nextStratum();
        Gizmo.Handles handles = drag == Drag.GIZMO && dragHandles != null ? Gizmo.handles(project, dragHandles.id(), camera)
                : Gizmo.handles(project, editor.selected(), camera);
        if(handles != null)
        {
            int hot = drag == Drag.GIZMO ? dragAxis : Gizmo.hit(handles, mouseX - centreX(), mouseY - centreY());
            for(int axis = 0; axis < 3; axis++)
            {
                drawHandle(graphics, handles.origin(), handles.ends()[axis], axis == hot ? 0xFFFFFFFF : Gizmo.COLOURS[axis]);
            }
            int ox = Math.round(centreX() + handles.origin().x);
            int oy = Math.round(centreY() + handles.origin().y);
            graphics.fill(ox - 2, oy - 2, ox + 2, oy + 2, 0xFFFFFFFF);
        }
    }

    /** Outlines of a box, or of every box of a part (with its children), in model space. */
    private static void addBoxLines(TblProject project, String id, int colour, List<Vector3f> lines, List<Integer> colours)
    {
        if(ProjectEdits.findBox(project, id).isPresent())
        {
            TblPart owner = ProjectEdits.parentOf(project, id).orElseThrow();
            Matrix4f m = ModelSpace.partMatrix(project, ProjectEdits.pathTo(project, owner.identifier()));
            TblBox box = ProjectEdits.findBox(project, id).orElseThrow();
            addEdges(ModelSpace.boxEdges(m, box), colour, lines, colours);
            return;
        }
        List<TblPart> path = ProjectEdits.pathTo(project, id);
        if(!path.isEmpty())
        {
            addPartLines(path.getLast(), ModelSpace.partMatrix(project, path), colour, lines, colours);
        }
    }

    private static void addPartLines(TblPart part, Matrix4f m, int colour, List<Vector3f> lines, List<Integer> colours)
    {
        for(TblBox box : part.boxes())
        {
            addEdges(ModelSpace.boxEdges(m, box), colour, lines, colours);
        }
        for(TblPart child : part.children())
        {
            addPartLines(child, ModelSpace.partMatrix(m, child), colour, lines, colours);
        }
    }

    private static void addEdges(List<Vector3f> edges, int colour, List<Vector3f> lines, List<Integer> colours)
    {
        lines.addAll(edges);
        for(int i = 0; i < edges.size() / 2; i++)
        {
            colours.add(colour);
        }
    }

    private void drawHandle(GuiGraphicsExtractor graphics, Vector2f from, Vector2f to, int colour)
    {
        float cx = centreX();
        float cy = centreY();
        float dx = to.x - from.x;
        float dy = to.y - from.y;
        int steps = Math.max(1, (int)Math.ceil(Math.max(Math.abs(dx), Math.abs(dy))));
        for(int i = 0; i <= steps; i++)
        {
            int x = Math.round(cx + from.x + dx * i / steps);
            int y = Math.round(cy + from.y + dy * i / steps);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, colour);
        }
        int ex = Math.round(cx + to.x);
        int ey = Math.round(cy + to.y);
        graphics.fill(ex - 3, ey - 3, ex + 3, ey + 3, colour);
    }

    // ---- picking -----------------------------------------------------------------------------------------------------

    /** Identifier of the box under the screen point, or null. */
    @Nullable
    public String pickId(double mouseX, double mouseY)
    {
        Vector3f[] ray = camera.ray(mouseX - centreX(), mouseY - centreY());
        ModelSpace.Hit hit = ModelSpace.pick(session.get().project(), ray[0], ray[1]);
        return hit == null ? null : hit.box().identifier();
    }

    /** Screen position (absolute GUI pixels) of a model point; used by tests and tools. */
    public Vector2f toScreen(Vector3f model)
    {
        return camera.project(model).add(centreX(), centreY());
    }

    // ---- input (called by WorkspaceTabula) ---------------------------------------------------------------------------

    public void press(MouseButtonEvent event)
    {
        pressX = event.x();
        pressY = event.y();
        EditorSession editor = session.get();
        if(event.button() == BUTTON_LEFT)
        {
            Gizmo.Handles handles = Gizmo.handles(editor.project(), editor.selected(), camera);
            int axis = handles == null ? -1 : Gizmo.hit(handles, (float)(event.x() - centreX()), (float)(event.y() - centreY()));
            if(axis >= 0)
            {
                drag = Drag.GIZMO;
                dragAxis = axis;
                dragHandles = handles;
                editor.endMerge(); //a new drag is a new undo step
                return;
            }
            editor.select(pickId(event.x(), event.y()));
            drag = Drag.NONE;
        }
        else if(event.button() == BUTTON_MIDDLE || (event.button() == BUTTON_RIGHT && event.hasShiftDown()))
        {
            drag = Drag.PAN;
        }
        else if(event.button() == BUTTON_RIGHT)
        {
            drag = Drag.ORBIT;
        }
    }

    public void dragged(MouseButtonEvent event, double dx, double dy)
    {
        switch(drag)
        {
            case ORBIT -> camera.orbit(dx, dy);
            case PAN -> camera.pan(dx, dy);
            case GIZMO -> {
                Gizmo.Handles handles = dragHandles;
                if(handles != null)
                {
                    float value = Gizmo.drag(handles, dragAxis, event.x() - pressX, event.y() - pressY);
                    moveTo(handles, dragAxis, value);
                }
            }
            case NONE -> {}
        }
    }

    public void released(MouseButtonEvent event)
    {
        if(drag == Drag.GIZMO)
        {
            session.get().endMerge();
        }
        drag = Drag.NONE;
        dragHandles = null;
        dragAxis = -1;
    }

    public void scrolled(double mouseX, double mouseY, double scrollY)
    {
        camera.zoom(scrollY, mouseX - centreX(), mouseY - centreY());
    }

    private void moveTo(Gizmo.Handles handles, int axis, float value)
    {
        String id = handles.id();
        String key = "gizmo:" + id;
        if(handles.isBox())
        {
            session.get().edit("Move box", p -> ProjectEdits.updateBox(p, id, b -> new TblBox(
                    axis == 0 ? value : b.posX(), axis == 1 ? value : b.posY(), axis == 2 ? value : b.posZ(),
                    b.dimX(), b.dimY(), b.dimZ(), b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(), b.identifier(), b.name(), b.unknownFields())), key);
        }
        else
        {
            session.get().edit("Move part", p -> ProjectEdits.updatePart(p, id, x -> new TblPart(x.notes(), x.texWidth(), x.texHeight(), x.matchProject(),
                    x.texOffX(), x.texOffY(), axis == 0 ? value : x.rotPX(), axis == 1 ? value : x.rotPY(), axis == 2 ? value : x.rotPZ(),
                    x.rotAX(), x.rotAY(), x.rotAZ(), x.mirror(), x.showModel(), x.boxes(), x.children(), x.identifier(), x.name(), x.unknownFields())), key);
        }
    }

    public void close()
    {
        model.close();
    }
}
