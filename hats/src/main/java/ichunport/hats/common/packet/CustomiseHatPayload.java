/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Client → server: save the colour, favourite and
 * accessory-visibility choices for one owned hat (the "customised hats" half of the 1.16 PacketHatCustomisation).
 */
package ichunport.hats.common.packet;

import ichunport.hats.common.hats.HatPart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** @param hat an inventory entry with the new personalisation; counts in it are ignored */
public record CustomiseHatPayload(HatPart hat) implements CustomPacketPayload
{
    public static final Type<CustomiseHatPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("hats_port", "customise_hat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CustomiseHatPayload> CODEC = HatPart.STREAM_CODEC.map(CustomiseHatPayload::new, CustomiseHatPayload::hat).cast();

    @Override
    public Type<CustomiseHatPayload> type()
    {
        return TYPE;
    }
}
