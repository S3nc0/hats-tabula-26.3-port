/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: loading runs on a background thread and publishes an immutable
 * Snapshot by atomic swap (ADR-001 "Threading"); .tbl parsing uses the hardened tabula-format reader; bundled hats
 * are extracted with zip-slip and size checks.
 */
package ichunport.hats.common.hats;

import ichunport.tabula.format.HatNotes;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class HatResourceHandler
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");

    /** Caps for extracting the bundled hats.zip; the real archive is ~1.3 MB with ~500 entries. */
    private static final long MAX_EXTRACT_ENTRY_BYTES = 5L * 1024 * 1024;
    private static final long MAX_EXTRACT_TOTAL_BYTES = 64L * 1024 * 1024;
    private static final int MAX_EXTRACT_ENTRIES = 4096;
    /** A single .tbl larger than this is skipped before it is read into memory. */
    private static final long MAX_TBL_FILE_BYTES = 20L * 1024 * 1024;

    private static final AtomicReference<Snapshot> SNAPSHOT = new AtomicReference<>(Snapshot.EMPTY);
    private static final List<Consumer<Snapshot>> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hats-Loader");
        t.setDaemon(true);
        return t;
    });
    private static volatile CompletableFuture<Snapshot> pending = CompletableFuture.completedFuture(Snapshot.EMPTY);

    private HatResourceHandler() {}

    /**
     * Immutable result of one load. Shared freely across threads.
     *
     * @param hats      base hats by name, sorted, with their accessories linked
     * @param orphans   accessories whose base hat or parent was not found (logged, not usable)
     */
    public record Snapshot(Map<String, HatInfo> hats, List<HatInfo> orphans, int generation)
    {
        public static final Snapshot EMPTY = new Snapshot(Map.of(), List.of(), 0);

        public HatInfo get(String name)
        {
            return hats.get(name);
        }
    }

    public static Snapshot snapshot()
    {
        return SNAPSHOT.get();
    }

    /** Called on the loader thread after each swap. Listeners must hand work to their own thread. */
    public static void addListener(Consumer<Snapshot> listener)
    {
        LISTENERS.add(listener);
    }

    public static Path getHatsDir()
    {
        return FabricLoader.getInstance().getConfigDir().resolve("hats");
    }

    /** Starts a (re)load in the background. Returns the future of the new snapshot; never completes exceptionally. */
    public static synchronized CompletableFuture<Snapshot> reload()
    {
        pending = CompletableFuture.supplyAsync(HatResourceHandler::loadNow, EXECUTOR);
        return pending;
    }

    /**
     * Re-extracts missing files from the bundled {@code hats.zip} without overwriting existing files, then reloads
     * the hat snapshot on the loader executor. Returns the number of extracted files, or {@code -1} on failure.
     */
    public static synchronized CompletableFuture<Integer> reextract()
    {
        CompletableFuture<Integer> result = new CompletableFuture<>();
        pending = CompletableFuture.supplyAsync(() -> {
            int extracted = -1;
            try
            {
                Path dir = getHatsDir();
                Files.createDirectories(dir);
                try(InputStream in = HatResourceHandler.class.getResourceAsStream("/hats.zip"))
                {
                    if(in == null)
                    {
                        LOGGER.error("Error reextracting hats.zip. InputStream was null.");
                    }
                    else
                    {
                        extracted = extract(dir, in);
                        Path marker = dir.resolve("files.extracted");
                        if(!Files.exists(marker))
                        {
                            Files.writeString(marker, "");
                        }
                        LOGGER.info("Reextracted {} Hat files.", extracted);
                    }
                }
            }
            catch(IOException | RuntimeException e)
            {
                LOGGER.error("Error reextracting hats.zip into {}", getHatsDir(), e);
                extracted = -1;
            }
            Snapshot snapshot = extracted >= 0 ? loadNow() : SNAPSHOT.get();
            result.complete(extracted);
            return snapshot;
        }, EXECUTOR);
        return result;
    }

    /** Waits for the load in progress (if any). Used before the server starts spawning mobs. */
    public static Snapshot awaitLoaded()
    {
        return pending.join();
    }

    private static Snapshot loadNow()
    {
        try
        {
            Path dir = getHatsDir();
            Files.createDirectories(dir);
            extractBundledHatsOnce(dir);

            List<HatInfo> bases = new ArrayList<>();
            List<HatInfo> accessories = new ArrayList<>();
            int[] files = new int[1];
            try(Stream<Path> walk = Files.walk(dir))
            {
                walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".tbl")).sorted().forEach(p -> {
                    HatInfo info = readHat(p);
                    if(info != null)
                    {
                        files[0]++;
                        (info.isAccessory() ? accessories : bases).add(info);
                    }
                });
            }

            Map<String, HatInfo> byName = new TreeMap<>();
            for(HatInfo base : bases)
            {
                if(byName.putIfAbsent(base.name(), base) != null)
                {
                    LOGGER.warn("Duplicate hat name {}; keeping the first one found", base.name());
                }
            }

            Map<String, List<HatInfo>> accessoriesByHat = new LinkedHashMap<>();
            for(HatInfo accessory : accessories)
            {
                accessoriesByHat.computeIfAbsent(accessory.accessoryFor(), k -> new ArrayList<>()).add(accessory);
            }
            List<HatInfo> orphans = new ArrayList<>();
            accessoriesByHat.forEach((hatName, list) -> {
                HatInfo base = byName.get(hatName);
                if(base == null)
                {
                    orphans.addAll(list);
                    return;
                }
                List<HatInfo> remaining = new ArrayList<>(list);
                byName.put(hatName, HatInfo.accessorise(base, remaining));
                orphans.addAll(remaining);
            });
            for(HatInfo orphan : orphans)
            {
                LOGGER.warn("Accessory {} has no base hat or parent named {}; skipping it", orphan.name(), orphan.accessoryParent() != null ? orphan.accessoryParent() : orphan.accessoryFor());
            }

            Snapshot snapshot = new Snapshot(Collections.unmodifiableMap(byName), List.copyOf(orphans), SNAPSHOT.get().generation() + 1);
            SNAPSHOT.set(snapshot);
            LOGGER.info("Loaded {} files. {} hats, {} accessories.", files[0], byName.size(), accessories.size() - orphans.size());
            for(Consumer<Snapshot> listener : LISTENERS)
            {
                try
                {
                    listener.accept(snapshot);
                }
                catch(RuntimeException e)
                {
                    LOGGER.error("Hat reload listener failed", e);
                }
            }
            return snapshot;
        }
        catch(IOException | RuntimeException e)
        {
            LOGGER.error("Error loading hats from {}; keeping the previous set", getHatsDir(), e);
            return SNAPSHOT.get();
        }
    }

    /** Reads one hat file. Returns null (after logging why) for anything unusable; never throws. */
    static HatInfo readHat(Path path)
    {
        String fileName = path.getFileName().toString();
        String name = fileName.substring(0, fileName.length() - ".tbl".length());
        byte[] bytes;
        try
        {
            if(Files.size(path) > MAX_TBL_FILE_BYTES)
            {
                LOGGER.warn("Hat file is larger than {} bytes, skipping: {}", MAX_TBL_FILE_BYTES, path);
                return null;
            }
            bytes = Files.readAllBytes(path);
        }
        catch(IOException e)
        {
            LOGGER.warn("Cannot read hat file {}: {}", path, e.toString());
            return null;
        }

        TblReadResult result = TblReader.read(new ByteArrayInputStream(bytes), path.toString());
        if(!(result instanceof TblReadResult.Ok ok))
        {
            LOGGER.warn("Error reading Tabula file {}: {}", path, ((TblReadResult.Failed)result).reason());
            return null;
        }
        if(ok.project().texture() == null)
        {
            LOGGER.warn("Tabula file has no texture, rejecting: {}", path);
            return null;
        }
        HatNotes notes = HatNotes.parse(ok.project());
        for(String warning : notes.warnings())
        {
            LOGGER.warn("{}: {}", path, warning);
        }
        return new HatInfo(name, ok.project(), notes, sha1(bytes), List.of());
    }

    private static String sha1(byte[] bytes)
    {
        try
        {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        }
        catch(NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-1 is required by every Java runtime", e);
        }
    }

    /** Extracts the bundled hats.zip into an empty hats folder once, marked by "files.extracted" (as in 1.16). */
    private static void extractBundledHatsOnce(Path dir) throws IOException
    {
        Path marker = dir.resolve("files.extracted");
        if(Files.exists(marker))
        {
            return;
        }
        try(InputStream in = HatResourceHandler.class.getResourceAsStream("/hats.zip"))
        {
            if(in == null)
            {
                LOGGER.error("Error extracting hats.zip. InputStream was null.");
                return;
            }
            LOGGER.info("Extracted {} Hat files.", extract(dir, in));
        }
        catch(IOException e)
        {
            LOGGER.error("Error extracting hats.zip; loading whatever is in {} already", dir, e);
            return;
        }
        Files.writeString(marker, "");
    }

    static int extract(Path dir, InputStream in) throws IOException
    {
        Path root = dir.toAbsolutePath().normalize();
        int count = 0;
        int entries = 0;
        long total = 0;
        byte[] buffer = new byte[8192];
        try(ZipInputStream zip = new ZipInputStream(in))
        {
            ZipEntry entry;
            while((entry = zip.getNextEntry()) != null)
            {
                if(++entries > MAX_EXTRACT_ENTRIES)
                {
                    throw new IOException("hats.zip has more than " + MAX_EXTRACT_ENTRIES + " entries");
                }
                String entryName = entry.getName();
                Path target = root.resolve(entryName).normalize();
                if(entryName.contains("\\") || !target.startsWith(root) || target.equals(root))
                {
                    LOGGER.warn("Skipping unsafe zip entry {}", entryName);
                    continue;
                }
                if(entry.isDirectory())
                {
                    Files.createDirectories(target);
                    continue;
                }
                if(Files.exists(target))
                {
                    continue; //never overwrite a user's file
                }
                Files.createDirectories(target.getParent());
                long size = 0;
                try(var out = Files.newOutputStream(target))
                {
                    int read;
                    while((read = zip.read(buffer)) > 0)
                    {
                        size += read;
                        total += read;
                        if(size > MAX_EXTRACT_ENTRY_BYTES || total > MAX_EXTRACT_TOTAL_BYTES)
                        {
                            throw new IOException("hats.zip entry " + entryName + " exceeds the size limit");
                        }
                        out.write(buffer, 0, read);
                    }
                }
                count++;
            }
        }
        return count;
    }
}
