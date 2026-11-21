/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: only the options used by the ported features are kept
 * (hat launcher, tutorial and client-only-mode options return with those features).
 */
package ichunport.hats.client.config;

import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.CategoryDivider;
import ichunport.ichunutil.common.config.annotations.Prop;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class ConfigClient extends ConfigBase
{
    @CategoryDivider(name = "clientOnly")
    @Prop(min = 0, max = 1000)
    public int maxHatRenders = 200;

    @Prop(min = 0, max = 5)
    public int hatUnlockString = 0;

    public boolean newHatToast = true;

    public boolean disableHatNameRenderInHatSelector = false;

    public boolean invisibleEntityInHatSelector = false;

    public boolean legacyHatsMenu = false;

    public List<String> filterSorterConfig = new ArrayList<>(List.of("filterUndiscovered", "sorterFavourite", "sorterRarity:inverse", "sorterAlphabetical"));

    public ConfigClient()
    {
        super("hats_port-client.toml");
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

    @NotNull
    @Override
    public Type getConfigType()
    {
        return Type.CLIENT;
    }
}
