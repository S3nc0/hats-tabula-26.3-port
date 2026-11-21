/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Shared file I/O, Hat template/export, texture loading, and copy/paste cloning helpers for Tabula editors.
 */
package ichunport.tabula.client.editor;

import com.mojang.blaze3d.platform.NativeImage;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.TblTexture;
import ichunport.tabula.format.TblWriter;
import ichunport.tabula.format.edit.ProjectEdits;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class TabulaProjectIo
{
    public static final int MAX_TEXTURE_PIXELS = 4096;

    private TabulaProjectIo() {}

    public record LoadedTexture(TblTexture texture, String fileName, String md5, int width, int height) {}

    public sealed interface ClipboardItem permits ClipboardItem.PartItem, ClipboardItem.BoxItem
    {
        record PartItem(TblPart part) implements ClipboardItem {}

        record BoxItem(TblBox box) implements ClipboardItem {}
    }

    public static TblProject loadHatTemplate() throws IOException
    {
        try(InputStream in = TabulaProjectIo.class.getResourceAsStream("/tabula_port/HatTemplate.tbl"))
        {
            if(in == null)
            {
                throw new IOException(I18n.get("tabula.gui.error.hatTemplateMissing"));
            }
            TblReadResult result = TblReader.read(in, "HatTemplate.tbl");
            if(result instanceof TblReadResult.Ok ok)
            {
                return ok.project();
            }
            throw new IOException(((TblReadResult.Failed)result).reason());
        }
    }

    public static void exportHatToPath(TblProject project, Path target) throws IOException
    {
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        TblWriter.write(project, temp);
        try
        {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        catch(AtomicMoveNotSupportedException e)
        {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
        for(Runnable listener : FabricLoader.getInstance().getEntrypoints("tabula_port:hats_exported", Runnable.class))
        {
            listener.run();
        }
    }

    public static LoadedTexture loadTexture(Path file) throws IOException
    {
        byte[] bytes = Files.readAllBytes(file);
        int width;
        int height;
        try(NativeImage image = NativeImage.read(bytes))
        {
            width = image.getWidth();
            height = image.getHeight();
        }
        catch(IOException | RuntimeException e)
        {
            throw new IOException(I18n.get("tabula.gui.error.invalidTexture", file.getFileName().toString()), e);
        }
        if(width <= 0 || height <= 0 || width > MAX_TEXTURE_PIXELS || height > MAX_TEXTURE_PIXELS)
        {
            throw new IOException(I18n.get("tabula.gui.error.textureTooLarge", width, height, MAX_TEXTURE_PIXELS));
        }
        String md5 = md5Hex(bytes);
        TblTexture texture = new TblTexture(bytes, width, height);
        return new LoadedTexture(texture, file.getFileName().toString(), md5, width, height);
    }

    public static ProjectEdits.Result paste(TblProject project, ClipboardItem item, @Nullable String targetParentPartId, Random random)
    {
        Set<String> used = new HashSet<>();
        project.allParts().forEach(p -> used.add(p.identifier()));
        project.allBoxes().forEach(b -> used.add(b.identifier()));

        if(item instanceof ClipboardItem.PartItem partItem)
        {
            TblPart copy = clonePartWithFreshIds(partItem.part(), used, random);
            return new ProjectEdits.Result(ProjectEdits.addPart(project, targetParentPartId, copy), copy.identifier());
        }
        ClipboardItem.BoxItem boxItem = (ClipboardItem.BoxItem)item;
        TblBox srcBox = boxItem.box();
        TblBox copyBox = new TblBox(srcBox.posX(), srcBox.posY(), srcBox.posZ(),
                srcBox.dimX(), srcBox.dimY(), srcBox.dimZ(),
                srcBox.expandX(), srcBox.expandY(), srcBox.expandZ(),
                srcBox.texOffX(), srcBox.texOffY(),
                freshId(used, random), srcBox.name(), srcBox.unknownFields());
        String ownerId = targetParentPartId;
        if(ownerId == null)
        {
            TblPart wrapper = new TblPart(List.of(), project.texWidth(), project.texHeight(), true, 0, 0,
                    0F, 0F, 0F, 0F, 0F, 0F, false, true, List.of(copyBox), List.of(),
                    freshId(used, random), "Part" + (project.partCountProjectLife() + 1), java.util.Map.of());
            return new ProjectEdits.Result(ProjectEdits.addPart(project, null, wrapper), copyBox.identifier());
        }
        return new ProjectEdits.Result(ProjectEdits.addBox(project, ownerId, copyBox), copyBox.identifier());
    }

    private static TblPart clonePartWithFreshIds(TblPart part, Set<String> used, Random random)
    {
        List<TblBox> boxes = new ArrayList<>(part.boxes().size());
        for(TblBox b : part.boxes())
        {
            boxes.add(new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                    b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                    freshId(used, random), b.name(), b.unknownFields()));
        }
        List<TblPart> children = new ArrayList<>(part.children().size());
        for(TblPart child : part.children())
        {
            children.add(clonePartWithFreshIds(child, used, random));
        }
        return new TblPart(part.notes(), part.texWidth(), part.texHeight(), part.matchProject(),
                part.texOffX(), part.texOffY(), part.rotPX(), part.rotPY(), part.rotPZ(),
                part.rotAX(), part.rotAY(), part.rotAZ(), part.mirror(), part.showModel(),
                boxes, children, freshId(used, random), part.name(), part.unknownFields());
    }

    private static String freshId(Set<String> used, Random random)
    {
        String id;
        do
        {
            id = ProjectEdits.newIdentifier(random);
        }
        while(!used.add(id));
        return id;
    }

    private static String md5Hex(byte[] bytes)
    {
        try
        {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(bytes));
        }
        catch(NoSuchAlgorithmException e)
        {
            throw new AssertionError("MD5 unavailable", e);
        }
    }
}
