/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: replaces ModelHat (a cut-down ModelTabula) and the texture half of the
 * 1.16 HatInfo. A .tbl becomes a vanilla ModelPart tree, drawn through the normal submit path (no immediate-mode GL),
 * and textures are DynamicTextures registered with the TextureManager and released on reload (H-03).
 */
package ichunport.hats.client.model;

import com.mojang.blaze3d.platform.NativeImage;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Render-thread-only cache of baked hats. Entries are created lazily the first time a hat is drawn and dropped
 * (textures released) when the hat snapshot changes.
 */
public final class HatModelCache
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");
    private static final Set<Direction> ALL_FACES = EnumSet.allOf(Direction.class);
    /** HSB-shifted copies of textures, across all hats. Each is a GPU texture, so the count is capped (H-03). */
    private static final int MAX_HSB_TEXTURES = 256;

    private static final Map<String, Baked> BAKED = new HashMap<>();
    private static final LinkedHashMap<String, Identifier> HSB_TEXTURES = new LinkedHashMap<>(16, 0.75F, true);
    private static int generation = -1;
    private static int textureCounter;
    /** Textures this cache registered and hasn't released yet (base + HSB). For the leak check and debugging. */
    private static int liveTextures;

    private HatModelCache() {}

    /**
     * A baked hat or accessory. Parts are recorded by the submit collector and drawn later, so they are never mutated
     * after baking: each set of hidden part names ("hats-accessory-hide-parent-part") gets its own baked tree.
     *
     * @param texture the unshifted texture, or null if it could not be read
     * @param image   CPU copy of the texture, kept for HSB shifting; closed on release
     */
    public static final class Baked
    {
        private static final int MAX_VARIANTS = 16;

        public final HatInfo info;
        @Nullable public final Identifier texture;
        @Nullable final NativeImage image;
        private final Map<Set<String>, List<ModelPart>> variants = new HashMap<>();

        Baked(HatInfo info, @Nullable Identifier texture, @Nullable NativeImage image)
        {
            this.info = info;
            this.texture = texture;
            this.image = image;
        }

        /** The top-level parts with the named parts (and their children) hidden. */
        public List<ModelPart> roots(Set<String> hidden)
        {
            List<ModelPart> roots = variants.get(hidden);
            if(roots == null)
            {
                if(variants.size() >= MAX_VARIANTS)
                {
                    variants.clear();
                }
                TblProject project = info.project();
                List<ModelPart> baked = new ArrayList<>(project.parts().size());
                for(TblPart part : project.parts())
                {
                    baked.add(bakePart(project, part, hidden));
                }
                roots = List.copyOf(baked);
                variants.put(Set.copyOf(hidden), roots);
            }
            return roots;
        }
    }

    /** The baked model for a hat or accessory name, or null if no such hat is loaded. Render thread only. */
    @Nullable
    public static Baked get(HatInfo info)
    {
        checkGeneration();
        Baked baked = BAKED.get(info.name());
        if(baked == null || baked.info != info)
        {
            if(baked != null)
            {
                release(baked);
            }
            baked = bake(info);
            BAKED.put(info.name(), baked);
        }
        return baked;
    }

    /** The texture to draw with: the base texture, or a cached HSB-shifted copy. Render thread only. */
    @Nullable
    public static Identifier texture(Baked baked, HatPart.Hsb hsb)
    {
        if(baked.texture == null || hsb.isNone() || baked.image == null)
        {
            return baked.texture;
        }
        String key = baked.info.contentHash() + '/' + hsb.h() + '/' + hsb.s() + '/' + hsb.b();
        Identifier id = HSB_TEXTURES.get(key);
        if(id == null)
        {
            id = register("hsb", shift(baked.image, hsb));
            HSB_TEXTURES.put(key, id);
            if(HSB_TEXTURES.size() > MAX_HSB_TEXTURES)
            {
                var eldest = HSB_TEXTURES.entrySet().iterator().next();
                releaseTexture(eldest.getValue());
                HSB_TEXTURES.remove(eldest.getKey());
            }
        }
        return id;
    }

    /** Drops every baked hat and texture. Called on reload and when leaving the game. Render thread only. */
    public static void clear()
    {
        BAKED.values().forEach(HatModelCache::release);
        BAKED.clear();
        HSB_TEXTURES.values().forEach(HatModelCache::releaseTexture);
        HSB_TEXTURES.clear();
    }

    public static int size()
    {
        return BAKED.size();
    }

    /** Number of GPU textures this cache owns right now. */
    public static int liveTextures()
    {
        return liveTextures;
    }

    private static void checkGeneration()
    {
        int current = HatResourceHandler.snapshot().generation();
        if(current != generation)
        {
            clear();
            generation = current;
        }
    }

    private static void release(Baked baked)
    {
        if(baked.texture != null)
        {
            releaseTexture(baked.texture); //closes the DynamicTexture and its image
        }
        if(baked.image != null)
        {
            baked.image.close(); //the CPU copy kept for HSB shifting
        }
    }

    private static Baked bake(HatInfo info)
    {
        TblProject project = info.project();
        Identifier texture = null;
        NativeImage keep = null;
        if(project.texture() != null)
        {
            try
            {
                NativeImage image = NativeImage.read(project.texture().bytes());
                keep = copy(image);
                texture = register("hat", image);
            }
            catch(IOException | RuntimeException e)
            {
                LOGGER.warn("Cannot read the texture of hat {}: {}", info.name(), e.toString());
            }
        }
        return new Baked(info, texture, keep);
    }

    /** 1.16 ModelHat.populateModel: rotation point, rotation in degrees, mirror, per-part or project texture size. */
    private static ModelPart bakePart(TblProject project, TblPart part, Set<String> hidden)
    {
        int texW = part.matchProject() ? project.texWidth() : part.texWidth();
        int texH = part.matchProject() ? project.texHeight() : part.texHeight();
        List<ModelPart.Cube> cubes = new ArrayList<>(part.boxes().size());
        for(TblBox box : part.boxes())
        {
            cubes.add(new ModelPart.Cube(part.texOffX() + box.texOffX(), part.texOffY() + box.texOffY(),
                    box.posX(), box.posY(), box.posZ(), box.dimX(), box.dimY(), box.dimZ(),
                    box.expandX(), box.expandY(), box.expandZ(), part.mirror(), texW, texH, ALL_FACES));
        }
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for(int i = 0; i < part.children().size(); i++)
        {
            children.put("c" + i, bakePart(project, part.children().get(i), hidden)); //Tabula names aren't unique
        }
        ModelPart modelPart = new ModelPart(cubes, children);
        modelPart.setPos(part.rotPX(), part.rotPY(), part.rotPZ());
        modelPart.setRotation((float)Math.toRadians(part.rotAX()), (float)Math.toRadians(part.rotAY()), (float)Math.toRadians(part.rotAZ()));
        modelPart.visible = part.showModel() && (part.name() == null || !hidden.contains(part.name()));
        return modelPart;
    }

    private static Identifier register(String kind, NativeImage image)
    {
        Identifier id = Identifier.fromNamespaceAndPath("hats_port", "dynamic/" + kind + "_" + (textureCounter++));
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
        liveTextures++;
        return id;
    }

    private static void releaseTexture(Identifier id)
    {
        Minecraft.getInstance().getTextureManager().release(id);
        liveTextures--;
    }

    private static NativeImage copy(NativeImage source)
    {
        NativeImage copy = new NativeImage(source.getWidth(), source.getHeight(), false);
        copy.copyFrom(source);
        return copy;
    }

    /** 1.16 getTextureResourceLocation: hue is shifted by h, saturation and brightness scaled by (1 - s) and (1 - b). */
    private static NativeImage shift(NativeImage source, HatPart.Hsb shift)
    {
        NativeImage image = copy(source);
        float[] hsb = new float[3];
        for(int x = 0; x < image.getWidth(); x++)
        {
            for(int y = 0; y < image.getHeight(); y++)
            {
                int argb = image.getPixel(x, y);
                int alpha = argb >>> 24;
                if(alpha > 0)
                {
                    rgbToHsb(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, hsb);
                    hsb[0] += shift.h();
                    hsb[1] *= 1F - shift.s();
                    hsb[2] *= 1F - shift.b();
                    image.setPixel(x, y, alpha << 24 | (hsbToRgb(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF));
                }
            }
        }
        return image;
    }

    /** Same maths as java.awt.Color.RGBtoHSB, without loading AWT. */
    static void rgbToHsb(int r, int g, int b, float[] out)
    {
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        float brightness = max / 255F;
        float saturation = max != 0 ? (max - min) / (float)max : 0F;
        float hue;
        if(saturation == 0F)
        {
            hue = 0F;
        }
        else
        {
            float rc = (max - r) / (float)(max - min);
            float gc = (max - g) / (float)(max - min);
            float bc = (max - b) / (float)(max - min);
            if(r == max)
            {
                hue = bc - gc;
            }
            else if(g == max)
            {
                hue = 2F + rc - bc;
            }
            else
            {
                hue = 4F + gc - rc;
            }
            hue /= 6F;
            if(hue < 0F)
            {
                hue += 1F;
            }
        }
        out[0] = hue;
        out[1] = saturation;
        out[2] = brightness;
    }

    /** Same maths as java.awt.Color.HSBtoRGB (returns 0xFFRRGGBB). */
    static int hsbToRgb(float hue, float saturation, float brightness)
    {
        int r = 0, g = 0, b = 0;
        if(saturation == 0F)
        {
            r = g = b = (int)(brightness * 255F + 0.5F);
        }
        else
        {
            float h = (hue - (float)Math.floor(hue)) * 6F;
            float f = h - (float)Math.floor(h);
            float p = brightness * (1F - saturation);
            float q = brightness * (1F - saturation * f);
            float t = brightness * (1F - saturation * (1F - f));
            switch((int)h)
            {
                case 0 -> { r = (int)(brightness * 255F + 0.5F); g = (int)(t * 255F + 0.5F); b = (int)(p * 255F + 0.5F); }
                case 1 -> { r = (int)(q * 255F + 0.5F); g = (int)(brightness * 255F + 0.5F); b = (int)(p * 255F + 0.5F); }
                case 2 -> { r = (int)(p * 255F + 0.5F); g = (int)(brightness * 255F + 0.5F); b = (int)(t * 255F + 0.5F); }
                case 3 -> { r = (int)(p * 255F + 0.5F); g = (int)(q * 255F + 0.5F); b = (int)(brightness * 255F + 0.5F); }
                case 4 -> { r = (int)(t * 255F + 0.5F); g = (int)(p * 255F + 0.5F); b = (int)(brightness * 255F + 0.5F); }
                case 5 -> { r = (int)(brightness * 255F + 0.5F); g = (int)(p * 255F + 0.5F); b = (int)(q * 255F + 0.5F); }
                default -> { }
            }
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
