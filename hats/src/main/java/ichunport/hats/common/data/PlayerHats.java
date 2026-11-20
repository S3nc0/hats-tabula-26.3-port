/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Replaces the per-player inventory that 1.16 kept in
 * world SavedData (HatsSavedData, keyed by UUID); it is now a data attachment on the player.
 */
package ichunport.hats.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import ichunport.hats.common.hats.HatPart;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * A player's hat inventory: one entry per base hat, each holding its count, flags, colour and owned accessories.
 *
 * @param version save format version; 1 is the first
 */
public record PlayerHats(int version, List<HatPart> inventory)
{
    public static final int CURRENT_VERSION = 1;
    /** Hard cap on inventory entries, to bound the attachment size (sync limit is ~1 MiB). */
    public static final int MAX_ENTRIES = 4096;
    public static final PlayerHats EMPTY = new PlayerHats(CURRENT_VERSION, List.of());

    public PlayerHats
    {
        inventory = inventory == null ? List.of() : List.copyOf(inventory.size() > MAX_ENTRIES ? inventory.subList(0, MAX_ENTRIES) : inventory);
    }

    /** The inventory entry for a base hat, or null. */
    public HatPart get(String name)
    {
        for(HatPart part : inventory)
        {
            if(part.name().equals(name))
            {
                return part;
            }
        }
        return null;
    }

    /** Returns a copy with the entry for {@code part.name()} replaced (or appended if absent). */
    public PlayerHats with(HatPart part)
    {
        List<HatPart> list = new ArrayList<>(inventory);
        for(int i = 0; i < list.size(); i++)
        {
            if(list.get(i).name().equals(part.name()))
            {
                list.set(i, part);
                return new PlayerHats(CURRENT_VERSION, list);
            }
        }
        list.add(part);
        return new PlayerHats(CURRENT_VERSION, list);
    }

    public static final Codec<PlayerHats> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("version", CURRENT_VERSION).forGetter(PlayerHats::version),
            HatPart.CODEC.listOf().optionalFieldOf("inventory", List.of()).forGetter(PlayerHats::inventory)
    ).apply(i, (v, inv) -> new PlayerHats(CURRENT_VERSION, inv)));

    public static final StreamCodec<ByteBuf, PlayerHats> STREAM_CODEC = HatPart.STREAM_CODEC
            .apply(ByteBufCodecs.list(MAX_ENTRIES))
            .map(inv -> new PlayerHats(CURRENT_VERSION, inv), PlayerHats::inventory);
}
