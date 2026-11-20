/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * One open project in the editor: its undo history (TAB-06), the selected part or box, the file it came from, and
 * change listeners for the panels. Every change goes through edit(...), so every change is undoable. 1.16 Tabula
 * kept this in Mainframe (with multi-user sessions, which are out of scope, ADR-003).
 */
package ichunport.tabula.client.editor;

import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.TblWriter;
import ichunport.tabula.format.edit.EditHistory;
import ichunport.tabula.format.edit.ProjectEdits;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.UnaryOperator;

public final class EditorSession
{
    private final Random random = new SecureRandom();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final EditHistory history;
    @Nullable
    private String selected;
    @Nullable
    private Path file;

    public EditorSession(TblProject project, @Nullable Path file)
    {
        this.history = new EditHistory(ProjectEdits.ensureUniqueIdentifiers(project, random));
        this.history.markSaved();
        this.file = file;
    }

    /** A new, empty 64x32 project, as 1.16 Tabula's "new project". */
    public static EditorSession blank()
    {
        return new EditorSession(new TblProject(System.getProperty("user.name", ""), TblProject.PROJ_VERSION, List.of(), 1F, 1F, 1F, 64, 32,
                null, null, List.of(), 0, ProjectEdits.newIdentifier(new SecureRandom()), "New Project", null, Map.of()), null);
    }

    /** Reads a .tbl file. Throws with the reader's reason when the file is rejected. */
    public static EditorSession open(Path path) throws IOException
    {
        TblReadResult result = TblReader.read(path);
        if(result instanceof TblReadResult.Ok ok)
        {
            return new EditorSession(ok.project(), path);
        }
        throw new IOException(((TblReadResult.Failed)result).reason());
    }

    public TblProject project()
    {
        return history.current();
    }

    public EditHistory history()
    {
        return history;
    }

    @Nullable
    public Path file()
    {
        return file;
    }

    public Random random()
    {
        return random;
    }

    // ---- selection ---------------------------------------------------------------------------------------------------

    /** Identifier of the selected part or box, or null. */
    @Nullable
    public String selected()
    {
        return selected;
    }

    public Optional<TblPart> selectedPart()
    {
        return selected == null ? Optional.empty() : ProjectEdits.findPart(project(), selected);
    }

    public Optional<TblBox> selectedBox()
    {
        return selected == null ? Optional.empty() : ProjectEdits.findBox(project(), selected);
    }

    /** The selected part, or the part holding the selected box. */
    public Optional<TblPart> selectedOrOwningPart()
    {
        Optional<TblPart> part = selectedPart();
        return part.isPresent() || selected == null ? part : ProjectEdits.parentOf(project(), selected);
    }

    public void select(@Nullable String id)
    {
        if(id != null && ProjectEdits.findPart(project(), id).isEmpty() && ProjectEdits.findBox(project(), id).isEmpty())
        {
            id = null;
        }
        if(!Objects.equals(id, selected))
        {
            selected = id;
            history.endMerge();
            fire();
        }
    }

    // ---- edits -------------------------------------------------------------------------------------------------------

    public void edit(String label, UnaryOperator<TblProject> change)
    {
        edit(label, change, null);
    }

    /** Applies a change as one undo step, or merges it into the previous step with the same {@code mergeKey}. */
    public void edit(String label, UnaryOperator<TblProject> change, @Nullable String mergeKey)
    {
        TblProject before = project();
        history.apply(label, change.apply(before), mergeKey);
        if(project() != before)
        {
            dropStaleSelection();
            fire();
        }
    }

    /** Ends a merged run of edits (mouse released, text field left). */
    public void endMerge()
    {
        history.endMerge();
    }

    public boolean undo()
    {
        boolean done = history.undo();
        if(done)
        {
            dropStaleSelection();
            fire();
        }
        return done;
    }

    public boolean redo()
    {
        boolean done = history.redo();
        if(done)
        {
            dropStaleSelection();
            fire();
        }
        return done;
    }

    /** Adds a new part under the selected part (or as a root) and selects it. */
    public void addPart()
    {
        TblPart part = ProjectEdits.newPart(project(), random, "Part" + (project().partCountProjectLife() + 1));
        String parent = selectedOrOwningPart().map(TblPart::identifier).orElse(null);
        edit("Add part", p -> ProjectEdits.addPart(p, parent, part));
        select(part.identifier());
    }

    /** Adds a new box to the selected part (or the part holding the selected box) and selects it. */
    public void addBox()
    {
        Optional<TblPart> owner = selectedOrOwningPart();
        if(owner.isEmpty())
        {
            addPart();
            return;
        }
        TblBox box = ProjectEdits.newBox(project(), random, "Box");
        edit("Add box", p -> ProjectEdits.addBox(p, owner.get().identifier(), box));
        select(box.identifier());
    }

    public void deleteSelected()
    {
        String id = selected;
        if(id != null)
        {
            edit("Delete", p -> ProjectEdits.delete(p, id));
        }
    }

    public void duplicateSelected()
    {
        String id = selected;
        if(id != null)
        {
            String[] copy = new String[1];
            edit("Duplicate", p -> {
                ProjectEdits.Result result = ProjectEdits.duplicate(p, id, random);
                copy[0] = result.id();
                return result.project();
            });
            select(copy[0]);
        }
    }

    // ---- files -------------------------------------------------------------------------------------------------------

    /** Writes the project to {@code path} (via a temporary file, so a failed save keeps the old file) and marks it saved. */
    public void save(Path path) throws IOException
    {
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        TblWriter.write(project(), temp);
        try
        {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        catch(AtomicMoveNotSupportedException e)
        {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        }
        file = path;
        history.markSaved();
        fire();
    }

    public boolean isDirty()
    {
        return history.isDirty();
    }

    // ---- listeners ---------------------------------------------------------------------------------------------------

    /** Called after every change to the project or the selection. */
    public void addListener(Runnable listener)
    {
        listeners.add(listener);
    }

    public void removeListener(Runnable listener)
    {
        listeners.remove(listener);
    }

    private void dropStaleSelection()
    {
        if(selected != null && ProjectEdits.findPart(project(), selected).isEmpty() && ProjectEdits.findBox(project(), selected).isEmpty())
        {
            selected = null;
        }
    }

    private void fire()
    {
        for(Runnable listener : listeners)
        {
            listener.run();
        }
    }
}
