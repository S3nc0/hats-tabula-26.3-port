/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Modal dialog for New Project and Edit Project (name, author, texture size, scale).
 */
package ichunport.tabula.client.gui.window;

import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementSharedSpace;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.client.gui.element.EditorNumberInput;
import ichunport.tabula.client.gui.element.EditorTextField;
import ichunport.tabula.client.gui.element.PanelFormat;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;

@SuppressWarnings("unchecked")
public class WindowProjectProps extends Window<WorkspaceTabula, WindowProjectProps.ViewProjectProps>
{
    public static final String ID_WINDOW = "tabula_window_project_props";
    public static final String ID_NAME = "tabula_proj_name";
    public static final String ID_AUTHOR = "tabula_proj_author";
    public static final String ID_TEX_W = "tabula_proj_tex_w";
    public static final String ID_TEX_H = "tabula_proj_tex_h";
    public static final String ID_SCALE_X = "tabula_proj_sx";
    public static final String ID_SCALE_Y = "tabula_proj_sy";
    public static final String ID_SCALE_Z = "tabula_proj_sz";
    public static final String ID_OK = "tabula_proj_ok";
    public static final String ID_CANCEL = "tabula_proj_cancel";

    @SuppressWarnings("this-escape")
    public WindowProjectProps(@NotNull WorkspaceTabula parent, boolean editExisting)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewProjectProps(this, editExisting));
        size(260, 146);
        disableDockingEntirely();
        isNotUnique();
    }

    public static void open(@NotNull WorkspaceTabula workspace, boolean editExisting)
    {
        WindowProjectProps window = new WindowProjectProps(workspace, editExisting);
        workspace.openWindowInCenter(window, 260, 146, true);
    }

    public static class ViewProjectProps extends View<WindowProjectProps>
    {
        private final boolean editExisting;
        private final EditorTextField nameField;
        private final EditorTextField authorField;
        private final EditorNumberInput texW;
        private final EditorNumberInput texH;
        private final EditorNumberInput scaleX;
        private final EditorNumberInput scaleY;
        private final EditorNumberInput scaleZ;

        @SuppressWarnings("this-escape")
        public ViewProjectProps(@NotNull WindowProjectProps parent, boolean editExisting)
        {
            super(parent, editExisting ? "tabula.gui.window.editProject" : "tabula.gui.window.newProject");
            this.editExisting = editExisting;

            int labelW = 64;
            int rowH = 14;
            int y = 6;
            int step = 18;

            addLabel("tabula.gui.project.name", y, labelW);
            nameField = textField(ID_NAME, y, labelW, rowH);
            y += step;

            addLabel("tabula.gui.project.author", y, labelW);
            authorField = textField(ID_AUTHOR, y, labelW, rowH);
            y += step;

            addLabel("tabula.gui.project.texSize", y, labelW);
            ElementSharedSpace texRow = sharedRow(y, labelW, rowH);
            texW = numField(texRow, ID_TEX_W, false, 1D, null, 70);
            texH = numField(texRow, ID_TEX_H, false, 1D, null, 70);
            y += step;

            addLabel("tabula.gui.project.scale", y, labelW);
            ElementSharedSpace scaleRow = sharedRow(y, labelW, rowH);
            scaleX = numField(scaleRow, ID_SCALE_X, true, 0.01D, 100D, 46);
            scaleY = numField(scaleRow, ID_SCALE_Y, true, 0.01D, 100D, 46);
            scaleZ = numField(scaleRow, ID_SCALE_Z, true, 0.01D, 100D, 46);

            ElementButton cancel = new ElementButton(this, I18n.get("gui.cancel"), (b, mx, my) -> parent.parent.closeModalWindow(parent));
            cancel.setId(ID_CANCEL);
            cancel.setSize(60, 18);
            cancel.setConstraint(new Constraint(cancel)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 6)
                    .right(this, Constraint.Property.Type.RIGHT, 8));
            elements.add(cancel);

            ElementButton ok = new ElementButton(this, I18n.get("gui.ok"), (b, mx, my) -> submit());
            ok.setId(ID_OK);
            ok.setSize(60, 18);
            ok.setConstraint(new Constraint(ok)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 6)
                    .right(cancel, Constraint.Property.Type.LEFT, 6));
            elements.add(ok);
        }

        private void addLabel(String key, int y, int width)
        {
            ElementTextWrapper label = new ElementTextWrapper(this)
            {
                @Override
                public int getMinWidth()
                {
                    return 4;
                }
            };
            label.setNoWrap().setText(I18n.get(key));
            label.setSize(width, 14);
            label.setConstraint(new Constraint(label)
                    .left(this, Constraint.Property.Type.LEFT, 8)
                    .top(this, Constraint.Property.Type.TOP, y + 1));
            elements.add(label);
        }

        private EditorTextField textField(String id, int y, int labelW, int rowH)
        {
            EditorTextField field = new EditorTextField(this);
            field.setId(id);
            field.setMaxStringLength(128);
            field.setSize(160, rowH);
            field.setConstraint(new Constraint(field)
                    .left(this, Constraint.Property.Type.LEFT, labelW + 10)
                    .right(this, Constraint.Property.Type.RIGHT, 8)
                    .top(this, Constraint.Property.Type.TOP, y));
            field.setEnterResponder(s -> submit());
            elements.add(field);
            return field;
        }

        private ElementSharedSpace sharedRow(int y, int labelW, int rowH)
        {
            ElementSharedSpace row = new ElementSharedSpace(this, ElementScrollBar.Orientation.HORIZONTAL);
            row.setSize(160, rowH);
            row.setConstraint(new Constraint(row)
                    .left(this, Constraint.Property.Type.LEFT, labelW + 10)
                    .right(this, Constraint.Property.Type.RIGHT, 8)
                    .top(this, Constraint.Property.Type.TOP, y));
            elements.add(row);
            return row;
        }

        private EditorNumberInput numField(ElementSharedSpace row, String id, boolean decimal, @Nullable Double min, @Nullable Double max, int width)
        {
            EditorNumberInput input = new EditorNumberInput(row, decimal);
            if(decimal)
            {
                input.setMaxDec(3);
            }
            if(min != null)
            {
                input.setMin(min);
            }
            if(max != null)
            {
                input.setMax(max);
            }
            input.setId(id);
            input.setSize(width, 14);
            Constraint c = new Constraint(input).top(row, Constraint.Property.Type.TOP, 0);
            if(row.elements.isEmpty())
            {
                c.left(row, Constraint.Property.Type.LEFT, 0);
            }
            else
            {
                c.left(row.elements.getLast(), Constraint.Property.Type.RIGHT, 2);
            }
            input.setConstraint(c);
            input.setEnterResponder(s -> submit());
            row.addElement(input);
            return input;
        }

        @Override
        public void init()
        {
            super.init();
            WorkspaceTabula workspace = parent.parent;
            if(editExisting)
            {
                TblProject p = workspace.session().project();
                nameField.setText(p.name());
                authorField.setText(p.author());
                texW.setText(Integer.toString(p.texWidth()));
                texH.setText(Integer.toString(p.texHeight()));
                scaleX.setText(PanelFormat.formatFloat(p.scaleX()));
                scaleY.setText(PanelFormat.formatFloat(p.scaleY()));
                scaleZ.setText(PanelFormat.formatFloat(p.scaleZ()));
            }
            else
            {
                nameField.setText("New Project");
                authorField.setText(System.getProperty("user.name", ""));
                texW.setText("64");
                texH.setText("32");
                scaleX.setText("1");
                scaleY.setText("1");
                scaleZ.setText("1");
            }
        }

        private void submit()
        {
            WorkspaceTabula workspace = parent.parent;
            String rawName = nameField.getText().trim();
            String projName = rawName.isEmpty() ? "New Project" : rawName;
            String projAuthor = authorField.getText().trim();
            Integer tw = PanelFormat.parseInt(texW.getText());
            Integer th = PanelFormat.parseInt(texH.getText());
            int w = Math.max(1, tw != null ? tw : 64);
            int h = Math.max(1, th != null ? th : 32);
            Float sxObj = PanelFormat.parseFloat(scaleX.getText());
            Float syObj = PanelFormat.parseFloat(scaleY.getText());
            Float szObj = PanelFormat.parseFloat(scaleZ.getText());
            float sx = Math.max(0.01F, sxObj != null ? sxObj : 1F);
            float sy = Math.max(0.01F, syObj != null ? syObj : 1F);
            float sz = Math.max(0.01F, szObj != null ? szObj : 1F);

            workspace.closeModalWindow(parent);

            if(editExisting)
            {
                workspace.session().edit("Edit project", p -> new TblProject(
                        projAuthor, p.projVersion(), p.notes(), sx, sy, sz, w, h,
                        p.textureFile(), p.textureFileMd5(), p.parts(), p.partCountProjectLife(),
                        p.identifier(), projName, p.texture(), p.unknownFields()
                ));
                workspace.session().endMerge();
            }
            else
            {
                TblProject next = new TblProject(
                        projAuthor, TblProject.PROJ_VERSION, List.of(), sx, sy, sz, w, h,
                        null, null, List.of(), 0,
                        ProjectEdits.newIdentifier(new SecureRandom()), projName, null, Map.of()
                );
                workspace.setSession(new EditorSession(next, null));
            }
        }
    }
}
