/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * Replaces the original PacketConfig: one SERVER config file (TOML text) sent from server to client on join.
 */
package ichunport.ichunutil.common.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ConfigSyncPayload(String fileName, byte[] toml) implements CustomPacketPayload
{
    public static final int MAX_FILE_NAME = 256;
    /** Hard cap enforced while decoding (netty thread), so a hostile server cannot make the client allocate more. */
    public static final int MAX_TOML_BYTES = 256 * 1024;

    public static final Type<ConfigSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("ichunutil_port", "config_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_FILE_NAME), ConfigSyncPayload::fileName,
            ByteBufCodecs.byteArray(MAX_TOML_BYTES), ConfigSyncPayload::toml,
            ConfigSyncPayload::new);

    @Override
    public Type<ConfigSyncPayload> type()
    {
        return TYPE;
    }
}
