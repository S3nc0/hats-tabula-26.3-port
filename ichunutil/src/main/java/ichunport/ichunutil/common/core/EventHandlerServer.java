/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.core;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

public class EventHandlerServer
{
    private static volatile MinecraftServer serverInstance;
    private static boolean initialized;

    public static synchronized void init()
    {
        if(!initialized)
        {
            initialized = true;
            ServerLifecycleEvents.SERVER_STARTING.register(server -> serverInstance = server);
            ServerLifecycleEvents.SERVER_STOPPING.register(server -> serverInstance = null);
        }
    }

    @Nullable
    public static MinecraftServer getServerInstance()
    {
        return serverInstance;
    }

    public final void registerPlayerLoggedInListener(Consumer<ServerPlayer> consumer)
    {
        ServerPlayConnectionEvents.INIT.register((handler, server) -> consumer.accept(handler.getPlayer()));
    }

    public final void registerPlayerLoggedOutListener(Consumer<ServerPlayer> consumer)
    {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> consumer.accept(handler.getPlayer()));
    }

    public final void registerServerAboutToStartListener(Consumer<MinecraftServer> consumer)
    {
        ServerLifecycleEvents.SERVER_STARTING.register(consumer::accept);
    }

    public final void registerServerStoppingListener(Consumer<MinecraftServer> consumer)
    {
        ServerLifecycleEvents.SERVER_STOPPING.register(consumer::accept);
    }

    public final void registerCommandRegistrationListener(Consumer<CommandDispatcher<CommandSourceStack>> consumer)
    {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> consumer.accept(dispatcher));
    }

    public static boolean isFakePlayer(ServerPlayer player)
    {
        return player instanceof FakePlayer || player.connection == null || player.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("fakeplayer");
    }
}
