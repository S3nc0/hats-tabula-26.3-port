package ichunport.hats.client.gui.sort;

import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class SorterFavourite extends HatSorter
{
    @Override
    public String type()
    {
        return "sorterFavourite";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        List<HatPart> favourite = new ArrayList<>();
        List<HatPart> notFavourite = new ArrayList<>();

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            if(HatPartHelper.hasFavourite(hat))
            {
                favourite.add(hat);
            }
            else
            {
                notFavourite.add(hat);
            }
        }

        hats.clear();
        if(isInverse)
        {
            hats.add(notFavourite);
            hats.add(favourite);
        }
        else
        {
            hats.add(favourite);
            hats.add(notFavourite);
        }
    }
}
