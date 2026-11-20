/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IOUtilTest
{
    @TempDir
    Path tempDir;

    @Test
    void testIsStringFileSafe()
    {
        assertTrue(IOUtil.isStringFileSafe("top_hat.tbl"));
        assertTrue(IOUtil.isStringFileSafe("MyHat-2026"));

        assertFalse(IOUtil.isStringFileSafe(null));
        assertFalse(IOUtil.isStringFileSafe(""));
        assertFalse(IOUtil.isStringFileSafe("trailing_dot."));
        assertFalse(IOUtil.isStringFileSafe("trailing_space "));
        assertFalse(IOUtil.isStringFileSafe("bad/slash"));
        assertFalse(IOUtil.isStringFileSafe("bad\\backslash"));
        assertFalse(IOUtil.isStringFileSafe("bad:colon"));
        assertFalse(IOUtil.isStringFileSafe("bad*star"));
        assertFalse(IOUtil.isStringFileSafe("bad?question"));
        assertFalse(IOUtil.isStringFileSafe("bad\"quote"));
        assertFalse(IOUtil.isStringFileSafe("bad<lt"));
        assertFalse(IOUtil.isStringFileSafe("bad>gt"));
        assertFalse(IOUtil.isStringFileSafe("bad|pipe"));

        // Windows reserved names
        assertFalse(IOUtil.isStringFileSafe("CON"));
        assertFalse(IOUtil.isStringFileSafe("con.tbl"));
        assertFalse(IOUtil.isStringFileSafe("PRN"));
        assertFalse(IOUtil.isStringFileSafe("AUX"));
        assertFalse(IOUtil.isStringFileSafe("NUL"));
        assertFalse(IOUtil.isStringFileSafe("COM1"));
        assertFalse(IOUtil.isStringFileSafe("LPT9.txt"));
    }

    @Test
    void testCompressAndDecompressRoundTrip() throws IOException
    {
        String original = "Hat model JSON payload with UTF-8: 帽子 & Café \n".repeat(25);
        byte[] compressed = IOUtil.compress(original);
        assertNotNull(compressed);
        assertTrue(compressed.length > 0);

        String decompressed = IOUtil.decompress(compressed);
        assertEquals(original, decompressed);
    }

    @Test
    void testMd5Checksum() throws IOException
    {
        Path file = tempDir.resolve("checksum_test.txt");
        Files.writeString(file, "hello world", StandardCharsets.UTF_8);

        String md5 = IOUtil.getMD5Checksum(file.toFile());
        assertEquals("5eb63bbbe01eeed093cb22bb8f5acdc3", md5);

        assertNull(IOUtil.getMD5Checksum(tempDir.resolve("missing.txt").toFile()));
    }

    @Test
    void testExtractFilesAndScourDirectory() throws IOException
    {
        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try(ZipOutputStream zos = new ZipOutputStream(zipBytes))
        {
            zos.putNextEntry(new ZipEntry("hat_one.tbl"));
            zos.write("hat_one_content".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("nested/hat_two.tbl"));
            zos.write("hat_two_content".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        Path extractDir = tempDir.resolve("extracted");
        int extractedCount = IOUtil.extractFiles(extractDir, new ByteArrayInputStream(zipBytes.toByteArray()), true);
        assertEquals(2, extractedCount);
        assertEquals("hat_one_content", Files.readString(extractDir.resolve("hat_one.tbl"), StandardCharsets.UTF_8));
        assertEquals("hat_two_content", Files.readString(extractDir.resolve("nested/hat_two.tbl"), StandardCharsets.UTF_8));

        // With overwrite = false, existing non-empty files should not be overwritten
        int skippedCount = IOUtil.extractFiles(extractDir, new ByteArrayInputStream(zipBytes.toByteArray()), false);
        assertEquals(0, skippedCount);

        List<String> discovered = new ArrayList<>();
        int scoured = IOUtil.scourDirectoryForFiles(extractDir, p -> {
            if(p.getFileName().toString().endsWith(".tbl"))
            {
                discovered.add(p.getFileName().toString());
                return true;
            }
            return false;
        });
        assertEquals(2, scoured);
        assertTrue(discovered.contains("hat_one.tbl"));
        assertTrue(discovered.contains("hat_two.tbl"));
    }

    @Test
    void testExtractFilesRejectsZipSlip() throws IOException
    {
        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try(ZipOutputStream zos = new ZipOutputStream(zipBytes))
        {
            zos.putNextEntry(new ZipEntry("../../evil.txt"));
            zos.write("pwned".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        Path extractDir = tempDir.resolve("safe_extract");
        assertThrows(IOException.class, () ->
            IOUtil.extractFiles(extractDir, new ByteArrayInputStream(zipBytes.toByteArray()), true)
        );
    }

    @Test
    void testEntityHelperWrap()
    {
        assertEquals(5, EntityHelper.wrap(5, 0, 10));
        assertEquals(0, EntityHelper.wrap(11, 0, 10));
        assertEquals(10, EntityHelper.wrap(-1, 0, 10));
    }
}
