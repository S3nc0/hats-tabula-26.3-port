/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * Fabric custom entrypoint (tabula_port:hats_exported) invoked when Tabula exports a hat into config/hats/.
 * Reloads HatResourceHandler on its loader thread and clears HatModelCache on the render thread once ready.
 */
package ichunport.hats.client;

import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.common.hats.HatResourceHandler;
import net.minecraft.client.Minecraft;

public final class TabulaExportListener implements Runnable
{
    @Override
    public void run()
    {
        HatResourceHandler.reload().thenRun(() -> Minecraft.getInstance().execute(HatModelCache::clear));
    }
}
