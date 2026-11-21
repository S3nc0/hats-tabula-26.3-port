/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Row model for the Tabula outliner tree.
 */
package ichunport.tabula.client.ui;

import org.jetbrains.annotations.Nullable;

public record OutlinerNode(
        String id,
        @Nullable String parentPartId,
        boolean isPart,
        int depth,
        boolean visible,
        boolean selfVisible,
        boolean locked,
        boolean hasChildren,
        boolean expanded,
        String name
)
{
}
