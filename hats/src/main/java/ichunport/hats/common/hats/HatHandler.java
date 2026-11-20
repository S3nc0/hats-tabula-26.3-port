/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: server logic over immutable HatParts stored in Fabric attachments
 * (assigning, adding and wearing hats). Packets are replaced by attachment sync; advancements, the hat launcher and
 * client-only mode are deferred (ADR-003). Everything here runs on the server thread.
 */
package ichunport.hats.common.hats;

import ichunport.hats.HatsMod;
import ichunport.hats.common.config.ConfigServer;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.head.HeadHandler;
import ichunport.hats.common.head.HeadInfo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class HatHandler
{
    public static final int MAX_COUNT = 999999999; //blame jackylam5

    private HatHandler() {}

    public static ConfigServer config()
    {
        return HatsMod.configServer;
    }

    public static EntityHat getEntityHat(LivingEntity ent)
    {
        return ent.getAttachedOrElse(HatAttachments.ENTITY_HAT, EntityHat.NONE);
    }

    public static HatPart getHatPart(LivingEntity ent)
    {
        return getEntityHat(ent).hat();
    }

    public static PlayerHats getPlayerHats(Player player)
    {
        return player.getAttachedOrElse(HatAttachments.PLAYER_HATS, PlayerHats.EMPTY);
    }

    public static boolean isBoss(EntityType<?> type)
    {
        HeadInfo info = HeadHandler.get(type);
        return info != null && info.isBoss();
    }

    public static boolean canWearHat(LivingEntity ent)
    {
        HeadInfo info = HeadHandler.get(ent.getType());
        return info != null && info.canWearHat() && !config().isMobDisabled(EntityType.getKey(ent.getType()));
    }

    public static double getHatChance(LivingEntity ent)
    {
        Double override = config().overrideChanceFor(EntityType.getKey(ent.getType()));
        if(override != null)
        {
            return override;
        }
        double chance = config().hatChance;
        if(isBoss(ent.getType()))
        {
            chance += config().bossHatChanceBonus;
        }
        return chance;
    }

    /** Called when a mob joins a server level: roll once, then remember the result (1.16 onEntityJoinedWorld). */
    public static void onMobLoaded(LivingEntity ent)
    {
        EntityHat current = getEntityHat(ent);
        if(current.allocated())
        {
            HatPart validated = validate(current.hat());
            if(!validated.equals(current.hat()))
            {
                ent.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(validated));
            }
            return;
        }
        if(HatResourceHandler.snapshot().hats().isEmpty())
        {
            return; //nothing loaded yet; leave unallocated so the mob rolls on its next load
        }
        HatPart hat = HatPart.EMPTY;
        if(canWearHat(ent) && ent.getRandom().nextDouble() < getHatChance(ent))
        {
            hat = rollHat(ent);
        }
        ent.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(hat));
    }

    /** 1.16 assignHat: seeded by the server seed + the mob's UUID, so a mob always rolls the same hat. */
    public static HatPart rollHat(LivingEntity ent)
    {
        HatPools pools = HatPools.get(config());
        Random random = new Random(Math.abs((config().randSeed + ent.getUUID()).hashCode()) * 425480085L); //Chat contributed random

        double chance = random.nextDouble();
        boolean boss = isBoss(ent.getType());
        if(boss)
        {
            chance += config().bossRarityBonus;
        }
        EnumRarity rarity = pools.rarityForChance(chance);
        List<List<HatInfo>> candidates = pools.pools(rarity);
        for(int r = rarity.ordinal(); candidates.isEmpty() && r >= 0; r--) //1.16 crashed on an empty rarity; step down instead
        {
            candidates = pools.pools(EnumRarity.values()[r]);
        }
        if(candidates.isEmpty())
        {
            return HatPart.EMPTY;
        }
        List<HatInfo> pool = candidates.get(random.nextInt(candidates.size()));
        HatInfo info = pool.get(random.nextInt(pool.size()));

        HeadInfo head = HeadHandler.get(ent.getType());
        int count = head != null ? head.headCount() : 1;
        return HatPart.of(info.name()).withCount(count).withChildren(rollAccessories(info, ent, boss, pools));
    }

    /** 1.16 assignAccessoriesToPart: each accessory rolls its rarity chance; per layer only one survives. */
    private static List<HatPart> rollAccessories(HatInfo info, LivingEntity ent, boolean boss, HatPools pools)
    {
        List<HatInfo> spawning = new ArrayList<>();
        Map<String, List<HatInfo>> conflicts = new HashMap<>();
        Random random = new Random();
        for(HatInfo accessory : info.accessories())
        {
            double accChance = config().rarityIndividual(pools.rarity(accessory));
            random.setSeed(Math.abs((config().randSeed + ent.getUUID() + accessory.fullName()).hashCode()) * 53579997854L); //Chat contributed random
            if(boss)
            {
                accChance += config().bossRarityBonus;
            }
            if(random.nextDouble() < accChance)
            {
                spawning.add(accessory);
                for(String layer : accessory.accessoryLayers())
                {
                    conflicts.computeIfAbsent(layer, k -> new ArrayList<>()).add(accessory);
                }
            }
        }
        for(List<HatInfo> conflict : conflicts.values())
        {
            List<HatInfo> left = new ArrayList<>(conflict);
            left.retainAll(spawning);
            while(left.size() > 1)
            {
                HatInfo loser = left.remove(ent.getRandom().nextInt(left.size())); //YOU LOST THE COIN TOSS
                spawning.remove(loser);
            }
        }
        List<HatPart> parts = new ArrayList<>();
        for(HatInfo accessory : spawning)
        {
            parts.add(HatPart.of(accessory.name()).withChildren(rollAccessories(accessory, ent, boss, pools)));
        }
        return parts;
    }

    /**
     * Drops parts whose hat file is gone (1.16 checkValidity), so a removed hat never reaches a client.
     * Returns {@link HatPart#EMPTY} if the base hat itself is unknown.
     */
    public static HatPart validate(HatPart part)
    {
        if(!part.isAHat())
        {
            return part;
        }
        HatInfo info = HatResourceHandler.snapshot().get(part.name());
        if(info == null)
        {
            return HatResourceHandler.snapshot().hats().isEmpty() ? part : HatPart.EMPTY;
        }
        return validateChildren(part, info);
    }

    private static HatPart validateChildren(HatPart part, HatInfo info)
    {
        List<HatPart> kept = new ArrayList<>();
        for(HatPart child : part.children())
        {
            for(HatInfo accessory : info.accessories())
            {
                if(accessory.name().equals(child.name()))
                {
                    kept.add(validateChildren(child, accessory));
                    break;
                }
            }
        }
        return part.withChildren(kept);
    }

    /** Whether hats come from the player's inventory, rather than every hat being free (creative, 1.16 useInventory). */
    public static boolean useInventory(Player player)
    {
        return !(player.isCreative() && !config().enableCreativeModeHatHunting);
    }

    /**
     * Adds a hat (and its accessories) to a player's inventory, the way killing a hatted mob does (1.16 addHat).
     * Returns the names of what was new to the player (base hat first if it was new), empty if nothing was.
     */
    public static List<String> addHat(ServerPlayer player, HatPart hatToAdd)
    {
        HatPart valid = validate(hatToAdd);
        if(!valid.isAHat())
        {
            return List.of();
        }
        PlayerHats hats = getPlayerHats(player);
        HatPart existing = hats.get(valid.name());
        List<String> newNames = new ArrayList<>();
        if(existing == null)
        {
            newNames.add(valid.name());
            existing = HatPart.of(valid.name()).withCount(0).withShowing(false);
        }
        collectNewNames(existing, valid, newNames);
        HatPart merged = add(existing, valid.mapTree(p -> p.withShowing(false)));
        if(!newNames.isEmpty())
        {
            merged = merged.withNew(true);
        }
        player.setAttached(HatAttachments.PLAYER_HATS, hats.with(merged));
        return newNames;
    }

    /**
     * Adjusts inventory counts for {@code hatToAdd} (positive or negative, clamped to {@code [0, MAX_COUNT]}) using the
     * same recursive merge as {@link #addHat}. Unlike {@link #addHat}, accepts zero/negative counts on the root or
     * accessories so commands can decrement counts or add accessories without changing the base hat's count.
     */
    public static void addCount(ServerPlayer player, HatPart hatToAdd)
    {
        if(hatToAdd.name().isEmpty())
        {
            return;
        }
        HatInfo info = HatResourceHandler.snapshot().get(hatToAdd.name());
        if(info == null && !HatResourceHandler.snapshot().hats().isEmpty())
        {
            return;
        }
        HatPart valid = (info != null ? validateChildren(hatToAdd, info) : hatToAdd).mapTree(p -> p.withShowing(false));
        PlayerHats hats = getPlayerHats(player);
        HatPart existing = hats.get(valid.name());
        if(existing == null)
        {
            HatPart positiveOnly = pruneUnownedNonPositive(null, valid);
            if(positiveOnly == null)
            {
                return;
            }
            existing = HatPart.of(positiveOnly.name()).withCount(0).withShowing(false);
            HatPart merged = add(existing, positiveOnly).withNew(true);
            player.setAttached(HatAttachments.PLAYER_HATS, hats.with(merged));
            return;
        }
        HatPart filtered = pruneUnownedNonPositive(existing, valid);
        if(filtered == null)
        {
            return;
        }
        List<String> newNames = new ArrayList<>();
        collectNewNames(existing, filtered, newNames);
        HatPart merged = add(existing, filtered);
        if(!newNames.isEmpty())
        {
            merged = merged.withNew(true);
        }
        player.setAttached(HatAttachments.PLAYER_HATS, hats.with(merged));
    }

    private static HatPart pruneUnownedNonPositive(HatPart existing, HatPart delta)
    {
        boolean ownedHere = existing != null;
        List<HatPart> keptChildren = new ArrayList<>();
        for(HatPart child : delta.children())
        {
            HatPart existingChild = existing != null ? existing.child(child.name()) : null;
            HatPart kept = pruneUnownedNonPositive(existingChild, child);
            if(kept != null)
            {
                keptChildren.add(kept);
            }
        }
        if(!ownedHere && delta.count() <= 0 && keptChildren.isEmpty())
        {
            return null;
        }
        int clamped = !ownedHere && delta.count() < 0 ? 0 : delta.count();
        return delta.withCount(clamped).withChildren(keptChildren);
    }

    /** Removes a base hat (when {@code accessoryName} is null) or an accessory anywhere under it from the player's inventory. */
    public static boolean removeHat(ServerPlayer player, String baseName, String accessoryName)
    {
        PlayerHats hats = getPlayerHats(player);
        if(accessoryName == null)
        {
            if(hats.get(baseName) == null)
            {
                return false;
            }
            List<HatPart> remaining = new ArrayList<>(hats.inventory().size());
            for(HatPart part : hats.inventory())
            {
                if(!part.name().equals(baseName))
                {
                    remaining.add(part);
                }
            }
            player.setAttached(HatAttachments.PLAYER_HATS, new PlayerHats(PlayerHats.CURRENT_VERSION, remaining));
            return true;
        }
        HatPart base = hats.get(baseName);
        if(base == null)
        {
            return false;
        }
        boolean[] removed = {false};
        HatPart updated = removeChild(base, accessoryName, removed);
        if(!removed[0])
        {
            return false;
        }
        player.setAttached(HatAttachments.PLAYER_HATS, hats.with(updated));
        return true;
    }

    private static HatPart removeChild(HatPart parent, String targetName, boolean[] removed)
    {
        List<HatPart> kept = new ArrayList<>(parent.children().size());
        for(HatPart child : parent.children())
        {
            if(child.name().equals(targetName))
            {
                removed[0] = true;
            }
            else
            {
                kept.add(removeChild(child, targetName, removed));
            }
        }
        return parent.withChildren(kept);
    }

    /** 1.16 HatPart.add: sums counts recursively; accessories the target lacks are appended and marked new. */
    static HatPart add(HatPart target, HatPart source)
    {
        long sum = (long)target.count() + source.count();
        int count = (int)Math.max(0, Math.min(MAX_COUNT, sum));
        List<HatPart> children = new ArrayList<>(target.children());
        List<HatPart> unmatched = new ArrayList<>(source.children());
        for(int i = 0; i < children.size(); i++)
        {
            for(int j = unmatched.size() - 1; j >= 0; j--)
            {
                if(children.get(i).name().equals(unmatched.get(j).name()))
                {
                    children.set(i, add(children.get(i), unmatched.remove(j)));
                    break;
                }
            }
        }
        for(HatPart newPart : unmatched)
        {
            children.add(newPart.count() > 0 ? newPart.withNew(true) : newPart);
        }
        return target.withCount(count).withChildren(children);
    }

    private static void collectNewNames(HatPart owned, HatPart added, List<String> names)
    {
        for(HatPart child : added.children())
        {
            HatPart ownedChild = owned.child(child.name());
            if(ownedChild == null || ownedChild.count() <= 0)
            {
                names.add(child.name());
            }
            collectNewNames(ownedChild != null ? ownedChild : HatPart.EMPTY, child, names);
        }
    }

    /** 1.16 hasFullPart: the owned part has at least {@code wanted.count} of the hat and of every accessory in it. */
    static boolean hasFullPart(HatPart owned, HatPart wanted)
    {
        if(owned.name().isEmpty() || !owned.name().equals(wanted.name()) || owned.count() < wanted.count())
        {
            return false;
        }
        for(HatPart wantedChild : wanted.children())
        {
            HatPart ownedChild = owned.child(wantedChild.name());
            if(ownedChild == null || !hasFullPart(ownedChild, wantedChild))
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Sets the hat a player wears after checking ownership (server side of the 1.16 PacketHatCustomisation). Only
     * showing accessories are kept; the count is forced to 1. Returns false (and changes nothing) if the player
     * doesn't own what they asked for.
     */
    public static boolean setPlayerHat(ServerPlayer player, HatPart requested)
    {
        if(!requested.isAHat() && requested.name().isEmpty())
        {
            player.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(HatPart.EMPTY));
            return true;
        }
        HatPart wanted = stripHidden(validate(requested)).mapTree(p -> p.withCount(1).withNew(false).withFavourite(false));
        if(!wanted.isAHat() || !wanted.name().equals(requested.name()))
        {
            return false;
        }
        if(useInventory(player))
        {
            HatPart owned = getPlayerHats(player).get(wanted.name());
            if(owned == null || !hasFullPart(owned, wanted))
            {
                return false;
            }
        }
        player.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(wanted));
        return true;
    }

    private static HatPart stripHidden(HatPart part)
    {
        List<HatPart> kept = new ArrayList<>();
        for(HatPart child : part.children())
        {
            if(child.showing())
            {
                kept.add(stripHidden(child));
            }
        }
        return part.withShowing(true).withChildren(kept);
    }

    /**
     * Applies the player's per-hat customisation (colour, favourite, which accessories show) to their inventory entry,
     * without touching counts. Unknown hats or accessories are ignored.
     */
    public static boolean customiseInventoryHat(ServerPlayer player, HatPart customised)
    {
        PlayerHats hats = getPlayerHats(player);
        HatPart owned = hats.get(customised.name());
        if(owned == null)
        {
            return false;
        }
        player.setAttached(HatAttachments.PLAYER_HATS, hats.with(copyPersonalisation(owned, customised)));
        return true;
    }

    private static HatPart copyPersonalisation(HatPart owned, HatPart from)
    {
        List<HatPart> children = new ArrayList<>(owned.children().size());
        for(HatPart child : owned.children())
        {
            HatPart fromChild = from.child(child.name());
            children.add(fromChild != null ? copyPersonalisation(child, fromChild) : child);
        }
        return new HatPart(owned.name(), owned.count(), from.favourite(), from.isNew(), from.showing(), from.colour(), from.hsb(), from.enchanted(), children);
    }
}
