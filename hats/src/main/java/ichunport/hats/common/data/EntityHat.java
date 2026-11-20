/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Replaces the 1.16 Forge capability that stored the
 * hat a living entity wears.
 */
package ichunport.hats.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import ichunport.hats.common.hats.HatPart;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The hat a living entity (mob or player) wears.
 *
 * @param version   save format version; 1 is the first. Bump it and migrate in {@link #CODEC} when the shape changes.
 * @param allocated true once the server has rolled for this mob, so it isn't re-rolled on every chunk load
 *                  (the 1.16 "hasBeenRandomlyAllocated", which used count == -1 for "not rolled yet")
 * @param hat       the worn hat, or {@link HatPart#EMPTY}
 */
public record EntityHat(int version, boolean allocated, HatPart hat)
{
    public static final int CURRENT_VERSION = 1;
    public static final EntityHat NONE = new EntityHat(CURRENT_VERSION, false, HatPart.EMPTY);

    public EntityHat
    {
        hat = hat == null ? HatPart.EMPTY : hat;
    }

    public static EntityHat of(HatPart hat)
    {
        return new EntityHat(CURRENT_VERSION, true, hat);
    }

    public static final Codec<EntityHat> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("version", CURRENT_VERSION).forGetter(EntityHat::version),
            Codec.BOOL.optionalFieldOf("allocated", false).forGetter(EntityHat::allocated),
            HatPart.CODEC.optionalFieldOf("hat", HatPart.EMPTY).forGetter(EntityHat::hat)
    ).apply(i, (v, a, h) -> new EntityHat(CURRENT_VERSION, a, h)));

    public static final StreamCodec<ByteBuf, EntityHat> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, EntityHat::allocated,
            HatPart.STREAM_CODEC, EntityHat::hat,
            (a, h) -> new EntityHat(CURRENT_VERSION, a, h));
}
