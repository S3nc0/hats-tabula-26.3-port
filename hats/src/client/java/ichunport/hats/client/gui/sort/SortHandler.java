package ichunport.hats.client.gui.sort;

import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class SortHandler
{
    public static final Map<String, Supplier<HatSorter>> SORTERS = new LinkedHashMap<>();

    static
    {
        SORTERS.put("filterContributor", FilterContributor::new);
        SORTERS.put("filterHas", FilterHas::new);
        SORTERS.put("filterHasAccessories", FilterHasAccessories::new);
        SORTERS.put("filterNotFavourite", FilterNotFavourite::new);
        SORTERS.put("filterUndiscovered", FilterUndiscovered::new);

        SORTERS.put("sorterAlphabetical", SorterAlphabetical::new);
        SORTERS.put("sorterCount", SorterCount::new);
        SORTERS.put("sorterDiscovered", SorterDiscovered::new);
        SORTERS.put("sorterFavourite", SorterFavourite::new);
        SORTERS.put("sorterNew", SorterNew::new);
        SORTERS.put("sorterRarity", SorterRarity::new);
    }

    private SortHandler() {}

    public static List<HatSorter> parse(List<String> configEntries)
    {
        List<HatSorter> result = new ArrayList<>();
        if(configEntries == null)
        {
            return result;
        }
        for(String entry : configEntries)
        {
            if(entry == null || entry.isEmpty())
            {
                continue;
            }
            String[] split = entry.split(":");
            Supplier<HatSorter> factory = SORTERS.get(split[0]);
            if(factory != null)
            {
                HatSorter sorter = factory.get();
                if(split.length > 1 && "inverse".equals(split[1]))
                {
                    sorter.isInverse = true;
                }
                result.add(sorter);
            }
        }
        return result;
    }

    public static List<String> serialize(List<HatSorter> sorters)
    {
        List<String> out = new ArrayList<>(sorters.size());
        for(HatSorter sorter : sorters)
        {
            out.add(sorter.isInverse ? sorter.type() + ":inverse" : sorter.type());
        }
        return out;
    }

    public static void sort(List<HatSorter> sorters, List<HatPart> hats, boolean allowFilter)
    {
        List<Object> working = new ArrayList<>(hats);
        for(HatSorter sorter : sorters)
        {
            if(!allowFilter && sorter.isFilter())
            {
                continue;
            }
            sorter.sortRecursive(working);
        }

        List<HatPart> newHats = new ArrayList<>();
        digForHats(newHats, working);

        hats.clear();
        hats.addAll(newHats);
    }

    private static void digForHats(List<HatPart> finalHatList, List<?> listOfHats)
    {
        for(Object item : listOfHats)
        {
            if(item instanceof List<?> nested)
            {
                digForHats(finalHatList, nested);
            }
            else if(item instanceof HatPart part)
            {
                finalHatList.add(part);
            }
        }
    }
}
