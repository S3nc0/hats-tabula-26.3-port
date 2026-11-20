package ichunport.ichunutil.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

/**
 * See Forge/NeoForge ModListScreen#updateCache in terms of use
 */
public class NativeImageTexture extends DynamicTexture
{
    private final Identifier resourceLocation;

    private NativeImageTexture(@NotNull Identifier resourceLocation, @NotNull NativeImage image)
    {
        super(resourceLocation::toString, image);
        this.resourceLocation = resourceLocation;
    }

    public Identifier getIdentifier()
    {
        return resourceLocation;
    }

    public static NativeImageTexture create(@NotNull NativeImage image)
    {
        //consider taking a "label" param for the Dynamic Texture
        return new NativeImageTexture(Identifier.fromNamespaceAndPath("ichunutil_port", "native_image_" + Math.abs(image.hashCode())), image);
    }
}
