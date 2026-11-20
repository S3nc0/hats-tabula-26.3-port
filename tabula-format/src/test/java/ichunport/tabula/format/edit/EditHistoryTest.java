package ichunport.tabula.format.edit;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditHistoryTest
{
    /** Gate 6: 200 random edits, all undone and redone, give back exactly the same projects at every step. */
    @Test
    void twoHundredUndoRedoStepsStayInSync()
    {
        Random random = new Random(42);
        TblProject start = ProjectEditsTest.sample(random);
        EditHistory history = new EditHistory(start);
        List<TblProject> states = new ArrayList<>();
        states.add(start);
        while(states.size() <= 200)
        {
            TblProject next = randomEdit(history.current(), random);
            if(!next.equals(history.current())) //no-op edits are (correctly) not recorded
            {
                history.apply("edit " + states.size(), next);
                states.add(history.current());
            }
        }
        assertEquals(200, history.undoSize());
        for(int i = 199; i >= 0; i--)
        {
            assertTrue(history.undo());
            assertEquals(states.get(i), history.current(), "after undo to step " + i);
        }
        assertFalse(history.undo());
        assertFalse(history.isDirty());
        for(int i = 1; i <= 200; i++)
        {
            assertTrue(history.redo());
            assertEquals(states.get(i), history.current(), "after redo to step " + i);
        }
        assertFalse(history.redo());
        // and back and forth in the middle
        for(int i = 0; i < 50; i++)
        {
            history.undo();
        }
        assertEquals(states.get(150), history.current());
        for(int i = 0; i < 20; i++)
        {
            history.redo();
        }
        assertEquals(states.get(170), history.current());
    }

    @Test
    void aNewEditClearsRedo()
    {
        Random random = new Random(1);
        EditHistory history = new EditHistory(ProjectEditsTest.sample(random));
        history.apply("a", randomEdit(history.current(), random));
        history.apply("b", randomEdit(history.current(), random));
        history.undo();
        assertTrue(history.canRedo());
        history.apply("c", randomEdit(history.current(), random));
        assertFalse(history.canRedo());
        assertEquals("c", history.undoLabel());
    }

    @Test
    void mergeKeyJoinsADragIntoOneStep()
    {
        Random random = new Random(2);
        TblProject start = ProjectEditsTest.sample(random);
        EditHistory history = new EditHistory(start);
        String id = ProjectEditsTest.part(start, "root").identifier();
        for(int i = 1; i <= 30; i++)
        {
            float x = i;
            history.apply("move", ProjectEdits.updatePart(history.current(), id, p -> rotP(p, x)), "drag:" + id);
        }
        assertEquals(1, history.undoSize());
        history.endMerge();
        history.apply("move", ProjectEdits.updatePart(history.current(), id, p -> rotP(p, 99F)), "drag:" + id);
        assertEquals(2, history.undoSize());
        history.undo();
        assertEquals(30F, ProjectEditsTest.part(history.current(), "root").rotPX());
        history.undo();
        assertEquals(start, history.current());
    }

    @Test
    void noOpEditsAreNotRecorded()
    {
        EditHistory history = new EditHistory(ProjectEditsTest.sample(new Random(3)));
        history.apply("nothing", history.current());
        assertFalse(history.canUndo());
    }

    @Test
    void limitDropsTheOldestSteps()
    {
        Random random = new Random(4);
        EditHistory history = new EditHistory(ProjectEditsTest.sample(random), 10);
        while(history.undoSize() < 10)
        {
            history.apply("e", randomEdit(history.current(), random));
        }
        for(int i = 0; i < 15; i++)
        {
            history.apply("e", randomEdit(history.current(), random));
        }
        assertEquals(10, history.undoSize());
    }

    @Test
    void dirtyTracksTheSavedProject()
    {
        Random random = new Random(5);
        EditHistory history = new EditHistory(ProjectEditsTest.sample(random));
        assertFalse(history.isDirty());
        history.apply("e", randomEdit(history.current(), random));
        assertTrue(history.isDirty());
        history.markSaved();
        assertFalse(history.isDirty());
        history.undo();
        assertTrue(history.isDirty());
        history.redo();
        assertFalse(history.isDirty());
    }

    static TblProject randomEdit(TblProject p, Random random)
    {
        List<TblPart> parts = p.allParts();
        List<TblBox> boxes = p.allBoxes();
        int kind = random.nextInt(6);
        if(parts.size() > 12 && kind < 2)
        {
            kind = 5; //keep the tree from growing without bound
        }
        switch(kind)
        {
            case 0:
                return ProjectEdits.addPart(p, random.nextBoolean() ? null : pick(parts, random).identifier(), ProjectEdits.newPart(p, random, "p" + random.nextInt(100)));
            case 1:
                return ProjectEdits.duplicate(p, pick(parts, random).identifier(), random).project();
            case 2:
            {
                TblBox box = pick(boxes, random);
                float d = 1 + random.nextInt(8);
                return ProjectEdits.updateBox(p, box.identifier(), b -> new TblBox(b.posX() + 1, b.posY(), b.posZ(), d, d, d, b.expandX(), b.expandY(),
                        b.expandZ(), b.texOffX(), b.texOffY(), b.identifier(), b.name(), b.unknownFields()));
            }
            case 3:
            {
                float v = random.nextInt(360);
                return ProjectEdits.updatePart(p, pick(parts, random).identifier(), x -> rotP(x, v));
            }
            case 4:
            {
                TblPart moving = pick(parts, random);
                TblPart target = pick(parts, random);
                try
                {
                    return ProjectEdits.reparent(p, moving.identifier(), random.nextInt(4) == 0 ? null : target.identifier());
                }
                catch(IllegalArgumentException e)
                {
                    return ProjectEdits.updatePart(p, moving.identifier(), x -> rotP(x, x.rotPX() + 1));
                }
            }
            default:
                if(parts.size() > 2)
                {
                    return ProjectEdits.delete(p, pick(parts, random).identifier());
                }
                return ProjectEdits.addBox(p, pick(parts, random).identifier(), ProjectEdits.newBox(p, random, "b"));
        }
    }

    private static <T> T pick(List<T> list, Random random)
    {
        return list.get(random.nextInt(list.size()));
    }

    static TblPart rotP(TblPart x, float v)
    {
        return new TblPart(x.notes(), x.texWidth(), x.texHeight(), x.matchProject(), x.texOffX(), x.texOffY(), v, x.rotPY(), x.rotPZ(),
                x.rotAX(), x.rotAY(), x.rotAZ(), x.mirror(), x.showModel(), x.boxes(), x.children(), x.identifier(), x.name(), x.unknownFields());
    }
}
