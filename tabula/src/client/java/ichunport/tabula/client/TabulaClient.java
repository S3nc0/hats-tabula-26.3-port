/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Client setup: the viewport's picture-in-picture renderer, and the "T" button on the title screen that opens the
 * editor (1.16 EventHandlerClient added the same button next to the menu buttons).
 */
package ichunport.tabula.client;

import ichunport.ichunutil.common.config.ConfigHandler;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.client.ui.TabulaEditorScreen;
import ichunport.tabula.client.viewport.ViewportRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.List;

public class TabulaClient implements ClientModInitializer
{
    public static final String ID_TITLE_BUTTON = "tabula_title_button";
    public static TabulaConfigClient configClient;

    @Override
    public void onInitializeClient()
    {
        configClient = ConfigHandler.registerConfig(new TabulaConfigClient());
        PictureInPictureRendererRegistry.register(context -> new ViewportRenderer());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if(screen instanceof TitleScreen)
            {
                addTitleButton(screen);
            }
        });
    }

    public static void openEditor(Screen lastScreen)
    {
        Screen editor = configClient != null && configClient.legacyEditor
                ? new WorkspaceTabula(lastScreen, EditorSession.blank())
                : new TabulaEditorScreen(lastScreen, EditorSession.blank());
        Minecraft.getInstance().gui.setScreen(editor);
    }

    private static void addTitleButton(Screen screen)
    {
        List<AbstractWidget> widgets = Screens.getWidgets(screen);
        int x = screen.width / 2 + 104;
        int y = screen.height / 4 + 48 + 72 + 12;
        for(AbstractWidget widget : widgets)
        {
            if(widget.getMessage().getContents() instanceof TranslatableContents contents && contents.getKey().equals("menu.quit"))
            {
                x = widget.getX() + widget.getWidth() + 4;
                y = widget.getY();
            }
        }
        Button button = Button.builder(Component.literal("T"), b -> openEditor(screen)).bounds(x, y, 20, 20).build();
        button.setTooltip(Tooltip.create(Component.translatable("tabula.gui.title")));
        widgets.add(button);
    }
}
