/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: split into an immutable, side-neutral definition. Rendering state
 * (model, textures, the mutable colour/hidden fields the 1.16 class set before each render) moved to the client
 * (HatModelCache / HatLayer); rarity and worth are computed by HatPools from the server config.
 */
package ichunport.hats.common.hats;

import ichunport.tabula.format.HatNotes;
import ichunport.tabula.format.TblProject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A hat or accessory loaded from one {@code .tbl} file.
 *
 * @param name        file name without {@code .tbl}; the id used everywhere (inventories, packets, commands)
 * @param project     the parsed model
 * @param notes       the parsed hat notes (rarity, pool, accessory links...)
 * @param contentHash SHA-1 of the file bytes, hex; identifies the exact model on the wire (ADR-001)
 * @param accessories accessories that attach to this hat (or to this accessory)
 */
public record HatInfo(String name, TblProject project, HatNotes notes, String contentHash, List<HatInfo> accessories)
{
    public HatInfo
    {
        accessories = List.copyOf(accessories);
    }

    /** Lang key of the hat's display name ({@code hats-lang-key:} note, HAT_PLAN.md), or null: then the name is the file name. */
    public String langKey()
    {
        for(String note : notes.unknownNotes())
        {
            if(note.startsWith("hats-lang-key:"))
            {
                String key = note.substring("hats-lang-key:".length()).trim();
                return key.isEmpty() ? null : key;
            }
        }
        return null;
    }

    public boolean isAccessory()
    {
        return notes.accessoryFor() != null;
    }

    public String accessoryFor()
    {
        return notes.accessoryFor();
    }

    public String accessoryParent()
    {
        return notes.accessoryParent();
    }

    public List<String> accessoryLayers()
    {
        return notes.accessoryLayers();
    }

    public List<String> hideParentParts()
    {
        return notes.hideParentParts();
    }

    public UUID contributorUuid()
    {
        return notes.contributorUuid();
    }

    /** {@code accessoryFor:accessoryParent|name}, as in 1.16; seeds the accessory rarity roll. */
    public String fullName()
    {
        StringBuilder sb = new StringBuilder();
        if(notes.accessoryFor() != null)
        {
            sb.append(notes.accessoryFor()).append(':');
        }
        if(notes.accessoryParent() != null)
        {
            sb.append(notes.accessoryParent()).append('|');
        }
        return sb.append(name).toString();
    }

    /** This hat or the accessory with this name somewhere below it, or null. */
    public HatInfo find(String hatName)
    {
        if(name.equals(hatName))
        {
            return this;
        }
        for(HatInfo accessory : accessories)
        {
            HatInfo found = accessory.find(hatName);
            if(found != null)
            {
                return found;
            }
        }
        return null;
    }

    public void forEach(Consumer<HatInfo> consumer)
    {
        consumer.accept(this);
        accessories.forEach(a -> a.forEach(consumer));
    }

    /** The full tree as an owned hat part with {@code count}; the accessories are owned but not showing (1.16 getAsHatPart). */
    public HatPart asHatPart(int count)
    {
        return asHatPart(count, true);
    }

    private HatPart asHatPart(int count, boolean showing)
    {
        List<HatPart> children = new ArrayList<>(accessories.size());
        for(HatInfo accessory : accessories)
        {
            children.add(accessory.asHatPart(count, false));
        }
        return HatPart.of(name).withCount(count).withShowing(showing).withChildren(children);
    }

    /**
     * Links accessories to their parents (1.16 accessorise): a base hat takes the accessories whose parent is unset or is
     * the base hat itself, then each accessory takes the ones naming it as parent. Returns a new tree; the input list
     * loses every accessory that found a home.
     */
    static HatInfo accessorise(HatInfo hat, List<HatInfo> pool)
    {
        List<HatInfo> mine = new ArrayList<>();
        for(HatInfo candidate : pool)
        {
            if(candidate.accessoryParent() == null || candidate.accessoryParent().equals(hat.name))
            {
                mine.add(candidate);
            }
        }
        pool.removeAll(mine);
        List<HatInfo> linked = new ArrayList<>(mine.size());
        for(HatInfo accessory : mine)
        {
            linked.add(accessorise(accessory, pool));
        }
        Collections.sort(linked, (a, b) -> a.name.compareTo(b.name));
        return new HatInfo(hat.name, hat.project, hat.notes, hat.contentHash, linked);
    }
}
