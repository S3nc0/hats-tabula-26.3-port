/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Orbit camera for the editor viewport (TAB-01). The picture is orthographic: the 26.3 picture-in-picture renderer
 * draws with an orthographic projection. 1.16 Tabula used a perspective camera; see docs/PORTING_NOTES.md.
 * A model point m (blocks) lands on the screen at  centre + pan + zoom * R * (m - target), R = rotX(pitch) * rotY(yaw),
 * with screen y pointing down like model y. Everything that maps between screen and model goes through here.
 */
package ichunport.tabula.client.viewport;

import org.joml.Matrix3f;
import org.joml.Vector2f;
import org.joml.Vector3f;

public final class ViewportCamera
{
    public static final float MIN_ZOOM = 4F;
    public static final float MAX_ZOOM = 2000F;

    /** Degrees; yaw turns around the vertical axis, pitch tilts (positive looks down on the model). */
    public float yaw = 225F;
    public float pitch = -25F;
    /** GUI pixels per block. */
    public float zoom = 80F;
    /** Screen offset of the target from the viewport centre, GUI pixels. */
    public float panX;
    public float panY;
    /** The model point the camera orbits, blocks. The default is the middle of a player-sized model. */
    public final Vector3f target = new Vector3f(0F, 0.5F, 0F);

    public Matrix3f rotation()
    {
        return new Matrix3f().rotateX((float)Math.toRadians(pitch)).rotateY((float)Math.toRadians(yaw));
    }

    public void orbit(double dx, double dy)
    {
        yaw = (float)((yaw + dx * 0.5D) % 360D);
        pitch = (float)Math.clamp(pitch - dy * 0.5D, -90D, 90D);
    }

    public void pan(double dx, double dy)
    {
        panX += (float)dx;
        panY += (float)dy;
    }

    /** Zooms by scroll steps, keeping the model point under (sx, sy) (relative to the centre) where it is. */
    public void zoom(double steps, double sx, double sy)
    {
        float old = zoom;
        zoom = (float)Math.clamp(zoom * Math.pow(1.15D, steps), MIN_ZOOM, MAX_ZOOM);
        float k = zoom / old;
        panX = (float)(sx - (sx - panX) * k);
        panY = (float)(sy - (sy - panY) * k);
    }

    public void reset()
    {
        yaw = 225F;
        pitch = -25F;
        zoom = 80F;
        panX = 0F;
        panY = 0F;
        target.set(0F, 0.5F, 0F);
    }

    /** Screen position of a model point, relative to the viewport centre (GUI pixels). */
    public Vector2f project(Vector3f model)
    {
        Vector3f v = rotation().transform(new Vector3f(model).sub(target));
        return new Vector2f(panX + zoom * v.x, panY + zoom * v.y);
    }

    /** View depth of a model point: smaller is nearer the viewer. */
    public float depth(Vector3f model)
    {
        return rotation().transform(new Vector3f(model).sub(target)).z;
    }

    /** Pick ray through (sx, sy) relative to the centre: [origin, direction], model space; t grows away from the viewer. */
    public Vector3f[] ray(double sx, double sy)
    {
        Matrix3f inverse = rotation().transpose();
        Vector3f view = new Vector3f((float)((sx - panX) / zoom), (float)((sy - panY) / zoom), -1000F);
        Vector3f origin = inverse.transform(view).add(target);
        Vector3f dir = inverse.transform(new Vector3f(0F, 0F, 1F));
        return new Vector3f[] { origin, dir };
    }
}
