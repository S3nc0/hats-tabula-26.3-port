package ichunport.ichunutil.common.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfigSyncPayloadTest
{
    // The codec only reads/writes plain bytes, so no registries are needed.
    private static RegistryFriendlyByteBuf buffer()
    {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
    }

    @Test
    void roundTrip()
    {
        byte[] toml = "[gameplay]\n\tmaxHatRenders = 42\n".getBytes(StandardCharsets.UTF_8);
        RegistryFriendlyByteBuf buf = buffer();
        ConfigSyncPayload.CODEC.encode(buf, new ConfigSyncPayload("hats_port.toml", toml));
        ConfigSyncPayload decoded = ConfigSyncPayload.CODEC.decode(buf);
        assertEquals("hats_port.toml", decoded.fileName());
        assertArrayEquals(toml, decoded.toml());
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void refusesToEncodeOversizedToml()
    {
        byte[] tooBig = new byte[ConfigSyncPayload.MAX_TOML_BYTES + 1];
        assertThrows(RuntimeException.class, () -> ConfigSyncPayload.CODEC.encode(buffer(), new ConfigSyncPayload("a.toml", tooBig)));
    }

    @Test
    void decoderRejectsOversizedLengthPrefixWithoutAllocating()
    {
        // A hostile server writes a valid file name, then claims a huge byte array.
        RegistryFriendlyByteBuf buf = buffer();
        FriendlyByteBuf.writeByteArray(buf, "a.toml".getBytes(StandardCharsets.UTF_8)); // same wire format as a short UTF-8 string
        buf.writeVarInt(Integer.MAX_VALUE);
        assertThrows(RuntimeException.class, () -> ConfigSyncPayload.CODEC.decode(buf));
    }

    @Test
    void decoderRejectsOverlongFileName()
    {
        RegistryFriendlyByteBuf buf = buffer();
        FriendlyByteBuf.writeByteArray(buf, "x".repeat(ConfigSyncPayload.MAX_FILE_NAME * 4 + 1).getBytes(StandardCharsets.UTF_8));
        FriendlyByteBuf.writeByteArray(buf, new byte[0]);
        assertThrows(RuntimeException.class, () -> ConfigSyncPayload.CODEC.decode(buf));
    }
}
