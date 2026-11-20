/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: derived values (rarity measures, override chances) are computed on
 * demand instead of cached in transient fields, so a config synced from the server is always consistent.
 */
package ichunport.hats.common.config;

import ichunport.hats.common.hats.EnumRarity;
import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.CategoryDivider;
import ichunport.ichunutil.common.config.annotations.Prop;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

public class ConfigServer extends ConfigBase
{
    private static final String SEED_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    @CategoryDivider(name = "hatRandomisation")
    public String randSeed = ""; //An empty string denotes a seed that is not set yet.

    @Prop(min = 0.0D, max = 1.0D)
    public double hatChance = 0.1D; //10% chance

    @Prop(validator = "overrideChance")
    public List<String> entityOverrideChance = new ArrayList<>();

    public List<String> disabledMobs = new ArrayList<>();

    @Prop(validator = "numbersOnly")
    public List<String> rarityWeight = new ArrayList<>(List.of("21", "13", "8", "5", "3")); //Common, Uncommon, Rare, Epic, Legendary

    @Prop(validator = "numbersOnly")
    public List<String> rarityCost = new ArrayList<>(List.of("10", "20", "40", "70", "110"));

    @Prop(min = 0.0D, max = 1.0D)
    public double bossHatChanceBonus = 0.1D;

    @Prop(min = 0.0D, max = 1.0D)
    public double bossRarityBonus = 0.2D;

    @CategoryDivider(name = "gameplay")
    @Prop(min = 0.0D)
    public double accessoryCostMultiplier = 1.5D;

    public boolean enableCreativeModeHatHunting = false;

    public boolean mobHatTakeover = true;

    /** HAT_PLAN.md: load the 100 extra bundled hats from config/hats/extra. Off = only the original set. */
    public boolean bundledExtraHats = true;

    public ConfigServer()
    {
        super("hats_port-server.toml");
    }

    @Override
    public void onConfigLoaded()
    {
        if(randSeed.isEmpty())
        {
            SecureRandom random = new SecureRandom();
            StringBuilder sb = new StringBuilder();
            for(int i = 0; i < 20; i++)
            {
                sb.append(SEED_CHARS.charAt(random.nextInt(SEED_CHARS.length())));
            }
            randSeed = sb.toString();
            save();
        }
    }

    /** Weight of each rarity, in EnumRarity order. Missing or invalid entries count as 0; an all-zero list counts COMMON as 1. */
    public int[] rarityWeights()
    {
        int[] weights = parseList(rarityWeight);
        int total = 0;
        for(int w : weights)
        {
            total += w;
        }
        if(total == 0)
        {
            weights[0] = 1;
        }
        return weights;
    }

    /** Cumulative probability per rarity (the original's rarityMeasure). */
    public double[] rarityMeasure()
    {
        int[] weights = rarityWeights();
        int total = 0;
        for(int w : weights)
        {
            total += w;
        }
        double[] measure = new double[weights.length];
        double stack = 0;
        for(int i = 0; i < weights.length; i++)
        {
            stack += weights[i];
            measure[i] = stack / total;
        }
        return measure;
    }

    /** Probability of each single rarity (the original's rarityIndividual), used as the accessory spawn chance. */
    public double rarityIndividual(EnumRarity rarity)
    {
        int[] weights = rarityWeights();
        int total = 0;
        for(int w : weights)
        {
            total += w;
        }
        return weights[rarity.ordinal()] / (double)total;
    }

    public int rarityCost(EnumRarity rarity)
    {
        return parseList(rarityCost)[rarity.ordinal()];
    }

    /** The per-entity spawn chance override in 0..1, or null if the entity has none. */
    @Nullable
    public Double overrideChanceFor(Identifier entityId)
    {
        for(String s : entityOverrideChance)
        {
            String[] split = s.split(",");
            if(split.length == 2 && entityId.equals(Identifier.tryParse(split[0].trim())))
            {
                try
                {
                    return Integer.parseInt(split[1].trim()) / 100D;
                }
                catch(NumberFormatException ignored){}
            }
        }
        return null;
    }

    public boolean isMobDisabled(Identifier entityId)
    {
        for(String s : disabledMobs)
        {
            if(entityId.equals(Identifier.tryParse(s.trim())))
            {
                return true;
            }
        }
        return false;
    }

    private static int[] parseList(List<String> list)
    {
        int[] values = new int[EnumRarity.values().length];
        for(int i = 0; i < Math.min(list.size(), values.length); i++)
        {
            try
            {
                values[i] = Math.max(0, Integer.parseInt(list.get(i).trim()));
            }
            catch(NumberFormatException ignored){}
        }
        return values;
    }

    public boolean numbersOnly(Object o)
    {
        if(o instanceof String s)
        {
            try
            {
                return Integer.parseInt(s) >= 0;
            }
            catch(NumberFormatException e)
            {
                return false;
            }
        }
        return false;
    }

    public boolean overrideChance(Object o)
    {
        if(o instanceof String s)
        {
            String[] split = s.split(",");
            if(split.length == 2 && Identifier.tryParse(split[0].trim()) != null)
            {
                try
                {
                    int chance = Integer.parseInt(split[1].trim());
                    return chance >= 0 && chance <= 100;
                }
                catch(NumberFormatException ignored){}
            }
        }
        return false;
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
        return Type.SERVER;
    }
}
