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

import com.google.common.base.Splitter;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class CommandHats
{
    private static final Splitter ON_COLON_SINGLE = Splitter.on(':').trimResults().omitEmptyStrings().limit(2);
    private static final Splitter ON_COLON_MULTI = Splitter.on(':').trimResults().omitEmptyStrings();

    private static final DynamicCommandExceptionType ERROR_UNKNOWN_HAT = new DynamicCommandExceptionType(
            name -> Component.translatableEscape("commands.hats_port.hat.unknown", name));
    private static final Dynamic2CommandExceptionType ERROR_UNKNOWN_ACCESSORY = new Dynamic2CommandExceptionType(
            (acc, hat) -> Component.translatableEscape("commands.hats_port.accessory.unknown", acc, hat));

    private static final SuggestionProvider<CommandSourceStack> HAT_SUGGESTIONS = (context, builder) -> {
        List<String> names = new ArrayList<>();
        for(HatInfo hat : HatResourceHandler.snapshot().hats().values())
        {
            names.add(hat.name());
            addAccessorySuggestions(names, hat.name(), hat.accessories());
        }
        for(int i = 0; i < names.size(); i++)
        {
            names.set(i, StringArgumentType.escapeIfRequired(names.get(i)));
        }
        return SharedSuggestionProvider.suggest(names, builder);
    };

    private CommandHats() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        dispatcher.register(Commands.literal("hats")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("setHat")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.literal("silent")
                                        .then(Commands.argument("names", StringArgumentType.string())
                                                .suggests(HAT_SUGGESTIONS)
                                                .executes(context -> setHat(
                                                        context.getSource(),
                                                        EntityArgument.getEntities(context, "targets"),
                                                        StringArgumentType.getString(context, "names"),
                                                        true
                                                ))
                                        )
                                )
                                .then(Commands.argument("names", StringArgumentType.string())
                                        .suggests(HAT_SUGGESTIONS)
                                        .executes(context -> setHat(
                                                context.getSource(),
                                                EntityArgument.getEntities(context, "targets"),
                                                StringArgumentType.getString(context, "names"),
                                                false
                                        ))
                                )
                        )
                )
                .then(Commands.literal("getHat")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(context -> getHat(
                                        context.getSource(),
                                        EntityArgument.getEntity(context, "target")
                                ))
                        )
                )
                .then(Commands.literal("addCount")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("names", StringArgumentType.string())
                                        .suggests(HAT_SUGGESTIONS)
                                        .then(Commands.argument("count", IntegerArgumentType.integer(-HatHandler.MAX_COUNT, HatHandler.MAX_COUNT))
                                                .executes(context -> addCount(
                                                        context.getSource(),
                                                        EntityArgument.getPlayer(context, "player"),
                                                        StringArgumentType.getString(context, "names"),
                                                        IntegerArgumentType.getInteger(context, "count")
                                                ))
                                        )
                                )
                        )
                )
                .then(Commands.literal("remove")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("names", StringArgumentType.string())
                                        .suggests(HAT_SUGGESTIONS)
                                        .executes(context -> remove(
                                                context.getSource(),
                                                EntityArgument.getPlayer(context, "player"),
                                                StringArgumentType.getString(context, "names")
                                        ))
                                )
                        )
                )
                .then(Commands.literal("clear")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> clear(
                                        context.getSource(),
                                        EntityArgument.getPlayer(context, "player")
                                ))
                        )
                )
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

    /**
     * Sets the worn hat directly on each living target (matching 1.16 admin command behaviour, which bypasses player
     * ownership checks; {@code silent} in 1.16 only suppressed the poof particle/sound packet, which is not yet ported).
     */
    private static int setHat(CommandSourceStack source, Collection<? extends Entity> targets, String namesArg, boolean silent) throws CommandSyntaxException
    {
        ResolvedHat resolved = resolveHatNames(namesArg, true);
        HatPart hat = buildWornPart(resolved.base(), new HashSet<>(resolved.accessories()));
        int count = 0;
        for(Entity entity : targets)
        {
            if(entity instanceof LivingEntity living)
            {
                living.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(hat));
                count++;
            }
        }
        final int updated = count;
        source.sendSuccess(() -> Component.translatable("commands.hats_port.setHat.success", updated), true);
        return updated;
    }

    private static int getHat(CommandSourceStack source, Entity target)
    {
        if(target instanceof LivingEntity living)
        {
            HatPart hat = HatHandler.getHatPart(living);
            if(hat.isAHat())
            {
                String text = formatHatPart(hat);
                source.sendSuccess(() -> Component.translatable("commands.hats_port.getHat.value", text), true);
                return Command.SINGLE_SUCCESS;
            }
        }
        source.sendFailure(Component.translatable("commands.hats_port.getHat.fail"));
        return 0;
    }

    public static String formatHatPart(HatPart part)
    {
        StringBuilder sb = new StringBuilder(part.name());
        List<String> details = new ArrayList<>();
        if(!part.showing())
        {
            details.add("hidden");
        }
        if(!part.colour().equals(HatPart.Colour.NONE))
        {
            HatPart.Colour c = part.colour();
            details.add(String.format(Locale.ROOT, "colour=%.2f,%.2f,%.2f,%.2f", c.r(), c.g(), c.b(), c.a()));
        }
        if(!part.hsb().isNone())
        {
            HatPart.Hsb h = part.hsb();
            details.add(String.format(Locale.ROOT, "hsb=%.2f,%.2f,%.2f", h.h(), h.s(), h.b()));
        }
        if(part.enchanted())
        {
            details.add("enchanted");
        }
        if(!details.isEmpty())
        {
            sb.append(" (").append(String.join("; ", details)).append(')');
        }
        if(!part.children().isEmpty())
        {
            sb.append(" [");
            for(int i = 0; i < part.children().size(); i++)
            {
                if(i > 0)
                {
                    sb.append(", ");
                }
                sb.append(formatHatPart(part.children().get(i)));
            }
            sb.append(']');
        }
        return sb.toString();
    }

    private static int addCount(CommandSourceStack source, ServerPlayer player, String namesArg, int count) throws CommandSyntaxException
    {
        ResolvedHat resolved = resolveHatNames(namesArg, false);
        String targetAccessory = resolved.accessories().isEmpty() ? null : resolved.accessories().get(0);
        HatPart delta = buildCountPart(resolved.base(), targetAccessory, count);
        HatHandler.addCount(player, delta);
        String addedName = targetAccessory != null ? targetAccessory : resolved.base().name();
        source.sendSuccess(() -> Component.translatable("commands.hats_port.addCount.success", addedName, player.getDisplayName()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int remove(CommandSourceStack source, ServerPlayer player, String namesArg) throws CommandSyntaxException
    {
        ResolvedHat resolved = resolveHatNames(namesArg, false);
        String accessoryName = resolved.accessories().isEmpty() ? null : resolved.accessories().get(0);
        String removedName = accessoryName != null ? accessoryName : resolved.base().name();
        if(HatHandler.removeHat(player, resolved.base().name(), accessoryName))
        {
            source.sendSuccess(() -> Component.translatable("commands.hats_port.remove.success", removedName, player.getDisplayName()), true);
            return Command.SINGLE_SUCCESS;
        }
        source.sendFailure(Component.translatable("commands.hats_port.remove.fail", removedName, player.getDisplayName()));
        return 0;
    }

    private static int clear(CommandSourceStack source, ServerPlayer player)
    {
        player.setAttached(HatAttachments.PLAYER_HATS, PlayerHats.EMPTY);
        source.sendSuccess(() -> Component.translatable("commands.hats_port.clear.success", player.getDisplayName()), true);
        return Command.SINGLE_SUCCESS;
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

    private static void addAccessorySuggestions(List<String> out, String baseName, List<HatInfo> accessories)
    {
        for(HatInfo accessory : accessories)
        {
            out.add(baseName + ":" + accessory.name());
            addAccessorySuggestions(out, baseName, accessory.accessories());
        }
    }

    private static ResolvedHat resolveHatNames(String input, boolean multi) throws CommandSyntaxException
    {
        List<String> parts = (multi ? ON_COLON_MULTI : ON_COLON_SINGLE).splitToList(input);
        if(parts.isEmpty())
        {
            throw ERROR_UNKNOWN_HAT.create(input);
        }
        HatInfo base = HatResourceHandler.snapshot().get(parts.get(0));
        if(base == null)
        {
            throw ERROR_UNKNOWN_HAT.create(parts.get(0));
        }
        List<String> accessories = new ArrayList<>();
        for(int i = 1; i < parts.size(); i++)
        {
            String accName = parts.get(i);
            if(findAccessory(base, accName) == null)
            {
                throw ERROR_UNKNOWN_ACCESSORY.create(accName, base.name());
            }
            accessories.add(accName);
        }
        return new ResolvedHat(base, accessories);
    }

    private static HatInfo findAccessory(HatInfo base, String accName)
    {
        for(HatInfo accessory : base.accessories())
        {
            HatInfo found = accessory.find(accName);
            if(found != null)
            {
                return found;
            }
        }
        return null;
    }

    private static HatPart buildCountPart(HatInfo info, String targetAccessory, int count)
    {
        if(targetAccessory == null)
        {
            return HatPart.of(info.name()).withCount(count).withShowing(false);
        }
        for(HatInfo child : info.accessories())
        {
            if(child.name().equals(targetAccessory))
            {
                return HatPart.of(info.name()).withCount(0).withShowing(false)
                        .withChildren(List.of(HatPart.of(child.name()).withCount(count).withShowing(false)));
            }
            if(child.find(targetAccessory) != null)
            {
                return HatPart.of(info.name()).withCount(0).withShowing(false)
                        .withChildren(List.of(buildCountPart(child, targetAccessory, count)));
            }
        }
        return HatPart.of(info.name()).withCount(0).withShowing(false);
    }

    private static HatPart buildWornPart(HatInfo info, Set<String> wantedAccessories)
    {
        List<HatPart> children = new ArrayList<>();
        for(HatInfo accessory : info.accessories())
        {
            if(wantedAccessories.contains(accessory.name()) || hasDescendantIn(accessory, wantedAccessories))
            {
                children.add(buildWornPart(accessory, wantedAccessories));
            }
        }
        return HatPart.of(info.name()).withChildren(children);
    }

    private static boolean hasDescendantIn(HatInfo info, Set<String> wanted)
    {
        for(HatInfo child : info.accessories())
        {
            if(wanted.contains(child.name()) || hasDescendantIn(child, wanted))
            {
                return true;
            }
        }
        return false;
    }

    private record ResolvedHat(HatInfo base, List<String> accessories) {}
}
