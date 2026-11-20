package ichunport.hats.client.gui.sort;

import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class FilterHasAccessories extends HatSorter
{
    @Override
    public String type()
    {
        return "filterHasAccessories";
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
        List<HatPart> hasAccessories = new ArrayList<>();
        List<HatPart> noAccessories = new ArrayList<>();

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            if(!HatPartHelper.hasUnlockedAccessory(hat))
            {
                noAccessories.add(hat);
            }
            else
            {
                hasAccessories.add(hat);
            }
        }

        hats.clear();
        hats.addAll(isInverse ? noAccessories : hasAccessories);
    }
}
