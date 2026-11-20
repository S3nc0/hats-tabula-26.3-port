/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: the 1.16 static HAT_POOLS map plus HatPool and the rarity/worth parts
 * of HatInfo, as one immutable object built per (hat snapshot, server config). The seeded java.util.Random
 * rolls and their magic multipliers are kept, so the same seed gives the same rarities as 1.16.
 */
package ichunport.hats.common.hats;

import ichunport.hats.common.config.ConfigServer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class HatPools
{
    private static volatile HatPools cached;

    private final int generation;
    private final String seed;
    private final double[] measure;
    private final int[] costs;
    private final double accessoryCostMultiplier;
    private final EnumMap<EnumRarity, List<List<HatInfo>>> poolsByRarity = new EnumMap<>(EnumRarity.class);
    private final Map<String, EnumRarity> rarityByFullName = new HashMap<>();

    private HatPools(HatResourceHandler.Snapshot snapshot, ConfigServer config)
    {
        this.generation = snapshot.generation();
        this.seed = config.randSeed;
        this.measure = config.rarityMeasure();
        this.costs = new int[EnumRarity.values().length];
        for(EnumRarity r : EnumRarity.values())
        {
            costs[r.ordinal()] = config.rarityCost(r);
        }
        this.accessoryCostMultiplier = config.accessoryCostMultiplier;

        //1.16 allocateHatPools: hats sharing a "hats-pool" note form one pool; a forced rarity on any hat forces the pool.
        Map<String, List<HatInfo>> poolsByName = new LinkedHashMap<>();
        Map<String, EnumRarity> forced = new HashMap<>();
        for(HatInfo hat : snapshot.hats().values())
        {
            String poolName = hat.notes().pool() != null ? hat.notes().pool() : hat.name();
            poolsByName.computeIfAbsent(poolName, k -> new ArrayList<>()).add(hat);
            if(hat.notes().rarity() != null)
            {
                forced.put(poolName, EnumRarity.from(hat.notes().rarity()));
            }
        }
        for(EnumRarity r : EnumRarity.values())
        {
            poolsByRarity.put(r, new ArrayList<>());
        }
        Random random = new Random();
        poolsByName.forEach((poolName, hats) -> {
            EnumRarity rarity = forced.get(poolName);
            if(rarity == null)
            {
                random.setSeed(Math.abs((seed + poolName).hashCode()) * 154041013L); //Chat contributed random
                rarity = rarityForChance(random.nextDouble());
            }
            poolsByRarity.get(rarity).add(List.copyOf(hats));
            for(HatInfo hat : hats)
            {
                rarityByFullName.put(hat.fullName(), rarity);
                for(HatInfo accessory : hat.accessories())
                {
                    accessory.forEach(this::rollAccessory);
                }
            }
        });
    }

    private void rollAccessory(HatInfo accessory)
    {
        EnumRarity rarity;
        if(accessory.notes().rarity() != null)
        {
            rarity = EnumRarity.from(accessory.notes().rarity());
        }
        else
        {
            Random random = new Random(); //1.16 getRarity for an accessory: seeded by the full name
            random.setSeed(Math.abs((seed + accessory.fullName()).hashCode()) * 154041013L);
            rarity = rarityForChance(random.nextDouble());
        }
        rarityByFullName.put(accessory.fullName(), rarity);
    }

    /** The pools for the current hats and config, rebuilt only when either changed. */
    public static HatPools get(ConfigServer config)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.snapshot();
        HatPools pools = cached;
        if(pools == null || pools.generation != snapshot.generation() || !pools.seed.equals(config.randSeed)
                || !Arrays.equals(pools.measure, config.rarityMeasure()) || pools.accessoryCostMultiplier != config.accessoryCostMultiplier
                || !Arrays.equals(pools.costs, costsOf(config)))
        {
            pools = new HatPools(snapshot, config);
            cached = pools;
        }
        return pools;
    }

    private static int[] costsOf(ConfigServer config)
    {
        int[] c = new int[EnumRarity.values().length];
        for(EnumRarity r : EnumRarity.values())
        {
            c[r.ordinal()] = config.rarityCost(r);
        }
        return c;
    }

    public EnumRarity rarityForChance(double chance)
    {
        EnumRarity[] rarities = EnumRarity.values();
        for(int i = 0; i < measure.length; i++)
        {
            if(chance < measure[i])
            {
                return rarities[i];
            }
        }
        return EnumRarity.COMMON;
    }

    public EnumRarity rarity(HatInfo hat)
    {
        return rarityByFullName.getOrDefault(hat.fullName(), EnumRarity.COMMON);
    }

    /** 1.16 getWorth: the forced worth, else the rarity cost (times the accessory multiplier for accessories). */
    public int worth(HatInfo hat)
    {
        Integer forcedWorth = hat.notes().worth();
        if(forcedWorth != null && forcedWorth >= 0)
        {
            return forcedWorth;
        }
        int value = costs[rarity(hat).ordinal()];
        if(hat.isAccessory())
        {
            value = (int)Math.ceil(accessoryCostMultiplier * value);
        }
        return value;
    }

    /** The pools of one rarity; each pool is a list of hats sharing a pool name. Never null. */
    public List<List<HatInfo>> pools(EnumRarity rarity)
    {
        return poolsByRarity.get(rarity);
    }
}
