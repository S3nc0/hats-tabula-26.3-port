package ichunport.hats.client.gui.sort;

import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class FilterHas extends HatSorter
{
    @Override
    public String type()
    {
        return "filterHas";
    }

    @Override
    public boolean isFilter()
    {
        return true;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        List<HatPart> owned = new ArrayList<>();
        List<HatPart> unowned = new ArrayList<>();

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            if(hat.count() <= 0)
            {
                unowned.add(hat);
            }
            else
            {
                owned.add(hat);
            }
        }

        hats.clear();
        hats.addAll(isInverse ? unowned : owned);
    }
}
