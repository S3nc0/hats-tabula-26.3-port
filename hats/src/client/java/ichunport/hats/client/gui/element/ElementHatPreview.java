/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). A BNS element that shows the local player (or another
 * entity) wearing a hat; the building block for the hat grid and the big preview in the Hats GUI.
 */
package ichunport.hats.client.gui.element;

import ichunport.hats.client.gui.HatPreview;
import ichunport.hats.common.hats.HatPart;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class ElementHatPreview<P extends Fragment<?>> extends Element<P>
{
    private Supplier<@Nullable HatPart> hat = () -> null;
    private Supplier<@Nullable LivingEntity> entity = () -> Minecraft.getInstance().player;
    public float yaw = -20F;
    public float pitch = 0F;
    public boolean invisible;
    /** Size of the entity relative to the element height; 1 fits a player-sized entity. */
    public float zoom = 1F;

    public ElementHatPreview(@NotNull P parent)
    {
        super(parent);
    }

    /** The hat to show; return null to show whatever the entity wears, or {@link HatPart#EMPTY} for no hat. */
    public ElementHatPreview<P> setHat(Supplier<@Nullable HatPart> hat)
    {
        this.hat = hat;
        return this;
    }

    public ElementHatPreview<P> setEntity(Supplier<@Nullable LivingEntity> entity)
    {
        this.entity = entity;
        return this;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        LivingEntity living = entity.get();
        if(living == null)
        {
            return;
        }
        int x0 = getLeft();
        int y0 = getTop();
        float size = height / Math.max(0.1F, living.getBbHeight() * 1.38F) * zoom;
        HatPreview.extract(graphics, x0, y0, x0 + width, y0 + height, size, living, hat.get(), yaw, pitch, invisible);
    }
}
