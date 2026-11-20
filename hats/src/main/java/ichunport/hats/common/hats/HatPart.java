/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: the mutable 1.16 HatsSavedData.HatPart (NBT + Forge capability) is now an
 * immutable record with a DFU Codec (persistence) and a depth/size-limited StreamCodec (network).
 */
package ichunport.hats.common.hats;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import io.netty.handler.codec.DecoderException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * One hat (or accessory) as worn or owned: the name of the hat file, how many the owner has, display flags,
 * the colour customisation and the accessories under it. A {@code count} below 0 means "no hat".
 *
 * @param colour  how far each channel is pulled towards 0: (0,0,0,0) is unchanged, (1,1,1,1) is black and invisible
 * @param hsb     hue / saturation / brightness shift; (0,0,0) is unchanged
 */
public record HatPart(String name, int count, boolean favourite, boolean isNew, boolean showing,
                      Colour colour, Hsb hsb, boolean enchanted, List<HatPart> children)
{
    public static final int MAX_NAME_LENGTH = 128;
    public static final int MAX_CHILDREN = 32;
    public static final int MAX_DEPTH = 8;

    public static final HatPart EMPTY = new HatPart("", -1, false, false, false, Colour.NONE, Hsb.NONE, false, List.of());

    public HatPart
    {
        name = name == null ? "" : (name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name);
        colour = colour == null ? Colour.NONE : colour;
        hsb = hsb == null ? Hsb.NONE : hsb;
        children = children == null ? List.of() : List.copyOf(children.size() > MAX_CHILDREN ? children.subList(0, MAX_CHILDREN) : children);
    }

    /** A new single hat (count 1, showing), the way the 1.16 {@code new HatPart(name)} was used. */
    public static HatPart of(String name)
    {
        return new HatPart(name, 1, false, false, true, Colour.NONE, Hsb.NONE, false, List.of());
    }

    public boolean isAHat()
    {
        return count > 0 && !name.isEmpty();
    }

    public HatPart withCount(int count) { return new HatPart(name, count, favourite, isNew, showing, colour, hsb, enchanted, children); }
    public HatPart withFavourite(boolean favourite) { return new HatPart(name, count, favourite, isNew, showing, colour, hsb, enchanted, children); }
    public HatPart withNew(boolean isNew) { return new HatPart(name, count, favourite, isNew, showing, colour, hsb, enchanted, children); }
    public HatPart withShowing(boolean showing) { return new HatPart(name, count, favourite, isNew, showing, colour, hsb, enchanted, children); }
    public HatPart withColour(Colour colour, Hsb hsb, boolean enchanted) { return new HatPart(name, count, favourite, isNew, showing, colour, hsb, enchanted, children); }
    public HatPart withChildren(List<HatPart> children) { return new HatPart(name, count, favourite, isNew, showing, colour, hsb, enchanted, children); }

    /** The child accessory with this name, or null. */
    public HatPart child(String childName)
    {
        for(HatPart child : children)
        {
            if(child.name.equals(childName))
            {
                return child;
            }
        }
        return null;
    }

    /** Returns a copy with {@code op} applied to every part of the tree, depth first (children before the parent). */
    public HatPart mapTree(UnaryOperator<HatPart> op)
    {
        List<HatPart> mapped = new ArrayList<>(children.size());
        for(HatPart child : children)
        {
            mapped.add(child.mapTree(op));
        }
        return op.apply(withChildren(mapped));
    }

    public int depth()
    {
        int max = 0;
        for(HatPart child : children)
        {
            max = Math.max(max, child.depth());
        }
        return max + 1;
    }

    public record Colour(float r, float g, float b, float a)
    {
        public static final Colour NONE = new Colour(0F, 0F, 0F, 0F);

        public Colour
        {
            r = clamp01(r);
            g = clamp01(g);
            b = clamp01(b);
            a = clamp01(a);
        }

        public static final Codec<Colour> CODEC = Codec.FLOAT.listOf(4, 4).xmap(
                l -> new Colour(l.get(0), l.get(1), l.get(2), l.get(3)),
                c -> List.of(c.r, c.g, c.b, c.a));

        /** The tint the renderer multiplies with: 1 minus each channel, packed as ARGB. */
        public int toArgb()
        {
            return ((int)((1F - a) * 255F + 0.5F) << 24) | ((int)((1F - r) * 255F + 0.5F) << 16) | ((int)((1F - g) * 255F + 0.5F) << 8) | (int)((1F - b) * 255F + 0.5F);
        }
    }

    public record Hsb(float h, float s, float b)
    {
        public static final Hsb NONE = new Hsb(0F, 0F, 0F);

        public Hsb
        {
            h = clamp01(h);
            s = clamp01(s);
            b = clamp01(b);
        }

        public static final Codec<Hsb> CODEC = Codec.FLOAT.listOf(3, 3).xmap(
                l -> new Hsb(l.get(0), l.get(1), l.get(2)),
                c -> List.of(c.h, c.s, c.b));

        public boolean isNone()
        {
            return h == 0F && s == 0F && b == 0F;
        }
    }

    private static float clamp01(float f)
    {
        return Float.isNaN(f) ? 0F : Math.max(0F, Math.min(1F, f));
    }

    /** Persistent codec. Lists that are too long are truncated by the constructor rather than failing the load. */
    public static final Codec<HatPart> CODEC = Codec.recursive("HatPart", self -> RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(HatPart::name),
            Codec.INT.fieldOf("count").forGetter(HatPart::count),
            Codec.BOOL.optionalFieldOf("favourite", false).forGetter(HatPart::favourite),
            Codec.BOOL.optionalFieldOf("new", false).forGetter(HatPart::isNew),
            Codec.BOOL.optionalFieldOf("showing", false).forGetter(HatPart::showing),
            Colour.CODEC.optionalFieldOf("colour", Colour.NONE).forGetter(HatPart::colour),
            Hsb.CODEC.optionalFieldOf("hsb", Hsb.NONE).forGetter(HatPart::hsb),
            Codec.BOOL.optionalFieldOf("enchanted", false).forGetter(HatPart::enchanted),
            self.listOf().optionalFieldOf("children", List.of()).forGetter(HatPart::children)
    ).apply(i, HatPart::new)));

    /**
     * Network codec. Hand-written so decoding can enforce {@link #MAX_DEPTH} (a recursive codec would let a client nest
     * parts until the stack overflows) and {@link #MAX_CHILDREN} / {@link #MAX_NAME_LENGTH} before allocating.
     */
    public static final StreamCodec<ByteBuf, HatPart> STREAM_CODEC = new StreamCodec<>()
    {
        private final StreamCodec<ByteBuf, String> nameCodec = ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH);

        @Override
        public HatPart decode(ByteBuf buf)
        {
            return read(buf, 1);
        }

        private HatPart read(ByteBuf buf, int depth)
        {
            if(depth > MAX_DEPTH)
            {
                throw new DecoderException("HatPart nested deeper than " + MAX_DEPTH);
            }
            String name = nameCodec.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            byte flags = buf.readByte();
            Colour colour = new Colour(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
            Hsb hsb = new Hsb(buf.readFloat(), buf.readFloat(), buf.readFloat());
            int childCount = ByteBufCodecs.VAR_INT.decode(buf);
            if(childCount < 0 || childCount > MAX_CHILDREN)
            {
                throw new DecoderException("HatPart has " + childCount + " children, max " + MAX_CHILDREN);
            }
            List<HatPart> children = new ArrayList<>(childCount);
            for(int i = 0; i < childCount; i++)
            {
                children.add(read(buf, depth + 1));
            }
            return new HatPart(name, count, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, colour, hsb, (flags & 8) != 0, children);
        }

        @Override
        public void encode(ByteBuf buf, HatPart part)
        {
            nameCodec.encode(buf, part.name);
            ByteBufCodecs.VAR_INT.encode(buf, part.count);
            buf.writeByte((part.favourite ? 1 : 0) | (part.isNew ? 2 : 0) | (part.showing ? 4 : 0) | (part.enchanted ? 8 : 0));
            buf.writeFloat(part.colour.r).writeFloat(part.colour.g).writeFloat(part.colour.b).writeFloat(part.colour.a);
            buf.writeFloat(part.hsb.h).writeFloat(part.hsb.s).writeFloat(part.hsb.b);
            ByteBufCodecs.VAR_INT.encode(buf, part.children.size());
            for(HatPart child : part.children)
            {
                encode(buf, child);
            }
        }
    };
}
