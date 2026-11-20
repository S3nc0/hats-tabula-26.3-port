/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Client-side view of the local player's hats and the
 * requests the GUI sends; replaces the client half of 1.16 HatHandler / EventHandlerClient. Client thread only.
 */
package ichunport.hats.client.core;

import ichunport.hats.HatsMod;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.packet.CustomiseHatPayload;
import ichunport.hats.common.packet.WearHatPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.util.ArrayList;
import java.util.List;

public final class ClientHatHandler
{
    private ClientHatHandler() {}

    /** True when the server runs Hats (it accepts our requests). Without it the GUI can only show, not change. */
    public static boolean serverHasMod()
    {
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(WearHatPayload.TYPE);
    }

    /**
     * True when every hat is free to wear: creative without hat hunting, as the server decides in
     * HatHandler.useInventory. The client only uses this to decide what to list; the server checks again.
     */
    public static boolean allHatsFree()
    {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.isCreative() && !HatsMod.configServer.enableCreativeModeHatHunting;
    }

    /** The hat the local player wears, or {@link HatPart#EMPTY}. */
    public static HatPart wornHat()
    {
        LocalPlayer player = Minecraft.getInstance().player;
        EntityHat hat = player != null ? player.getAttached(HatAttachments.ENTITY_HAT) : null;
        return hat != null ? hat.hat() : HatPart.EMPTY;
    }

    /** The local player's synced inventory. */
    public static PlayerHats inventory()
    {
        LocalPlayer player = Minecraft.getInstance().player;
        PlayerHats hats = player != null ? player.getAttached(HatAttachments.PLAYER_HATS) : null;
        return hats != null ? hats : PlayerHats.EMPTY;
    }

    /**
     * The hats the GUI should list, one entry per base hat known to this client: owned entries from the inventory,
     * or (when every hat is free) the full tree from the hat files. Hats the server knows but this client has no
     * file for are left out, since they can't be drawn.
     */
    public static List<HatPart> selectableHats()
    {
        List<HatPart> list = new ArrayList<>();
        boolean free = allHatsFree();
        PlayerHats inventory = inventory();
        for(HatInfo info : HatResourceHandler.snapshot().hats().values())
        {
            HatPart owned = inventory.get(info.name());
            if(owned != null && owned.count() > 0)
            {
                list.add(owned);
            }
            else if(free)
            {
                list.add(info.asHatPart(1));
            }
        }
        return list;
    }

    /** Asks the server to put this hat on (showing accessories and colours as given). */
    public static void requestWear(HatPart hat)
    {
        if(serverHasMod())
        {
            ClientPlayNetworking.send(new WearHatPayload(hat));
        }
    }

    public static void requestTakeOff()
    {
        requestWear(HatPart.EMPTY);
    }

    /** Saves colours, favourite and accessory visibility for one owned hat. */
    public static void requestCustomise(HatPart hat)
    {
        if(serverHasMod())
        {
            ClientPlayNetworking.send(new CustomiseHatPayload(hat));
        }
    }
}
