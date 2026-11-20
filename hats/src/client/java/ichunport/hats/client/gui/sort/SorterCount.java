package ichunport.hats.client.gui.sort;

import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

public class SorterCount extends HatSorter
{
    @Override
    public String type()
    {
        return "sorterCount";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        TreeMap<Integer, List<HatPart>> hatsByCount = new TreeMap<>(Comparator.naturalOrder());

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            hatsByCount.computeIfAbsent(hat.count(), k -> new ArrayList<>()).add(hat);
        }

        hats.clear();
        hatsByCount.forEach((k, v) -> hats.add(v));
        if(isInverse)
        {
            Collections.reverse(hats);
        }
    }
}
