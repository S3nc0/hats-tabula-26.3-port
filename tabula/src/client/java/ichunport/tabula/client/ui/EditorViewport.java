/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 */
package ichunport.tabula.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.UiToast;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The centre 3D viewport of the redesigned Tabula editor, drawn as a Cobble M3 sunken well.
 * <pre>
 *   left click         select the box under the mouse (empty space clears the selection)
 *   left drag handle   move / rotate / scale the selection along that axis (one undo step per drag)
 *   right drag         orbit       middle drag, shift + right drag   pan       wheel   zoom
 * </pre>
 * MOVE moves a box's position or a part's rotation point; ROTATE turns the selected part (or the part owning the
 * selected box) about one axis, 1 degree per GUI pixel; SCALE changes the selected box's size in whole pixels.
 * <p>
 * Vanilla screens only pass left-button drags and releases to the focused child. The editor screen forwards the
 * others while {@link #capturing()} is true (see {@link #mouseDragged} and {@link #mouseReleased}).
 */
public final class EditorViewport extends AbstractWidget
{
    public enum GizmoMode { MOVE, ROTATE, SCALE }

    public enum View { FRONT, SIDE, TOP, ISO }

    /** The well's fill: dark in both themes so the model and the coloured handles read the same everywhere. */
    public static final int WELL = 0xFF2B2B2B;
    private static final int COLOUR_SELECTED_BOX = 0xFFFFD000;
    private static final int COLOUR_SELECTED_PART = 0xFF40C0FF;
    private static final int COLOUR_HOVER = 0xA0FFFFFF;
    private static final int COLOUR_HEAD = 0xC0A0A0A0;
    /** Degrees of rotation per GUI pixel dragged along a rotate handle. */
    private static final float DEGREES_PER_PIXEL = 1F;

    public final ViewportCamera camera = new ViewportCamera();
    private final TabulaModel model = new TabulaModel();
    private final EditorSession session;
    private Predicate<String> lockCheck = id -> false;
    private GizmoMode gizmoMode = GizmoMode.MOVE;
    private boolean showGrid = true;
    private boolean showHatReference;

    private enum Drag { NONE, ORBIT, PAN, GIZMO }
    private Drag drag = Drag.NONE;
    private double pressX;
    private double pressY;
    private int dragAxis = -1;
    @Nullable
    private Gizmo.Handles dragHandles;
    @Nullable
    private String hovered;
    private final float[] dragStartRot = new float[3];
    private final float[] dragStartDims = new float[3];

    public EditorViewport(int x, int y, int width, int height, EditorSession session)
    {
        super(x, y, width, height, Component.translatable("tabula.editor.viewport"));
        this.session = session;
    }

    public void setLockCheck(@Nullable Predicate<String> lockCheck)
    {
        this.lockCheck = lockCheck != null ? lockCheck : id -> false;
    }

    private boolean isSelectionOrTargetLocked(String targetId)
    {
        String sel = session.selected();
        return lockCheck.test(targetId) || (sel != null && lockCheck.test(sel));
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

    /** View preset buttons and the View menu. Keeps zoom and target; clears the pan. */
    public void setView(View view)
    {
        switch(view)
        {
            case FRONT -> { camera.yaw = 180F; camera.pitch = 0F; }
            case SIDE -> { camera.yaw = 90F; camera.pitch = 0F; }
            case TOP -> { camera.yaw = 180F; camera.pitch = -90F; }
            case ISO -> { camera.yaw = 225F; camera.pitch = -25F; }
        }
        camera.panX = 0F;
        camera.panY = 0F;
    }

    /** F: centre the camera on the selected part's rotation point or the selected box's centre. */
    public void focusSelection()
    {
        Vector3f point = selectionPoint(session.project(), session.selected());
        if(point != null)
        {
            camera.target.set(point);
            camera.panX = 0F;
            camera.panY = 0F;
        }
    }

    public boolean showGrid()
    {
        return showGrid;
    }

    public void setShowGrid(boolean show)
    {
        this.showGrid = show;
    }

    /** Hat mode: draw the translucent player and the outline of the head the Hats renderer puts the hat on. */
    public void setShowHatReference(boolean show)
    {
        this.showHatReference = show;
    }

    public boolean showHatReference()
    {
        return showHatReference;
    }

    /** True while a right/middle drag (or a gizmo drag) is in progress and the screen should forward mouse events. */
    public boolean capturing()
    {
        return drag != Drag.NONE;
    }

    public float centreX()
    {
        return getX() + width / 2F;
    }

    public float centreY()
    {
        return getY() + height / 2F;
    }

    // ---- drawing -----------------------------------------------------------------------------------------------------

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        TblProject project = session.project();
        model.update(project);
        hovered = drag == Drag.NONE && isMouseOver(mouseX, mouseY) ? pickId(mouseX, mouseY) : null;

        UiDraw.sunken(g, getX(), getY(), width, height, WELL);
        int x0 = getX() + 1, y0 = getY() + 1, x1 = getRight() - 1, y1 = getBottom() - 1;

        List<Vector3f> lines = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        if(showHatReference)
        {
            Vector3f[] head = { new Vector3f(-4F / 16F, -8F / 16F, -4F / 16F), new Vector3f(4F / 16F, 0F, 4F / 16F) };
            addEdges(cuboidEdges(head[0], head[1]), COLOUR_HEAD, lines, colours);
        }
        String selected = session.selected();
        if(hovered != null && !hovered.equals(selected))
        {
            addBoxLines(project, hovered, COLOUR_HOVER, lines, colours);
        }
        if(selected != null)
        {
            addBoxLines(project, selected, ProjectEdits.findBox(project, selected).isPresent() ? COLOUR_SELECTED_BOX : COLOUR_SELECTED_PART, lines, colours);
        }
        int[] colourArray = colours.stream().mapToInt(Integer::intValue).toArray();
        g.guiRenderState.addPicturesInPictureState(new ViewportRenderState(model.roots(), model.texture(), camera,
                new float[] { project.scaleX(), project.scaleY(), project.scaleZ() }, List.copyOf(lines), colourArray, showGrid,
                showHatReference, x0, y0, x1, y1, g.scissorStack.peek()));

        g.nextStratum();
        Gizmo.Handles handles = drag == Drag.GIZMO && dragHandles != null ? Gizmo.handles(project, dragHandles.id(), camera)
                : handlesFor(project, selected);
        if(handles != null)
        {
            boolean locked = isSelectionOrTargetLocked(handles.id());
            int hot = locked ? -1 : (drag == Drag.GIZMO ? dragAxis : isMouseOver(mouseX, mouseY) ? Gizmo.hit(handles, mouseX - centreX(), mouseY - centreY()) : -1);
            for(int axis = 0; axis < 3; axis++)
            {
                int col = locked ? ARGB.color(110, Gizmo.COLOURS[axis] & 0xFFFFFF) : (axis == hot ? 0xFFFFFFFF : Gizmo.COLOURS[axis]);
                drawHandle(g, handles.origin(), handles.ends()[axis], col);
            }
            int ox = Math.round(centreX() + handles.origin().x);
            int oy = Math.round(centreY() + handles.origin().y);
            g.fill(ox - 2, oy - 2, ox + 2, oy + 2, locked ? 0x80FFFFFF : 0xFFFFFFFF);
        }
        drawAxisIndicator(g, x0 + 16, y1 - 16);
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), width, height, UiTokens.RADIUS_CONTROL);
        }
    }

    /** The handles for the current mode: parts for MOVE/ROTATE (a box rotates its part), boxes only for SCALE. */
    @Nullable
    private Gizmo.Handles handlesFor(TblProject project, @Nullable String selected)
    {
        if(selected == null)
        {
            return null;
        }
        return switch(gizmoMode)
        {
            case MOVE -> Gizmo.handles(project, selected, camera);
            case ROTATE -> {
                Optional<TblPart> owner = ProjectEdits.findPart(project, selected).or(() -> ProjectEdits.parentOf(project, selected));
                yield owner.map(p -> Gizmo.handles(project, p.identifier(), camera)).orElse(null);
            }
            case SCALE -> ProjectEdits.findBox(project, selected).isPresent() ? Gizmo.handles(project, selected, camera) : null;
        };
    }

    /** The small orientation key in the bottom-left corner: X red, Y (up) green, Z blue, nearest drawn last. */
    private void drawAxisIndicator(GuiGraphicsExtractor g, int cx, int cy)
    {
        Matrix3f r = camera.rotation();
        Vector3f[] axes = { r.transform(new Vector3f(1F, 0F, 0F)), r.transform(new Vector3f(0F, -1F, 0F)), r.transform(new Vector3f(0F, 0F, 1F)) };
        String[] labels = { "X", "Y", "Z" };
        Integer[] order = { 0, 1, 2 };
        //the picture-in-picture renderer flips z, so a larger view z is nearer the viewer
        Arrays.sort(order, (i, j) -> Float.compare(axes[i].z, axes[j].z));
        for(int axis : order)
        {
            Vector2f end = new Vector2f(axes[axis].x * 10F, axes[axis].y * 10F);
            drawLine(g, cx, cy, cx + end.x, cy + end.y, Gizmo.COLOURS[axis]);
            g.text(UiDraw.font(), labels[axis], Math.round(cx + end.x * 1.35F) - 2, Math.round(cy + end.y * 1.35F) - 4, Gizmo.COLOURS[axis], true);
        }
    }

    private static void drawLine(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, int colour)
    {
        float dx = bx - ax;
        float dy = by - ay;
        int steps = Math.max(1, (int)Math.ceil(Math.max(Math.abs(dx), Math.abs(dy))));
        for(int i = 0; i <= steps; i++)
        {
            int x = Math.round(ax + dx * i / steps);
            int y = Math.round(ay + dy * i / steps);
            g.fill(x, y, x + 1, y + 1, colour);
        }
    }

    /** One gizmo axis: a 2px stem and a tip shaped by the mode (filled square, hollow square, small block). */
    private void drawHandle(GuiGraphicsExtractor g, Vector2f from, Vector2f to, int colour)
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
            g.fill(x - 1, y - 1, x + 1, y + 1, colour);
        }
        int ex = Math.round(cx + to.x);
        int ey = Math.round(cy + to.y);
        switch(gizmoMode)
        {
            case MOVE -> g.fill(ex - 3, ey - 3, ex + 3, ey + 3, colour);
            case ROTATE -> g.outline(ex - 4, ey - 4, 8, 8, colour);
            case SCALE -> {
                g.fill(ex - 3, ey - 3, ex + 3, ey + 3, 0xFF000000);
                g.fill(ex - 2, ey - 2, ex + 2, ey + 2, colour);
            }
        }
    }

    /** Outlines of a box, or of every box of a part (with its children), in model space. */
    private static void addBoxLines(TblProject project, String id, int colour, List<Vector3f> lines, List<Integer> colours)
    {
        Optional<TblBox> box = ProjectEdits.findBox(project, id);
        if(box.isPresent())
        {
            TblPart owner = ProjectEdits.parentOf(project, id).orElseThrow();
            Matrix4f m = ModelSpace.partMatrix(project, ProjectEdits.pathTo(project, owner.identifier()));
            addEdges(ModelSpace.boxEdges(m, box.get()), colour, lines, colours);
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

    /** The 12 edges of an axis-aligned cuboid as line-segment pairs. */
    private static List<Vector3f> cuboidEdges(Vector3f min, Vector3f max)
    {
        List<Vector3f> out = new ArrayList<>(24);
        float[] xs = { min.x, max.x }, ys = { min.y, max.y }, zs = { min.z, max.z };
        for(float y : ys)
        {
            for(float z : zs)
            {
                out.add(new Vector3f(xs[0], y, z));
                out.add(new Vector3f(xs[1], y, z));
            }
        }
        for(float x : xs)
        {
            for(float z : zs)
            {
                out.add(new Vector3f(x, ys[0], z));
                out.add(new Vector3f(x, ys[1], z));
            }
            for(float y : ys)
            {
                out.add(new Vector3f(x, y, zs[0]));
                out.add(new Vector3f(x, y, zs[1]));
            }
        }
        return out;
    }

    /** Model-space point (blocks) of a part's rotation point or a box's centre; null when nothing is selected. */
    @Nullable
    static Vector3f selectionPoint(TblProject project, @Nullable String id)
    {
        if(id == null)
        {
            return null;
        }
        if(ProjectEdits.findPart(project, id).isPresent())
        {
            return ModelSpace.partMatrix(project, ProjectEdits.pathTo(project, id)).transformPosition(new Vector3f());
        }
        Optional<TblBox> box = ProjectEdits.findBox(project, id);
        Optional<TblPart> owner = ProjectEdits.parentOf(project, id);
        if(box.isEmpty() || owner.isEmpty())
        {
            return null;
        }
        TblBox b = box.get();
        Vector3f centre = new Vector3f(b.posX() + b.dimX() / 2F, b.posY() + b.dimY() / 2F, b.posZ() + b.dimZ() / 2F).div(16F);
        return ModelSpace.partMatrix(project, ProjectEdits.pathTo(project, owner.get().identifier())).transformPosition(centre);
    }

    // ---- picking -----------------------------------------------------------------------------------------------------

    /** Identifier of the box under the screen point, or null. */
    @Nullable
    public String pickId(double mouseX, double mouseY)
    {
        Vector3f[] ray = camera.ray(mouseX - centreX(), mouseY - centreY());
        ModelSpace.Hit hit = ModelSpace.pick(session.project(), ray[0], ray[1]);
        return hit == null ? null : hit.box().identifier();
    }

    /** Screen position (absolute GUI pixels) of a model point; used by tests. */
    public Vector2f toScreen(Vector3f point)
    {
        return camera.project(point).add(centreX(), centreY());
    }

    // ---- input -------------------------------------------------------------------------------------------------------

    @Override
    protected boolean isValidClickButton(MouseButtonInfo info)
    {
        int b = info.button();
        return b == InputConstants.MOUSE_BUTTON_LEFT || b == InputConstants.MOUSE_BUTTON_MIDDLE || b == InputConstants.MOUSE_BUTTON_RIGHT;
    }

    @Override
    public void playDownSound(SoundManager soundManager)
    {
        //a viewport click is not a button press
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        pressX = event.x();
        pressY = event.y();
        if(event.button() == InputConstants.MOUSE_BUTTON_LEFT)
        {
            Gizmo.Handles handles = handlesFor(session.project(), session.selected());
            int axis = handles == null ? -1 : Gizmo.hit(handles, (float)(event.x() - centreX()), (float)(event.y() - centreY()));
            if(axis >= 0)
            {
                if(isSelectionOrTargetLocked(handles.id()))
                {
                    UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
                    drag = Drag.NONE;
                    return;
                }
                beginGizmo(handles, axis);
                return;
            }
            session.select(pickId(event.x(), event.y()));
            drag = Drag.NONE;
        }
        else if(event.button() == InputConstants.MOUSE_BUTTON_MIDDLE || (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && event.hasShiftDown()))
        {
            drag = Drag.PAN;
        }
        else if(event.button() == InputConstants.MOUSE_BUTTON_RIGHT)
        {
            drag = Drag.ORBIT;
        }
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy)
    {
        switch(drag)
        {
            case ORBIT -> camera.orbit(dx, dy);
            case PAN -> camera.pan(dx, dy);
            case GIZMO -> {
                Gizmo.Handles handles = dragHandles;
                if(handles != null)
                {
                    applyGizmo(handles, dragAxis, event.x() - pressX, event.y() - pressY);
                }
            }
            case NONE -> {}
        }
    }

    @Override
    public void onRelease(MouseButtonEvent event)
    {
        if(drag == Drag.GIZMO)
        {
            session.endMerge();
        }
        drag = Drag.NONE;
        dragHandles = null;
        dragAxis = -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(!isMouseOver(mouseX, mouseY))
        {
            return false;
        }
        camera.zoom(scrollY, mouseX - centreX(), mouseY - centreY());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(event.isLeft())
        {
            camera.orbit(-12D, 0D);
            return true;
        }
        if(event.isRight())
        {
            camera.orbit(12D, 0D);
            return true;
        }
        if(event.isUp())
        {
            camera.orbit(0D, -12D);
            return true;
        }
        if(event.isDown())
        {
            camera.orbit(0D, 12D);
            return true;
        }
        return super.keyPressed(event);
    }

    /** Applies a gizmo drag of (dx, dy) GUI pixels since the press; each drag merges into one undo step. */
    void applyGizmo(Gizmo.Handles handles, int axis, double dx, double dy)
    {
        String id = handles.id();
        if(isSelectionOrTargetLocked(id))
        {
            return;
        }
        String key = "gizmo:" + gizmoMode + ":" + id;
        switch(gizmoMode)
        {
            case MOVE -> {
                float value = Gizmo.drag(handles, axis, dx, dy);
                if(handles.isBox())
                {
                    session.edit("Move box", p -> ProjectEdits.updateBox(p, id, b -> withPos(b, axis, value)), key);
                }
                else
                {
                    session.edit("Move part", p -> ProjectEdits.updatePart(p, id, x -> withRotP(x, axis, value)), key);
                }
            }
            case ROTATE -> {
                Vector2f dir = handles.perUnit()[axis];
                float pixels = (float)((dx * dir.x + dy * dir.y) / Math.max(1e-6F, dir.length()));
                float degrees = wrap(dragStartRot[axis] + Math.round(pixels * DEGREES_PER_PIXEL));
                session.edit("Rotate part", p -> ProjectEdits.updatePart(p, id, x -> withRotA(x, axis, degrees)), key);
            }
            case SCALE -> {
                Vector2f a = handles.perUnit()[axis];
                double units = (dx * a.x + dy * a.y) / Math.max(1e-6F, a.lengthSquared());
                float dim = Math.max(0F, dragStartDims[axis] + Math.round(units));
                session.edit("Resize box", p -> ProjectEdits.updateBox(p, id, b -> withDim(b, axis, dim)), key);
            }
        }
    }

    /** Starts a gizmo drag on {@code axis}: remembers the starting rotation and size, and opens a new undo step. */
    void beginGizmo(Gizmo.Handles handles, int axis)
    {
        if(isSelectionOrTargetLocked(handles.id()))
        {
            return;
        }
        drag = Drag.GIZMO;
        dragAxis = axis;
        dragHandles = handles;
        TblProject project = session.project();
        ProjectEdits.findPart(project, handles.id()).ifPresent(p -> {
            dragStartRot[0] = p.rotAX();
            dragStartRot[1] = p.rotAY();
            dragStartRot[2] = p.rotAZ();
        });
        ProjectEdits.findBox(project, handles.id()).ifPresent(b -> {
            dragStartDims[0] = b.dimX();
            dragStartDims[1] = b.dimY();
            dragStartDims[2] = b.dimZ();
        });
        session.endMerge();
    }

    private static float wrap(float degrees)
    {
        float d = degrees % 360F;
        if(d > 180F)
        {
            d -= 360F;
        }
        else if(d < -180F)
        {
            d += 360F;
        }
        return d;
    }

    private static TblBox withPos(TblBox b, int axis, float v)
    {
        return new TblBox(axis == 0 ? v : b.posX(), axis == 1 ? v : b.posY(), axis == 2 ? v : b.posZ(),
                b.dimX(), b.dimY(), b.dimZ(), b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(), b.identifier(), b.name(), b.unknownFields());
    }

    private static TblBox withDim(TblBox b, int axis, float v)
    {
        return new TblBox(b.posX(), b.posY(), b.posZ(), axis == 0 ? v : b.dimX(), axis == 1 ? v : b.dimY(), axis == 2 ? v : b.dimZ(),
                b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(), b.identifier(), b.name(), b.unknownFields());
    }

    private static TblPart withRotP(TblPart x, int axis, float v)
    {
        return new TblPart(x.notes(), x.texWidth(), x.texHeight(), x.matchProject(), x.texOffX(), x.texOffY(),
                axis == 0 ? v : x.rotPX(), axis == 1 ? v : x.rotPY(), axis == 2 ? v : x.rotPZ(),
                x.rotAX(), x.rotAY(), x.rotAZ(), x.mirror(), x.showModel(), x.boxes(), x.children(), x.identifier(), x.name(), x.unknownFields());
    }

    private static TblPart withRotA(TblPart x, int axis, float v)
    {
        return new TblPart(x.notes(), x.texWidth(), x.texHeight(), x.matchProject(), x.texOffX(), x.texOffY(),
                x.rotPX(), x.rotPY(), x.rotPZ(), axis == 0 ? v : x.rotAX(), axis == 1 ? v : x.rotAY(), axis == 2 ? v : x.rotAZ(),
                x.mirror(), x.showModel(), x.boxes(), x.children(), x.identifier(), x.name(), x.unknownFields());
    }

    /** Frees the model's GPU texture; the editor screen calls this from {@code removed()}. */
    public void close()
    {
        model.close();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out)
    {
        out.add(NarratedElementType.TITLE, getMessage());
    }
}
