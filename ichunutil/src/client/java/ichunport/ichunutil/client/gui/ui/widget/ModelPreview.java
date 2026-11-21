/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.function.Supplier;

/**
 * A 3D viewport (ADR-010 {@code ModelPreview}): drag to rotate, wheel to zoom, arrow keys rotate when focused, R resets,
 * optional auto-rotate. What is drawn comes from a {@link Renderer} (each frame, inside the widget's box), so callers
 * can show an entity ({@link #entity}), a hat, or a raw model through their own picture-in-picture renderer.
 */
public class ModelPreview extends AbstractWidget
{
    @FunctionalInterface
    public interface Renderer
    {
        /** Draw inside (x0, y0)-(x1, y1); yaw/pitch in degrees, zoom 1 = fit. */
        void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float yaw, float pitch, float zoom);
    }

    public static final float MIN_ZOOM = 0.5F, MAX_ZOOM = 3F;

    private final Renderer renderer;
    private float yaw = -25F, pitch = 10F, zoom = 1F;
    private boolean autoRotate;
    private long lastMs = -1;

    public ModelPreview(int x, int y, int w, int h, Component name, Renderer renderer)
    {
        super(x, y, w, h, name);
        this.renderer = renderer;
    }

    public ModelPreview setAutoRotate(boolean on)
    {
        this.autoRotate = on;
        return this;
    }

    public boolean autoRotate()
    {
        return autoRotate;
    }

    public float yaw()
    {
        return yaw;
    }

    public float pitch()
    {
        return pitch;
    }

    public float zoom()
    {
        return zoom;
    }

    public void reset()
    {
        yaw = -25F;
        pitch = 10F;
        zoom = 1F;
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy)
    {
        yaw = Mth.wrapDegrees(yaw + (float)dx * 2F);
        pitch = Mth.clamp(pitch + (float)dy * 2F, -80F, 80F);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY)
    {
        zoom = Mth.clamp(zoom * (float)Math.pow(1.1, scrollY), MIN_ZOOM, MAX_ZOOM);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e)
    {
        float step = e.hasShiftDown() ? 45F : 10F;
        if(e.isLeft() || e.isRight())
        {
            yaw = Mth.wrapDegrees(yaw + (e.isLeft() ? -step : step));
            return true;
        }
        if(e.isUp() || e.isDown())
        {
            pitch = Mth.clamp(pitch + (e.isUp() ? -step : step), -80F, 80F);
            return true;
        }
        if(e.key() == InputConstants.KEY_R)
        {
            reset();
            return true;
        }
        return false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        long now = System.currentTimeMillis();
        if(autoRotate && lastMs >= 0 && !isMouseOver(mouseX, mouseY))
        {
            yaw = Mth.wrapDegrees(yaw + (now - lastMs) * 0.03F);
        }
        lastMs = now;
        UiTokens t = UiTheme.tokens();
        UiDraw.sunken(g, getX(), getY(), getWidth(), getHeight(), t.slot()); // Cobble M3: viewports are sunken wells
        renderer.draw(g, getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, yaw, pitch, zoom);
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        output.add(NarratedElementType.TITLE, getMessage());
        output.add(NarratedElementType.USAGE, Component.translatable("ichunutil_port.ui.preview.usage"));
    }

    /** Draws a living entity (the vanilla {@code InventoryScreen} pattern), turned by the preview's yaw and pitch. */
    public static Renderer entity(Supplier<@Nullable LivingEntity> entity)
    {
        return (g, x0, y0, x1, y1, yaw, pitch, zoom) -> {
            LivingEntity e = entity.get();
            if(e == null)
            {
                Component none = Component.translatable("ichunutil_port.ui.preview.none");
                String text = UiDraw.truncate(UiDraw.font(), none.getString(), x1 - x0 - 2 * UiTokens.XS);
                g.centeredText(UiDraw.font(), text, (x0 + x1) / 2, (y0 + y1 - 8) / 2, Cobble.FMT_WHITE); // white + shadow on the sunken well
                return;
            }
            EntityRenderer<? super LivingEntity, ?> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
            EntityRenderState state = r.createRenderState(e, 1F);
            state.shadowPieces.clear();
            state.outlineColor = 0;
            Quaternionf rotation = new Quaternionf().rotateZ((float)Math.PI);
            Quaternionf xRotation = new Quaternionf().rotateX(pitch * ((float)Math.PI / 180F));
            rotation.mul(xRotation);
            if(state instanceof LivingEntityRenderState living)
            {
                living.bodyRot = 180F + yaw;
                living.yRot = 0F;
                living.xRot = 0F;
                living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
                living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
                living.scale = 1F;
            }
            float size = Math.min(x1 - x0, y1 - y0) / Math.max(1F, state.boundingBoxHeight) * 0.42F * zoom;
            Vector3f translation = new Vector3f(0F, state.boundingBoxHeight / 2F + 0.0625F, 0F);
            g.entity(state, size, translation, rotation, xRotation, x0, y0, x1, y1);
        };
    }
}
