/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Undo/redo for the editor (TAB-06). Projects are immutable, so each step stores the whole project before and after;
 * unchanged subtrees are shared between steps, so a step costs only the path that changed. Undo and redo just swap
 * which project is current, so they can't drift out of sync with the edits. 1.16 Tabula kept a list of JSON
 * snapshots instead.
 */
package ichunport.tabula.format.edit;

import ichunport.tabula.format.TblProject;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

public final class EditHistory
{
    public static final int DEFAULT_LIMIT = 1000;

    /** One undoable step. {@code mergeKey} lets a stream of small edits (a gizmo drag, typing) become one step. */
    public record Step(String label, TblProject before, TblProject after, String mergeKey) {}

    private final int limit;
    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();
    private TblProject current;
    private TblProject saved;
    /** Set when a merge key may no longer merge (after undo/redo or {@link #endMerge()}). */
    private boolean mergeBroken = true;

    public EditHistory(TblProject start)
    {
        this(start, DEFAULT_LIMIT);
    }

    public EditHistory(TblProject start, int limit)
    {
        if(limit < 1)
        {
            throw new IllegalArgumentException("limit must be at least 1");
        }
        this.current = Objects.requireNonNull(start, "start");
        this.saved = start;
        this.limit = limit;
    }

    public TblProject current()
    {
        return current;
    }

    /** Makes {@code next} current as a new undo step. Does nothing when it equals the current project. */
    public void apply(String label, TblProject next)
    {
        apply(label, next, null);
    }

    /**
     * Like {@link #apply(String, TblProject)}, but when the previous step has the same non-null {@code mergeKey} and
     * nothing broke the run since, the two become one step (undo goes back to before the first).
     */
    public void apply(String label, TblProject next, String mergeKey)
    {
        Objects.requireNonNull(next, "next");
        if(next.equals(current))
        {
            return;
        }
        Step last = undo.peekLast();
        if(mergeKey != null && !mergeBroken && last != null && mergeKey.equals(last.mergeKey()))
        {
            undo.removeLast();
            undo.addLast(new Step(last.label(), last.before(), next, mergeKey));
        }
        else
        {
            undo.addLast(new Step(label, current, next, mergeKey));
            while(undo.size() > limit)
            {
                undo.removeFirst();
            }
        }
        mergeBroken = mergeKey == null;
        redo.clear();
        current = next;
    }

    /** Ends a merge run, so the next edit with the same key starts a new step (call on mouse release, focus loss). */
    public void endMerge()
    {
        mergeBroken = true;
    }

    public boolean canUndo()
    {
        return !undo.isEmpty();
    }

    public boolean canRedo()
    {
        return !redo.isEmpty();
    }

    /** Label of the step undo would revert, or null. */
    public String undoLabel()
    {
        return undo.isEmpty() ? null : undo.peekLast().label();
    }

    public String redoLabel()
    {
        return redo.isEmpty() ? null : redo.peekLast().label();
    }

    public boolean undo()
    {
        if(undo.isEmpty())
        {
            return false;
        }
        Step step = undo.removeLast();
        redo.addLast(step);
        current = step.before();
        mergeBroken = true;
        return true;
    }

    public boolean redo()
    {
        if(redo.isEmpty())
        {
            return false;
        }
        Step step = redo.removeLast();
        undo.addLast(step);
        current = step.after();
        mergeBroken = true;
        return true;
    }

    public int undoSize()
    {
        return undo.size();
    }

    public int redoSize()
    {
        return redo.size();
    }

    /** Marks the current project as the one on disk. */
    public void markSaved()
    {
        saved = current;
    }

    /** True when the current project differs from the last saved (or opened) one. */
    public boolean isDirty()
    {
        return !current.equals(saved);
    }
}
