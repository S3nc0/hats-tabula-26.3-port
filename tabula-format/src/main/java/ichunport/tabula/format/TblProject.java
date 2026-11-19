package ichunport.tabula.format;

import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable Tabula v5 project representation, including optional texture bytes and IHDR metadata.
 */
public record TblProject(
        String author,
        int projVersion,
        List<String> notes,
        float scaleX,
        float scaleY,
        float scaleZ,
        int texWidth,
        int texHeight,
        String textureFile,
        String textureFileMd5,
        List<TblPart> parts,
        int partCountProjectLife,
        String identifier,
        String name,
        TblTexture texture,
        Map<String, JsonElement> unknownFields
) {
    public static final int PROJ_VERSION = 5;
    public static final int IDENTIFIER_LENGTH = 20;

    public TblProject {
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(notes, "notes");
        Objects.requireNonNull(parts, "parts");
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(unknownFields, "unknownFields");
        notes = List.copyOf(notes);
        parts = List.copyOf(parts);
        LinkedHashMap<String, JsonElement> copy = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : unknownFields.entrySet()) {
            copy.put(
                    Objects.requireNonNull(entry.getKey(), "unknownFields key"),
                    entry.getValue() == null ? null : entry.getValue().deepCopy()
            );
        }
        unknownFields = Collections.unmodifiableMap(copy);
    }

    /**
     * Returns a flat list of all parts in the project hierarchy in pre-order traversal,
     * matching the semantics of original {@code Project.getAllParts()}.
     */
    public List<TblPart> allParts() {
        List<TblPart> result = new ArrayList<>(this.parts);
        for (TblPart part : this.parts) {
            collectParts(part, result);
        }
        return Collections.unmodifiableList(result);
    }

    private static void collectParts(TblPart part, List<TblPart> out) {
        out.addAll(part.children());
        for (TblPart child : part.children()) {
            collectParts(child, out);
        }
    }

    /**
     * Returns a flat list of all boxes across all parts in the project hierarchy.
     */
    public List<TblBox> allBoxes() {
        List<TblBox> result = new ArrayList<>();
        for (TblPart part : this.parts) {
            collectBoxes(part, result);
        }
        return Collections.unmodifiableList(result);
    }

    private static void collectBoxes(TblPart part, List<TblBox> out) {
        out.addAll(part.boxes());
        for (TblPart child : part.children()) {
            collectBoxes(child, out);
        }
    }
}
