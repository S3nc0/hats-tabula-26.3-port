/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Move gizmo for the selection: three axis handles drawn in screen space at the selected part's rotation point (moves
 * rotPX/Y/Z, in the parent's frame) or the selected box's corner (moves posX/Y/Z, in its part's frame). Dragging a
 * handle projects the mouse movement onto that axis's on-screen direction. 1.16 Tabula moved things with arrow
 * keys and number fields; the gizmo is the port's addition from the brief's Phase 6 list.
 */
package ichunport.tabula.client.viewport;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

public final class Gizmo
{
    /** On-screen length of a handle, GUI pixels. */
    public static final float HANDLE_LENGTH = 40F;
    public static final float GRAB_DISTANCE = 4F;
    public static final int[] COLOURS = { 0xFFFF4040, 0xFF40FF40, 0xFF4080FF };

    /**
     * Handles for one frame, screen positions relative to the viewport centre.
     *
     * @param id          the part or box being moved
     * @param isBox       true: moves the box position; false: moves the part's rotation point
     * @param origin      screen position of the moved point
     * @param ends        screen end of each axis handle (x, y, z)
     * @param perUnit     screen movement for +1 model pixel along each axis
     * @param start       the current values (rotP or pos)
     */
    public record Handles(String id, boolean isBox, Vector2f origin, Vector2f[] ends, Vector2f[] perUnit, float[] start) {}

    private Gizmo() {}

    @Nullable
    public static Handles handles(TblProject project, @Nullable String selected, ViewportCamera camera)
    {
        if(selected == null)
        {
            return null;
        }
        Optional<TblPart> part = ProjectEdits.findPart(project, selected);
        Matrix4f frame;
        Vector3f point;
        float[] start;
        boolean isBox;
        if(part.isPresent())
        {
            List<TblPart> path = ProjectEdits.pathTo(project, selected);
            frame = ModelSpace.parentFrame(project, path);
            TblPart p = part.get();
            start = new float[] { p.rotPX(), p.rotPY(), p.rotPZ() };
            isBox = false;
        }
        else
        {
            Optional<TblBox> box = ProjectEdits.findBox(project, selected);
            Optional<TblPart> owner = ProjectEdits.parentOf(project, selected);
            if(box.isEmpty() || owner.isEmpty())
            {
                return null;
            }
            frame = ModelSpace.partMatrix(project, ProjectEdits.pathTo(project, owner.get().identifier()));
            TblBox b = box.get();
            start = new float[] { b.posX(), b.posY(), b.posZ() };
            isBox = true;
        }
        point = frame.transformPosition(new Vector3f(start[0], start[1], start[2]).div(16F));
        Vector2f origin = camera.project(point);
        Vector2f[] ends = new Vector2f[3];
        Vector2f[] perUnit = new Vector2f[3];
        for(int axis = 0; axis < 3; axis++)
        {
            Vector3f unit = new Vector3f();
            unit.setComponent(axis, 1F / 16F);
            Vector3f moved = frame.transformPosition(new Vector3f(start[0], start[1], start[2]).div(16F).add(unit));
            Vector2f step = camera.project(moved).sub(origin);
            perUnit[axis] = step;
            float length = step.length();
            //an axis pointing at the viewer has no usable screen direction; leave its handle as a dot
            ends[axis] = length < 1e-4F ? new Vector2f(origin) : new Vector2f(step).mul(HANDLE_LENGTH / length).add(origin);
        }
        return new Handles(selected, isBox, origin, ends, perUnit, start);
    }

    /** The axis whose handle is within grab distance of (sx, sy), nearest first; -1 for none. */
    public static int hit(Handles handles, float sx, float sy)
    {
        int best = -1;
        float bestDistance = GRAB_DISTANCE;
        for(int axis = 0; axis < 3; axis++)
        {
            float d = distanceToSegment(sx, sy, handles.origin(), handles.ends()[axis]);
            if(d <= bestDistance && handles.perUnit()[axis].lengthSquared() > 1e-6F)
            {
                best = axis;
                bestDistance = d;
            }
        }
        return best;
    }

    /** New value along {@code axis} after the mouse moved (dx, dy) since the press, snapped to 1/4 pixel. */
    public static float drag(Handles handles, int axis, double dx, double dy)
    {
        Vector2f a = handles.perUnit()[axis];
        double units = (dx * a.x + dy * a.y) / a.lengthSquared();
        return handles.start()[axis] + Math.round(units * 4D) / 4F;
    }

    static float distanceToSegment(float px, float py, Vector2f a, Vector2f b)
    {
        float vx = b.x - a.x;
        float vy = b.y - a.y;
        float len2 = vx * vx + vy * vy;
        float t = len2 < 1e-6F ? 0F : Math.clamp(((px - a.x) * vx + (py - a.y) * vy) / len2, 0F, 1F);
        float cx = a.x + t * vx - px;
        float cy = a.y + t * vy - py;
        return (float)Math.sqrt(cx * cx + cy * cy);
    }
}
