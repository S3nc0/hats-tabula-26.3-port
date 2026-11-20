/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Turns the editor's current TblProject into vanilla ModelParts and owns the project's GPU texture. Rebuilt whenever
 * the project changes (projects are immutable, so "changed" is a reference check). A baked model is never changed
 * after it was handed to the renderer: GUI submissions are deferred to the end of the frame.
 */
package ichunport.tabula.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TabulaModel implements AutoCloseable
{
    private static final Logger LOGGER = LoggerFactory.getLogger("tabula_port");
    private static final Set<Direction> ALL_FACES = EnumSet.allOf(Direction.class);
    private static int textureCounter;

    @Nullable
    private TblProject project;
    private List<ModelPart> roots = List.of();
    @Nullable
    private TblTexture bakedTexture;
    private int bakedTexWidth;
    private int bakedTexHeight;
    @Nullable
    private Identifier texture;

    /** Makes the baked model match {@code project}; does nothing when it already does. Render thread only. */
    public void update(TblProject next)
    {
        if(next == project)
        {
            return;
        }
        project = next;
        List<ModelPart> baked = new ArrayList<>(next.parts().size());
        for(TblPart part : next.parts())
        {
            baked.add(bake(next, part));
        }
        roots = List.copyOf(baked);
        if(texture == null || !sameTexture(next))
        {
            uploadTexture(next);
        }
    }

    public List<ModelPart> roots()
    {
        return roots;
    }

    @Nullable
    public Identifier texture()
    {
        return texture;
    }

    private boolean sameTexture(TblProject next)
    {
        if(next.texture() != null)
        {
            return next.texture().equals(bakedTexture);
        }
        return bakedTexture == null && bakedTexWidth == next.texWidth() && bakedTexHeight == next.texHeight();
    }

    private void uploadTexture(TblProject next)
    {
        NativeImage image = null;
        if(next.texture() != null)
        {
            try
            {
                image = NativeImage.read(next.texture().bytes());
            }
            catch(IOException | RuntimeException e)
            {
                LOGGER.warn("Project texture can't be read, showing a blank one: {}", e.toString());
            }
        }
        if(image == null)
        {
            image = blank(Math.clamp(next.texWidth(), 1, 4096), Math.clamp(next.texHeight(), 1, 4096));
        }
        releaseTexture();
        texture = Identifier.fromNamespaceAndPath("tabula_port", "dynamic/project_" + (textureCounter++));
        Identifier id = texture;
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image)); //the texture owns the image now
        bakedTexture = next.texture();
        bakedTexWidth = next.texWidth();
        bakedTexHeight = next.texHeight();
    }

    /** Light grey with a darker 1px border, so faces read as boxes without a texture (1.16 drew untextured boxes white). */
    private static NativeImage blank(int width, int height)
    {
        NativeImage image = new NativeImage(width, height, false);
        for(int x = 0; x < width; x++)
        {
            for(int y = 0; y < height; y++)
            {
                image.setPixel(x, y, 0xFFD8D8D8);
            }
        }
        return image;
    }

    private static ModelPart bake(TblProject project, TblPart part)
    {
        int texW = part.matchProject() ? project.texWidth() : part.texWidth();
        int texH = part.matchProject() ? project.texHeight() : part.texHeight();
        List<ModelPart.Cube> cubes = new ArrayList<>(part.boxes().size());
        for(TblBox box : part.boxes())
        {
            cubes.add(new ModelPart.Cube(part.texOffX() + box.texOffX(), part.texOffY() + box.texOffY(),
                    box.posX(), box.posY(), box.posZ(), box.dimX(), box.dimY(), box.dimZ(),
                    box.expandX(), box.expandY(), box.expandZ(), part.mirror(), Math.max(1, texW), Math.max(1, texH), ALL_FACES));
        }
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for(int i = 0; i < part.children().size(); i++)
        {
            children.put("c" + i, bake(project, part.children().get(i))); //Tabula names aren't unique
        }
        ModelPart modelPart = new ModelPart(cubes, children);
        modelPart.setPos(part.rotPX(), part.rotPY(), part.rotPZ());
        modelPart.setRotation((float)Math.toRadians(part.rotAX()), (float)Math.toRadians(part.rotAY()), (float)Math.toRadians(part.rotAZ()));
        modelPart.visible = part.showModel();
        return modelPart;
    }

    private void releaseTexture()
    {
        if(texture != null)
        {
            Minecraft.getInstance().getTextureManager().release(texture);
            texture = null;
        }
    }

    @Override
    public void close()
    {
        releaseTexture();
        project = null;
        roots = List.of();
        bakedTexture = null;
    }
}
