package ichunport.hats.client.gui;

import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure tree/query helpers for immutable {@link HatPart} trees used by the ported selection GUI.
 */
public final class HatPartHelper
{
    private static final HatPart.Hsb UNDISCOVERED_HSB = new HatPart.Hsb(0F, 0F, 1F);

    private HatPartHelper() {}

    public static boolean has(HatPart part, String lowerQuery)
    {
        if(part.name().toLowerCase(Locale.ROOT).contains(lowerQuery))
        {
            return true;
        }
        for(HatPart child : part.children())
        {
            if(has(child, lowerQuery))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean hasUnlockedAccessory(HatPart part)
    {
        for(HatPart child : part.children())
        {
            if(child.count() > 0 || hasUnlockedAccessory(child))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean hasFavourite(HatPart part)
    {
        if(part.favourite())
        {
            return true;
        }
        for(HatPart child : part.children())
        {
            if(hasFavourite(child))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean hasNew(HatPart part)
    {
        if(part.isNew())
        {
            return true;
        }
        for(HatPart child : part.children())
        {
            if(hasNew(child))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean isUndiscovered(HatPart part)
    {
        return part.count() == 0 && part.hsb().b() == 1F;
    }

    public static HatPart clearNew(HatPart part)
    {
        return part.mapTree(p -> p.withNew(false));
    }

    /** Replaces {@code root} or the descendant whose name matches {@code modified.name()}. */
    public static HatPart setModifier(HatPart root, HatPart modified)
    {
        if(root.name().equals(modified.name()))
        {
            return modified;
        }
        List<HatPart> children = new ArrayList<>(root.children().size());
        boolean changed = false;
        for(HatPart child : root.children())
        {
            HatPart next = setModifier(child, modified);
            if(next != child)
            {
                changed = true;
            }
            children.add(next);
        }
        return changed ? root.withChildren(children) : root;
    }

    /** Ensures {@code targetName} and every ancestor leading to it has {@code showing = true} for preview rendering. */
    public static HatPart forceShowingPath(HatPart part, String targetName)
    {
        if(part.name().equals(targetName))
        {
            return part.withShowing(true);
        }
        List<HatPart> children = new ArrayList<>(part.children().size());
        boolean found = false;
        for(HatPart child : part.children())
        {
            HatPart next = forceShowingPath(child, targetName);
            if(findPart(next, targetName) != null)
            {
                found = true;
            }
            children.add(next);
        }
        return found ? part.withShowing(true).withChildren(children) : part;
    }

    /** Copies personalisation flags (favourite, new, showing, colour, hsb, enchanted) from {@code from} onto {@code base}. */
    public static HatPart copyPersonalisation(HatPart base, HatPart from)
    {
        List<HatPart> children = new ArrayList<>(base.children().size());
        for(HatPart child : base.children())
        {
            HatPart fromChild = from.child(child.name());
            children.add(fromChild != null ? copyPersonalisation(child, fromChild) : child);
        }
        return new HatPart(base.name(), base.count(), from.favourite(), from.isNew(), from.showing(), from.colour(), from.hsb(), from.enchanted(), children);
    }

    /** Merges known hat definitions with an optional owned inventory entry. */
    public static HatPart buildDisplayPart(HatInfo info, @Nullable HatPart owned, boolean allFree)
    {
        if(allFree)
        {
            HatPart template = info.asHatPart(1);
            return owned != null && owned.count() > 0 ? mergeTree(template, owned, true) : template;
        }
        if(owned == null)
        {
            return info.asHatPart(0).mapTree(p -> p.withCount(0).withColour(HatPart.Colour.NONE, UNDISCOVERED_HSB, false));
        }
        return mergeMissingWithUndiscovered(info, owned);
    }

    private static HatPart mergeMissingWithUndiscovered(HatInfo info, @Nullable HatPart owned)
    {
        List<HatPart> children = new ArrayList<>(info.accessories().size());
        for(HatInfo acc : info.accessories())
        {
            HatPart ownedChild = owned != null ? owned.child(acc.name()) : null;
            children.add(mergeMissingWithUndiscovered(acc, ownedChild));
        }
        if(owned == null || owned.count() <= 0)
        {
            HatPart.Hsb hsb = owned != null && !owned.hsb().isNone() ? owned.hsb() : UNDISCOVERED_HSB;
            return new HatPart(info.name(), 0, owned != null && owned.favourite(), owned != null && owned.isNew(), false,
                    owned != null ? owned.colour() : HatPart.Colour.NONE, hsb, owned != null && owned.enchanted(), children);
        }
        return owned.withChildren(children);
    }

    private static HatPart mergeTree(HatPart template, HatPart owned, boolean preserveOwnedCount)
    {
        List<HatPart> children = new ArrayList<>(template.children().size());
        for(HatPart templateChild : template.children())
        {
            HatPart ownedChild = owned.child(templateChild.name());
            children.add(ownedChild != null ? mergeTree(templateChild, ownedChild, preserveOwnedCount) : templateChild);
        }
        int count = preserveOwnedCount ? Math.max(template.count(), owned.count()) : template.count();
        return new HatPart(template.name(), count, owned.favourite(), owned.isNew(), owned.showing(), owned.colour(), owned.hsb(), owned.enchanted(), children);
    }

    public static @Nullable HatInfo findInfo(@Nullable HatPart rootOrigin, HatPart target)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.snapshot();
        if(rootOrigin != null && !rootOrigin.name().isEmpty())
        {
            HatInfo base = snapshot.get(rootOrigin.name());
            if(base != null)
            {
                HatInfo found = base.find(target.name());
                if(found != null)
                {
                    return found;
                }
            }
        }
        HatInfo direct = snapshot.get(target.name());
        if(direct != null)
        {
            return direct;
        }
        for(HatInfo info : snapshot.hats().values())
        {
            HatInfo found = info.find(target.name());
            if(found != null)
            {
                return found;
            }
        }
        return null;
    }

    /** Recursively finds any descendant matching {@code name}. */
    public static @Nullable HatPart findPart(HatPart root, String name)
    {
        if(root.name().equals(name))
        {
            return root;
        }
        for(HatPart child : root.children())
        {
            HatPart found = findPart(child, name);
            if(found != null)
            {
                return found;
            }
        }
        return null;
    }
}
