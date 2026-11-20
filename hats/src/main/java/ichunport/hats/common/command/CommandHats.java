/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: uses vanilla string arguments with SuggestionProvider instead of a custom
 * ArgumentType (so no client argument-type mapping is needed), Fabric's CommandRegistrationCallback, and 26.3
 * Commands.hasPermission(Commands.LEVEL_GAMEMASTERS). Added the reload subcommand; dropped nbt variants and
 * reextract heads (neither NBT HatParts nor bundled heads.zip exist in 26.3).
 */
package ichunport.hats.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

public final class CommandHats
{
    private CommandHats() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        dispatcher.register(Commands.literal("hats")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("reload")
                        .executes(context -> reload(context.getSource()))
                )
                .then(Commands.literal("reextract")
                        .then(Commands.literal("hats")
                                .executes(context -> reextractHats(context.getSource()))
                        )
                )
        );
    }

    private static int reload(CommandSourceStack source)
    {
        HeadHandler.load();
        MinecraftServer server = source.getServer();
        HatResourceHandler.reload().thenAccept(snapshot -> server.execute(() ->
                source.sendSuccess(() -> Component.translatable("commands.hats_port.reload.success", snapshot.hats().size()), true)
        ));
        return Command.SINGLE_SUCCESS;
    }

    private static int reextractHats(CommandSourceStack source)
    {
        MinecraftServer server = source.getServer();
        HatResourceHandler.reextract().thenAccept(count -> server.execute(() -> {
            if(count >= 0)
            {
                source.sendSuccess(() -> Component.translatable("commands.hats_port.reextract.success", count), true);
            }
            else
            {
                source.sendFailure(Component.translatable("commands.hats_port.reextract.failed"));
            }
        }));
        return Command.SINGLE_SUCCESS;
    }
}
