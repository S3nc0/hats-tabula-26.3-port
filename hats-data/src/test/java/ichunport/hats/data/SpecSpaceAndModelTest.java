/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.HatSpec.FaceSpec;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies SpecSpace geometry, HatBuilder .tbl transforms, and per-face UV orientation directly against
 * Minecraft 26.3 ModelPart / ModelPart.Cube / ModelPart.Polygon math.
 */
class SpecSpaceAndModelTest
{
    /**
     * A cube with a 3-axis rotation, non-zero pivot, inflate, and a rotated/pivoted parent: the corners computed by
     * SpecSpace must equal those obtained by building the .tbl with HatBuilder and applying Minecraft's ModelPart
     * math (rotP/16, Quaternionf.rotationZYX on rotA, pos/dim/expand), converted back to spec space.
     */
    @Test
    void threeAxisRotatedChildCubeMatchesMinecraftModelPartMath()
    {
        CubeSpec parent = new CubeSpec(
                "parent", null,
                new float[] { 1.5F, 2.0F, -1.0F },
                new float[] { -2.0F, 0.0F, -2.0F },
                new int[] { 4, 3, 4 },
                new float[] { 17.5F, -28.0F, 11.25F },
                null, 0.25F,
                new FaceSpec("solid", List.of("a"), null, null, null, null, null),
                null
        );
        CubeSpec child = new CubeSpec(
                "child", "parent",
                new float[] { -1.25F, 3.5F, 2.25F },
                new float[] { -1.0F, 0.5F, -2.0F },
                new int[] { 5, 3, 4 },
                new float[] { -33.0F, 41.5F, -19.75F },
                null, 0.5F,
                new FaceSpec("solid", List.of("a"), null, null, null, null, null),
                null
        );
        HatSpec spec = new HatSpec(
                "rot_test", "common", null, null,
                "hats_port.hat.rot_test", "hats_port.hat.rot_test.desc",
                new HatSpec.TextureSpec(64, 32, Map.of("a", "#AA5522")),
                List.of(parent, child),
                null
        );
        Map<String, String> lang = Map.of(
                "hats_port.hat.rot_test", "Rot Test",
                "hats_port.hat.rot_test.desc", "Rotation verification."
        );

        TblProject project = HatBuilder.build(spec, lang).getFirst().project();
        TblPart tblParent = project.parts().getFirst();
        TblPart tblChild = tblParent.children().getFirst();
        TblBox tblBox = tblChild.boxes().getFirst();

        // Minecraft ModelPart.translateAndRotate for parent then child (in blocks, 16 px = 1 block)
        Mat4 mcWorld = Mat4.identity()
                .mul(modelPartMatrix(tblParent))
                .mul(modelPartMatrix(tblChild));

        // Minecraft ModelPart.Cube vertices (ModelPart.java:267-286)
        float minX = tblBox.posX() - tblBox.expandX();
        float minY = tblBox.posY() - tblBox.expandY();
        float minZ = tblBox.posZ() - tblBox.expandZ();
        float maxX = tblBox.posX() + tblBox.dimX() + tblBox.expandX();
        float maxY = tblBox.posY() + tblBox.dimY() + tblBox.expandY();
        float maxZ = tblBox.posZ() + tblBox.dimZ() + tblBox.expandZ();

        double[][] mcCornersInSpec = new double[8][];
        float[][] rawMcVertices = {
                { minX, minY, minZ }, { maxX, minY, minZ }, { maxX, maxY, minZ }, { minX, maxY, minZ },
                { minX, minY, maxZ }, { maxX, minY, maxZ }, { maxX, maxY, maxZ }, { minX, maxY, maxZ }
        };
        for(int i = 0; i < 8; i++)
        {
            double[] worldBlocks = mcWorld.transform(
                    rawMcVertices[i][0] / 16.0,
                    rawMcVertices[i][1] / 16.0,
                    rawMcVertices[i][2] / 16.0
            );
            // Convert back from Minecraft world blocks (Y down, -Z front) to spec pixels (Y up, +Z front)
            mcCornersInSpec[i] = new double[] {
                    worldBlocks[0] * 16.0,
                    -worldBlocks[1] * 16.0,
                    -worldBlocks[2] * 16.0
            };
        }

        // SpecSpace world corners for all 6 faces of the child cube
        SpecSpace.Mat specWorld = SpecSpace.transforms(spec.cubes()).get("child");
        for(SpecSpace.Face face : SpecSpace.faces(child, 0, 0))
        {
            for(double[] localCorner : face.corners())
            {
                double[] specPt = specWorld.apply(localCorner[0], localCorner[1], localCorner[2]);
                boolean matched = false;
                for(double[] mcPt : mcCornersInSpec)
                {
                    if(Math.abs(specPt[0] - mcPt[0]) < 1e-4
                            && Math.abs(specPt[1] - mcPt[1]) < 1e-4
                            && Math.abs(specPt[2] - mcPt[2]) < 1e-4)
                    {
                        matched = true;
                        break;
                    }
                }
                assertTrue(matched, "SpecSpace corner on face " + face.name() + " did not match any MC ModelPart corner");
            }
        }
    }

    /**
     * Paints every face with a 'pixels' pattern where all 4 corners of all 6 faces have distinct colours, then samples
     * the generated PNG at the exact UV coordinates that ModelPart.Cube + ModelPart.Polygon assign to each vertex
     * (including the inverted/mirrored UP/down face) and verifies every corner colour matches.
     */
    @Test
    void everyFacePixelOrientationMatchesModelPartPolygonUvs() throws Exception
    {
        // Asymmetric size w=5, h=4, d=3 so width/height/depth swaps are impossible to hide.
        int w = 5, h = 4, d = 3;
        Map<String, String> palette = new LinkedHashMap<>();
        String keys = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        for(int i = 0; i < 25; i++)
        {
            // Distinct opaque ARGB colours encoded cleanly in RGB
            palette.put(String.valueOf(keys.charAt(i)), String.format("#%02X%02X%02X", 10 + i * 9, 250 - i * 8, 40 + (i * 17) % 200));
        }

        // Each face gets 4 unique corner keys: [TL, TR, BR, BL], with '.'/X fill elsewhere.
        Map<String, FaceSpec> faceSpecs = new LinkedHashMap<>();
        Map<String, int[]> expectedCornerArgb = new LinkedHashMap<>();
        String[] faceNames = SpecSpace.FACES;
        int[][] faceSizes = { { w, d }, { w, d }, { w, h }, { w, h }, { d, h }, { d, h } };
        for(int f = 0; f < faceNames.length; f++)
        {
            String tl = String.valueOf(keys.charAt(f * 4));
            String tr = String.valueOf(keys.charAt(f * 4 + 1));
            String br = String.valueOf(keys.charAt(f * 4 + 2));
            String bl = String.valueOf(keys.charAt(f * 4 + 3));
            int fw = faceSizes[f][0], fh = faceSizes[f][1];
            List<String> rows = buildCornerPattern(fw, fh, tl, tr, br, bl, "Y");
            faceSpecs.put(faceNames[f], new FaceSpec("pixels", null, null, null, rows, null, null));
            expectedCornerArgb.put(faceNames[f], new int[] {
                    parseHex(palette.get(tl)),
                    parseHex(palette.get(tr)),
                    parseHex(palette.get(br)),
                    parseHex(palette.get(bl))
            });
        }

        CubeSpec cube = new CubeSpec(
                "box", null, null,
                new float[] { -2, 1, -1 }, new int[] { w, h, d },
                null, new int[] { 7, 5 }, null, null, faceSpecs
        );
        HatSpec spec = new HatSpec(
                "uv_orient", "common", null, null,
                "hats_port.hat.uv_orient", "hats_port.hat.uv_orient.desc",
                new HatSpec.TextureSpec(64, 32, palette),
                List.of(cube), null
        );
        Map<String, String> lang = Map.of(
                "hats_port.hat.uv_orient", "UV Orient",
                "hats_port.hat.uv_orient.desc", "Tests per-face pixel orientation."
        );

        HatBuilder.Built built = HatBuilder.build(spec, lang).getFirst();
        BufferedImage tex = ImageIO.read(new ByteArrayInputStream(built.project().texture().bytes()));
        assertNotNull(tex);

        TblBox tblBox = built.project().parts().getFirst().boxes().getFirst();
        float x0 = tblBox.posX();
        float y0 = tblBox.posY();
        float z0 = tblBox.posZ();
        float x1 = x0 + tblBox.dimX();
        float y1 = y0 + tblBox.dimY();
        float z1 = z0 + tblBox.dimZ();

        // ModelPart.Cube vertices (ModelPart.java:279-286)
        double[] t0 = { x0, y0, z0 }, t1 = { x1, y0, z0 }, t2 = { x1, y1, z0 }, t3 = { x0, y1, z0 };
        double[] l0 = { x0, y0, z1 }, l1 = { x1, y0, z1 }, l2 = { x1, y1, z1 }, l3 = { x0, y1, z1 };

        int u = tblBox.texOffX(), v = tblBox.texOffY();
        float u0 = u;
        float u1 = u + d;
        float u2 = u + d + w;
        float u22 = u + d + w + w;
        float u3 = u + d + w + d;
        float u4 = u + d + w + d + w;
        float v0 = v;
        float v1 = v + d;
        float v2 = v + d + h;

        // ModelPart.Cube polygons (ModelPart.java:297-319) mapped to SpecSpace face names
        record McPolygon(String specFace, double[][] verts, float argU0, float argV0, float argU1, float argV1) {}
        List<McPolygon> polygons = List.of(
                new McPolygon("up", new double[][] { l1, l0, t0, t1 }, u1, v0, u2, v1),     // Direction.DOWN
                new McPolygon("down", new double[][] { t2, t3, l3, l2 }, u2, v1, u22, v0),  // Direction.UP (mirrored)
                new McPolygon("left", new double[][] { t0, l0, l3, t3 }, u0, v1, u1, v2),   // Direction.WEST
                new McPolygon("front", new double[][] { t1, t0, t3, t2 }, u1, v1, u2, v2),  // Direction.NORTH
                new McPolygon("right", new double[][] { l1, t1, t2, l2 }, u2, v1, u3, v2),  // Direction.EAST
                new McPolygon("back", new double[][] { l0, l1, l2, l3 }, u3, v1, u4, v2)    // Direction.SOUTH
        );

        Map<String, SpecSpace.Face> specFaces = new LinkedHashMap<>();
        for(SpecSpace.Face sf : SpecSpace.faces(cube, u, v))
        {
            specFaces.put(sf.name(), sf);
        }

        for(McPolygon poly : polygons)
        {
            // ModelPart.Polygon UV assignment (ModelPart.java:361-364)
            float[] vu = { poly.argU1, poly.argU0, poly.argU0, poly.argU1 };
            float[] vv = { poly.argV0, poly.argV0, poly.argV1, poly.argV1 };
            float centerU = (poly.argU0 + poly.argU1) / 2.0F;
            float centerV = (poly.argV0 + poly.argV1) / 2.0F;

            SpecSpace.Face sf = specFaces.get(poly.specFace);
            int[] expectedCorners = expectedCornerArgb.get(poly.specFace);
            int matchedMask = 0;

            for(int vi = 0; vi < 4; vi++)
            {
                // Convert MC vertex to spec space (x, -y, -z) and identify which SpecSpace corner [0..3] = [TL,TR,BR,BL] it is
                double sx = poly.verts[vi][0];
                double sy = -poly.verts[vi][1];
                double sz = -poly.verts[vi][2];
                int cornerIdx = -1;
                for(int c = 0; c < 4; c++)
                {
                    double[] sc = sf.corners()[c];
                    if(Math.abs(sx - sc[0]) < 1e-5 && Math.abs(sy - sc[1]) < 1e-5 && Math.abs(sz - sc[2]) < 1e-5)
                    {
                        cornerIdx = c;
                        break;
                    }
                }
                assertTrue(cornerIdx >= 0, "Vertex " + vi + " on " + poly.specFace + " did not match any SpecSpace corner");
                matchedMask |= (1 << cornerIdx);

                // Sample 0.5 texel inward from the polygon vertex UV toward the polygon center
                int texX = (int)Math.floor(vu[vi] + Math.signum(centerU - vu[vi]) * 0.5F);
                int texY = (int)Math.floor(vv[vi] + Math.signum(centerV - vv[vi]) * 0.5F);
                int actualArgb = tex.getRGB(texX, texY);
                assertEquals(expectedCorners[cornerIdx], actualArgb,
                        "Corner " + cornerIdx + " mismatch on face '" + poly.specFace + "' at tex (" + texX + "," + texY + ")");
            }
            assertEquals(0b1111, matchedMask, "All 4 corners must be matched for face " + poly.specFace);
        }
    }

    private static List<String> buildCornerPattern(int fw, int fh, String tl, String tr, String br, String bl, String mid)
    {
        java.util.ArrayList<String> rows = new java.util.ArrayList<>(fh);
        for(int r = 0; r < fh; r++)
        {
            StringBuilder sb = new StringBuilder(fw);
            for(int c = 0; c < fw; c++)
            {
                if(r == 0 && c == 0) sb.append(tl);
                else if(r == 0 && c == fw - 1) sb.append(tr);
                else if(r == fh - 1 && c == fw - 1) sb.append(br);
                else if(r == fh - 1 && c == 0) sb.append(bl);
                else sb.append(mid);
            }
            rows.add(sb.toString());
        }
        return rows;
    }

    private static int parseHex(String hex)
    {
        return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
    }

    /** Exact JOML Matrix4f translation * Quaternionf.rotationZYX(zRot, yRot, xRot) from ModelPart.translateAndRotate. */
    private static Mat4 modelPartMatrix(TblPart part)
    {
        double tx = part.rotPX() / 16.0;
        double ty = part.rotPY() / 16.0;
        double tz = part.rotPZ() / 16.0;
        double x = Math.toRadians(part.rotAX());
        double y = Math.toRadians(part.rotAY());
        double z = Math.toRadians(part.rotAZ());

        // JOML Quaternionf.rotationZYX(z, y, x)
        double sx = Math.sin(x * 0.5), cx = Math.cos(x * 0.5);
        double sy = Math.sin(y * 0.5), cy = Math.cos(y * 0.5);
        double sz = Math.sin(z * 0.5), cz = Math.cos(z * 0.5);
        double qx = sx * cy * cz - cx * sy * sz;
        double qy = cx * sy * cz + sx * cy * sz;
        double qz = cx * cy * sz - sx * sy * cz;
        double qw = cx * cy * cz + sx * sy * sz;

        double xx = qx * qx, yy = qy * qy, zz = qz * qz;
        double xy = qx * qy, xz = qx * qz, yz = qy * qz;
        double wx = qw * qx, wy = qw * qy, wz = qw * qz;

        return new Mat4(new double[] {
                1 - 2 * (yy + zz), 2 * (xy - wz),     2 * (xz + wy),     tx,
                2 * (xy + wz),     1 - 2 * (xx + zz), 2 * (yz - wx),     ty,
                2 * (xz - wy),     2 * (yz + wx),     1 - 2 * (xx + yy), tz,
                0,                 0,                 0,                 1
        });
    }

    private record Mat4(double[] m)
    {
        static Mat4 identity()
        {
            return new Mat4(new double[] { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1 });
        }

        Mat4 mul(Mat4 o)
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
            return new Mat4(r);
        }

        double[] transform(double x, double y, double z)
        {
            return new double[] {
                    m[0] * x + m[1] * y + m[2] * z + m[3],
                    m[4] * x + m[5] * y + m[6] * z + m[7],
                    m[8] * x + m[9] * y + m[10] * z + m[11]
            };
        }
    }
}
