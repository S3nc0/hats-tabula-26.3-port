/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Client configuration for Tabula (legacyEditor switch to keep the BNS editor accessible).
 */
package ichunport.tabula.client;

import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.CategoryDivider;
import ichunport.ichunutil.common.config.annotations.Prop;
import org.jetbrains.annotations.NotNull;

public class TabulaConfigClient extends ConfigBase
{
    @CategoryDivider(name = "clientOnly")
    @Prop
    public boolean legacyEditor = false;

    public TabulaConfigClient()
    {
        super("tabula_port-client.toml");
    }

    @NotNull
    @Override
    public String getModId()
    {
        return "tabula_port";
    }

    @NotNull
    @Override
    public String getConfigName()
    {
        return "Tabula (26.3 Port)";
    }

    @NotNull
    @Override
    public Type getConfigType()
    {
        return Type.CLIENT;
    }
}
