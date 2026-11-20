/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Editing operations on the immutable TblProject tree. Every operation returns a new project and leaves the old one
 * untouched, so an undo history is just a list of projects (see EditHistory). Parts and boxes are addressed by their
 * identifier, which ensureUniqueIdentifiers() makes unique when a project is opened.
 */
package ichunport.tabula.format.edit;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.UnaryOperator;

public final class ProjectEdits
{
    /** Printable ASCII, as 1.16 RandomStringUtils.randomAscii(Project.IDENTIFIER_LENGTH). */
    private static final int ASCII_FIRST = 32;
    private static final int ASCII_COUNT = 95;

    private ProjectEdits() {}

    // ---- identifiers -------------------------------------------------------------------------------------------------

    public static String newIdentifier(Random random)
    {
        char[] chars = new char[TblProject.IDENTIFIER_LENGTH];
        for(int i = 0; i < chars.length; i++)
        {
            chars[i] = (char)(ASCII_FIRST + random.nextInt(ASCII_COUNT));
        }
        return new String(chars);
    }

    /**
     * Gives every part and box with an empty or already-used identifier a new one (files from other tools, or copied
     * parts, can repeat them). Returns the same instance when nothing needed changing.
     */
    public static TblProject ensureUniqueIdentifiers(TblProject project, Random random)
    {
        Set<String> used = new HashSet<>();
        boolean[] changed = { false };
        List<TblPart> parts = new ArrayList<>(project.parts().size());
        for(TblPart part : project.parts())
        {
            parts.add(uniquePart(part, used, random, changed));
        }
        return changed[0] ? withParts(project, parts) : project;
    }

    private static TblPart uniquePart(TblPart part, Set<String> used, Random random, boolean[] changed)
    {
        String id = part.identifier();
        if(id.isEmpty() || !used.add(id))
        {
            id = freshIdentifier(used, random);
            changed[0] = true;
        }
        List<TblBox> boxes = new ArrayList<>(part.boxes().size());
        for(TblBox box : part.boxes())
        {
            String boxId = box.identifier();
            if(boxId.isEmpty() || !used.add(boxId))
            {
                boxId = freshIdentifier(used, random);
                changed[0] = true;
            }
            boxes.add(boxId.equals(box.identifier()) ? box : withIdentifier(box, boxId));
        }
        List<TblPart> children = new ArrayList<>(part.children().size());
        for(TblPart child : part.children())
        {
            children.add(uniquePart(child, used, random, changed));
        }
        return rebuild(part, id, part.name(), boxes, children);
    }

    private static String freshIdentifier(Set<String> used, Random random)
    {
        String id;
        do
        {
            id = newIdentifier(random);
        }
        while(!used.add(id));
        return id;
    }

    // ---- lookups -----------------------------------------------------------------------------------------------------

    public static Optional<TblPart> findPart(TblProject project, String partId)
    {
        for(TblPart part : project.allParts())
        {
            if(part.identifier().equals(partId))
            {
                return Optional.of(part);
            }
        }
        return Optional.empty();
    }

    public static Optional<TblBox> findBox(TblProject project, String boxId)
    {
        for(TblBox box : project.allBoxes())
        {
            if(box.identifier().equals(boxId))
            {
                return Optional.of(box);
            }
        }
        return Optional.empty();
    }

    /** The part that holds this box, or that has this part as a child; empty for a root part or an unknown id. */
    public static Optional<TblPart> parentOf(TblProject project, String id)
    {
        for(TblPart part : project.allParts())
        {
            for(TblBox box : part.boxes())
            {
                if(box.identifier().equals(id))
                {
                    return Optional.of(part);
                }
            }
            for(TblPart child : part.children())
            {
                if(child.identifier().equals(id))
                {
                    return Optional.of(part);
                }
            }
        }
        return Optional.empty();
    }

    /** Parts from a root down to {@code partId} inclusive (for building its transform); empty when unknown. */
    public static List<TblPart> pathTo(TblProject project, String partId)
    {
        List<TblPart> path = new ArrayList<>();
        for(TblPart root : project.parts())
        {
            if(pathTo(root, partId, path))
            {
                return path;
            }
        }
        return List.of();
    }

    private static boolean pathTo(TblPart part, String partId, List<TblPart> path)
    {
        path.add(part);
        if(part.identifier().equals(partId))
        {
            return true;
        }
        for(TblPart child : part.children())
        {
            if(pathTo(child, partId, path))
            {
                return true;
            }
        }
        path.removeLast();
        return false;
    }

    // ---- updates -----------------------------------------------------------------------------------------------------

    /** Replaces the part {@code partId} with {@code op(part)}. The operator must keep the identifier. */
    public static TblProject updatePart(TblProject project, String partId, UnaryOperator<TblPart> op)
    {
        boolean[] found = { false };
        List<TblPart> parts = mapParts(project.parts(), part -> {
            if(part.identifier().equals(partId))
            {
                found[0] = true;
                TblPart updated = op.apply(part);
                if(!updated.identifier().equals(partId))
                {
                    throw new IllegalArgumentException("updatePart must keep the identifier");
                }
                return updated;
            }
            return part;
        });
        requireFound(found, partId);
        return withParts(project, parts);
    }

    /** Replaces the box {@code boxId} with {@code op(box)}. The operator must keep the identifier. */
    public static TblProject updateBox(TblProject project, String boxId, UnaryOperator<TblBox> op)
    {
        boolean[] found = { false };
        List<TblPart> parts = mapParts(project.parts(), part -> {
            if(part.boxes().stream().noneMatch(b -> b.identifier().equals(boxId)))
            {
                return part;
            }
            List<TblBox> boxes = new ArrayList<>(part.boxes().size());
            for(TblBox box : part.boxes())
            {
                if(box.identifier().equals(boxId))
                {
                    found[0] = true;
                    TblBox updated = op.apply(box);
                    if(!updated.identifier().equals(boxId))
                    {
                        throw new IllegalArgumentException("updateBox must keep the identifier");
                    }
                    boxes.add(updated);
                }
                else
                {
                    boxes.add(box);
                }
            }
            return rebuild(part, part.identifier(), part.name(), boxes, part.children());
        });
        requireFound(found, boxId);
        return withParts(project, parts);
    }

    /** Adds {@code part} as the last child of {@code parentId}, or as the last root part when parentId is null. */
    public static TblProject addPart(TblProject project, String parentId, TblPart part)
    {
        requireNewIds(project, part);
        if(parentId == null)
        {
            List<TblPart> parts = new ArrayList<>(project.parts());
            parts.add(part);
            return withCount(withParts(project, parts), project.partCountProjectLife() + 1);
        }
        return withCount(updatePart(project, parentId, parent -> {
            List<TblPart> children = new ArrayList<>(parent.children());
            children.add(part);
            return rebuild(parent, parent.identifier(), parent.name(), parent.boxes(), children);
        }), project.partCountProjectLife() + 1);
    }

    public static TblProject addBox(TblProject project, String partId, TblBox box)
    {
        if(findBox(project, box.identifier()).isPresent() || findPart(project, box.identifier()).isPresent())
        {
            throw new IllegalArgumentException("identifier already used: " + box.identifier());
        }
        return updatePart(project, partId, part -> {
            List<TblBox> boxes = new ArrayList<>(part.boxes());
            boxes.add(box);
            return rebuild(part, part.identifier(), part.name(), boxes, part.children());
        });
    }

    /** Removes the part (with everything under it) or box with this identifier. */
    public static TblProject delete(TblProject project, String id)
    {
        boolean[] found = { false };
        List<TblPart> roots = new ArrayList<>();
        for(TblPart root : project.parts())
        {
            if(root.identifier().equals(id))
            {
                found[0] = true;
            }
            else
            {
                roots.add(deleteUnder(root, id, found));
            }
        }
        requireFound(found, id);
        return withParts(project, roots);
    }

    private static TblPart deleteUnder(TblPart part, String id, boolean[] found)
    {
        List<TblBox> boxes = new ArrayList<>(part.boxes().size());
        for(TblBox box : part.boxes())
        {
            if(box.identifier().equals(id))
            {
                found[0] = true;
            }
            else
            {
                boxes.add(box);
            }
        }
        List<TblPart> children = new ArrayList<>(part.children().size());
        for(TblPart child : part.children())
        {
            if(child.identifier().equals(id))
            {
                found[0] = true;
            }
            else
            {
                children.add(deleteUnder(child, id, found));
            }
        }
        return rebuild(part, part.identifier(), part.name(), boxes, children);
    }

    /**
     * Copies the part or box {@code id} (deeply, with new identifiers) right after the original, under the same
     * parent. Returns the new project; the copy's identifier is in {@link Result#id()}.
     */
    public static Result duplicate(TblProject project, String id, Random random)
    {
        Set<String> used = new HashSet<>();
        for(TblPart part : project.allParts())
        {
            used.add(part.identifier());
        }
        for(TblBox box : project.allBoxes())
        {
            used.add(box.identifier());
        }
        Optional<TblPart> part = findPart(project, id);
        if(part.isPresent())
        {
            TblPart copy = copyPart(part.get(), used, random);
            Optional<TblPart> parent = parentOf(project, id);
            List<TblPart> siblings = new ArrayList<>(parent.isPresent() ? parent.get().children() : project.parts());
            siblings.add(siblings.indexOf(part.get()) + 1, copy);
            TblProject updated = parent.isPresent()
                    ? updatePart(project, parent.get().identifier(), p -> rebuild(p, p.identifier(), p.name(), p.boxes(), siblings))
                    : withParts(project, siblings);
            return new Result(withCount(updated, project.partCountProjectLife() + 1), copy.identifier());
        }
        Optional<TblBox> box = findBox(project, id);
        if(box.isEmpty())
        {
            throw new IllegalArgumentException("no part or box " + id);
        }
        TblBox copy = withIdentifier(box.get(), freshIdentifier(used, random));
        TblPart owner = parentOf(project, id).orElseThrow();
        List<TblBox> boxes = new ArrayList<>(owner.boxes());
        boxes.add(boxes.indexOf(box.get()) + 1, copy);
        return new Result(updatePart(project, owner.identifier(), p -> rebuild(p, p.identifier(), p.name(), boxes, p.children())), copy.identifier());
    }

    private static TblPart copyPart(TblPart part, Set<String> used, Random random)
    {
        List<TblBox> boxes = new ArrayList<>(part.boxes().size());
        for(TblBox box : part.boxes())
        {
            boxes.add(withIdentifier(box, freshIdentifier(used, random)));
        }
        List<TblPart> children = new ArrayList<>(part.children().size());
        for(TblPart child : part.children())
        {
            children.add(copyPart(child, used, random));
        }
        return rebuild(part, freshIdentifier(used, random), part.name(), boxes, children);
    }

    /**
     * Moves part {@code partId} to be the last child of {@code newParentId} (or a root part when null). The part keeps
     * its local values, as 1.16 Tabula did when dragging in the part tree. Moving a part under itself is refused.
     */
    public static TblProject reparent(TblProject project, String partId, String newParentId)
    {
        TblPart part = findPart(project, partId).orElseThrow(() -> new IllegalArgumentException("no part " + partId));
        if(newParentId != null)
        {
            if(newParentId.equals(partId) || pathTo(project, newParentId).stream().anyMatch(p -> p.identifier().equals(partId)))
            {
                throw new IllegalArgumentException("can't move a part under itself");
            }
        }
        TblProject without = delete(project, partId);
        return withCount(addPart(without, newParentId, part), project.partCountProjectLife());
    }

    /** Moves a box to another part (keeping its values). */
    public static TblProject moveBox(TblProject project, String boxId, String newPartId)
    {
        TblBox box = findBox(project, boxId).orElseThrow(() -> new IllegalArgumentException("no box " + boxId));
        findPart(project, newPartId).orElseThrow(() -> new IllegalArgumentException("no part " + newPartId));
        return addBox(delete(project, boxId), newPartId, box);
    }

    // ---- new values --------------------------------------------------------------------------------------------------

    /** A new part with one 1x1x1 box, as 1.16 Tabula's "new part" button made. */
    public static TblPart newPart(TblProject project, Random random, String name)
    {
        Set<String> used = new HashSet<>();
        project.allParts().forEach(p -> used.add(p.identifier()));
        project.allBoxes().forEach(b -> used.add(b.identifier()));
        TblBox box = new TblBox(0F, 0F, 0F, 1F, 1F, 1F, 0F, 0F, 0F, 0, 0, freshIdentifier(used, random), "Box", Map.of());
        return new TblPart(List.of(), project.texWidth(), project.texHeight(), true, 0, 0, 0F, 0F, 0F, 0F, 0F, 0F,
                false, true, List.of(box), List.of(), freshIdentifier(used, random), name, Map.of());
    }

    public static TblBox newBox(TblProject project, Random random, String name)
    {
        Set<String> used = new HashSet<>();
        project.allParts().forEach(p -> used.add(p.identifier()));
        project.allBoxes().forEach(b -> used.add(b.identifier()));
        return new TblBox(0F, 0F, 0F, 1F, 1F, 1F, 0F, 0F, 0F, 0, 0, freshIdentifier(used, random), name, Map.of());
    }

    // ---- record helpers ----------------------------------------------------------------------------------------------

    public record Result(TblProject project, String id) {}

    public static TblProject withParts(TblProject p, List<TblPart> parts)
    {
        return new TblProject(p.author(), p.projVersion(), p.notes(), p.scaleX(), p.scaleY(), p.scaleZ(), p.texWidth(), p.texHeight(),
                p.textureFile(), p.textureFileMd5(), parts, p.partCountProjectLife(), p.identifier(), p.name(), p.texture(), p.unknownFields());
    }

    private static TblProject withCount(TblProject p, int count)
    {
        return new TblProject(p.author(), p.projVersion(), p.notes(), p.scaleX(), p.scaleY(), p.scaleZ(), p.texWidth(), p.texHeight(),
                p.textureFile(), p.textureFileMd5(), p.parts(), count, p.identifier(), p.name(), p.texture(), p.unknownFields());
    }

    private static TblPart rebuild(TblPart p, String identifier, String name, List<TblBox> boxes, List<TblPart> children)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(), p.rotPX(), p.rotPY(), p.rotPZ(),
                p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(), boxes, children, identifier, name, p.unknownFields());
    }

    private static TblBox withIdentifier(TblBox b, String identifier)
    {
        return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(), b.expandX(), b.expandY(), b.expandZ(),
                b.texOffX(), b.texOffY(), identifier, b.name(), b.unknownFields());
    }

    private static List<TblPart> mapParts(List<TblPart> parts, UnaryOperator<TblPart> op)
    {
        List<TblPart> out = new ArrayList<>(parts.size());
        for(TblPart part : parts)
        {
            TblPart mapped = op.apply(part);
            List<TblPart> children = mapParts(mapped.children(), op);
            out.add(children.equals(mapped.children()) ? mapped : rebuild(mapped, mapped.identifier(), mapped.name(), mapped.boxes(), children));
        }
        return out;
    }

    private static void requireNewIds(TblProject project, TblPart part)
    {
        Set<String> used = new HashSet<>();
        project.allParts().forEach(p -> used.add(p.identifier()));
        project.allBoxes().forEach(b -> used.add(b.identifier()));
        checkIds(part, used);
    }

    private static void checkIds(TblPart part, Set<String> used)
    {
        if(!used.add(part.identifier()))
        {
            throw new IllegalArgumentException("identifier already used: " + part.identifier());
        }
        for(TblBox box : part.boxes())
        {
            if(!used.add(box.identifier()))
            {
                throw new IllegalArgumentException("identifier already used: " + box.identifier());
            }
        }
        for(TblPart child : part.children())
        {
            checkIds(child, used);
        }
    }

    private static void requireFound(boolean[] found, String id)
    {
        if(!found[0])
        {
            throw new IllegalArgumentException("no part or box " + id);
        }
    }
}
