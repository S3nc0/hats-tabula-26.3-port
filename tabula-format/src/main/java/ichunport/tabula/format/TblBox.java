package ichunport.tabula.format;

import com.google.gson.JsonElement;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable 3D box within a {@link TblPart} in a Tabula v5 project.
 */
public record TblBox(
        float posX,
        float posY,
        float posZ,
        float dimX,
        float dimY,
        float dimZ,
        float expandX,
        float expandY,
        float expandZ,
        int texOffX,
        int texOffY,
        String identifier,
        String name,
        Map<String, JsonElement> unknownFields
) {
    public TblBox {
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(unknownFields, "unknownFields");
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
