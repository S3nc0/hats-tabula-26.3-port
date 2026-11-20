/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: Forge events become Fabric callbacks; capabilities become attachments,
 * so login/clone/tracking packets are no longer needed (Fabric syncs and copies attachments itself).
 */
package ichunport.hats.common.core;

import ichunport.hats.common.command.CommandHats;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.packet.CustomiseHatPayload;
import ichunport.hats.common.packet.WearHatPayload;
import ichunport.ichunutil.common.network.Networking;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class EventHandlerServer
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");

    private EventHandlerServer() {}

    public static void init()
    {
        //The hats must be known before the first mob loads, or every mob would roll against an empty set.
        ServerLifecycleEvents.SERVER_STARTING.register(server -> HatResourceHandler.awaitLoaded());

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> CommandHats.register(dispatcher));

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if(entity instanceof LivingEntity living && !(entity instanceof Player)) //don't allocate player hats.
            {
                HatHandler.onMobLoaded(living);
            }
        });

        ServerLivingEntityEvents.AFTER_DEATH.register(EventHandlerServer::onLivingDeath);

        //Rates: the GUI sends one request per click; 10/s sustained with a burst of 20 is far above human use.
        Networking.registerServerbound(WearHatPayload.TYPE, WearHatPayload.CODEC, 20, 10D, (payload, player) -> {
            if(!HatHandler.setPlayerHat(player, payload.hat()))
            {
                LOGGER.debug("Refused hat {} for {}: not owned", payload.hat().name(), player.getGameProfile().name());
            }
        });
        Networking.registerServerbound(CustomiseHatPayload.TYPE, CustomiseHatPayload.CODEC, 20, 10D, (payload, player) -> HatHandler.customiseInventoryHat(player, payload.hat()));
    }

    /** 1.16 onLivingDeath: a player killer unlocks the hat; a hatless mob killer may take it over. */
    private static void onLivingDeath(LivingEntity dead, DamageSource source)
    {
        if(dead instanceof Player || dead.isRemoved())
        {
            return;
        }
        HatPart hat = HatHandler.getHatPart(dead);
        if(!hat.isAHat())
        {
            return;
        }
        Entity killer = source.getEntity();
        if(killer instanceof ServerPlayer player && !(killer instanceof FakePlayer))
        {
            List<String> newNames = HatHandler.addHat(player, hat);
            if(!newNames.isEmpty())
            {
                player.sendSystemMessage(Component.translatable("hats.unlock.new", String.join(", ", newNames)), true);
            }
        }
        else if(killer instanceof LivingEntity living && living.isAlive() && !(killer instanceof Player) && HatHandler.config().mobHatTakeover)
        {
            if(HatHandler.canWearHat(living) && !HatHandler.getHatPart(living).isAHat())
            {
                living.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(hat));
            }
        }
    }
}
