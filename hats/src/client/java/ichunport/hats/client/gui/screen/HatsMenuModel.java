/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.client.gui.screen;

import ichunport.hats.HatsMod;
import ichunport.hats.client.core.ClientHatHandler;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.EnumRarity;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatPools;
import ichunport.hats.common.hats.HatResourceHandler;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Shared client model for the Hats selection menus ({@link HatsScreen} and legacy {@link ichunport.hats.client.gui.WorkspaceHats}):
 * hat source building, ownership checks, server-packet actions, customisation persistence, filters, sorting, and collection progress.
 */
public class HatsMenuModel
{
    public static final String POOL_ALL = "__all__";
    public static final String POOL_STANDARD = "__standard__";

    public enum OwnershipFilter
    {
        ALL("hats.gui.filter.ownership.all"),
        OWNED("hats.gui.filter.ownership.owned"),
        UNOWNED("hats.gui.filter.ownership.unowned");

        private final String langKey;

        OwnershipFilter(String langKey)
        {
            this.langKey = langKey;
        }

        public Component label()
        {
            return Component.translatable(langKey);
        }
    }

    public enum SortMode
    {
        NAME("hats.gui.sort.name"),
        TIER("hats.gui.sort.tier"),
        NEWEST("hats.gui.sort.newest"),
        WORTH("hats.gui.sort.worth");

        private final String langKey;

        SortMode(String langKey)
        {
            this.langKey = langKey;
        }

        public Component label()
        {
            return Component.translatable(langKey);
        }
    }

    public record PoolOption(String id, Component label)
    {
        @Override
        public boolean equals(Object o)
        {
            return o instanceof PoolOption other && id.equals(other.id);
        }

        @Override
        public int hashCode()
        {
            return id.hashCode();
        }
    }

    public record TierCount(int owned, int total) {}

    public record AccessoryEntry(HatPart part, int depth) {}

    private HatPart selected;
    private final List<HatPart> changedHats = new ArrayList<>();
    private final Runnable onRefresh;
    private final Random random = new Random();

    // Filters & sorting used by HatsScreen
    private final EnumSet<EnumRarity> enabledTiers = EnumSet.allOf(EnumRarity.class);
    private String poolFilter = POOL_ALL;
    private OwnershipFilter ownershipFilter = OwnershipFilter.ALL;
    private boolean favouritesOnly;
    private boolean hasAccessoriesOnly;
    private SortMode sortMode = SortMode.NAME;
    private String query = "";

    public HatsMenuModel(Runnable onRefresh)
    {
        this.onRefresh = onRefresh;
        this.selected = ClientHatHandler.wornHat();
    }

    public HatPart selected()
    {
        return selected;
    }

    public void setSelected(HatPart selected)
    {
        this.selected = selected != null ? selected : HatPart.EMPTY;
    }

    public List<HatPart> changedHats()
    {
        return changedHats;
    }

    public boolean usePlayerInventory()
    {
        return !ClientHatHandler.allHatsFree();
    }

    public boolean isOwnedInInventory(String hatName)
    {
        return !hatName.isEmpty() && ClientHatHandler.inventory().get(hatName) != null;
    }

    public boolean isUsable(HatPart part)
    {
        return part.isAHat() && (!usePlayerInventory() || part.count() > 0);
    }

    public List<HatPart> getHatPartSource()
    {
        boolean allFree = ClientHatHandler.allHatsFree();
        PlayerHats inventory = ClientHatHandler.inventory();
        Map<String, HatPart> changedByName = Map.of();
        if(!changedHats.isEmpty())
        {
            changedByName = new HashMap<>(changedHats.size());
            for(HatPart changed : changedHats)
            {
                changedByName.put(changed.name(), changed);
            }
        }
        var hats = HatResourceHandler.snapshot().hats().values();
        List<HatPart> list = new ArrayList<>(hats.size());
        for(HatInfo info : hats)
        {
            HatPart owned = inventory.get(info.name());
            HatPart part = HatPartHelper.buildDisplayPart(info, owned, allFree);
            HatPart changed = changedByName.get(part.name());
            if(changed != null)
            {
                part = HatPartHelper.copyPersonalisation(part, changed);
            }
            list.add(part);
        }
        return list;
    }

    public void recordChangedHat(HatPart origin)
    {
        if(origin.name().isEmpty())
        {
            return;
        }
        changedHats.removeIf(h -> h.name().equals(origin.name()));
        changedHats.add(origin);
    }

    public void selectHat(HatPart origin, @Nullable HatPart clickedLevel, boolean clearNewFlag)
    {
        HatPart next = origin;
        if(clearNewFlag && clickedLevel != null && clickedLevel.isNew())
        {
            HatPart updatedLevel = clickedLevel.withNew(false);
            next = HatPartHelper.setModifier(origin, updatedLevel);
            recordChangedHat(next);
            if(isOwnedInInventory(next.name()))
            {
                ClientHatHandler.requestCustomise(next);
            }
        }
        this.selected = next;
    }

    public void applyCustomisation(HatPart updatedOrigin, boolean persistToServer)
    {
        if(updatedOrigin.name().isEmpty())
        {
            return;
        }
        recordChangedHat(updatedOrigin);
        if(this.selected.name().equals(updatedOrigin.name()))
        {
            this.selected = updatedOrigin;
        }
        if(persistToServer && isOwnedInInventory(updatedOrigin.name()))
        {
            ClientHatHandler.requestCustomise(updatedOrigin);
        }
        onRefresh.run();
    }

    public void wear(HatPart hat)
    {
        if(hat.isAHat())
        {
            ClientHatHandler.requestWear(hat.withShowing(true));
        }
    }

    public void takeOff()
    {
        ClientHatHandler.requestTakeOff();
        this.selected = HatPart.EMPTY;
        onRefresh.run();
    }

    public boolean toggleSelectedFavourite()
    {
        if(!selected.isAHat() || !isOwnedInInventory(selected.name()))
        {
            return false;
        }
        HatPart updated = selected.withFavourite(!selected.favourite());
        applyCustomisation(updated, true);
        return true;
    }

    public @Nullable HatPart pickRandomOwnedHat(List<HatPart> preferredList, boolean shiftHue)
    {
        List<HatPart> candidates = new ArrayList<>();
        for(HatPart part : preferredList)
        {
            if(isOwnedInInventory(part.name()) && isUsable(part))
            {
                candidates.add(part);
            }
        }
        if(candidates.isEmpty())
        {
            for(HatPart part : getHatPartSource())
            {
                if(isOwnedInInventory(part.name()) && isUsable(part))
                {
                    candidates.add(part);
                }
            }
        }
        if(candidates.isEmpty() && !usePlayerInventory())
        {
            for(HatPart part : preferredList)
            {
                if(isUsable(part))
                {
                    candidates.add(part);
                }
            }
            if(candidates.isEmpty())
            {
                for(HatPart part : getHatPartSource())
                {
                    if(isUsable(part))
                    {
                        candidates.add(part);
                    }
                }
            }
        }
        if(candidates.isEmpty())
        {
            return null;
        }
        HatPart chosen = chooseAvoidingCurrent(candidates);
        if(shiftHue)
        {
            chosen = chosen.withColour(chosen.colour(),
                    new HatPart.Hsb(random.nextFloat(), chosen.hsb().s(), chosen.hsb().b()),
                    chosen.enchanted());
        }
        selectHat(chosen, chosen, chosen.isNew());
        return this.selected;
    }

    private HatPart chooseAvoidingCurrent(List<HatPart> candidates)
    {
        if(candidates.size() > 1 && selected.isAHat())
        {
            List<HatPart> others = new ArrayList<>(candidates.size() - 1);
            for(HatPart candidate : candidates)
            {
                if(!candidate.name().equals(selected.name()))
                {
                    others.add(candidate);
                }
            }
            if(!others.isEmpty())
            {
                return others.get(random.nextInt(others.size()));
            }
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    // ---- Filters & sorting ----

    public boolean isTierEnabled(EnumRarity rarity)
    {
        return enabledTiers.contains(rarity);
    }

    public void setTierEnabled(EnumRarity rarity, boolean enabled)
    {
        if(enabled)
        {
            enabledTiers.add(rarity);
        }
        else
        {
            enabledTiers.remove(rarity);
        }
    }

    public String poolFilter()
    {
        return poolFilter;
    }

    public void setPoolFilter(String poolFilter)
    {
        this.poolFilter = poolFilter;
    }

    public OwnershipFilter ownershipFilter()
    {
        return ownershipFilter;
    }

    public void setOwnershipFilter(OwnershipFilter ownershipFilter)
    {
        this.ownershipFilter = ownershipFilter;
    }

    public boolean favouritesOnly()
    {
        return favouritesOnly;
    }

    public void setFavouritesOnly(boolean favouritesOnly)
    {
        this.favouritesOnly = favouritesOnly;
    }

    public boolean hasAccessoriesOnly()
    {
        return hasAccessoriesOnly;
    }

    public void setHasAccessoriesOnly(boolean hasAccessoriesOnly)
    {
        this.hasAccessoriesOnly = hasAccessoriesOnly;
    }

    public SortMode sortMode()
    {
        return sortMode;
    }

    public void setSortMode(SortMode sortMode)
    {
        this.sortMode = sortMode;
    }

    public String query()
    {
        return query;
    }

    public void setQuery(String query)
    {
        this.query = query != null ? query : "";
    }

    public List<PoolOption> availablePools()
    {
        Map<String, Integer> poolCounts = poolCounts();
        List<PoolOption> options = new ArrayList<>();
        options.add(new PoolOption(POOL_ALL, Component.translatable("hats.gui.filter.pool.all")));
        options.add(new PoolOption(POOL_STANDARD, Component.translatable("hats.gui.filter.pool.standard")));
        List<String> sharedPools = new ArrayList<>();
        for(Map.Entry<String, Integer> e : poolCounts.entrySet())
        {
            if(e.getValue() >= 2)
            {
                sharedPools.add(e.getKey());
            }
        }
        sharedPools.sort(String::compareToIgnoreCase);
        for(String pool : sharedPools)
        {
            options.add(new PoolOption(pool, poolLabel(pool)));
        }
        return options;
    }

    private static Component poolLabel(String pool)
    {
        if("contributors".equals(pool))
        {
            return Component.translatable("hats.gui.filter.pool.contributors");
        }
        return Component.literal(Character.toUpperCase(pool.charAt(0)) + pool.substring(1));
    }

    private static Map<String, Integer> poolCounts()
    {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for(HatInfo info : HatResourceHandler.snapshot().hats().values())
        {
            String pool = info.notes().pool();
            if(pool != null && !pool.isEmpty())
            {
                counts.merge(pool, 1, Integer::sum);
            }
        }
        return counts;
    }

    public List<HatPart> filteredAndSorted()
    {
        List<HatPart> source = getHatPartSource();
        Map<String, Integer> poolCounts = poolCounts();
        HatPools pools = HatPools.get(HatsMod.configServer);
        String lower = query.trim().toLowerCase(Locale.ROOT);
        boolean hasQuery = !lower.isEmpty();

        List<HatPart> filtered = new ArrayList<>(source.size());
        Map<String, String> nameCache = new HashMap<>(source.size());
        Map<String, EnumRarity> rarityCache = new HashMap<>(source.size());
        Map<String, Integer> worthCache = new HashMap<>(source.size());

        for(HatPart part : source)
        {
            HatInfo info = HatPartHelper.findInfo(null, part);
            EnumRarity rarity = info != null ? pools.rarity(info) : EnumRarity.COMMON;
            if(!enabledTiers.contains(rarity))
            {
                continue;
            }
            if(!matchesPool(info, poolCounts))
            {
                continue;
            }
            boolean owned = isOwnedInInventory(part.name());
            if(ownershipFilter == OwnershipFilter.OWNED && !owned)
            {
                continue;
            }
            if(ownershipFilter == OwnershipFilter.UNOWNED && owned)
            {
                continue;
            }
            if(favouritesOnly && !HatPartHelper.hasFavourite(part))
            {
                continue;
            }
            if(hasAccessoriesOnly && !matchesHasAccessories(part, owned))
            {
                continue;
            }
            String plain = plainName(info, part);
            if(hasQuery && !plain.toLowerCase(Locale.ROOT).contains(lower) && !HatPartHelper.has(part, lower))
            {
                continue;
            }
            filtered.add(part);
            nameCache.put(part.name(), plain);
            rarityCache.put(part.name(), rarity);
            worthCache.put(part.name(), info != null ? pools.worth(info) : 0);
        }

        Comparator<HatPart> byName = Comparator.comparing(p -> nameCache.getOrDefault(p.name(), p.name()), String::compareToIgnoreCase);
        Comparator<HatPart> comparator = switch(sortMode)
        {
            case NAME -> byName;
            case TIER -> Comparator.<HatPart>comparingInt(p -> rarityCache.getOrDefault(p.name(), EnumRarity.COMMON).ordinal())
                    .reversed().thenComparing(byName);
            case NEWEST -> Comparator.<HatPart, Boolean>comparing(HatPartHelper::hasNew)
                    .reversed()
                    .thenComparing(Comparator.<HatPart, Boolean>comparing(p -> isOwnedInInventory(p.name())).reversed())
                    .thenComparing(byName);
            case WORTH -> Comparator.<HatPart>comparingInt(p -> worthCache.getOrDefault(p.name(), 0))
                    .reversed().thenComparing(byName);
        };
        filtered.sort(comparator);
        return filtered;
    }

    private boolean matchesPool(@Nullable HatInfo info, Map<String, Integer> poolCounts)
    {
        if(POOL_ALL.equals(poolFilter))
        {
            return true;
        }
        String pool = info != null ? info.notes().pool() : null;
        boolean isShared = pool != null && poolCounts.getOrDefault(pool, 0) >= 2;
        if(POOL_STANDARD.equals(poolFilter))
        {
            return !isShared;
        }
        return poolFilter.equals(pool);
    }

    private static boolean matchesHasAccessories(HatPart part, boolean owned)
    {
        if(owned)
        {
            return HatPartHelper.hasUnlockedAccessory(part);
        }
        return !part.children().isEmpty();
    }

    // ---- Metadata & progress ----

    public static Component tierLabel(EnumRarity rarity)
    {
        return Component.translatable("hats.tier." + rarity.name().toLowerCase(Locale.ROOT));
    }

    public static Component shortTierLabel(EnumRarity rarity)
    {
        return Component.translatable("hats.tier." + rarity.name().toLowerCase(Locale.ROOT) + ".short");
    }

    public static Component displayName(@Nullable HatInfo info, HatPart part)
    {
        if(info != null && info.langKey() != null)
        {
            return Component.translatable(info.langKey());
        }
        return Component.literal(part.name());
    }

    public static String plainName(@Nullable HatInfo info, HatPart part)
    {
        return displayName(info, part).getString();
    }

    public static @Nullable Component description(@Nullable HatInfo info)
    {
        if(info == null)
        {
            return null;
        }
        if(info.langKey() != null && Language.getInstance().has(info.langKey() + ".desc"))
        {
            return Component.translatable(info.langKey() + ".desc");
        }
        String rawDesc = info.notes().description();
        if(rawDesc != null && !rawDesc.isEmpty())
        {
            return Component.literal(rawDesc);
        }
        return null;
    }

    public static EnumRarity rarity(@Nullable HatInfo info)
    {
        return info == null ? EnumRarity.COMMON : HatPools.get(HatsMod.configServer).rarity(info);
    }

    public static int worth(@Nullable HatInfo info)
    {
        return info == null ? 0 : HatPools.get(HatsMod.configServer).worth(info);
    }

    public Map<EnumRarity, TierCount> tierProgress()
    {
        int[] owned = new int[EnumRarity.values().length];
        int[] total = new int[EnumRarity.values().length];
        HatPools pools = HatPools.get(HatsMod.configServer);
        PlayerHats inv = ClientHatHandler.inventory();
        for(HatInfo info : HatResourceHandler.snapshot().hats().values())
        {
            int idx = pools.rarity(info).ordinal();
            total[idx]++;
            if(inv.get(info.name()) != null)
            {
                owned[idx]++;
            }
        }
        EnumMap<EnumRarity, TierCount> map = new EnumMap<>(EnumRarity.class);
        for(EnumRarity r : EnumRarity.values())
        {
            map.put(r, new TierCount(owned[r.ordinal()], total[r.ordinal()]));
        }
        return map;
    }

    // ---- Accessories & conflict detection ----

    public static List<AccessoryEntry> flattenedAccessories(HatPart origin)
    {
        List<AccessoryEntry> out = new ArrayList<>();
        if(!origin.isAHat())
        {
            return out;
        }
        for(HatPart child : origin.children())
        {
            collectAccessories(child, 0, out);
        }
        return out;
    }

    private static void collectAccessories(HatPart node, int depth, List<AccessoryEntry> out)
    {
        out.add(new AccessoryEntry(node, depth));
        for(HatPart child : node.children())
        {
            collectAccessories(child, depth + 1, out);
        }
    }

    public static boolean hasAccessoryConflict(HatPart origin, HatPart candidate)
    {
        if(candidate.showing())
        {
            return false;
        }
        HatInfo candidateInfo = HatPartHelper.findInfo(origin, candidate);
        if(candidateInfo == null || candidateInfo.accessoryLayers().isEmpty())
        {
            return false;
        }
        Set<String> usedLayers = new HashSet<>();
        for(HatPart child : origin.children())
        {
            collectActiveLayers(origin, child, candidate.name(), usedLayers);
        }
        for(String layer : candidateInfo.accessoryLayers())
        {
            if(usedLayers.contains(layer))
            {
                return true;
            }
        }
        return false;
    }

    private static void collectActiveLayers(HatPart origin, HatPart node, String skipName, Set<String> out)
    {
        if(!node.name().equals(skipName) && node.showing())
        {
            HatInfo info = HatPartHelper.findInfo(origin, node);
            if(info != null)
            {
                out.addAll(info.accessoryLayers());
            }
        }
        for(HatPart child : node.children())
        {
            collectActiveLayers(origin, child, skipName, out);
        }
    }

    public HatPart toggleAccessory(HatPart origin, HatPart accessory, boolean showing)
    {
        HatPart updatedAcc = accessory.withShowing(showing).withNew(false);
        HatPart updatedOrigin = HatPartHelper.setModifier(origin, updatedAcc);
        if(showing)
        {
            updatedOrigin = HatPartHelper.forceShowingPath(updatedOrigin, accessory.name()).withShowing(true);
        }
        return updatedOrigin;
    }
}
