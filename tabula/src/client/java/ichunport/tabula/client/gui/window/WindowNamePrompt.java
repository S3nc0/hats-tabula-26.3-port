/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Modal text prompt for Save As and Export to Hats filenames with safe-name validation.
 */
package ichunport.tabula.client.gui.window;

import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewPopup;
import ichunport.tabula.client.editor.TabulaPaths;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.client.gui.element.EditorTextField;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

@SuppressWarnings("unchecked")
public class WindowNamePrompt extends Window<WorkspaceTabula, WindowNamePrompt.ViewNamePrompt>
{
    public static final String ID_WINDOW = "tabula_window_name_prompt";
    public static final String ID_NAME = "tabula_prompt_name";
    public static final String ID_OK = "tabula_prompt_ok";
    public static final String ID_CANCEL = "tabula_prompt_cancel";

    @SuppressWarnings("this-escape")
    public WindowNamePrompt(@NotNull WorkspaceTabula parent, String titleKey, String promptKey, String initialValue,
            String confirmKey, Consumer<String> onConfirm)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewNamePrompt(this, titleKey, promptKey, initialValue, confirmKey, onConfirm));
        size(250, 96);
        disableDockingEntirely();
        isNotUnique();
    }

    public static void open(@NotNull WorkspaceTabula workspace, String titleKey, String promptKey, String initialValue,
            String confirmKey, Consumer<String> onConfirm)
    {
        WindowNamePrompt window = new WindowNamePrompt(workspace, titleKey, promptKey, initialValue, confirmKey, onConfirm);
        workspace.openWindowInCenter(window, 250, 96, true);
    }

    public static class ViewNamePrompt extends View<WindowNamePrompt>
    {
        private final EditorTextField nameField;
        private final String initialValue;
        private final Consumer<String> onConfirm;

        @SuppressWarnings("this-escape")
        public ViewNamePrompt(@NotNull WindowNamePrompt parent, String titleKey, String promptKey, String initialValue,
                String confirmKey, Consumer<String> onConfirm)
        {
            super(parent, titleKey);
            this.initialValue = initialValue;
            this.onConfirm = onConfirm;

            ElementTextWrapper prompt = new ElementTextWrapper(this)
            {
                @Override
                public int getMinWidth()
                {
                    return 4;
                }
            };
            prompt.setNoWrap().setText(I18n.get(promptKey));
            prompt.setSize(230, 12);
            prompt.setConstraint(new Constraint(prompt)
                    .left(this, Constraint.Property.Type.LEFT, 8)
                    .right(this, Constraint.Property.Type.RIGHT, 8)
                    .top(this, Constraint.Property.Type.TOP, 8));
            elements.add(prompt);

            nameField = new EditorTextField(this);
            nameField.setId(ID_NAME);
            nameField.setMaxStringLength(128);
            nameField.setSize(230, 15);
            nameField.setConstraint(new Constraint(nameField)
                    .left(this, Constraint.Property.Type.LEFT, 8)
                    .right(this, Constraint.Property.Type.RIGHT, 8)
                    .top(prompt, Constraint.Property.Type.BOTTOM, 6));
            nameField.setEnterResponder(s -> submit());
            elements.add(nameField);

            ElementButton cancel = new ElementButton(this, I18n.get("gui.cancel"), (b, mx, my) -> parent.parent.closeModalWindow(parent));
            cancel.setId(ID_CANCEL);
            cancel.setSize(60, 18);
            cancel.setConstraint(new Constraint(cancel)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 6)
                    .right(this, Constraint.Property.Type.RIGHT, 8));
            elements.add(cancel);

            ElementButton ok = new ElementButton(this, I18n.get(confirmKey), (b, mx, my) -> submit());
            ok.setId(ID_OK);
            ok.setSize(60, 18);
            ok.setConstraint(new Constraint(ok)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 6)
                    .right(cancel, Constraint.Property.Type.LEFT, 6));
            elements.add(ok);
        }

        @Override
        public void init()
        {
            super.init();
            nameField.setText(initialValue);
        }

        private void submit()
        {
            String raw = nameField.getText().trim();
            WorkspaceTabula workspace = parent.parent;
            if(!TabulaPaths.isValidFileName(raw))
            {
                ViewPopup.popup(workspace, 260, 120, "tabula.gui.popup.error", null, I18n.get("tabula.gui.error.invalidFilename"));
                return;
            }
            workspace.closeModalWindow(parent);
            onConfirm.accept(raw);
        }
    }
}
