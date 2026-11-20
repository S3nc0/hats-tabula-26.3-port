package ichunport.hats.client.gui.sort;

import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class FilterNotFavourite extends HatSorter
{
    @Override
    public String type()
    {
        return "filterNotFavourite";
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
        List<HatPart> notFavourite = new ArrayList<>();
        List<HatPart> favourite = new ArrayList<>();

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
        hats.addAll(isInverse ? notFavourite : favourite);
    }
}
