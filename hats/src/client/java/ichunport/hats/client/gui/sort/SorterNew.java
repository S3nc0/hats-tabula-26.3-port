package ichunport.hats.client.gui.sort;

import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class SorterNew extends HatSorter
{
    @Override
    public String type()
    {
        return "sorterNew";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        List<HatPart> newHats = new ArrayList<>();
        List<HatPart> oldHats = new ArrayList<>();

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            if(HatPartHelper.hasNew(hat))
            {
                newHats.add(hat);
            }
            else
            {
                oldHats.add(hat);
            }
        }

        hats.clear();
        if(isInverse)
        {
            hats.add(oldHats);
            hats.add(newHats);
        }
        else
        {
            hats.add(newHats);
            hats.add(oldHats);
        }
    }
}
