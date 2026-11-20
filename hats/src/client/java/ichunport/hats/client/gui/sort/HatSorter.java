package ichunport.hats.client.gui.sort;

import ichunport.hats.common.hats.HatPart;

import java.util.List;

public abstract class HatSorter
{
    public boolean isInverse;

    public abstract String type();

    public boolean isFilter()
    {
        return false;
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // mixed bucket lists during multi-stage hierarchical sort (1.16 BNS/Hats design)
    public void sortRecursive(List hats)
    {
        if(!hats.isEmpty())
        {
            if(hats.getFirst() instanceof HatPart)
            {
                sort(hats);
            }
            else if(hats.getFirst() instanceof List<?>)
            {
                for(Object list : hats)
                {
                    if(list instanceof List<?> childList)
                    {
                        sortRecursive(childList);
                    }
                }
            }
        }
    }

    @SuppressWarnings("rawtypes")
    public abstract void sort(List hats);
}
