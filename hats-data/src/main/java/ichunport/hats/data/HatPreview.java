/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.SpecSpace.Face;
import ichunport.hats.data.SpecSpace.Mat;
import ichunport.tabula.format.HatNotes;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renders hats without the game: an orthographic, z-buffered, alpha-tested software rasteriser with Minecraft-style
 * face shading, on a neutral reference head (x -4..4, y -8..0, z -4..4; not Mojang's skin). Pixels are sampled
 * nearest-neighbour from the painted texture, so what you see is what the game draws, minus lighting and translucency
 * blending (alpha below 50 % is dropped).
 */
public final class HatPreview
{
    private HatPreview() {}

    public static final int SIZE = 256;
    /** Screen pixels per model pixel; fixed so every hat is drawn at the same scale. */
    public static final double SCALE = 6.0;

    public enum View
    {
        /** From the front-right, 30 degrees above. */
        ISO(-35, 30),
        FRONT(0, 0);

        final double yaw, pitch;

        View(double yaw, double pitch)
        {
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    /** LayerHat's {@code head.headScale() * 1.005F}, with the default head scale of 1. */
    static final double HAT_SCALE = 1.005;

    /** A model to draw: its cubes, their placement in the texture and the painted texture. */
    public record Model(List<CubeSpec> cubes, Map<String, int[]> uvs, BufferedImage texture) {}

    public static BufferedImage render(List<Model> models, View view, int background)
    {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        int[] px = new int[SIZE * SIZE];
        Arrays.fill(px, background);
        double[] depth = new double[SIZE * SIZE];
        Arrays.fill(depth, Double.NEGATIVE_INFINITY);
        // camera: yaw about Y then pitch about X; larger z = nearer to the viewer
        Mat cam = Mat.rotX(view.pitch).mul(Mat.rotY(view.yaw));
        double cx = SIZE / 2.0, cy = SIZE * 0.62; // the head sits low so tall hats fit

        drawModel(head(), cam, cx, cy, px, depth);
        // LayerHat scales hats by 1.005 about the head-top origin (against z-fighting), so a cube flush with the head
        // (e.g. a band at z = 4) is drawn over it; do the same here.
        Mat hatCam = cam.mul(new Mat(new double[] { HAT_SCALE, 0, 0, 0, 0, HAT_SCALE, 0, 0, 0, 0, HAT_SCALE, 0, 0, 0, 0, 1 }));
        for(Model m : models)
        {
            drawModel(m, hatCam, cx, cy, px, depth);
        }
        img.setRGB(0, 0, SIZE, SIZE, px, 0, SIZE);
        return img;
    }

    private static void drawModel(Model m, Mat cam, double cx, double cy, int[] px, double[] depth)
    {
        Map<String, Mat> world = SpecSpace.transforms(m.cubes());
        for(CubeSpec c : m.cubes())
        {
            int[] uv = m.uvs().get(c.name());
            Mat toCam = cam.mul(world.get(c.name()));
            for(Face face : SpecSpace.faces(c, uv[0], uv[1]))
            {
                drawFace(face, toCam, m.texture(), cx, cy, px, depth);
            }
        }
    }

    private static void drawFace(Face face, Mat toCam, BufferedImage tex, double cx, double cy, int[] px, double[] depth)
    {
        double[][] s = new double[4][];
        for(int i = 0; i < 4; i++)
        {
            double[] p = toCam.apply(face.corners()[i][0], face.corners()[i][1], face.corners()[i][2]);
            s[i] = new double[] { cx + p[0] * SCALE, cy - p[1] * SCALE, p[2] };
        }
        // back-face cull: corners are clockwise on screen when seen from outside
        double area = (s[1][0] - s[0][0]) * (s[3][1] - s[0][1]) - (s[1][1] - s[0][1]) * (s[3][0] - s[0][0]);
        if(area <= 0)
        {
            return;
        }
        double shade = switch(face.name())
        {
            case "up" -> 1.0;
            case "down" -> 0.5;
            case "front", "back" -> 0.8;
            default -> 0.6;
        };
        // two triangles: (0,1,2) and (0,2,3); face coords (fu, fv) in 0..1, (0,0) = top-left
        triangle(s[0], s[1], s[2], new double[] { 0, 0 }, new double[] { 1, 0 }, new double[] { 1, 1 }, face, tex, shade, px, depth);
        triangle(s[0], s[2], s[3], new double[] { 0, 0 }, new double[] { 1, 1 }, new double[] { 0, 1 }, face, tex, shade, px, depth);
    }

    private static void triangle(double[] a, double[] b, double[] c, double[] ta, double[] tb, double[] tc, Face face,
            BufferedImage tex, double shade, int[] px, double[] depth)
    {
        int minX = Math.max(0, (int)Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int maxX = Math.min(SIZE - 1, (int)Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int minY = Math.max(0, (int)Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int maxY = Math.min(SIZE - 1, (int)Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        double area = edge(a, b, c[0], c[1]);
        if(Math.abs(area) < 1e-9)
        {
            return;
        }
        for(int y = minY; y <= maxY; y++)
        {
            for(int x = minX; x <= maxX; x++)
            {
                double sx = x + 0.5, sy = y + 0.5;
                double w0 = edge(b, c, sx, sy) / area, w1 = edge(c, a, sx, sy) / area, w2 = edge(a, b, sx, sy) / area;
                if(w0 < 0 || w1 < 0 || w2 < 0)
                {
                    continue;
                }
                double z = w0 * a[2] + w1 * b[2] + w2 * c[2];
                int i = y * SIZE + x;
                if(z <= depth[i])
                {
                    continue;
                }
                double fu = w0 * ta[0] + w1 * tb[0] + w2 * tc[0];
                double fv = w0 * ta[1] + w1 * tb[1] + w2 * tc[1];
                int col = Math.min(face.w() - 1, Math.max(0, (int)(fu * face.w())));
                int row = Math.min(face.h() - 1, Math.max(0, (int)(fv * face.h())));
                int tx = face.texPixelX(col), ty = face.texPixelY(row);
                if(tx < 0 || ty < 0 || tx >= tex.getWidth() || ty >= tex.getHeight())
                {
                    continue;
                }
                int argb = tex.getRGB(tx, ty);
                if((argb >>> 24) < 128)
                {
                    continue;
                }
                depth[i] = z;
                px[i] = 0xFF000000 | shadeRgb(argb, shade);
            }
        }
    }

    private static double edge(double[] a, double[] b, double x, double y)
    {
        return (b[0] - a[0]) * (y - a[1]) - (b[1] - a[1]) * (x - a[0]);
    }

    private static int shadeRgb(int argb, double s)
    {
        int r = (int)(((argb >> 16) & 0xFF) * s), g = (int)(((argb >> 8) & 0xFF) * s), b = (int)((argb & 0xFF) * s);
        return (r << 16) | (g << 8) | b;
    }

    private static Model reference;

    /** The neutral reference head: grey-beige skin, darker hair on top and back, two eyes and a mouth on the front. */
    static synchronized Model head()
    {
        if(reference == null)
        {
            CubeSpec cube = new CubeSpec("head", null, null, new float[] { -4, -8, -4 }, new int[] { 8, 8, 8 }, null, new int[] { 0, 0 }, null, null, null);
            BufferedImage tex = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
            int skin = 0xFFB9A48E, hair = 0xFF5A4636, eye = 0xFF2B2F3A, white = 0xFFEDEDED, mouth = 0xFF8A6A58;
            for(Face f : SpecSpace.faces(cube, 0, 0))
            {
                for(int r = 0; r < f.h(); r++)
                {
                    for(int c = 0; c < f.w(); c++)
                    {
                        int col = skin;
                        if(f.name().equals("up") || f.name().equals("back") || (r < 2 && !f.name().equals("down")))
                        {
                            col = hair;
                        }
                        if(f.name().equals("front"))
                        {
                            if(r == 4 && (c == 1 || c == 6))
                            {
                                col = white;
                            }
                            if(r == 4 && (c == 2 || c == 5))
                            {
                                col = eye;
                            }
                            if(r == 6 && c >= 3 && c <= 4)
                            {
                                col = mouth;
                            }
                        }
                        tex.setRGB(f.texPixelX(c), f.texPixelY(r), col);
                    }
                }
            }
            reference = new Model(List.of(cube), Map.of("head", new int[] { 0, 0 }), tex);
        }
        return reference;
    }

    /**
     * A contact sheet: one row per hat with its ISO and FRONT views (scaled to half size) and its name, tier and id.
     */
    public static BufferedImage sheet(String title, List<String> labels, List<BufferedImage[]> views, int background, int labelColour)
    {
        int cell = SIZE / 2, cols = 4, rows = (labels.size() + cols - 1) / cols, header = 28, labelH = 26;
        int w = cols * (cell * 2 + 8) + 8, h = header + Math.max(1, rows) * (cell + labelH + 8) + 8;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(background, true));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(labelColour, true));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        g.drawString(title, 8, 20);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        for(int i = 0; i < labels.size(); i++)
        {
            int x = 8 + (i % cols) * (cell * 2 + 8), y = header + (i / cols) * (cell + labelH + 8);
            BufferedImage[] v = views.get(i);
            g.drawImage(v[0], x, y, cell, cell, null);
            g.drawImage(v[1], x + cell, y, cell, cell, null);
            String[] lines = labels.get(i).split("\n");
            for(int l = 0; l < lines.length; l++)
            {
                g.drawString(lines[l], x + 2, y + cell + 12 + l * 12);
            }
        }
        g.dispose();
        return out;
    }

    /**
     * Previews of a hat and its accessories, all shown on together. Like LayerHat, the base hat's parts named by an
     * accessory's {@code hats-accessory-hide-parent-part:} notes are hidden, with their children.
     */
    public static BufferedImage[] views(List<HatBuilder.Built> built, int background)
    {
        Set<String> hidden = new HashSet<>();
        for(HatBuilder.Built b : built.subList(1, built.size()))
        {
            hidden.addAll(HatNotes.parse(b.project()).hideParentParts());
        }
        List<Model> models = new ArrayList<>();
        for(int i = 0; i < built.size(); i++)
        {
            HatBuilder.Built b = built.get(i);
            models.add(new Model(i == 0 ? visible(b.cubes(), hidden) : b.cubes(), b.uvs(), b.texture()));
        }
        return new BufferedImage[] { render(models, View.ISO, background), render(models, View.FRONT, background) };
    }

    private static List<CubeSpec> visible(List<CubeSpec> cubes, Set<String> hidden)
    {
        if(hidden.isEmpty())
        {
            return cubes;
        }
        Map<String, CubeSpec> byName = new HashMap<>();
        cubes.forEach(c -> byName.put(c.name(), c));
        List<CubeSpec> out = new ArrayList<>();
        for(CubeSpec c : cubes)
        {
            boolean show = true;
            for(CubeSpec at = c; at != null && show; at = at.parent() == null ? null : byName.get(at.parent()))
            {
                show = !hidden.contains(at.name());
            }
            if(show)
            {
                out.add(c);
            }
        }
        return out;
    }
}
