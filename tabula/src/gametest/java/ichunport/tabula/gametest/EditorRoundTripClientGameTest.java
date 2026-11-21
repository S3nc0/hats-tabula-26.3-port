/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * The editor's open/save path on every tabula-format fixture (nested folders included): EditorSession.open then save must keep model.json text
 * identical to what TblWriter writes for the read project (the format round-trip is covered by TblRoundTripTest), keep
 * texture.png byte-identical to the original file, leave the session clean, and a second open/save must give the same
 * bytes again. Fixtures whose identifiers clash are made unique on open (ProjectEdits.ensureUniqueIdentifiers); for those
 * only the identifiers may differ, and the test says which fixtures they are.
 */
package ichunport.tabula.gametest;

import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.TblWriter;
import ichunport.tabula.format.edit.ProjectEdits;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class EditorRoundTripClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("tabula_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        Path fixtures = findFixtures();
        List<Path> files;
        try(Stream<Path> list = Files.walk(fixtures))
        {
            files = list.filter(p -> p.toString().endsWith(".tbl")).sorted().toList();
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot list " + fixtures, e);
        }
        check(files.size() >= 20, "found the tabula-format fixtures, got " + files.size());
        List<String> problems = new ArrayList<>();
        List<String> renamedIds = new ArrayList<>();
        Path work;
        try
        {
            work = Files.createTempDirectory("tabula-roundtrip");
        }
        catch(IOException e)
        {
            throw new AssertionError(e);
        }
        for(Path fixture : files)
        {
            String name = fixtures.relativize(fixture).toString().replace('/', '_').replace('\\', '_');
            try
            {
                byte[] original = Files.readAllBytes(fixture);
                TblProject read = ((TblReadResult.Ok)TblReader.read(fixture)).project();
                boolean idsClash = !ProjectEdits.ensureUniqueIdentifiers(read, new Random(0)).equals(read);
                ByteArrayOutputStream reference = new ByteArrayOutputStream();
                TblWriter.write(read, reference);

                Path copy = work.resolve(name);
                Files.write(copy, original);
                EditorSession session = EditorSession.open(copy);
                Path saved = work.resolve("saved-" + name);
                session.save(saved);
                if(session.isDirty())
                {
                    problems.add(name + ": dirty after save");
                }
                byte[] first = Files.readAllBytes(saved);
                if(!Arrays.equals(entry(original, "texture.png"), entry(first, "texture.png")))
                {
                    problems.add(name + ": texture.png bytes changed");
                }
                String refJson = new String(entry(reference.toByteArray(), "model.json"), StandardCharsets.UTF_8);
                String savedJson = new String(entry(first, "model.json"), StandardCharsets.UTF_8);
                if(idsClash)
                {
                    renamedIds.add(name);
                    TblProject back = ((TblReadResult.Ok)TblReader.read(saved)).project();
                    if(back.allBoxes().size() != read.allBoxes().size() || back.allParts().size() != read.allParts().size())
                    {
                        problems.add(name + ": parts or boxes lost while making identifiers unique");
                    }
                }
                else if(!refJson.equals(savedJson))
                {
                    problems.add(name + ": model.json differs from TblWriter's output");
                }
                EditorSession again = EditorSession.open(saved);
                Path saved2 = work.resolve("saved2-" + name);
                again.save(saved2);
                if(!Arrays.equals(first, Files.readAllBytes(saved2)))
                {
                    problems.add(name + ": a second open/save changed the file");
                }
            }
            catch(IOException | RuntimeException e)
            {
                problems.add(name + ": " + e);
            }
        }
        check(problems.isEmpty(), "editor open/save round trip: " + problems);
        LOGGER.info("Editor round trip passed on {} fixtures (identifiers made unique in {})", files.size(), renamedIds);
    }

    /** tabula-format/src/test/resources/fixtures, found by walking up from the game directory. */
    private static Path findFixtures()
    {
        for(Path dir = FabricLoader.getInstance().getGameDir().toAbsolutePath(); dir != null; dir = dir.getParent())
        {
            Path candidate = dir.resolve("tabula-format/src/test/resources/fixtures");
            if(Files.isDirectory(candidate))
            {
                return candidate;
            }
        }
        throw new AssertionError("tabula-format fixtures not found above " + FabricLoader.getInstance().getGameDir());
    }

    private static byte[] entry(byte[] zip, String name) throws IOException
    {
        try(ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip)))
        {
            for(ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry())
            {
                if(e.getName().equals(name))
                {
                    return in.readAllBytes();
                }
            }
        }
        return new byte[0];
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Editor round trip check failed: " + what);
        }
    }
}
