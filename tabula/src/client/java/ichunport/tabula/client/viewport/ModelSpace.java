/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Model-space maths for the viewport: part and box transforms (the same steps as ModelPart.translateAndRotate),
 * picking a box under the mouse, and box outlines. Units are blocks (1/16 of a model pixel), like ModelPart after
 * its /16. No rendering here, so picking and the gizmo can be checked without a GPU.
 */
package ichunport.tabula.client.viewport;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class ModelSpace
{
    private ModelSpace() {}

    /** A box hit by a pick ray: the box, the part holding it, and the distance along the ray (smaller is nearer). */
    public record Hit(TblBox box, TblPart part, float distance) {}

    /** Project scale, applied before the root parts (1.16 Tabula scaled the whole model by it). */
    public static Matrix4f projectMatrix(TblProject project)
    {
        return new Matrix4f().scale(project.scaleX(), project.scaleY(), project.scaleZ());
    }

    /** {@code parent} followed by this part's ModelPart.translateAndRotate. Returns a new matrix. */
    public static Matrix4f partMatrix(Matrix4f parent, TblPart part)
    {
        Matrix4f m = new Matrix4f(parent).translate(part.rotPX() / 16F, part.rotPY() / 16F, part.rotPZ() / 16F);
        if(part.rotAX() != 0F || part.rotAY() != 0F || part.rotAZ() != 0F)
        {
            m.rotate(new Quaternionf().rotationZYX((float)Math.toRadians(part.rotAZ()), (float)Math.toRadians(part.rotAY()), (float)Math.toRadians(part.rotAX())));
        }
        return m;
    }

    /** Matrix of the last part of {@code path} (root first), including the project scale. */
    public static Matrix4f partMatrix(TblProject project, List<TblPart> path)
    {
        Matrix4f m = projectMatrix(project);
        for(TblPart part : path)
        {
            m = partMatrix(m, part);
        }
        return m;
    }

    /** The frame a part's rotation point is given in: its parent's matrix (or the project's for a root). */
    public static Matrix4f parentFrame(TblProject project, List<TblPart> path)
    {
        return partMatrix(project, path.subList(0, Math.max(0, path.size() - 1)));
    }

    /** Box corners in part space (blocks): min and max, grown by the box's expand. */
    public static Vector3f[] boxBounds(TblBox box)
    {
        return new Vector3f[] {
                new Vector3f(box.posX() - box.expandX(), box.posY() - box.expandY(), box.posZ() - box.expandZ()).div(16F),
                new Vector3f(box.posX() + box.dimX() + box.expandX(), box.posY() + box.dimY() + box.expandY(), box.posZ() + box.dimZ() + box.expandZ()).div(16F)
        };
    }

    /**
     * The nearest visible box hit by the ray {@code origin + t * dir} (model space), or null. Hidden parts
     * (showModel false) and everything under them are skipped, as they are not drawn.
     */
    @Nullable
    public static Hit pick(TblProject project, Vector3f origin, Vector3f dir)
    {
        Hit[] best = { null };
        Matrix4f base = projectMatrix(project);
        for(TblPart part : project.parts())
        {
            pick(part, base, origin, dir, best);
        }
        return best[0];
    }

    private static void pick(TblPart part, Matrix4f parent, Vector3f origin, Vector3f dir, Hit[] best)
    {
        if(!part.showModel())
        {
            return;
        }
        Matrix4f m = partMatrix(parent, part);
        Matrix4f inverse = new Matrix4f(m).invert();
        Vector3f localOrigin = inverse.transformPosition(new Vector3f(origin));
        Vector3f localDir = inverse.transformDirection(new Vector3f(dir)); //affine, so t is the same in both spaces
        for(TblBox box : part.boxes())
        {
            Vector3f[] bounds = boxBounds(box);
            float t = rayBox(localOrigin, localDir, bounds[0], bounds[1]);
            if(t >= 0F && (best[0] == null || t < best[0].distance()))
            {
                best[0] = new Hit(box, part, t);
            }
        }
        for(TblPart child : part.children())
        {
            pick(child, m, origin, dir, best);
        }
    }

    /** Slab test: entry distance of the ray into the box, or -1 when it misses. Boxes may be inside out (negative size). */
    static float rayBox(Vector3f o, Vector3f d, Vector3f a, Vector3f b)
    {
        float tMin = Float.NEGATIVE_INFINITY;
        float tMax = Float.POSITIVE_INFINITY;
        for(int axis = 0; axis < 3; axis++)
        {
            float lo = Math.min(a.get(axis), b.get(axis));
            float hi = Math.max(a.get(axis), b.get(axis));
            float oi = o.get(axis);
            float di = d.get(axis);
            if(Math.abs(di) < 1e-9F)
            {
                if(oi < lo || oi > hi)
                {
                    return -1F;
                }
                continue;
            }
            float t1 = (lo - oi) / di;
            float t2 = (hi - oi) / di;
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
            if(tMin > tMax)
            {
                return -1F;
            }
        }
        if(tMax < 0F)
        {
            return -1F;
        }
        return Math.max(tMin, 0F);
    }

    /** The 12 edges of a box in model space, as 24 points (pairs). */
    public static List<Vector3f> boxEdges(Matrix4f partMatrix, TblBox box)
    {
        Vector3f[] b = boxBounds(box);
        Vector3f[] c = new Vector3f[8];
        for(int i = 0; i < 8; i++)
        {
            c[i] = partMatrix.transformPosition(new Vector3f((i & 1) == 0 ? b[0].x : b[1].x, (i & 2) == 0 ? b[0].y : b[1].y, (i & 4) == 0 ? b[0].z : b[1].z));
        }
        int[][] edges = { {0,1},{2,3},{4,5},{6,7}, {0,2},{1,3},{4,6},{5,7}, {0,4},{1,5},{2,6},{3,7} };
        List<Vector3f> out = new ArrayList<>(24);
        for(int[] e : edges)
        {
            out.add(c[e[0]]);
            out.add(c[e[1]]);
        }
        return out;
    }
}
