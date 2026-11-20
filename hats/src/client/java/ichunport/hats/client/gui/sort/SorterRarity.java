package ichunport.hats.client.gui.sort;

import ichunport.hats.HatsMod;
import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.EnumRarity;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatPools;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

public class SorterRarity extends HatSorter
{
    @Override
    public String type()
    {
        return "sorterRarity";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        List<HatPart> unsorted = new ArrayList<>();
        EnumMap<EnumRarity, List<HatPart>> hatsByRarity = new EnumMap<>(EnumRarity.class);
        HatPools pools = HatPools.get(HatsMod.configServer);
        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            HatInfo info = HatPartHelper.findInfo(null, hat);
            if(info != null)
            {
                hatsByRarity.computeIfAbsent(pools.rarity(info), k -> new ArrayList<>()).add(hat);
            }
            else
            {
                unsorted.add(hat);
            }
        }

        hats.clear();
        for(EnumRarity rarity : EnumRarity.values())
        {
            if(hatsByRarity.containsKey(rarity))
            {
                hats.add(hatsByRarity.get(rarity));
            }
        }
        if(isInverse)
        {
            Collections.reverse(hats);
        }
        if(!unsorted.isEmpty())
        {
            hats.add(unsorted);
        }
    }
}
