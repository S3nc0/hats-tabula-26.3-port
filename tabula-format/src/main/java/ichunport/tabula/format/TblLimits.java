package ichunport.tabula.format;

/**
 * Hardening limits enforced by {@link TblReader} when loading untrusted {@code .tbl} archives.
 *
 * @param maxEntryBytes        Maximum uncompressed bytes per ZIP entry (default 5 MB).
 * @param maxTotalBytes        Maximum total uncompressed bytes across the entire ZIP archive (default 20 MB).
 * @param maxEntries           Maximum number of entries allowed in the ZIP archive (default 100).
 * @param maxPartsAndBoxes     Maximum combined count of parts and boxes in the project tree (default 500).
 * @param maxDepth             Maximum part nesting hierarchy depth, where top-level parts are depth 1 (default 10).
 * @param maxTextureDimension  Maximum UV texture map dimension ({@code texWidth}/{@code texHeight} in JSON) per side (default 1024).
 * @param maxTexturePixels     Maximum PNG IHDR pixel dimension per side (default 2048, supporting HD textures).
 */
public record TblLimits(
        long maxEntryBytes,
        long maxTotalBytes,
        int maxEntries,
        int maxPartsAndBoxes,
        int maxDepth,
        int maxTextureDimension,
        int maxTexturePixels
) {
    public static final long DEFAULT_MAX_ENTRY_BYTES = 5L * 1024L * 1024L;
    public static final long DEFAULT_MAX_TOTAL_BYTES = 20L * 1024L * 1024L;
    public static final int DEFAULT_MAX_ENTRIES = 100;
    public static final int DEFAULT_MAX_PARTS_AND_BOXES = 500;
    public static final int DEFAULT_MAX_DEPTH = 10;
    public static final int DEFAULT_MAX_TEXTURE_DIMENSION = 1024;
    public static final int DEFAULT_MAX_TEXTURE_PIXELS = 2048;

    public static final TblLimits DEFAULT = new TblLimits(
            DEFAULT_MAX_ENTRY_BYTES,
            DEFAULT_MAX_TOTAL_BYTES,
            DEFAULT_MAX_ENTRIES,
            DEFAULT_MAX_PARTS_AND_BOXES,
            DEFAULT_MAX_DEPTH,
            DEFAULT_MAX_TEXTURE_DIMENSION,
            DEFAULT_MAX_TEXTURE_PIXELS
    );

    public TblLimits {
        if (maxEntryBytes <= 0) {
            throw new IllegalArgumentException("maxEntryBytes must be > 0");
        }
        if (maxTotalBytes <= 0) {
            throw new IllegalArgumentException("maxTotalBytes must be > 0");
        }
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be > 0");
        }
        if (maxPartsAndBoxes <= 0) {
            throw new IllegalArgumentException("maxPartsAndBoxes must be > 0");
        }
        if (maxDepth <= 0) {
            throw new IllegalArgumentException("maxDepth must be > 0");
        }
        if (maxTextureDimension <= 0) {
            throw new IllegalArgumentException("maxTextureDimension must be > 0");
        }
        if (maxTexturePixels <= 0) {
            throw new IllegalArgumentException("maxTexturePixels must be > 0");
        }
    }

    /**
     * Convenience 6-argument constructor that defaults {@code maxTexturePixels} to {@link #DEFAULT_MAX_TEXTURE_PIXELS}.
     */
    public TblLimits(
            long maxEntryBytes,
            long maxTotalBytes,
            int maxEntries,
            int maxPartsAndBoxes,
            int maxDepth,
            int maxTextureDimension
    ) {
        this(
                maxEntryBytes,
                maxTotalBytes,
                maxEntries,
                maxPartsAndBoxes,
                maxDepth,
                maxTextureDimension,
                DEFAULT_MAX_TEXTURE_PIXELS
        );
    }
}
