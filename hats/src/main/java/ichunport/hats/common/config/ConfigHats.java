/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.hats.common.config;

import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.CategoryDivider;
import ichunport.ichunutil.common.config.annotations.Prop;
import org.jetbrains.annotations.NotNull;

public class ConfigHats extends ConfigBase
{
    @CategoryDivider(name = "hatRandomisation")
    @Prop(min = 0.0D, max = 1.0D)
    public double hatChance = 0.1D;

    @Prop(min = 0.0D, max = 1.0D)
    public double bossHatChanceBonus = 0.1D;

    @CategoryDivider(name = "gameplay")
    @Prop(min = 0, max = 1000)
    public int maxHatRenders = 200;

    public boolean enableCreativeModeHatHunting = false;

    public ConfigHats()
    {
        super("hats_port.toml");
    }

    @NotNull
    @Override
    public String getModId()
    {
        return "hats_port";
    }

    @NotNull
    @Override
    public String getConfigName()
    {
        return "Hats (26.3 Port)";
    }
}
