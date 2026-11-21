/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port (client half of me.ichun.mods.hats.common.Hats + EventHandlerClient).
 */
package ichunport.hats.client;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.hats.client.config.ConfigClient;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.client.gui.screen.HatsScreen;
import ichunport.hats.client.layer.LayerHat;
import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.client.render.HatRenderExtractor;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.ichunutil.client.key.KeyBind;
import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

public class HatsClient implements ClientModInitializer
{
    public static ConfigClient configClient;
    public static KeyBind keyBindHats;

    /** Opens the hat GUI from gameplay only (no other screen open), like 1.16. */
    public static void openHatsMenu()
    {
        Minecraft mc = Minecraft.getInstance();
        if(mc.player != null && mc.gui.screen() == null)
        {
            mc.gui.setScreen(configClient.legacyHatsMenu ? new WorkspaceHats(null) : new HatsScreen(null));
        }
    }

    @Override
    public void onInitializeClient()
    {
        configClient = ConfigHandler.registerConfig(new ConfigClient());

        //HAT-15: H opens the hat selection GUI (1.16 "hats.key.hatsMenu"). The key is SDL3-safe: InputConstants, not GLFW.
        keyBindHats = new KeyBind(new KeyMapping("hats.key.hatsMenu", InputConstants.KEY_H, KeyMapping.Category.INVENTORY), listener -> openHatsMenu(), null).register();

        //Every living entity renderer gets the layer; entities without head info or a hat simply skip it.
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> addLayer(renderer, helper));
        LevelExtractionEvents.END_EXTRACTION.register(context -> HatRenderExtractor.resetFrame());

        //A reload swaps the snapshot on the loader thread; GPU textures are freed on the render thread.
        HatResourceHandler.addListener(snapshot -> Minecraft.getInstance().execute(HatModelCache::clear));
        //Leaving the game: DISCONNECT runs while the level is still set, so a later frame would bake the hats again.
        //Clearing once no level is left catches every way out (disconnect, quit to title, failed join).
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if(client.level == null && (HatModelCache.size() > 0 || HatModelCache.liveTextures() > 0))
            {
                HatModelCache.clear();
            }
        });
    }

    /**
     * The callback hands out {@code LivingEntityRenderer<?, ?, ?>}, whose model type is {@code EntityModel<? super S>},
     * while the helper wants {@code RenderLayer<S, ? extends EntityModel<S>>}; no wildcard capture satisfies both.
     * LayerHat only calls model methods that take no state, so the raw construction is safe.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addLayer(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper)
    {
        helper.register(new LayerHat(renderer));
    }
}
