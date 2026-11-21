/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * File browser OverlayScreen over tabula/projects (*.tbl) and tabula/textures (*.png).
 */
package ichunport.tabula.client.ui;

import ichunport.ichunutil.client.gui.bns.BnsText;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.OverlayScreen;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.Toggle;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class TabulaFileBrowserScreen extends OverlayScreen
{
    @FunctionalInterface
    public interface SelectionCallback
    {
        void onFileSelected(Path file, boolean optionFlag);
    }

    private final Path directory;
    private final String extension;
    private final Component subtitle;
    private final Component confirmLabel;
    private final @Nullable Component optionLabel;
    private boolean optionFlag;
    private final SelectionCallback callback;

    private List<Path> files = List.of();
    private @Nullable Path selectedFile;
    private VirtualGrid<Path> list;
    private TextButton confirmButton;
    private int subtitleX, subtitleY, subtitleW;

    public TabulaFileBrowserScreen(
            Screen parent,
            Component title,
            Path directory,
            String extension,
            Component subtitle,
            Component confirmLabel,
            @Nullable Component optionLabel,
            boolean optionDefault,
            SelectionCallback callback)
    {
        super(parent, title, true);
        this.directory = directory;
        this.extension = extension.toLowerCase(Locale.ROOT);
        this.subtitle = subtitle;
        this.confirmLabel = confirmLabel;
        this.optionLabel = optionLabel;
        this.optionFlag = optionDefault;
        this.callback = callback;
    }

    @Override
    protected void init()
    {
        files = listMatchingFiles();
        int boxW = Math.min(320, width - 2 * UiTokens.SM);
        int boxH = Math.min(220, height - 2 * UiTokens.SM);
        int boxX = (width - boxW) / 2;
        int boxY = (height - boxH) / 2;

        Panel panel = new Panel(boxX, boxY, boxW, boxH, getTitle());
        addRenderableOnly(panel);
        ScreenRectangle c = panel.content();

        subtitleX = c.left();
        subtitleY = c.top();
        subtitleW = c.width();

        int listTop = c.top() + UiTokens.LINE_HEIGHT + UiTokens.XS;
        int bottomReserve = UiTokens.CONTROL_HEIGHT + UiTokens.XS;
        int listH = Math.max(32, c.bottom() - bottomReserve - listTop);

        list = VirtualGrid.list(
                c.left(), listTop, c.width(), listH,
                getTitle(), 16,
                this::drawFileRow,
                file -> Component.literal(file.getFileName().toString())
        )
                .emptyText(Component.translatable("tabula.gui.browser.empty", "*" + extension))
                .onSelect((i, file) -> {
                    selectedFile = file;
                    if(confirmButton != null)
                    {
                        confirmButton.active = file != null;
                    }
                })
                .onActivate((i, file) -> confirm(file));
        list.setItems(files);
        if(selectedFile != null && files.contains(selectedFile))
        {
            list.select(files.indexOf(selectedFile));
        }
        else if(!files.isEmpty())
        {
            list.select(0);
            selectedFile = files.getFirst();
        }
        else
        {
            selectedFile = null;
        }
        addRenderableWidget(list);

        int btnY = c.bottom() - UiTokens.CONTROL_HEIGHT;
        TextButton cancel = new TextButton(CommonComponents.GUI_CANCEL, TextButton.Variant.SECONDARY, b -> onClose());
        confirmButton = new TextButton(confirmLabel, TextButton.Variant.PRIMARY, b -> confirmSelected());
        confirmButton.active = selectedFile != null;

        int cancelX = c.right() - cancel.getWidth();
        int confirmX = cancelX - UiTokens.XS - confirmButton.getWidth();
        cancel.setPosition(cancelX, btnY);
        confirmButton.setPosition(confirmX, btnY);

        if(optionLabel != null)
        {
            int toggleW = confirmX - c.left() - UiTokens.SM;
            if(toggleW >= 24)
            {
                Toggle toggle = new Toggle(c.left(), btnY, toggleW, optionLabel, optionFlag, (t, val) -> optionFlag = val);
                addRenderableWidget(toggle);
            }
        }

        addRenderableWidget(confirmButton);
        addRenderableWidget(cancel);
        setInitialFocus(list);
    }

    public @Nullable VirtualGrid<Path> fileList()
    {
        return list;
    }

    public @Nullable TextButton confirmButton()
    {
        return confirmButton;
    }

    private void confirmSelected()
    {
        Path file = list != null ? list.selectedItem() : selectedFile;
        if(file != null)
        {
            confirm(file);
        }
    }

    private void confirm(Path file)
    {
        minecraft.gui.setScreen(parent);
        callback.onFileSelected(file, optionFlag);
    }

    private void drawFileRow(GuiGraphicsExtractor g, Path file, int index, int x, int y, int w, int h,
            boolean hovered, boolean selected, int mouseX, int mouseY)
    {
        UiTokens t = UiTheme.tokens();
        int rowText = UiDraw.listRow(g, x, y, w, h, hovered, selected);
        String name = file.getFileName().toString();
        long bytes = 0L;
        try
        {
            bytes = Files.size(file);
        }
        catch(IOException ignored)
        {
        }
        String sizeStr = BnsText.readableFileSize(bytes);
        int sizeW = UiDraw.font().width(sizeStr);
        int nameW = Math.max(12, w - 2 * UiTokens.XS - sizeW - UiTokens.SM);
        UiDraw.label(g, Component.literal(name), x + UiTokens.XS, y + (h - 8) / 2, nameW, rowText, mouseX, mouseY);
        g.text(UiDraw.font(), sizeStr, x + w - UiTokens.XS - sizeW, y + (h - 8) / 2, selected ? rowText : t.textSecondary(), false);
    }

    private List<Path> listMatchingFiles()
    {
        try
        {
            Files.createDirectories(directory);
            try(Stream<Path> stream = Files.list(directory))
            {
                return stream
                        .filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension))
                        .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .toList();
            }
        }
        catch(IOException e)
        {
            return List.of();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(g, mouseX, mouseY, a);
        UiDraw.label(g, subtitle, subtitleX, subtitleY, subtitleW, UiTheme.tokens().textSecondary(), mouseX, mouseY);
    }
}
