/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.HatSpec.FaceSpec;
import ichunport.hats.data.HatSpec.TextureSpec;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Verifies HatPreview back-face culling, depth ordering, directional shading, and face visibility vs LayerHat.
 */
class HatPreviewTest
{
    private static final int BG = 0xFF101216;

    private static HatBuilder.Built buildSingle(String id, List<CubeSpec> cubes, Map<String, String> palette)
    {
        HatSpec spec = new HatSpec(
                id, "common", null, null,
                "hats_port.hat." + id, "hats_port.hat." + id + ".desc",
                new TextureSpec(64, 32, palette),
                cubes, null
        );
        Map<String, String> lang = Map.of(
                "hats_port.hat." + id, id,
                "hats_port.hat." + id + ".desc", "Preview test."
        );
        return HatBuilder.build(spec, lang).getFirst();
    }

    private static HatPreview.Model toModel(HatBuilder.Built b)
    {
        return new HatPreview.Model(b.cubes(), b.uvs(), b.texture());
    }

    @Test
    void backFaceIsCulledWhenFrontFaceIsTransparent()
    {
        // Front face is '.' (transparent), back face is red '#FF0000'. Back-face culling must cull 'back' in FRONT view.
        FaceSpec transparent = new FaceSpec("solid", List.of("."), null, null, null, null, null);
        FaceSpec red = new FaceSpec("solid", List.of("r"), null, null, null, null, null);
        CubeSpec cube = new CubeSpec(
                "box", null, null,
                new float[] { -2, 2, -2 }, new int[] { 4, 4, 4 },
                null, null, null, red, Map.of("front", transparent)
        );
        HatBuilder.Built built = buildSingle("cull_test", List.of(cube), Map.of("r", "#FF0000"));
        BufferedImage img = HatPreview.render(List.of(toModel(built)), HatPreview.View.FRONT, BG);

        int cx = HatPreview.SIZE / 2;
        int cy = (int)(HatPreview.SIZE * 0.62 - 4 * HatPreview.SCALE);
        assertEquals(BG, img.getRGB(cx, cy), "Back face must be culled when looking through transparent front face");
    }

    @Test
    void depthBufferKeepsNearerCubeRegardlessOfDrawOrder()
    {
        FaceSpec red = new FaceSpec("solid", List.of("r"), null, null, null, null, null);
        FaceSpec blue = new FaceSpec("solid", List.of("b"), null, null, null, null, null);
        // Near cube at z=4..6, far wider cube behind it at z=0..2. Near cube appears FIRST in list.
        CubeSpec near = new CubeSpec("near", null, null, new float[] { -1, 2, 4 }, new int[] { 2, 2, 2 }, null, null, null, red, null);
        CubeSpec far = new CubeSpec("far", null, null, new float[] { -3, 1, 0 }, new int[] { 6, 4, 2 }, null, null, null, blue, null);

        HatBuilder.Built built = buildSingle("depth_test", List.of(near, far), Map.of("r", "#FF0000", "b", "#0000FF"));
        BufferedImage img = HatPreview.render(List.of(toModel(built)), HatPreview.View.FRONT, BG);

        int cx = HatPreview.SIZE / 2;
        int cy = (int)(HatPreview.SIZE * 0.62 - 3 * HatPreview.SCALE);
        // Front face shade = 0.8 -> #FF0000 * 0.8 = 204 = 0xCC
        assertEquals(0xFFCC0000, img.getRGB(cx, cy), "Nearer cube must not be overwritten by later-drawn farther cube");
    }

    @Test
    void isoViewShowsUpFrontAndRightFacesWithMinecraftShading()
    {
        // White cube sitting on top of the head: check up (1.0), front (0.8), right (0.6) shades in ISO view.
        FaceSpec white = new FaceSpec("solid", List.of("w"), null, null, null, null, null);
        CubeSpec cube = new CubeSpec("box", null, null, new float[] { -4, 0, -4 }, new int[] { 8, 8, 8 }, null, null, null, white, null);
        HatBuilder.Built built = buildSingle("iso_shade", List.of(cube), Map.of("w", "#FFFFFF"));
        BufferedImage img = HatPreview.render(List.of(toModel(built)), HatPreview.View.ISO, BG);

        // Sample centers of up (0, 8, 0), front (0, 4, 4), right (4, 4, 0) projected with View.ISO(-35, 30)
        int[] upPx = projectIso(0, 8, 0);
        int[] frontPx = projectIso(0, 4, 4);
        int[] rightPx = projectIso(4, 4, 0);

        assertEquals(0xFFFFFFFF, img.getRGB(upPx[0], upPx[1]), "up face shade 1.0");
        assertEquals(0xFFCCCCCC, img.getRGB(frontPx[0], frontPx[1]), "front face shade 0.8");
        assertEquals(0xFF999999, img.getRGB(rightPx[0], rightPx[1]), "right (+x) face shade 0.6");
    }

    @Test
    void flushHeadbandAtZ4IsVisibleOverReferenceHead()
    {
        // LayerHat scales hats by 1.005F so cubes flush with the head (z=4) render over it; HatPreview omits this and uses z <= depth[i].
        FaceSpec red = new FaceSpec("solid", List.of("r"), null, null, null, null, null);
        CubeSpec band = new CubeSpec("band", null, null, new float[] { -4, -3, -4 }, new int[] { 8, 2, 8 }, null, null, null, red, null);
        HatBuilder.Built built = buildSingle("headband", List.of(band), Map.of("r", "#FF0000"));
        BufferedImage img = HatPreview.render(List.of(toModel(built)), HatPreview.View.FRONT, BG);

        int cx = HatPreview.SIZE / 2;
        int cy = (int)(HatPreview.SIZE * 0.62 + 2 * HatPreview.SCALE); // y = -2 in spec space
        assertNotEquals(0xFFB9A48E, img.getRGB(cx, cy), "Flush headband should not be hidden by the reference head");
        assertEquals(0xFFCC0000, img.getRGB(cx, cy));
    }

    private static int[] projectIso(double x, double y, double z)
    {
        SpecSpace.Mat cam = SpecSpace.Mat.rotX(30).mul(SpecSpace.Mat.rotY(-35));
        double[] p = cam.apply(x, y, z);
        int sx = (int)Math.round(HatPreview.SIZE / 2.0 + p[0] * HatPreview.SCALE);
        int sy = (int)Math.round(HatPreview.SIZE * 0.62 - p[1] * HatPreview.SCALE);
        return new int[] { sx, sy };
    }

    /** Like LayerHat, an accessory's hats-accessory-hide-parent-part hides that base part (and its children) in previews. */
    @Test
    void viewsHideParentPartsNamedByAccessories()
    {
        FaceSpec red = new FaceSpec("solid", List.of("r"), null, null, null, null, null);
        FaceSpec blue = new FaceSpec("solid", List.of("b"), null, null, null, null, null);
        CubeSpec crown = new CubeSpec("crown", null, null, new float[] { -2, 0, -2 }, new int[] { 4, 4, 4 }, null, null, null, red, null);
        CubeSpec plume = new CubeSpec("plume", "crown", null, new float[] { -1, 4, -1 }, new int[] { 2, 4, 2 }, null, null, null, red, null);
        CubeSpec band = new CubeSpec("band", null, null, new float[] { -1, 0, 3 }, new int[] { 2, 1, 1 }, null, null, null, blue, null);
        HatSpec spec = new HatSpec("hide_test", "rare", null, null, "hats_port.hat.hide_test", "hats_port.hat.hide_test.desc",
                new TextureSpec(64, 32, Map.of("r", "#FF0000", "b", "#0000FF")), List.of(crown, plume),
                List.of(new HatSpec.AccessorySpec("hide_test_band", "hats_port.hat.hide_test_band", List.of(band), List.of("crown"))));
        Map<String, String> lang = Map.of("hats_port.hat.hide_test", "Hide Test", "hats_port.hat.hide_test.desc", "Preview test.",
                "hats_port.hat.hide_test_band", "Hide Test Band");
        BufferedImage front = HatPreview.views(HatBuilder.build(spec, lang), BG)[1];
        int cx = HatPreview.SIZE / 2;
        int crownY = (int)(HatPreview.SIZE * 0.62 - 2 * HatPreview.SCALE);
        int plumeY = (int)(HatPreview.SIZE * 0.62 - 6 * HatPreview.SCALE);
        assertEquals(BG, front.getRGB(cx, plumeY), "the plume (child of the hidden crown) is hidden too");
        assertNotEquals(0xFFCC0000, front.getRGB(cx + (int)HatPreview.SCALE, crownY), "the crown is hidden");
        assertEquals(0xFF0000CC, front.getRGB(cx, (int)(HatPreview.SIZE * 0.62 - 0.5 * HatPreview.SCALE)), "the accessory is drawn");
    }
}
