package ichunport.tabula.format;

import java.util.Arrays;

/**
 * Immutable PNG texture payload and its IHDR dimensions.
 */
public record TblTexture(
        byte[] bytes,
        int width,
        int height
) {
    public TblTexture {
        if (bytes == null) {
            throw new IllegalArgumentException("Texture bytes cannot be null");
        }
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Texture dimensions must be positive: " + width + "x" + height);
        }
        bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TblTexture that)) return false;
        return width == that.width
                && height == that.height
                && Arrays.equals(bytes, that.bytes);
    }

    @Override
    public int hashCode() {
        int result = Arrays.hashCode(bytes);
        result = 31 * result + width;
        result = 31 * result + height;
        return result;
    }

    @Override
    public String toString() {
        return "TblTexture[width=" + width + ", height=" + height + ", byteLength=" + bytes.length + "]";
    }
}
