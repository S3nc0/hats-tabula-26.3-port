package ichunport.hats.client.gui.sort;

import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class SorterDiscovered extends HatSorter
{
    @Override
    public String type()
    {
        return "sorterDiscovered";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        List<HatPart> discovered = new ArrayList<>();
        List<HatPart> undiscovered = new ArrayList<>();

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            if(HatPartHelper.isUndiscovered(hat))
            {
                undiscovered.add(hat);
            }
            else
            {
                discovered.add(hat);
            }
        }

        hats.clear();
        if(isInverse)
        {
            hats.add(undiscovered);
            hats.add(discovered);
        }
        else
        {
            hats.add(discovered);
            hats.add(undiscovered);
        }
    }
}
