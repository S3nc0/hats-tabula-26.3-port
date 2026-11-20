package ichunport.tabula.format.edit;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.TblWriter;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectEditsTest
{
    static TblProject empty()
    {
        return new TblProject("tester", TblProject.PROJ_VERSION, List.of(), 1F, 1F, 1F, 64, 32, null, null, List.of(), 0,
                "projectidentifier000", "Test", null, Map.of());
    }

    /** root(boxA) > child(boxB) > grandchild ; second root */
    static TblProject sample(Random random)
    {
        TblProject p = empty();
        TblPart root = ProjectEdits.newPart(p, random, "root");
        p = ProjectEdits.addPart(p, null, root);
        TblPart child = ProjectEdits.newPart(p, random, "child");
        p = ProjectEdits.addPart(p, root.identifier(), child);
        TblPart grandchild = ProjectEdits.newPart(p, random, "grandchild");
        p = ProjectEdits.addPart(p, child.identifier(), grandchild);
        TblPart second = ProjectEdits.newPart(p, random, "second");
        return ProjectEdits.addPart(p, null, second);
    }

    static TblPart part(TblProject p, String name)
    {
        return p.allParts().stream().filter(x -> x.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void addAndFindParts()
    {
        TblProject p = sample(new Random(1));
        assertEquals(2, p.parts().size());
        assertEquals(4, p.allParts().size());
        assertEquals(4, p.allBoxes().size());
        assertEquals(4, p.partCountProjectLife());
        TblPart grandchild = part(p, "grandchild");
        assertEquals(List.of("root", "child", "grandchild"), ProjectEdits.pathTo(p, grandchild.identifier()).stream().map(TblPart::name).toList());
        assertEquals("child", ProjectEdits.parentOf(p, grandchild.identifier()).orElseThrow().name());
        assertEquals("grandchild", ProjectEdits.parentOf(p, grandchild.boxes().getFirst().identifier()).orElseThrow().name());
        assertTrue(ProjectEdits.parentOf(p, part(p, "root").identifier()).isEmpty());
    }

    @Test
    void updatesLeaveTheOldProjectAlone()
    {
        TblProject p = sample(new Random(2));
        String id = part(p, "grandchild").identifier();
        TblProject moved = ProjectEdits.updatePart(p, id, x -> new TblPart(x.notes(), x.texWidth(), x.texHeight(), x.matchProject(), x.texOffX(), x.texOffY(),
                5F, 6F, 7F, x.rotAX(), x.rotAY(), x.rotAZ(), x.mirror(), x.showModel(), x.boxes(), x.children(), x.identifier(), x.name(), x.unknownFields()));
        assertEquals(5F, part(moved, "grandchild").rotPX());
        assertEquals(0F, part(p, "grandchild").rotPX());
        assertSame(p.parts().get(1), moved.parts().get(1), "untouched subtrees are shared");

        String boxId = part(p, "child").boxes().getFirst().identifier();
        TblProject resized = ProjectEdits.updateBox(p, boxId, b -> new TblBox(b.posX(), b.posY(), b.posZ(), 4F, 5F, 6F, b.expandX(), b.expandY(), b.expandZ(),
                b.texOffX(), b.texOffY(), b.identifier(), b.name(), b.unknownFields()));
        assertEquals(4F, ProjectEdits.findBox(resized, boxId).orElseThrow().dimX());
        assertEquals(1F, ProjectEdits.findBox(p, boxId).orElseThrow().dimX());

        assertThrows(IllegalArgumentException.class, () -> ProjectEdits.updatePart(p, "missing", x -> x));
        assertThrows(IllegalArgumentException.class, () -> ProjectEdits.updateBox(p, boxId, b -> ProjectEdits.newBox(p, new Random(), "other")));
    }

    @Test
    void deleteRemovesTheWholeSubtree()
    {
        TblProject p = sample(new Random(3));
        TblProject d = ProjectEdits.delete(p, part(p, "child").identifier());
        assertEquals(List.of("root", "second"), d.allParts().stream().map(TblPart::name).toList());
        assertEquals(2, d.allBoxes().size());
        String box = part(d, "second").boxes().getFirst().identifier();
        assertEquals(0, part(ProjectEdits.delete(d, box), "second").boxes().size());
        assertThrows(IllegalArgumentException.class, () -> ProjectEdits.delete(p, "missing"));
    }

    @Test
    void duplicateCopiesDeeplyWithNewIdentifiers()
    {
        Random random = new Random(4);
        TblProject p = sample(random);
        String child = part(p, "child").identifier();
        ProjectEdits.Result r = ProjectEdits.duplicate(p, child, random);
        TblProject d = r.project();
        assertEquals(6, d.allParts().size());
        List<TblPart> rootChildren = part(d, "root").children();
        assertEquals(2, rootChildren.size());
        assertEquals(child, rootChildren.get(0).identifier());
        assertEquals(r.id(), rootChildren.get(1).identifier(), "the copy sits right after the original");
        assertUnique(d);

        ProjectEdits.Result box = ProjectEdits.duplicate(d, part(d, "second").boxes().getFirst().identifier(), random);
        assertEquals(2, part(box.project(), "second").boxes().size());
        assertUnique(box.project());

        ProjectEdits.Result root = ProjectEdits.duplicate(p, part(p, "root").identifier(), random);
        assertEquals(List.of("root", "root", "second"), root.project().parts().stream().map(TblPart::name).toList());
        assertUnique(root.project());
    }

    @Test
    void reparentMovesAndRefusesCycles()
    {
        TblProject p = sample(new Random(5));
        String child = part(p, "child").identifier();
        String grandchild = part(p, "grandchild").identifier();
        String second = part(p, "second").identifier();
        TblProject moved = ProjectEdits.reparent(p, child, second);
        assertEquals(List.of("second", "child", "grandchild"), ProjectEdits.pathTo(moved, grandchild).stream().map(TblPart::name).toList());
        assertEquals(p.partCountProjectLife(), moved.partCountProjectLife());
        TblProject toRoot = ProjectEdits.reparent(p, grandchild, null);
        assertEquals(3, toRoot.parts().size());
        assertThrows(IllegalArgumentException.class, () -> ProjectEdits.reparent(p, child, grandchild));
        assertThrows(IllegalArgumentException.class, () -> ProjectEdits.reparent(p, child, child));

        String box = part(p, "root").boxes().getFirst().identifier();
        TblProject boxMoved = ProjectEdits.moveBox(p, box, second);
        assertEquals(0, part(boxMoved, "root").boxes().size());
        assertEquals(2, part(boxMoved, "second").boxes().size());
    }

    @Test
    void ensureUniqueIdentifiersFixesEmptyAndRepeatedIds()
    {
        TblProject p = sample(new Random(6));
        assertSame(p, ProjectEdits.ensureUniqueIdentifiers(p, new Random(7)));
        TblPart root = part(p, "root");
        TblPart clash = new TblPart(root.notes(), root.texWidth(), root.texHeight(), root.matchProject(), root.texOffX(), root.texOffY(), root.rotPX(), root.rotPY(),
                root.rotPZ(), root.rotAX(), root.rotAY(), root.rotAZ(), root.mirror(), root.showModel(), root.boxes(), List.of(), root.identifier(), "clash", Map.of());
        TblPart blank = new TblPart(root.notes(), root.texWidth(), root.texHeight(), root.matchProject(), root.texOffX(), root.texOffY(), root.rotPX(), root.rotPY(),
                root.rotPZ(), root.rotAX(), root.rotAY(), root.rotAZ(), root.mirror(), root.showModel(), List.of(), List.of(), "", "blank", Map.of());
        TblProject bad = ProjectEdits.withParts(p, List.of(p.parts().get(0), p.parts().get(1), clash, blank));
        TblProject fixed = ProjectEdits.ensureUniqueIdentifiers(bad, new Random(8));
        assertNotEquals(bad, fixed);
        assertUnique(fixed);
        assertEquals(root.identifier(), part(fixed, "root").identifier(), "the first use keeps its identifier");
    }

    @Test
    void editedProjectSurvivesSaveAndLoad() throws IOException
    {
        Random random = new Random(9);
        TblProject p = sample(random);
        p = ProjectEdits.duplicate(p, part(p, "child").identifier(), random).project();
        p = ProjectEdits.reparent(p, part(p, "grandchild").identifier(), null);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TblWriter.write(p, out);
        TblReadResult read = TblReader.read(new ByteArrayInputStream(out.toByteArray()), "edited.tbl");
        assertEquals(p, assertInstanceOf(TblReadResult.Ok.class, read).project());
    }

    @Test
    void identifiersArePrintableAscii()
    {
        String id = ProjectEdits.newIdentifier(new Random(10));
        assertEquals(TblProject.IDENTIFIER_LENGTH, id.length());
        assertFalse(id.chars().anyMatch(c -> c < 32 || c > 126));
    }

    static void assertUnique(TblProject p)
    {
        Set<String> ids = new HashSet<>();
        p.allParts().forEach(x -> assertTrue(ids.add(x.identifier()), "repeated id " + x.identifier()));
        p.allBoxes().forEach(x -> assertTrue(ids.add(x.identifier()), "repeated id " + x.identifier()));
    }
}
