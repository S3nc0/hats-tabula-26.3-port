package ichunport.tabula.format;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Defensive, zero-exception reader for Tabula {@code .tbl} v5 archives.
 * Round-trip is lossless for {@code model.json} and {@code texture.png} only; any other ZIP entries are dropped with a warning.
 */
public final class TblReader {

    private static final long TECHNE_DEFAULT_WHITE_PIXEL_CRC = 0xf970c898L;

    private static final byte[] PNG_SIGNATURE = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private static final Set<String> KNOWN_ROOT_KEYS = Set.of(
            "author",
            "projVersion",
            "notes",
            "scaleX",
            "scaleY",
            "scaleZ",
            "texWidth",
            "texHeight",
            "textureFile",
            "textureFileMd5",
            "parts",
            "partCountProjectLife",
            "identifier",
            "name"
    );

    private static final Set<String> KNOWN_PART_KEYS = Set.of(
            "notes",
            "texWidth",
            "texHeight",
            "matchProject",
            "texOffX",
            "texOffY",
            "rotPX",
            "rotPY",
            "rotPZ",
            "rotAX",
            "rotAY",
            "rotAZ",
            "mirror",
            "showModel",
            "boxes",
            "children",
            "identifier",
            "name"
    );

    private static final Set<String> KNOWN_BOX_KEYS = Set.of(
            "posX",
            "posY",
            "posZ",
            "dimX",
            "dimY",
            "dimZ",
            "expandX",
            "expandY",
            "expandZ",
            "texOffX",
            "texOffY",
            "identifier",
            "name"
    );

    private TblReader() {
    }

    /**
     * Reads a {@code .tbl} file from a {@link Path} using {@link TblLimits#DEFAULT}.
     * Never throws any exception or error for bad input (rethrows {@link VirtualMachineError} except {@link StackOverflowError}).
     */
    public static TblReadResult read(Path path) {
        return read(path, TblLimits.DEFAULT);
    }

    /**
     * Reads a {@code .tbl} file from a {@link Path} using custom {@link TblLimits}.
     * Never throws any exception or error for bad input (rethrows {@link VirtualMachineError} except {@link StackOverflowError}).
     */
    public static TblReadResult read(Path path, TblLimits limits) {
        if (path == null) {
            return new TblReadResult.Failed("path is null");
        }
        if (limits == null) {
            return new TblReadResult.Failed("limits is null");
        }
        String sourceName = path.toString();
        try {
            if (!Files.exists(path)) {
                return new TblReadResult.Failed(sourceName + ": file does not exist");
            }
            if (Files.isDirectory(path)) {
                return new TblReadResult.Failed(sourceName + ": path is a directory");
            }
            try (InputStream in = Files.newInputStream(path)) {
                return read(in, sourceName, limits);
            }
        } catch (StackOverflowError soe) {
            return new TblReadResult.Failed(sourceName + ": " + describeThrowable(soe));
        } catch (VirtualMachineError vme) {
            throw vme;
        } catch (Throwable t) {
            return new TblReadResult.Failed(sourceName + ": " + describeThrowable(t));
        }
    }

    /**
     * Reads a {@code .tbl} stream using {@link TblLimits#DEFAULT}.
     * Never throws any exception or error for bad input (rethrows {@link VirtualMachineError} except {@link StackOverflowError}).
     */
    public static TblReadResult read(InputStream in, String sourceName) {
        return read(in, sourceName, TblLimits.DEFAULT);
    }

    /**
     * Reads a {@code .tbl} stream using custom {@link TblLimits}.
     * Never throws any exception or error for bad input (rethrows {@link VirtualMachineError} except {@link StackOverflowError}).
     */
    public static TblReadResult read(InputStream in, String sourceName, TblLimits limits) {
        String src = sourceName != null ? sourceName : "<stream>";
        if (in == null) {
            return new TblReadResult.Failed(src + ": input stream is null");
        }
        if (limits == null) {
            return new TblReadResult.Failed(src + ": limits is null");
        }
        try {
            return readInternal(in, src, limits);
        } catch (ValidationException ve) {
            return new TblReadResult.Failed(src + ": " + ve.getMessage());
        } catch (StackOverflowError soe) {
            return new TblReadResult.Failed(src + ": " + describeThrowable(soe));
        } catch (VirtualMachineError vme) {
            throw vme;
        } catch (Throwable t) {
            return new TblReadResult.Failed(src + ": " + describeThrowable(t));
        }
    }

    private static TblReadResult readInternal(InputStream in, String sourceName, TblLimits limits) throws IOException {
        byte[] firstFour = in.readNBytes(4);
        if (firstFour.length < 4
                || firstFour[0] != 0x50
                || firstFour[1] != 0x4B
                || (firstFour[2] != 0x03 && firstFour[2] != 0x05 && firstFour[2] != 0x07)
                || (firstFour[3] != 0x04 && firstFour[3] != 0x06 && firstFour[3] != 0x08)) {
            return new TblReadResult.Failed(sourceName + ": not a valid ZIP archive (missing PK magic signature)");
        }

        InputStream combined = new PrependInputStream(firstFour, in);
        ZipInputStream zis = new ZipInputStream(combined, StandardCharsets.UTF_8);

        int entryCount = 0;
        long totalBytes = 0;
        byte[] modelJsonBytes = null;
        byte[] texturePngBytes = null;
        List<String> warnings = new ArrayList<>();

        byte[] buffer = new byte[8192];
        ZipEntry entry;
        while ((entry = zis.getNextEntry()) != null) {
            entryCount++;
            if (entryCount > limits.maxEntries()) {
                return new TblReadResult.Failed(sourceName + ": ZIP entry count exceeds maximum allowed (" + limits.maxEntries() + ")");
            }

            String entryName = entry.getName();
            String zipSlipReason = validateEntryName(entryName);
            if (zipSlipReason != null) {
                return new TblReadResult.Failed(sourceName + ": invalid ZIP entry name '" + entryName + "' (" + zipSlipReason + ")");
            }

            // Stream and count actual uncompressed bytes; never trust entry.getSize()
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            long entryBytes = 0;
            int read;
            while ((read = zis.read(buffer)) != -1) {
                entryBytes += read;
                totalBytes += read;
                if (entryBytes > limits.maxEntryBytes()) {
                    return new TblReadResult.Failed(sourceName + ": ZIP entry '" + entryName + "' exceeds maximum uncompressed entry size (" + limits.maxEntryBytes() + " bytes)");
                }
                if (totalBytes > limits.maxTotalBytes()) {
                    return new TblReadResult.Failed(sourceName + ": total uncompressed archive size exceeds maximum allowed (" + limits.maxTotalBytes() + " bytes)");
                }
                baos.write(buffer, 0, read);
            }

            if (entry.isDirectory()) {
                continue;
            }

            byte[] content = baos.toByteArray();
            if (entryName.endsWith(".json")) {
                if ("model.json".equals(entryName) || modelJsonBytes == null) {
                    modelJsonBytes = content;
                }
            } else if (entryName.endsWith(".png")) {
                CRC32 crc = new CRC32();
                crc.update(content);
                if (crc.getValue() != TECHNE_DEFAULT_WHITE_PIXEL_CRC) {
                    if ("texture.png".equals(entryName) || texturePngBytes == null) {
                        texturePngBytes = content;
                    }
                } else {
                    warnings.add("Ignored legacy Techne 1x1 white placeholder texture entry: " + entryName);
                }
            } else if (entryName.equals("model.xml")) {
                return new TblReadResult.Failed(sourceName + ": legacy Techne model.xml format is not supported in v5 reader; legacy import is TAB-08, later");
            } else {
                warnings.add("Unexpected extra entry in .tbl archive (tampered): " + entryName);
            }
        }

        if (entryCount == 0) {
            return new TblReadResult.Failed(sourceName + ": empty or corrupt ZIP archive (0 entries)");
        }
        if (modelJsonBytes == null) {
            return new TblReadResult.Failed(sourceName + ": archive is missing model.json");
        }

        String jsonString = new String(modelJsonBytes, StandardCharsets.UTF_8);
        JsonElement rootElement = JsonParser.parseString(jsonString);
        if (rootElement == null || !rootElement.isJsonObject()) {
            return new TblReadResult.Failed(sourceName + ": model.json root is not a JSON object");
        }

        JsonObject root = rootElement.getAsJsonObject();

        // Check projVersion first
        int projVersion = getInt(root, "projVersion", "projVersion", 1);
        if (projVersion != TblProject.PROJ_VERSION) {
            return new TblReadResult.Failed("unsupported projVersion " + projVersion + "; legacy import is TAB-08, later");
        }

        String author = getString(root, "author", "author", "");
        List<String> notes = getStringList(root, "notes", "notes");

        float scaleX = getFiniteFloat(root, "scaleX", "scaleX", 1.0f);
        float scaleY = getFiniteFloat(root, "scaleY", "scaleY", 1.0f);
        float scaleZ = getFiniteFloat(root, "scaleZ", "scaleZ", 1.0f);
        if (scaleX <= 0.0f) {
            throw new ValidationException("scaleX must be positive, got " + scaleX);
        }
        if (scaleY <= 0.0f) {
            throw new ValidationException("scaleY must be positive, got " + scaleY);
        }
        if (scaleZ <= 0.0f) {
            throw new ValidationException("scaleZ must be positive, got " + scaleZ);
        }

        int texWidth = getInt(root, "texWidth", "texWidth", 64);
        int texHeight = getInt(root, "texHeight", "texHeight", 32);
        validateUvTextureDimensions(texWidth, texHeight, "texWidth", "texHeight", limits);

        String textureFile = getNullableString(root, "textureFile", "textureFile");
        String textureFileMd5 = getNullableString(root, "textureFileMd5", "textureFileMd5");
        int partCountProjectLife = getInt(root, "partCountProjectLife", "partCountProjectLife", 0);
        String identifier = getString(root, "identifier", "identifier", "");
        String name = getString(root, "name", "name", "");

        TreeCounter counter = new TreeCounter();
        List<TblPart> parts = parsePartsList(root, "parts", "parts", 1, limits, counter);

        Map<String, JsonElement> unknownRootFields = extractUnknownFields(root, KNOWN_ROOT_KEYS, "");

        TblTexture texture = null;
        if (texturePngBytes == null) {
            warnings.add("Missing texture.png in .tbl archive");
        } else {
            texture = parsePngTexture(texturePngBytes, limits);
            // Check if PNG aspect ratio or integer scaling differs from UV texWidth x texHeight
            boolean sameAspect = ((long) texture.width() * (long) texHeight) == ((long) texture.height() * (long) texWidth);
            boolean integerMultiple = (texture.width() % texWidth == 0)
                    && (texture.height() % texHeight == 0)
                    && (texture.width() / texWidth == texture.height() / texHeight)
                    && (texture.width() / texWidth >= 1);
            if (!sameAspect || !integerMultiple) {
                warnings.add("PNG dimensions (" + texture.width() + "x" + texture.height()
                        + ") are not an integer multiple with matching aspect ratio of model UV dimensions ("
                        + texWidth + "x" + texHeight + ")");
            }
        }

        TblProject project = new TblProject(
                author,
                projVersion,
                notes,
                scaleX,
                scaleY,
                scaleZ,
                texWidth,
                texHeight,
                textureFile,
                textureFileMd5,
                parts,
                partCountProjectLife,
                identifier,
                name,
                texture,
                unknownRootFields
        );

        return new TblReadResult.Ok(project, warnings);
    }

    private static List<TblPart> parsePartsList(
            JsonObject parentObj,
            String memberName,
            String path,
            int currentDepth,
            TblLimits limits,
            TreeCounter counter
    ) {
        if (!parentObj.has(memberName) || parentObj.get(memberName).isJsonNull()) {
            return List.of();
        }
        JsonElement el = parentObj.get(memberName);
        if (!el.isJsonArray()) {
            throw new ValidationException(path + ": expected JSON array");
        }
        JsonArray arr = el.getAsJsonArray();
        if (!arr.isEmpty() && currentDepth > limits.maxDepth()) {
            throw new ValidationException(path + ": part nesting depth " + currentDepth + " exceeds maximum allowed (" + limits.maxDepth() + ")");
        }
        List<TblPart> result = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            String partPath = path + "[" + i + "]";
            JsonElement item = arr.get(i);
            if (item == null || !item.isJsonObject()) {
                throw new ValidationException(partPath + ": expected JSON object for Part");
            }
            result.add(parsePart(item.getAsJsonObject(), partPath, currentDepth, limits, counter));
        }
        return result;
    }

    private static TblPart parsePart(
            JsonObject obj,
            String path,
            int currentDepth,
            TblLimits limits,
            TreeCounter counter
    ) {
        counter.increment(limits, path);

        List<String> notes = getStringList(obj, "notes", path + ".notes");
        int texWidth = getInt(obj, "texWidth", path + ".texWidth", 64);
        int texHeight = getInt(obj, "texHeight", path + ".texHeight", 32);
        validateUvTextureDimensions(texWidth, texHeight, path + ".texWidth", path + ".texHeight", limits);

        boolean matchProject = getBoolean(obj, "matchProject", path + ".matchProject", true);
        int texOffX = getInt(obj, "texOffX", path + ".texOffX", 0);
        int texOffY = getInt(obj, "texOffY", path + ".texOffY", 0);

        float rotPX = getFiniteFloat(obj, "rotPX", path + ".rotPX", 0.0f);
        float rotPY = getFiniteFloat(obj, "rotPY", path + ".rotPY", 0.0f);
        float rotPZ = getFiniteFloat(obj, "rotPZ", path + ".rotPZ", 0.0f);

        float rotAX = getFiniteFloat(obj, "rotAX", path + ".rotAX", 0.0f);
        float rotAY = getFiniteFloat(obj, "rotAY", path + ".rotAY", 0.0f);
        float rotAZ = getFiniteFloat(obj, "rotAZ", path + ".rotAZ", 0.0f);

        boolean mirror = getBoolean(obj, "mirror", path + ".mirror", false);
        boolean showModel = getBoolean(obj, "showModel", path + ".showModel", true);

        List<TblBox> boxes = parseBoxesList(obj, "boxes", path + ".boxes", limits, counter);
        List<TblPart> children = parsePartsList(obj, "children", path + ".children", currentDepth + 1, limits, counter);

        String identifier = getString(obj, "identifier", path + ".identifier", "");
        String name = getString(obj, "name", path + ".name", "");

        Map<String, JsonElement> unknownFields = extractUnknownFields(obj, KNOWN_PART_KEYS, path + ".");

        return new TblPart(
                notes,
                texWidth,
                texHeight,
                matchProject,
                texOffX,
                texOffY,
                rotPX,
                rotPY,
                rotPZ,
                rotAX,
                rotAY,
                rotAZ,
                mirror,
                showModel,
                boxes,
                children,
                identifier,
                name,
                unknownFields
        );
    }

    private static List<TblBox> parseBoxesList(
            JsonObject partObj,
            String memberName,
            String path,
            TblLimits limits,
            TreeCounter counter
    ) {
        if (!partObj.has(memberName) || partObj.get(memberName).isJsonNull()) {
            return List.of();
        }
        JsonElement el = partObj.get(memberName);
        if (!el.isJsonArray()) {
            throw new ValidationException(path + ": expected JSON array");
        }
        JsonArray arr = el.getAsJsonArray();
        List<TblBox> result = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            String boxPath = path + "[" + i + "]";
            JsonElement item = arr.get(i);
            if (item == null || !item.isJsonObject()) {
                throw new ValidationException(boxPath + ": expected JSON object for Box");
            }
            result.add(parseBox(item.getAsJsonObject(), boxPath, limits, counter));
        }
        return result;
    }

    private static TblBox parseBox(
            JsonObject obj,
            String path,
            TblLimits limits,
            TreeCounter counter
    ) {
        counter.increment(limits, path);

        float posX = getFiniteFloat(obj, "posX", path + ".posX", 0.0f);
        float posY = getFiniteFloat(obj, "posY", path + ".posY", 0.0f);
        float posZ = getFiniteFloat(obj, "posZ", path + ".posZ", 0.0f);

        float dimX = getFiniteFloat(obj, "dimX", path + ".dimX", 1.0f);
        float dimY = getFiniteFloat(obj, "dimY", path + ".dimY", 1.0f);
        float dimZ = getFiniteFloat(obj, "dimZ", path + ".dimZ", 1.0f);
        if (dimX < 0.0f) {
            throw new ValidationException(path + ".dimX must be non-negative, got " + dimX);
        }
        if (dimY < 0.0f) {
            throw new ValidationException(path + ".dimY must be non-negative, got " + dimY);
        }
        if (dimZ < 0.0f) {
            throw new ValidationException(path + ".dimZ must be non-negative, got " + dimZ);
        }

        float expandX = getFiniteFloat(obj, "expandX", path + ".expandX", 0.0f);
        float expandY = getFiniteFloat(obj, "expandY", path + ".expandY", 0.0f);
        float expandZ = getFiniteFloat(obj, "expandZ", path + ".expandZ", 0.0f);

        int texOffX = getInt(obj, "texOffX", path + ".texOffX", 0);
        int texOffY = getInt(obj, "texOffY", path + ".texOffY", 0);

        String identifier = getString(obj, "identifier", path + ".identifier", "");
        String name = getString(obj, "name", path + ".name", "Box");

        Map<String, JsonElement> unknownFields = extractUnknownFields(obj, KNOWN_BOX_KEYS, path + ".");

        return new TblBox(
                posX,
                posY,
                posZ,
                dimX,
                dimY,
                dimZ,
                expandX,
                expandY,
                expandZ,
                texOffX,
                texOffY,
                identifier,
                name,
                unknownFields
        );
    }

    private static void validateUvTextureDimensions(
            int width,
            int height,
            String widthPath,
            String heightPath,
            TblLimits limits
    ) {
        if (width <= 0 || width > limits.maxTextureDimension()) {
            throw new ValidationException(widthPath + " out of allowed range [1, " + limits.maxTextureDimension() + "]: " + width);
        }
        if (height <= 0 || height > limits.maxTextureDimension()) {
            throw new ValidationException(heightPath + " out of allowed range [1, " + limits.maxTextureDimension() + "]: " + height);
        }
    }

    private static TblTexture parsePngTexture(byte[] bytes, TblLimits limits) {
        if (bytes.length < 24) {
            throw new ValidationException("texture.png is truncated (length " + bytes.length + " < 24 bytes)");
        }
        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (bytes[i] != PNG_SIGNATURE[i]) {
                throw new ValidationException("texture.png does not have a valid PNG signature");
            }
        }
        int ihdrLength = readBigEndianInt(bytes, 8);
        if (ihdrLength != 13) {
            throw new ValidationException("texture.png has invalid IHDR chunk length: " + ihdrLength);
        }
        if (bytes[12] != 'I' || bytes[13] != 'H' || bytes[14] != 'D' || bytes[15] != 'R') {
            throw new ValidationException("texture.png first chunk is not IHDR");
        }
        int width = readBigEndianInt(bytes, 16);
        int height = readBigEndianInt(bytes, 20);
        if (width <= 0 || width > limits.maxTexturePixels()) {
            throw new ValidationException("texture.png IHDR width out of allowed range [1, " + limits.maxTexturePixels() + "]: " + width);
        }
        if (height <= 0 || height > limits.maxTexturePixels()) {
            throw new ValidationException("texture.png IHDR height out of allowed range [1, " + limits.maxTexturePixels() + "]: " + height);
        }
        return new TblTexture(bytes, width, height);
    }

    private static int readBigEndianInt(byte[] b, int offset) {
        return ((b[offset] & 0xFF) << 24)
                | ((b[offset + 1] & 0xFF) << 16)
                | ((b[offset + 2] & 0xFF) << 8)
                | (b[offset + 3] & 0xFF);
    }

    private static String validateEntryName(String name) {
        if (name == null || name.isEmpty()) {
            return "empty entry name";
        }
        if (name.indexOf('\0') >= 0) {
            return "contains NUL character";
        }
        if (name.indexOf('\\') >= 0) {
            return "contains backslash";
        }
        if (name.startsWith("/")) {
            return "starts with leading slash (absolute path)";
        }
        if (name.indexOf(':') >= 0) {
            return "contains drive letter or colon";
        }
        String[] segments = name.split("/", -1);
        for (int i = 0; i < segments.length; i++) {
            String seg = segments[i];
            if ("..".equals(seg) || ".".equals(seg)) {
                return "contains relative path traversal segment '" + seg + "'";
            }
            if (seg.isEmpty() && i < segments.length - 1) {
                return "contains empty path segment";
            }
        }
        return null;
    }

    private static Map<String, JsonElement> extractUnknownFields(JsonObject obj, Set<String> knownKeys, String pathPrefix) {
        Map<String, JsonElement> unknown = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (!knownKeys.contains(entry.getKey())) {
                String fieldPath = pathPrefix + entry.getKey();
                validateNoNonFiniteNumbers(entry.getValue(), fieldPath);
                unknown.put(entry.getKey(), entry.getValue().deepCopy());
            }
        }
        return unknown;
    }

    private static void validateNoNonFiniteNumbers(JsonElement el, String path) {
        if (el == null || el.isJsonNull()) {
            return;
        }
        if (el.isJsonPrimitive()) {
            JsonPrimitive prim = el.getAsJsonPrimitive();
            if (prim.isNumber()) {
                double d;
                try {
                    d = prim.getAsDouble();
                } catch (NumberFormatException e) {
                    throw new ValidationException(path + ": invalid numeric value '" + prim.getAsString() + "'");
                }
                if (!Double.isFinite(d)) {
                    throw new ValidationException(path + ": non-finite numeric value (" + prim.getAsString() + ")");
                }
            }
        } else if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            for (int i = 0; i < arr.size(); i++) {
                validateNoNonFiniteNumbers(arr.get(i), path + "[" + i + "]");
            }
        } else if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                validateNoNonFiniteNumbers(entry.getValue(), path + "." + entry.getKey());
            }
        }
    }

    private static float getFiniteFloat(JsonObject obj, String key, String path, float defaultValue) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return defaultValue;
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonPrimitive()) {
            throw new ValidationException(path + ": expected numeric primitive");
        }
        JsonPrimitive prim = el.getAsJsonPrimitive();
        if (!prim.isNumber()) {
            throw new ValidationException(path + ": expected number, got " + prim);
        }
        double d;
        try {
            d = prim.getAsDouble();
        } catch (NumberFormatException e) {
            throw new ValidationException(path + ": invalid float '" + prim.getAsString() + "'");
        }
        float f = (float) d;
        if (!Double.isFinite(d) || !Float.isFinite(f)) {
            throw new ValidationException(path + ": non-finite float value (" + prim.getAsString() + ")");
        }
        return f;
    }

    private static int getInt(JsonObject obj, String key, String path, int defaultValue) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return defaultValue;
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonPrimitive()) {
            throw new ValidationException(path + ": expected integer primitive");
        }
        JsonPrimitive prim = el.getAsJsonPrimitive();
        if (!prim.isNumber()) {
            throw new ValidationException(path + ": expected integer number, got " + prim);
        }
        double d;
        try {
            d = prim.getAsDouble();
        } catch (NumberFormatException e) {
            throw new ValidationException(path + ": invalid integer '" + prim.getAsString() + "'");
        }
        if (!Double.isFinite(d) || d != Math.rint(d) || d < Integer.MIN_VALUE || d > Integer.MAX_VALUE) {
            throw new ValidationException(path + ": expected 32-bit integer, got " + prim.getAsString());
        }
        return (int) d;
    }

    private static boolean getBoolean(JsonObject obj, String key, String path, boolean defaultValue) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return defaultValue;
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isBoolean()) {
            throw new ValidationException(path + ": expected boolean, got " + el);
        }
        return el.getAsBoolean();
    }

    private static String getString(JsonObject obj, String key, String path, String defaultValue) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return defaultValue;
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw new ValidationException(path + ": expected string, got " + el);
        }
        return el.getAsString();
    }

    private static String getNullableString(JsonObject obj, String key, String path) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw new ValidationException(path + ": expected string or null, got " + el);
        }
        return el.getAsString();
    }

    private static List<String> getStringList(JsonObject obj, String key, String path) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return List.of();
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonArray()) {
            throw new ValidationException(path + ": expected JSON array of strings");
        }
        JsonArray arr = el.getAsJsonArray();
        List<String> list = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonElement item = arr.get(i);
            if (item == null || !item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) {
                throw new ValidationException(path + "[" + i + "]: expected string element");
            }
            list.add(item.getAsString());
        }
        return list;
    }

    private static String describeThrowable(Throwable t) {
        String msg = t.getMessage();
        if (msg == null || msg.isBlank()) {
            return t.getClass().getSimpleName();
        }
        return t.getClass().getSimpleName() + ": " + msg;
    }

    private static final class TreeCounter {
        int totalPartsAndBoxes = 0;

        void increment(TblLimits limits, String path) {
            totalPartsAndBoxes++;
            if (totalPartsAndBoxes > limits.maxPartsAndBoxes()) {
                throw new ValidationException(path + ": total parts + boxes count exceeds maximum allowed (" + limits.maxPartsAndBoxes() + ")");
            }
        }
    }

    private static final class ValidationException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        ValidationException(String message) {
            super(message);
        }
    }

    private static final class PrependInputStream extends InputStream {
        private final byte[] prefix;
        private int prefixPos;
        private final InputStream tail;

        PrependInputStream(byte[] prefix, InputStream tail) {
            this.prefix = prefix;
            this.prefixPos = 0;
            this.tail = tail;
        }

        @Override
        public int read() throws IOException {
            if (prefixPos < prefix.length) {
                return prefix[prefixPos++] & 0xFF;
            }
            return tail.read();
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (len == 0) {
                return 0;
            }
            if (prefixPos < prefix.length) {
                int copy = Math.min(len, prefix.length - prefixPos);
                System.arraycopy(prefix, prefixPos, b, off, copy);
                prefixPos += copy;
                return copy;
            }
            return tail.read(b, off, len);
        }

        @Override
        public void close() throws IOException {
            tail.close();
        }
    }
}
