/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HatPipelineTest
{
    private static Path resource(String name) throws URISyntaxException
    {
        return Path.of(HatPipelineTest.class.getResource("/" + name).toURI());
    }

    private static Map<String, HatSpec> specs() throws IOException, URISyntaxException
    {
        return HatsData.loadSpecs(resource("specs"));
    }

    private static Map<String, String> lang() throws IOException, URISyntaxException
    {
        return HatsData.loadLang(resource("sample_lang.json"));
    }

    @Test
    void sampleSpecsAreValid() throws Exception
    {
        assertEquals(List.of(), HatValidator.validate(specs(), lang(), Set.of()));
    }

    @Test
    void generationIsByteIdentical() throws Exception
    {
        byte[] a = HatsData.generate(specs(), lang());
        byte[] b = HatsData.generate(specs(), lang());
        assertArrayEquals(a, b);
        List<String> names = new ArrayList<>();
        try(ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(a)))
        {
            for(ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry())
            {
                names.add(e.getName());
            }
        }
        assertEquals(List.of("Sample Bucket.tbl", "Sample Tower.tbl", "Sample Tower/Sample Tower Bird.tbl"), names);
    }

    /** Spec space -> model space: y and z flip, rotations become (x, -y, -z), notes carry tier, pool, worth, lang key. */
    @Test
    void specMapsToTabulaModelSpace() throws Exception
    {
        HatSpec tower = specs().get("specs/rare/sample_tower.json");
        List<HatBuilder.Built> built = HatBuilder.build(tower, lang());
        TblProject p = built.getFirst().project();
        assertEquals(List.of("hats-rarity:RARE", "hats-pool:sample_tower", "hats-worth:0",
                "hats-description:A test hat with parents, rotation and an accessory.", "hats-lang-key:hats_port.hat.sample_tower"), p.notes());
        TblPart base = p.parts().getFirst();
        TblBox box = base.boxes().getFirst();
        // from (-4, 0, -4), size 8x2x8 -> pos (-4, -(0+2), -(-4+8)) = (-4, -2, -4)
        assertEquals(-4F, box.posX());
        assertEquals(-2F, box.posY());
        assertEquals(-4F, box.posZ());
        TblPart wall = base.children().getFirst();
        assertEquals(-2F, wall.rotPY()); // pivot y 2 (up) -> model -2 (Y down)
        TblPart spire = wall.children().stream().filter(c -> c.name().equals("roof")).findFirst().orElseThrow().children().getFirst();
        assertEquals(0F, spire.rotAX());
        assertEquals(-45F, spire.rotAY());
        assertEquals(List.of("hats-accessory:Sample Tower", "hats-rarity:RARE", "hats-lang-key:hats_port.hat.sample_tower_bird"),
                built.get(1).project().notes());
    }

    /**
     * Face pixels land where 26.3 ModelPart.Cube reads them: for texture offset (u, v) and size w x h x d, the front
     * (-Z in model space) is at (u+d, v+d), the top at (u+d, v), the bottom at (u+d+w, v) mirrored, -x at (u, v+d),
     * +x at (u+d+w, v+d) and the back at (u+2d+w, v+d).
     */
    @Test
    void facesUseMinecraftBoxUvLayout()
    {
        HatSpec.CubeSpec cube = new HatSpec.CubeSpec("c", null, null, new float[] { 0, 0, 0 }, new int[] { 3, 2, 4 }, null, null, null, null, null);
        Map<String, int[]> expected = Map.of("front", new int[] { 4, 4 }, "up", new int[] { 4, 0 }, "down", new int[] { 7, 0 },
                "left", new int[] { 0, 4 }, "right", new int[] { 7, 4 }, "back", new int[] { 11, 4 });
        Map<String, int[]> got = new HashMap<>();
        for(SpecSpace.Face f : SpecSpace.faces(cube, 0, 0))
        {
            got.put(f.name(), new int[] { f.texX(), f.texY() });
        }
        expected.forEach((face, xy) -> assertArrayEquals(xy, got.get(face), face));
        SpecSpace.Face down = SpecSpace.faces(cube, 0, 0).stream().filter(f -> f.name().equals("down")).findFirst().orElseThrow();
        assertEquals(9, down.texPixelX(0)); // mirrored: column 0 (+x seen from below) is the texture's right edge
        assertArrayEquals(new int[] { 14, 6 }, SpecSpace.netSize(cube));
    }

    @Test
    void validatorReportsBrokenSpecs() throws Exception
    {
        Map<String, HatSpec> specs = new HashMap<>(specs());
        HatSpec good = specs.get("specs/common/sample_bucket.json");
        List<HatSpec.CubeSpec> cubes = new ArrayList<>(good.cubes());
        cubes.add(new HatSpec.CubeSpec("far", "nobody", null, new float[] { 30, 0, 0 }, new int[] { 1, 0, 1 }, null, null, null,
                new HatSpec.FaceSpec("solid", List.of("z"), null, null, null, null, null), null));
        specs.put("specs/common/sample_bucket.json", new HatSpec(good.id(), "mythic", good.pools(), good.worth(), "wrong.key",
                good.descriptionKey(), good.texture(), cubes, null));
        String all = String.join("\n", HatValidator.validate(specs, lang(), Set.of("sample tower")));
        assertTrue(all.contains("unknown tier 'mythic'"), all);
        specs.put("specs/common/sample_bucket.json", new HatSpec(good.id(), good.tier(), good.pools(), good.worth(), "wrong.key",
                good.descriptionKey(), good.texture(), cubes, null));
        all = String.join("\n", HatValidator.validate(specs, lang(), Set.of("sample tower")));
        assertTrue(all.contains("lang key must be hats_port.hat.sample_bucket"), all);
        assertTrue(all.contains("size must be three whole numbers >= 1"), all);
        assertTrue(all.contains("already a bundled hat"), all);
    }

    @Test
    void validatorChecksBoundsParentsAndColours() throws Exception
    {
        HatSpec good = specs().get("specs/common/sample_bucket.json");
        HatSpec.FaceSpec missingColour = new HatSpec.FaceSpec("solid", List.of("z"), null, null, null, null, null);
        List<HatSpec.CubeSpec> cubes = List.of(
                new HatSpec.CubeSpec("a", "b", null, new float[] { 30, 0, 0 }, new int[] { 1, 1, 1 }, null, null, null, missingColour, null),
                new HatSpec.CubeSpec("b", "a", null, new float[] { 0, 0, 0 }, new int[] { 1, 1, 1 }, null, null, null, good.cubes().getFirst().fill(), null));
        HatSpec bad = new HatSpec(good.id(), good.tier(), null, null, good.nameKey(), good.descriptionKey(), good.texture(), cubes, null);
        String all = String.join("\n", HatValidator.validate(Map.of("specs/common/sample_bucket.json", bad), lang(), Set.of()));
        assertTrue(all.contains("circular parent chain"), all);
        assertTrue(all.contains("colour 'z' is not in the palette"), all);
        HatSpec far = new HatSpec(good.id(), good.tier(), null, null, good.nameKey(), good.descriptionKey(), good.texture(),
                List.of(new HatSpec.CubeSpec("a", null, null, new float[] { 30, 0, 0 }, new int[] { 1, 1, 1 }, null, null, null, good.cubes().getFirst().fill(), null)), null);
        all = String.join("\n", HatValidator.validate(Map.of("specs/common/sample_bucket.json", far), lang(), Set.of()));
        assertTrue(all.contains("outside the allowed box"), all);
    }

    @Test
    void previewDrawsTheHatAboveTheHead(@TempDir Path out) throws Exception
    {
        HatsData.preview(specs(), lang(), out);
        BufferedImage front = ImageIO.read(Files.newInputStream(out.resolve("common/sample_bucket.png")));
        assertEquals(512, front.getWidth());
        // FRONT view (right half): the crown's front stripes alternate a/w rows just above the head top
        int cx = 256 + 128;
        int headTop = (int)(HatPreview.SIZE * 0.62);
        int stripe1 = front.getRGB(cx, headTop - (int)(HatPreview.SCALE * 1.5)) & 0xFFFFFF;
        int stripe2 = front.getRGB(cx, headTop - (int)(HatPreview.SCALE * 2.5)) & 0xFFFFFF;
        assertTrue(stripe1 != stripe2, "front stripes should alternate");
        assertTrue(Files.exists(out.resolve("sheet_rare.png")));
        BufferedImage pixelsUnderHead = front.getSubimage(256, headTop + 2, 256, 1);
        assertTrue(pixelsUnderHead.getRGB(128, 0) != HatsData.PREVIEW_BACKGROUND, "the reference head is drawn");
        assertTrue(new ByteArrayInputStream(Files.readAllBytes(out.resolve("sheet_common.png"))).available() > 0);
    }
}
