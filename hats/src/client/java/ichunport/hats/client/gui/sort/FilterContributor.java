package ichunport.hats.client.gui.sort;

import ichunport.hats.client.gui.HatPartHelper;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;

import java.util.ArrayList;
import java.util.List;

public class FilterContributor extends HatSorter
{
    @Override
    public String type()
    {
        return "filterContributor";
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
        List<HatPart> contrib = new ArrayList<>();
        List<HatPart> nonContrib = new ArrayList<>();

        for(Object o : hats)
        {
            HatPart hat = (HatPart)o;
            HatInfo info = HatPartHelper.findInfo(null, hat);
            if(info != null && info.contributorUuid() != null)
            {
                contrib.add(hat);
            }
            else
            {
                nonContrib.add(hat);
            }
        }

        hats.clear();
        hats.addAll(isInverse ? contrib : nonContrib);
    }
}
