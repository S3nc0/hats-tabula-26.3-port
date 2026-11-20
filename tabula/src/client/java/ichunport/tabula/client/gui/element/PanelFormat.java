/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Number formatting and parsing helpers shared by the Part Info and Box Info inspector panels.
 */
package ichunport.tabula.client.gui.element;

import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PanelFormat
{
    private PanelFormat() {}

    public static String formatFloat(float value)
    {
        if(!Float.isFinite(value))
        {
            return "0";
        }
        float clean = Math.abs(value) < 0.0005F ? 0F : value;
        BigDecimal bd = BigDecimal.valueOf(clean).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros();
        if(bd.scale() < 0)
        {
            bd = bd.setScale(0, RoundingMode.UNNECESSARY);
        }
        return bd.toPlainString();
    }

    @Nullable
    public static Float parseFloat(String text)
    {
        if(text.isEmpty() || text.equals("-") || text.equals(".") || text.equals("-."))
        {
            return null;
        }
        try
        {
            float value = Float.parseFloat(text);
            return Float.isFinite(value) ? value : null;
        }
        catch(NumberFormatException e)
        {
            return null;
        }
    }

    @Nullable
    public static Integer parseInt(String text)
    {
        if(text.isEmpty() || text.equals("-"))
        {
            return null;
        }
        try
        {
            return Integer.parseInt(text);
        }
        catch(NumberFormatException e)
        {
            return null;
        }
    }
}
