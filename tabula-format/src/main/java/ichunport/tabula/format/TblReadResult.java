package ichunport.tabula.format;

import java.util.List;
import java.util.Objects;

/**
 * Result of reading a {@code .tbl} file via {@link TblReader}.
 * Never throws on bad input; returns {@link Ok} or {@link Failed}.
 */
public sealed interface TblReadResult permits TblReadResult.Ok, TblReadResult.Failed {

    /**
     * Successful read result containing the parsed {@link TblProject} and any non-fatal warnings.
     */
    record Ok(TblProject project, List<String> warnings) implements TblReadResult {
        public Ok {
            Objects.requireNonNull(project, "project");
            Objects.requireNonNull(warnings, "warnings");
            warnings = List.copyOf(warnings);
        }
    }

    /**
     * Failed read result containing a human-readable explanation of why the file was rejected.
     */
    record Failed(String reason) implements TblReadResult {
        public Failed {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
