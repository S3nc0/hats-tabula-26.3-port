/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.util;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class IOUtil
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    private IOUtil() {}

    //in part from https://stackoverflow.com/questions/1976007/what-characters-are-forbidden-in-windows-and-linux-directory-names
    public static boolean isStringFileSafe(String s)
    {
        if(s == null)
        {
            return false;
        }
        String[] invalidChars = new String[] { "\\", "/", ":", "*", "?", "\"", "<", ">", "|" };
        for(String c : invalidChars)
        {
            if(s.contains(c))
            {
                return false;
            }
        }
        String[] invalidNames = new String[] {
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
        };
        for(String invalidName : invalidNames)
        {
            String sUpperCase = s.toUpperCase(Locale.ROOT);
            if(sUpperCase.contains(".") && sUpperCase.substring(0, sUpperCase.indexOf(".")).equals(invalidName) || sUpperCase.equals(invalidName))
            {
                return false;
            }
        }
        return !(s.isEmpty() || s.endsWith(".") || s.endsWith(" "));
    }

    public static void renameFilesToLowerCaseInDir(Path dir)
    {
        try(Stream<Path> files = Files.list(dir))
        {
            files.forEach(path -> {
                if(Files.isDirectory(path))
                {
                    renameFilesToLowerCaseInDir(path);
                }
                else if(!path.getFileName().toString().equals(path.getFileName().toString().toLowerCase(Locale.ROOT)))
                {
                    Path newPath = dir.resolve(path.getFileName().toString().toLowerCase(Locale.ROOT));
                    try
                    {
                        Files.move(path, newPath, StandardCopyOption.REPLACE_EXISTING);
                        LOGGER.info("Renaming {} to {}", path, newPath);
                    }
                    catch(IOException e)
                    {
                        LOGGER.error("Failed to rename {} to {}", path, newPath, e);
                    }
                }
            });
        }
        catch(IOException e)
        {
            LOGGER.error("Error accessing dir {}!", dir, e);
        }
    }

    public static int extractFiles(@NotNull Path dir, @NotNull InputStream inputStream, boolean overwrite) throws IOException
    {
        int i = 0;
        Path normalizedDir = dir.toAbsolutePath().normalize();
        if(!Files.exists(normalizedDir))
        {
            Files.createDirectories(normalizedDir);
        }
        try(ZipInputStream zipStream = new ZipInputStream(inputStream))
        {
            ZipEntry entry;

            while((entry = zipStream.getNextEntry()) != null)
            {
                Path path = normalizedDir.resolve(entry.getName()).normalize();
                if(!path.startsWith(normalizedDir))
                {
                    throw new IOException("Zip entry is outside of target dir: " + entry.getName());
                }
                if(!overwrite && Files.exists(path) && Files.size(path) > 3L) //check if there are at least some bytes written so we know the file isn't empty
                {
                    continue;
                }

                if(entry.isDirectory())
                {
                    if(!Files.exists(path))
                    {
                        Files.createDirectories(path);
                    }
                }
                else
                {
                    Path parent = path.getParent();
                    if(parent != null && !Files.exists(parent))
                    {
                        Files.createDirectories(parent);
                    }
                    try(OutputStream out = Files.newOutputStream(path))
                    {
                        byte[] buffer = new byte[8192];
                        int len;
                        while((len = zipStream.read(buffer)) != -1)
                        {
                            out.write(buffer, 0, len);
                        }

                        i++;
                    }
                }
            }
        }
        return i;
    }

    //function return true if the file is processed.
    public static int scourDirectoryForFiles(Path path, Function<Path, Boolean> fileFunction) throws IOException
    {
        if(!Files.exists(path))
        {
            Files.createDirectories(path);
        }

        int count = 0;
        try(Stream<Path> filesStream = Files.list(path))
        {
            List<Path> files = filesStream.toList();

            for(Path p : files)
            {
                if(Files.isDirectory(p))
                {
                    count += scourDirectoryForFiles(p, fileFunction);
                }
                else if(fileFunction.apply(p))
                {
                    count++;
                }
            }
        }
        return count;
    }

    /*
     * Taken from http://www.rgagnon.com/javadetails/java-0416.html
     * and http://www.rgagnon.com/javadetails/java-0596.html
     * Modified for use. Thanks!
     */
    static final byte[] HEX_CHAR_TABLE = { (byte)'0', (byte)'1', (byte)'2', (byte)'3', (byte)'4', (byte)'5', (byte)'6', (byte)'7', (byte)'8', (byte)'9', (byte)'a', (byte)'b', (byte)'c', (byte)'d', (byte)'e', (byte)'f' };

    private static byte[] createChecksum(File filename) throws Exception
    {
        try(InputStream fis = new FileInputStream(filename))
        {
            byte[] buffer = new byte[1024];
            MessageDigest complete = MessageDigest.getInstance("MD5");
            int numRead;
            do
            {
                numRead = fis.read(buffer);
                if(numRead > 0)
                {
                    complete.update(buffer, 0, numRead);
                }
            }
            while(numRead != -1);
            return complete.digest();
        }
    }

    public static String getMD5Checksum(File file)
    {
        try
        {
            byte[] b = createChecksum(file);
            return getHexString(b);
        }
        catch(Exception e)
        {
            LOGGER.warn("Failed to generate MD5 checksum for {}", file.getName());
            return null;
        }
    }

    private static String getHexString(byte[] raw)
    {
        byte[] hex = new byte[2 * raw.length];
        int index = 0;

        for(byte b : raw)
        {
            int v = b & 0xFF;
            hex[index++] = HEX_CHAR_TABLE[v >>> 4];
            hex[index++] = HEX_CHAR_TABLE[v & 0xF];
        }
        return new String(hex, StandardCharsets.US_ASCII);
    }

    //compresses a string using gzip
    public static byte[] compress(String string) throws IOException
    {
        byte[] utf8Bytes = string.getBytes(StandardCharsets.UTF_8);
        try(ByteArrayOutputStream os = new ByteArrayOutputStream(utf8Bytes.length))
        {
            try(GZIPOutputStream gos = new GZIPOutputStream(os))
            {
                gos.write(utf8Bytes);
            }
            return os.toByteArray();
        }
    }

    //decompressed a byte array to a string using gzip
    public static String decompress(byte[] compressed) throws IOException
    {
        final int BUFFER_SIZE = 32;
        try(ByteArrayInputStream is = new ByteArrayInputStream(compressed);
            GZIPInputStream gis = new GZIPInputStream(is, BUFFER_SIZE);
            ByteArrayOutputStream out = new ByteArrayOutputStream())
        {
            byte[] data = new byte[BUFFER_SIZE];
            int bytesRead;
            while((bytesRead = gis.read(data)) != -1)
            {
                out.write(data, 0, bytesRead);
            }
            return out.toString(StandardCharsets.UTF_8);
        }
    }
}
