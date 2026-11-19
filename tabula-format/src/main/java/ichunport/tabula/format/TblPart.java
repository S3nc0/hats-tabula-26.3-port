package ichunport.tabula.format;

import com.google.gson.JsonElement;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable transform group / part in a Tabula v5 project.
 */
public record TblPart(
        List<String> notes,
        int texWidth,
        int texHeight,
        boolean matchProject,
        int texOffX,
        int texOffY,
        float rotPX,
        float rotPY,
        float rotPZ,
        float rotAX,
        float rotAY,
        float rotAZ,
        boolean mirror,
        boolean showModel,
        List<TblBox> boxes,
        List<TblPart> children,
        String identifier,
        String name,
        Map<String, JsonElement> unknownFields
) {
    public TblPart {
        Objects.requireNonNull(notes, "notes");
        Objects.requireNonNull(boxes, "boxes");
        Objects.requireNonNull(children, "children");
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(unknownFields, "unknownFields");
        notes = List.copyOf(notes);
        boxes = List.copyOf(boxes);
        children = List.copyOf(children);
        LinkedHashMap<String, JsonElement> copy = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : unknownFields.entrySet()) {
            copy.put(
                    Objects.requireNonNull(entry.getKey(), "unknownFields key"),
                    entry.getValue() == null ? null : entry.getValue().deepCopy()
            );
        }
        unknownFields = Collections.unmodifiableMap(copy);
    }
}
