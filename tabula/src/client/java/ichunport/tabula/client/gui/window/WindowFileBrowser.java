/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * In-game file browser modal over tabula/projects (*.tbl) and tabula/textures (*.png).
 */
package ichunport.tabula.client.gui.window;

import ichunport.ichunutil.client.gui.bns.BnsText;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggle;
import ichunport.tabula.client.gui.WorkspaceTabula;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

@SuppressWarnings("unchecked")
public class WindowFileBrowser extends Window<WorkspaceTabula, WindowFileBrowser.ViewFileBrowser>
{
    public static final String ID_WINDOW = "tabula_window_file_browser";
    public static final String ID_LIST = "tabula_browser_list";
    public static final String ID_UPDATE_DIMS = "tabula_browser_update_dims";
    public static final String ID_OK = "tabula_browser_ok";
    public static final String ID_CANCEL = "tabula_browser_cancel";

    @FunctionalInterface
    public interface FileSelectionCallback
    {
        void onFileSelected(Path file, boolean optionFlag);
    }

    @SuppressWarnings("this-escape")
    public WindowFileBrowser(@NotNull WorkspaceTabula parent, String titleKey, Path directory, String extension,
            String subtitle, String confirmKey, @Nullable String optionToggleKey, boolean optionDefault,
            FileSelectionCallback callback)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewFileBrowser(this, titleKey, directory, extension, subtitle, confirmKey, optionToggleKey, optionDefault, callback));
        size(284, 178);
        disableDockingEntirely();
        isNotUnique();
    }

    public static String itemId(String filename)
    {
        return "tabula_browser_item_" + filename;
    }

    public static void open(@NotNull WorkspaceTabula workspace, String titleKey, Path directory, String extension,
            String subtitle, String confirmKey, @Nullable String optionToggleKey, boolean optionDefault,
            FileSelectionCallback callback)
    {
        WindowFileBrowser window = new WindowFileBrowser(workspace, titleKey, directory, extension, subtitle, confirmKey, optionToggleKey, optionDefault, callback);
        workspace.openWindowInCenter(window, 284, 178, true);
    }

    public static class ViewFileBrowser extends View<WindowFileBrowser>
    {
        private final ElementList<ViewFileBrowser, Path> list;
        private final @Nullable ElementToggle optionToggle;
        private final FileSelectionCallback callback;
        private final Path directory;
        private final String extension;
        private boolean initialized;

        @SuppressWarnings("this-escape")
        public ViewFileBrowser(@NotNull WindowFileBrowser parent, String titleKey, Path directory, String extension,
                String subtitle, String confirmKey, @Nullable String optionToggleKey, boolean optionDefault,
                FileSelectionCallback callback)
        {
            super(parent, titleKey);
            this.directory = directory;
            this.extension = extension.toLowerCase(Locale.ROOT);
            this.callback = callback;

            ElementTextWrapper pathLabel = new ElementTextWrapper(this)
            {
                @Override
                public int getMinWidth()
                {
                    return 4;
                }
            };
            pathLabel.setNoWrap().setText(subtitle);
            pathLabel.setSize(250, 12);
            pathLabel.setConstraint(new Constraint(pathLabel)
                    .left(this, Constraint.Property.Type.LEFT, 6)
                    .right(this, Constraint.Property.Type.RIGHT, 6)
                    .top(this, Constraint.Property.Type.TOP, 4));
            elements.add(pathLabel);

            int bottomReserved = 28;
            ElementScrollBar sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            sv.setWidth(14);
            sv.setConstraint(new Constraint(sv)
                    .top(pathLabel, Constraint.Property.Type.BOTTOM, 4)
                    .bottom(this, Constraint.Property.Type.BOTTOM, bottomReserved)
                    .right(this, Constraint.Property.Type.RIGHT, 6));
            elements.add(sv);

            list = new ElementList<>(this);
            list.setId(ID_LIST);
            list.setScrollVertical(sv);
            list.setConstraint(new Constraint(list)
                    .top(pathLabel, Constraint.Property.Type.BOTTOM, 4)
                    .bottom(this, Constraint.Property.Type.BOTTOM, bottomReserved)
                    .left(this, Constraint.Property.Type.LEFT, 6)
                    .right(sv, Constraint.Property.Type.LEFT, 2));
            elements.add(list);

            if(optionToggleKey != null)
            {
                optionToggle = new ElementToggle(this, optionToggleKey, (btn, mx, my) -> {});
                optionToggle.setToggled(optionDefault);
                optionToggle.setId(ID_UPDATE_DIMS);
                optionToggle.setSize(124, 18);
                optionToggle.setConstraint(new Constraint(optionToggle)
                        .bottom(this, Constraint.Property.Type.BOTTOM, 5)
                        .left(this, Constraint.Property.Type.LEFT, 6));
                elements.add(optionToggle);
            }
            else
            {
                optionToggle = null;
            }

            ElementButton cancel = new ElementButton(this, I18n.get("gui.cancel"), (b, mx, my) -> parent.parent.closeModalWindow(parent));
            cancel.setId(ID_CANCEL);
            cancel.setSize(60, 18);
            cancel.setConstraint(new Constraint(cancel)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 5)
                    .right(this, Constraint.Property.Type.RIGHT, 6));
            elements.add(cancel);

            ElementButton ok = new ElementButton(this, I18n.get(confirmKey), (b, mx, my) -> confirmSelected());
            ok.setId(ID_OK);
            ok.setSize(60, 18);
            ok.setConstraint(new Constraint(ok)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 5)
                    .right(cancel, Constraint.Property.Type.LEFT, 6));
            elements.add(ok);
        }

        @Override
        public void init()
        {
            super.init();
            if(!initialized)
            {
                initialized = true;
                populate();
            }
        }

        private void populate()
        {
            list.items.clear();
            List<Path> files = listMatchingFiles();
            if(files.isEmpty())
            {
                ElementList.Item<Path> empty = list.addItem((Path)null);
                empty.setHeight(16);
                empty.addTextWrapper(I18n.get("tabula.gui.browser.empty", "*" + extension));
            }
            else
            {
                for(Path file : files)
                {
                    String name = file.getFileName().toString();
                    ElementList.Item<Path> item = list.addItem(file);
                    item.setId(itemId(name));
                    item.setHeight(15);
                    item.staySelectedOnDefocus();
                    item.setDoubleClickHandler(clicked -> confirm(file));

                    ElementTextWrapper nameLabel = new ElementTextWrapper(item)
                    {
                        @Override
                        public int getMinWidth()
                        {
                            return 8;
                        }
                    };
                    nameLabel.setNoWrap().setText(name);
                    nameLabel.setSize(160, 13);
                    nameLabel.setConstraint(new Constraint(nameLabel)
                            .left(item, Constraint.Property.Type.LEFT, 3)
                            .right(item, Constraint.Property.Type.RIGHT, 52)
                            .top(item, Constraint.Property.Type.TOP, 1));
                    item.addElement(nameLabel);

                    long bytes = 0L;
                    try
                    {
                        bytes = Files.size(file);
                    }
                    catch(IOException ignored)
                    {
                    }
                    ElementTextWrapper sizeLabel = new ElementTextWrapper(item)
                    {
                        @Override
                        public int getMinWidth()
                        {
                            return 8;
                        }
                    };
                    sizeLabel.setNoWrap().setText(BnsText.readableFileSize(bytes));
                    sizeLabel.setSize(46, 13);
                    sizeLabel.setConstraint(new Constraint(sizeLabel)
                            .right(item, Constraint.Property.Type.RIGHT, 3)
                            .top(item, Constraint.Property.Type.TOP, 1));
                    item.addElement(sizeLabel);
                }
            }
            list.init();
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

        private void confirmSelected()
        {
            List<ElementList.Item<Path>> selected = list.getSelectedItems();
            if(selected.isEmpty())
            {
                return;
            }
            Path chosen = selected.getFirst().getObject();
            if(chosen != null)
            {
                confirm(chosen);
            }
        }

        private void confirm(Path file)
        {
            boolean flag = optionToggle != null && optionToggle.toggleState;
            parent.parent.closeModalWindow(parent);
            callback.onFileSelected(file, flag);
        }
    }
}
