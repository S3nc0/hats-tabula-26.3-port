/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * Modified 2026 for the 26.3 Fabric port: registration goes straight to Fabric (KeyMappingHelper + client tick
 * event) instead of the loader delegate. Forge-only "key conflict contexts" are dropped: Fabric has no equivalent.
 */
package ichunport.ichunutil.client.key;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class KeyBind
{
    public final KeyListener keyListener;
    private boolean registered;

    /**
     * Construct and {@link #register()} during client initialisation (before the options screen is built).
     */
    public KeyBind(@NotNull KeyMapping keyBinding, @Nullable Consumer<KeyListener> pressConsumer, @Nullable Consumer<KeyListener> releaseConsumer)
    {
        this.keyListener = new KeyListener(keyBinding, pressConsumer, releaseConsumer);
    }

    public KeyBind setTickConsumer(Consumer<KeyListener> tickConsumer)
    {
        this.keyListener.setTickConsumer(tickConsumer);
        return this;
    }

    public KeyBind setHoldable()
    {
        this.keyListener.setHoldable();
        return this;
    }

    public KeyBind register()
    {
        if(!registered)
        {
            registered = true;
            KeyMappingHelper.registerKeyMapping(this.keyListener.keyBinding);
            ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        }
        return this;
    }

    public void onClientTick(Minecraft mc)
    {
        this.keyListener.tick(mc);
    }
}
