package ichunport.tabula.format;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.time.LocalDateTime;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Deterministic writer for Tabula {@code .tbl} v5 archives.
 * Produces archives compatible with the original 1.16 Tabula/iChunUtil reader.
 */
public final class TblWriter {

    /** The timestamp written on every entry (see {@link #entry}). */
    public static final LocalDateTime FIXED_TIME = LocalDateTime.of(2000, 1, 1, 0, 0);

    private static final Gson SIMPLE_GSON = new GsonBuilder().disableHtmlEscaping().create();

    private TblWriter() {
    }

    /**
     * Writes a {@link TblProject} to a file path as a {@code .tbl} ZIP archive.
     */
    public static void write(TblProject project, Path path) throws IOException {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(path, "path");
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (OutputStream out = Files.newOutputStream(path)) {
            write(project, out);
        }
    }

    /**
     * Writes a {@link TblProject} to an {@link OutputStream} as a {@code .tbl} ZIP archive.
     * Always writes {@code model.json} first, followed by {@code texture.png} if a texture is present.
     */
    public static void write(TblProject project, OutputStream out) throws IOException {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(out, "out");

        ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8);
        zos.setLevel(9);

        ZipEntry modelEntry = entry("model.json");
        zos.putNextEntry(modelEntry);
        byte[] jsonBytes = toJsonString(project).getBytes(StandardCharsets.UTF_8);
        zos.write(jsonBytes);
        zos.closeEntry();

        TblTexture texture = project.texture();
        if (texture != null) {
            byte[] texBytes = texture.bytes();
            ZipEntry textureEntry = entry("texture.png");
            zos.putNextEntry(textureEntry);
            zos.write(texBytes);
            zos.closeEntry();
        }

        zos.finish();
        zos.flush();
    }

    /**
     * Zip entries carry a fixed local timestamp so the same project always gives the same bytes (no wall-clock time,
     * no time zone).
     */
    private static ZipEntry entry(String name) {
        ZipEntry entry = new ZipEntry(name);
        entry.setTimeLocal(FIXED_TIME);
        return entry;
    }

    /**
     * Serializes a {@link TblProject} to its {@code model.json} JSON string representation.
     */
    public static String toJsonString(TblProject project) {
        Objects.requireNonNull(project, "project");
        return SIMPLE_GSON.toJson(toJsonObject(project));
    }

    /**
     * Converts a {@link TblProject} to a Gson {@link JsonObject} preserving original 1.16 field order
     * and any unknown fields.
     */
    public static JsonObject toJsonObject(TblProject project) {
        Objects.requireNonNull(project, "project");
        JsonObject root = new JsonObject();
        root.addProperty("author", project.author());
        root.addProperty("projVersion", project.projVersion());

        JsonArray notesArr = new JsonArray();
        for (String note : project.notes()) {
            notesArr.add(note);
        }
        root.add("notes", notesArr);

        root.addProperty("scaleX", project.scaleX());
        root.addProperty("scaleY", project.scaleY());
        root.addProperty("scaleZ", project.scaleZ());

        root.addProperty("texWidth", project.texWidth());
        root.addProperty("texHeight", project.texHeight());

        if (project.textureFile() != null) {
            root.addProperty("textureFile", project.textureFile());
        }
        if (project.textureFileMd5() != null) {
            root.addProperty("textureFileMd5", project.textureFileMd5());
        }

        JsonArray partsArr = new JsonArray();
        for (TblPart part : project.parts()) {
            partsArr.add(partToJsonObject(part));
        }
        root.add("parts", partsArr);

        root.addProperty("partCountProjectLife", project.partCountProjectLife());
        root.addProperty("identifier", project.identifier());
        root.addProperty("name", project.name());

        for (Map.Entry<String, JsonElement> entry : project.unknownFields().entrySet()) {
            root.add(entry.getKey(), entry.getValue() == null ? null : entry.getValue().deepCopy());
        }
        return root;
    }

    private static JsonObject partToJsonObject(TblPart part) {
        JsonObject obj = new JsonObject();

        JsonArray notesArr = new JsonArray();
        for (String note : part.notes()) {
            notesArr.add(note);
        }
        obj.add("notes", notesArr);

        obj.addProperty("texWidth", part.texWidth());
        obj.addProperty("texHeight", part.texHeight());
        obj.addProperty("matchProject", part.matchProject());
        obj.addProperty("texOffX", part.texOffX());
        obj.addProperty("texOffY", part.texOffY());

        obj.addProperty("rotPX", part.rotPX());
        obj.addProperty("rotPY", part.rotPY());
        obj.addProperty("rotPZ", part.rotPZ());

        obj.addProperty("rotAX", part.rotAX());
        obj.addProperty("rotAY", part.rotAY());
        obj.addProperty("rotAZ", part.rotAZ());

        obj.addProperty("mirror", part.mirror());
        obj.addProperty("showModel", part.showModel());

        JsonArray boxesArr = new JsonArray();
        for (TblBox box : part.boxes()) {
            boxesArr.add(boxToJsonObject(box));
        }
        obj.add("boxes", boxesArr);

        JsonArray childrenArr = new JsonArray();
        for (TblPart child : part.children()) {
            childrenArr.add(partToJsonObject(child));
        }
        obj.add("children", childrenArr);

        obj.addProperty("identifier", part.identifier());
        obj.addProperty("name", part.name());

        for (Map.Entry<String, JsonElement> entry : part.unknownFields().entrySet()) {
            obj.add(entry.getKey(), entry.getValue() == null ? null : entry.getValue().deepCopy());
        }
        return obj;
    }

    private static JsonObject boxToJsonObject(TblBox box) {
        JsonObject obj = new JsonObject();
        obj.addProperty("posX", box.posX());
        obj.addProperty("posY", box.posY());
        obj.addProperty("posZ", box.posZ());
        obj.addProperty("dimX", box.dimX());
        obj.addProperty("dimY", box.dimY());
        obj.addProperty("dimZ", box.dimZ());
        obj.addProperty("expandX", box.expandX());
        obj.addProperty("expandY", box.expandY());
        obj.addProperty("expandZ", box.expandZ());
        obj.addProperty("texOffX", box.texOffX());
        obj.addProperty("texOffY", box.texOffY());
        obj.addProperty("identifier", box.identifier());
        obj.addProperty("name", box.name());

        for (Map.Entry<String, JsonElement> entry : box.unknownFields().entrySet()) {
            obj.add(entry.getKey(), entry.getValue() == null ? null : entry.getValue().deepCopy());
        }
        return obj;
    }
}
