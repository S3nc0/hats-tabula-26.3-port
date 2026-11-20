/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Client → server request to wear a hat; replaces the
 * "hat change" half of the 1.16 PacketHatCustomisation. The server checks ownership before applying it.
 */
package ichunport.hats.common.packet;

import ichunport.hats.common.hats.HatPart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** @param hat the hat to wear with its showing accessories and colours, or {@link HatPart#EMPTY} to take it off */
public record WearHatPayload(HatPart hat) implements CustomPacketPayload
{
    public static final Type<WearHatPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hats_port", "wear_hat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WearHatPayload> CODEC = HatPart.STREAM_CODEC.map(WearHatPayload::new, WearHatPayload::hat).cast();

    @Override
    public Type<WearHatPayload> type()
    {
        return TYPE;
    }
}
