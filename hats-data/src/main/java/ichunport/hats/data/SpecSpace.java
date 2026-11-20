/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.CubeSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Geometry of a hat in spec space and its mapping to Tabula/Minecraft model space.
 *
 * <p>Model space (what the Hats renderer draws, checked against 26.3 {@code ModelPart.Cube} and
 * {@code LayerHat}): origin at the top centre of the head, Y down, the face on -Z, x the same as spec x. Spec space flips
 * y and z, which is a 180 degree turn about X, so positions map as (x, -y, -z) and rotations as (rx, -ry, -rz) in the
 * same X-then-Y-then-Z order ({@code ModelPart} uses {@code rotationZYX(z, y, x)} = Rz·Ry·Rx).
 */
public final class SpecSpace
{
    private SpecSpace() {}

    public static final String[] FACES = { "up", "down", "front", "back", "left", "right" };

    /** A 4x4 affine transform in spec space, row-major. */
    public record Mat(double[] m)
    {
        public static Mat identity()
        {
            return new Mat(new double[] { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1 });
        }

        public Mat mul(Mat o)
        {
            double[] r = new double[16];
            for(int i = 0; i < 4; i++)
            {
                for(int j = 0; j < 4; j++)
                {
                    double s = 0;
                    for(int k = 0; k < 4; k++)
                    {
                        s += m[i * 4 + k] * o.m[k * 4 + j];
                    }
                    r[i * 4 + j] = s;
                }
            }
            return new Mat(r);
        }

        public double[] apply(double x, double y, double z)
        {
            return new double[] {
                    m[0] * x + m[1] * y + m[2] * z + m[3],
                    m[4] * x + m[5] * y + m[6] * z + m[7],
                    m[8] * x + m[9] * y + m[10] * z + m[11] };
        }

        public static Mat translate(double x, double y, double z)
        {
            return new Mat(new double[] { 1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1 });
        }

        public static Mat rotX(double deg)
        {
            double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
            return new Mat(new double[] { 1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1 });
        }

        public static Mat rotY(double deg)
        {
            double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
            return new Mat(new double[] { c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1 });
        }

        public static Mat rotZ(double deg)
        {
            double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
            return new Mat(new double[] { c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1 });
        }
    }

    /**
     * One face ready to draw: corners in spec space as seen from outside (top-left, top-right, bottom-right,
     * bottom-left), its size in face pixels, and where its pixels live in the texture.
     *
     * @param texX  texture x of face column 0 (or of the last column when {@code flipX})
     * @param flipX true for {@code down}: face column c is texture column {@code texX + w - 1 - c}
     */
    public record Face(String name, CubeSpec cube, double[][] corners, int w, int h, int texX, int texY, boolean flipX)
    {
        public int texPixelX(int column)
        {
            return flipX ? texX + w - 1 - column : texX + column;
        }

        public int texPixelY(int row)
        {
            return texY + row;
        }
    }

    /** World transforms of every cube (pivot and rotation applied, parents first). Missing parents throw. */
    public static Map<String, Mat> transforms(List<CubeSpec> cubes)
    {
        Map<String, CubeSpec> byName = new HashMap<>();
        for(CubeSpec c : cubes)
        {
            byName.put(c.name(), c);
        }
        Map<String, Mat> out = new HashMap<>();
        for(CubeSpec c : cubes)
        {
            transform(c, byName, out, new ArrayList<>());
        }
        return out;
    }

    private static Mat transform(CubeSpec c, Map<String, CubeSpec> byName, Map<String, Mat> done, List<String> stack)
    {
        Mat known = done.get(c.name());
        if(known != null)
        {
            return known;
        }
        if(stack.contains(c.name()))
        {
            throw new IllegalArgumentException("circular parent chain: " + String.join(" -> ", stack) + " -> " + c.name());
        }
        stack.add(c.name());
        Mat parent = Mat.identity();
        if(c.parent() != null)
        {
            CubeSpec p = byName.get(c.parent());
            if(p == null)
            {
                throw new IllegalArgumentException("cube " + c.name() + " has a missing parent " + c.parent());
            }
            parent = transform(p, byName, done, stack);
        }
        float[] pivot = vec(c.pivot());
        float[] rot = vec(c.rotation());
        Mat m = parent.mul(Mat.translate(pivot[0], pivot[1], pivot[2]))
                .mul(Mat.rotZ(rot[2])).mul(Mat.rotY(rot[1])).mul(Mat.rotX(rot[0]));
        stack.remove(stack.size() - 1);
        done.put(c.name(), m);
        return m;
    }

    /** The six faces of a cube in local spec space (before its transform), with texture placement. */
    public static List<Face> faces(CubeSpec c, int u, int v)
    {
        float[] f = vec(c.from());
        float g = c.inflate() == null ? 0F : c.inflate();
        int w = c.size()[0], h = c.size()[1], d = c.size()[2];
        double x0 = f[0] - g, y0 = f[1] - g, z0 = f[2] - g;
        double x1 = f[0] + w + g, y1 = f[1] + h + g, z1 = f[2] + d + g;
        List<Face> out = new ArrayList<>(6);
        out.add(new Face("up", c, new double[][] { { x0, y1, z0 }, { x1, y1, z0 }, { x1, y1, z1 }, { x0, y1, z1 } }, w, d, u + d, v, false));
        out.add(new Face("down", c, new double[][] { { x1, y0, z0 }, { x0, y0, z0 }, { x0, y0, z1 }, { x1, y0, z1 } }, w, d, u + d + w, v, true));
        out.add(new Face("front", c, new double[][] { { x0, y1, z1 }, { x1, y1, z1 }, { x1, y0, z1 }, { x0, y0, z1 } }, w, h, u + d, v + d, false));
        out.add(new Face("back", c, new double[][] { { x1, y1, z0 }, { x0, y1, z0 }, { x0, y0, z0 }, { x1, y0, z0 } }, w, h, u + 2 * d + w, v + d, false));
        out.add(new Face("left", c, new double[][] { { x0, y1, z0 }, { x0, y1, z1 }, { x0, y0, z1 }, { x0, y0, z0 } }, d, h, u, v + d, false));
        out.add(new Face("right", c, new double[][] { { x1, y1, z1 }, { x1, y1, z0 }, { x1, y0, z0 }, { x1, y0, z1 } }, d, h, u + d + w, v + d, false));
        return out;
    }

    /** Width and height of a cube's texture net: (2d + 2w) x (d + h). */
    public static int[] netSize(CubeSpec c)
    {
        int w = c.size()[0], h = c.size()[1], d = c.size()[2];
        return new int[] { 2 * d + 2 * w, d + h };
    }

    static float[] vec(float[] v)
    {
        return v == null ? new float[3] : v;
    }
}
