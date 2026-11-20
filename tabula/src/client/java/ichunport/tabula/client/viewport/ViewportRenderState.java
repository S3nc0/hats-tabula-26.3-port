/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Everything the viewport renderer needs for one frame, captured while the GUI is extracted.
 */
package ichunport.tabula.client.viewport;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/**
 * @param roots      baked model, never changed after capture
 * @param lines      model-space line segments (pairs of points) with one ARGB colour per segment
 * @param scale      GUI pixels per block (the camera zoom)
 */
public record ViewportRenderState(List<ModelPart> roots, @Nullable Identifier texture, float yaw, float pitch, float panX, float panY,
                                  Vector3f target, float projectScaleX, float projectScaleY, float projectScaleZ,
                                  List<Vector3f> lines, int[] lineColours, boolean grid, boolean ghost,
                                  int x0, int y0, int x1, int y1, float scale,
                                  @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState
{
    public ViewportRenderState(List<ModelPart> roots, @Nullable Identifier texture, ViewportCamera camera, float[] projectScale,
                               List<Vector3f> lines, int[] lineColours, boolean grid, boolean ghost,
                               int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea)
    {
        this(roots, texture, camera.yaw, camera.pitch, camera.panX, camera.panY, new Vector3f(camera.target), projectScale[0], projectScale[1],
                projectScale[2], lines, lineColours, grid, ghost, x0, y0, x1, y1, camera.zoom, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
    }
}
