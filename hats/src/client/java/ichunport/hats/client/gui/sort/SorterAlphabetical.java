package ichunport.hats.client.gui.sort;

import ichunport.hats.common.hats.HatPart;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class SorterAlphabetical extends HatSorter
{
    private static final Comparator<HatPart> BY_NAME = Comparator.comparing(HatPart::name, String::compareToIgnoreCase);

    @Override
    public String type()
    {
        return "sorterAlphabetical";
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sort(List hats)
    {
        ((List<HatPart>)hats).sort(BY_NAME);
        if(isInverse)
        {
            Collections.reverse(hats);
        }
    }
}
