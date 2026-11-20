/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Docked Box Info inspector panel (TAB-04): name, dimensions (dimX/Y/Z), position (posX/Y/Z), expansion
 * (expandX/Y/Z), and texture offset (texOffX/Y). Live edits merge per field so one typing session is one undo
 * step; Enter and focus loss end the merge cleanly.
 */
package ichunport.tabula.client.gui.window;

import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementSharedSpace;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.client.gui.element.EditorNumberInput;
import ichunport.tabula.client.gui.element.EditorTextField;
import ichunport.tabula.client.gui.element.PanelFormat;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.edit.ProjectEdits;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

@SuppressWarnings("unchecked")
public class WindowBoxInfo extends Window<WorkspaceTabula, WindowBoxInfo.ViewBoxInfo>
{
    public static final String ID_WINDOW = "tabula_window_box_info";
    public static final String ID_BOX_NAME = "tabula_box_name";
    public static final String ID_DIM_X = "tabula_box_dx";
    public static final String ID_DIM_Y = "tabula_box_dy";
    public static final String ID_DIM_Z = "tabula_box_dz";
    public static final String ID_POS_X = "tabula_box_px";
    public static final String ID_POS_Y = "tabula_box_py";
    public static final String ID_POS_Z = "tabula_box_pz";
    public static final String ID_EXP_X = "tabula_box_ex";
    public static final String ID_EXP_Y = "tabula_box_ey";
    public static final String ID_EXP_Z = "tabula_box_ez";
    public static final String ID_TEX_X = "tabula_box_ux";
    public static final String ID_TEX_Y = "tabula_box_uy";

    @SuppressWarnings("this-escape")
    public WindowBoxInfo(@NotNull WorkspaceTabula parent)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewBoxInfo(this));
        size(152, 96);
        disableUndocking();
        disableDrag();
    }

    public static class ViewBoxInfo extends View<WindowBoxInfo>
    {
        private final EditorTextField boxName;
        private final EditorNumberInput dimX;
        private final EditorNumberInput dimY;
        private final EditorNumberInput dimZ;
        private final EditorNumberInput posX;
        private final EditorNumberInput posY;
        private final EditorNumberInput posZ;
        private final EditorNumberInput expandX;
        private final EditorNumberInput expandY;
        private final EditorNumberInput expandZ;
        private final EditorNumberInput texOffX;
        private final EditorNumberInput texOffY;

        private EditorSession session;
        private final Runnable sessionListener = () -> refresh(false);
        private boolean initialized;
        private boolean suppressUpdates;
        @Nullable
        private String activeField;
        @Nullable
        private String boundBoxId;

        @SuppressWarnings("this-escape")
        public ViewBoxInfo(@NotNull WindowBoxInfo parent)
        {
            super(parent, "tabula.gui.window.boxInfo");
            WorkspaceTabula workspace = parent.parent;
            this.session = workspace.session();

            int labelWidth = 27;
            int rowHeight = 13;
            int y = 1;
            int step = 15;

            // Row 1: Name
            addRowLabel("tabula.gui.box.name", y, labelWidth);
            boxName = new EditorTextField(this);
            boxName.setId(ID_BOX_NAME);
            boxName.setMaxStringLength(256);
            boxName.setSize(114, rowHeight);
            boxName.setConstraint(new Constraint(boxName)
                    .left(this, Constraint.Property.Type.LEFT, labelWidth + 1)
                    .right(this, Constraint.Property.Type.RIGHT, 1)
                    .top(this, Constraint.Property.Type.TOP, y));
            boxName.setResponder(s -> editBox("boxName", "name", box -> withName(box, s)));
            boxName.setEnterResponder(s -> commitTextField("boxName", "name", box -> withName(box, s)));
            boxName.setFocusLostHandler(() -> commitTextField("boxName", "name", box -> withName(box, boxName.getText())));
            elements.add(boxName);
            y += step;

            // Row 2: Dim X / Y / Z
            addRowLabel("tabula.gui.box.dim", y, labelWidth);
            ElementSharedSpace dimRow = addSharedRow(y, rowHeight, labelWidth);
            dimX = floatField(dimRow, ID_DIM_X, 0D, "dimX", 38, (box, val) -> withDim(box, Math.max(0F, val), box.dimY(), box.dimZ()));
            dimY = floatField(dimRow, ID_DIM_Y, 0D, "dimY", 38, (box, val) -> withDim(box, box.dimX(), Math.max(0F, val), box.dimZ()));
            dimZ = floatField(dimRow, ID_DIM_Z, 0D, "dimZ", 38, (box, val) -> withDim(box, box.dimX(), box.dimY(), Math.max(0F, val)));
            y += step;

            // Row 3: Pos X / Y / Z
            addRowLabel("tabula.gui.box.pos", y, labelWidth);
            ElementSharedSpace posRow = addSharedRow(y, rowHeight, labelWidth);
            posX = floatField(posRow, ID_POS_X, null, "posX", 38, (box, val) -> withPos(box, val, box.posY(), box.posZ()));
            posY = floatField(posRow, ID_POS_Y, null, "posY", 38, (box, val) -> withPos(box, box.posX(), val, box.posZ()));
            posZ = floatField(posRow, ID_POS_Z, null, "posZ", 38, (box, val) -> withPos(box, box.posX(), box.posY(), val));
            y += step;

            // Row 4: Expand X / Y / Z
            addRowLabel("tabula.gui.box.expand", y, labelWidth);
            ElementSharedSpace expRow = addSharedRow(y, rowHeight, labelWidth);
            expandX = floatField(expRow, ID_EXP_X, null, "expandX", 38, (box, val) -> withExpand(box, val, box.expandY(), box.expandZ()));
            expandY = floatField(expRow, ID_EXP_Y, null, "expandY", 38, (box, val) -> withExpand(box, box.expandX(), val, box.expandZ()));
            expandZ = floatField(expRow, ID_EXP_Z, null, "expandZ", 38, (box, val) -> withExpand(box, box.expandX(), box.expandY(), val));
            y += step;

            // Row 5: UV X / Y
            addRowLabel("tabula.gui.box.uv", y, labelWidth);
            ElementSharedSpace uvRow = addSharedRow(y, rowHeight, labelWidth);
            texOffX = intField(uvRow, ID_TEX_X, "texOffX", 57, (box, val) -> withTexOff(box, val, box.texOffY()));
            texOffY = intField(uvRow, ID_TEX_Y, "texOffY", 57, (box, val) -> withTexOff(box, box.texOffX(), val));

            session.addListener(sessionListener);
            workspace.addSessionListener(this::rebindSession);
        }

        private void addRowLabel(String langKey, int y, int width)
        {
            ElementTextWrapper label = new ElementTextWrapper(this)
            {
                @Override
                public int getMinWidth()
                {
                    return 4;
                }
            };
            label.setNoWrap().setText(I18n.get(langKey));
            label.setSize(width, 13);
            label.setConstraint(new Constraint(label)
                    .left(this, Constraint.Property.Type.LEFT, 1)
                    .top(this, Constraint.Property.Type.TOP, y));
            elements.add(label);
        }

        private ElementSharedSpace addSharedRow(int y, int height, int labelWidth)
        {
            ElementSharedSpace row = new ElementSharedSpace(this, ElementScrollBar.Orientation.HORIZONTAL);
            row.setSize(114, height);
            row.setConstraint(new Constraint(row)
                    .left(this, Constraint.Property.Type.LEFT, labelWidth + 1)
                    .right(this, Constraint.Property.Type.RIGHT, 1)
                    .top(this, Constraint.Property.Type.TOP, y));
            elements.add(row);
            return row;
        }

        private EditorNumberInput intField(ElementSharedSpace row, String id, String propKey, int width, IntUpdater updater)
        {
            EditorNumberInput input = new EditorNumberInput(row, false);
            input.setId(id);
            input.setSize(width, 13);
            Constraint c = new Constraint(input).top(row, Constraint.Property.Type.TOP, 0);
            if(row.elements.isEmpty())
            {
                c.left(row, Constraint.Property.Type.LEFT, 0);
            }
            else
            {
                c.left(row.elements.getLast(), Constraint.Property.Type.RIGHT, 0);
            }
            input.setConstraint(c);
            input.setResponder(s -> {
                Integer parsed = PanelFormat.parseInt(s);
                if(parsed != null)
                {
                    editBox(id, propKey, box -> updater.apply(box, parsed));
                }
            });
            input.setEnterResponder(s -> commitIntField(input, id, propKey, updater));
            input.setFocusLostHandler(() -> commitIntField(input, id, propKey, updater));
            row.addElement(input);
            return input;
        }

        private EditorNumberInput floatField(ElementSharedSpace row, String id, @Nullable Double min, String propKey, int width, FloatUpdater updater)
        {
            EditorNumberInput input = new EditorNumberInput(row, true);
            input.setMaxDec(3);
            if(min != null)
            {
                input.setMin(min);
            }
            input.setId(id);
            input.setSize(width, 13);
            Constraint c = new Constraint(input).top(row, Constraint.Property.Type.TOP, 0);
            if(row.elements.isEmpty())
            {
                c.left(row, Constraint.Property.Type.LEFT, 0);
            }
            else
            {
                c.left(row.elements.getLast(), Constraint.Property.Type.RIGHT, 0);
            }
            input.setConstraint(c);
            input.setResponder(s -> {
                Float parsed = PanelFormat.parseFloat(s);
                if(parsed != null)
                {
                    float val = min != null && parsed < min ? min.floatValue() : parsed;
                    editBox(id, propKey, box -> updater.apply(box, val));
                }
            });
            input.setEnterResponder(s -> commitFloatField(input, id, propKey, min, updater));
            input.setFocusLostHandler(() -> commitFloatField(input, id, propKey, min, updater));
            row.addElement(input);
            return input;
        }

        @Override
        public void init()
        {
            super.init();
            initialized = true;
            refresh(true);
        }

        private void rebindSession(EditorSession next)
        {
            session.removeListener(sessionListener);
            session = next;
            session.addListener(sessionListener);
            refresh(true);
        }

        @Override
        public void onClose()
        {
            if(!parent.parent.isDocked(parent))
            {
                session.removeListener(sessionListener);
            }
            super.onClose();
        }

        private void commitTextField(String fieldKey, String propKey, UnaryOperator<TblBox> op)
        {
            if(suppressUpdates)
            {
                return;
            }
            editBox(fieldKey, propKey, op);
            session.endMerge();
            refresh(false);
        }

        private void commitIntField(EditorNumberInput field, String fieldKey, String propKey, IntUpdater updater)
        {
            if(suppressUpdates)
            {
                return;
            }
            Integer parsed = PanelFormat.parseInt(field.getText());
            if(parsed != null)
            {
                editBox(fieldKey, propKey, box -> updater.apply(box, parsed));
            }
            else if(field.getText().isEmpty())
            {
                editBox(fieldKey, propKey, box -> updater.apply(box, 0));
            }
            session.endMerge();
            refresh(false);
        }

        private void commitFloatField(EditorNumberInput field, String fieldKey, String propKey, @Nullable Double min, FloatUpdater updater)
        {
            if(suppressUpdates)
            {
                return;
            }
            Float parsed = PanelFormat.parseFloat(field.getText());
            if(parsed != null)
            {
                float val = min != null && parsed < min ? min.floatValue() : parsed;
                editBox(fieldKey, propKey, box -> updater.apply(box, val));
            }
            else if(field.getText().isEmpty())
            {
                float val = min != null && min > 0 ? min.floatValue() : 0F;
                editBox(fieldKey, propKey, box -> updater.apply(box, val));
            }
            session.endMerge();
            refresh(false);
        }

        private void editBox(String fieldKey, String propKey, UnaryOperator<TblBox> update)
        {
            if(suppressUpdates || boundBoxId == null)
            {
                return;
            }
            TblBox current = ProjectEdits.findBox(session.project(), boundBoxId).orElse(null);
            if(current == null)
            {
                return;
            }
            TblBox next = update.apply(current);
            if(next.equals(current))
            {
                return;
            }
            String id = current.identifier();
            activeField = fieldKey;
            try
            {
                session.edit("Edit box", p -> ProjectEdits.updateBox(p, id, update), "field:" + id + ":" + propKey);
            }
            finally
            {
                activeField = null;
            }
        }

        private void refresh(boolean force)
        {
            if(!initialized)
            {
                return;
            }
            TblBox box = session.selectedBox().orElse(null);
            boundBoxId = box != null ? box.identifier() : null;

            suppressUpdates = true;
            try
            {
                boolean hasBox = box != null;
                boxName.setEditable(hasBox);
                dimX.setEditable(hasBox);
                dimY.setEditable(hasBox);
                dimZ.setEditable(hasBox);
                posX.setEditable(hasBox);
                posY.setEditable(hasBox);
                posZ.setEditable(hasBox);
                expandX.setEditable(hasBox);
                expandY.setEditable(hasBox);
                expandZ.setEditable(hasBox);
                texOffX.setEditable(hasBox);
                texOffY.setEditable(hasBox);

                if(box == null)
                {
                    setIfChanged(boxName, "", "boxName", force);
                    setIfChanged(dimX, "", ID_DIM_X, force);
                    setIfChanged(dimY, "", ID_DIM_Y, force);
                    setIfChanged(dimZ, "", ID_DIM_Z, force);
                    setIfChanged(posX, "", ID_POS_X, force);
                    setIfChanged(posY, "", ID_POS_Y, force);
                    setIfChanged(posZ, "", ID_POS_Z, force);
                    setIfChanged(expandX, "", ID_EXP_X, force);
                    setIfChanged(expandY, "", ID_EXP_Y, force);
                    setIfChanged(expandZ, "", ID_EXP_Z, force);
                    setIfChanged(texOffX, "", ID_TEX_X, force);
                    setIfChanged(texOffY, "", ID_TEX_Y, force);
                    return;
                }

                setIfChanged(boxName, box.name(), "boxName", force);
                setIfChanged(dimX, PanelFormat.formatFloat(box.dimX()), ID_DIM_X, force);
                setIfChanged(dimY, PanelFormat.formatFloat(box.dimY()), ID_DIM_Y, force);
                setIfChanged(dimZ, PanelFormat.formatFloat(box.dimZ()), ID_DIM_Z, force);
                setIfChanged(posX, PanelFormat.formatFloat(box.posX()), ID_POS_X, force);
                setIfChanged(posY, PanelFormat.formatFloat(box.posY()), ID_POS_Y, force);
                setIfChanged(posZ, PanelFormat.formatFloat(box.posZ()), ID_POS_Z, force);
                setIfChanged(expandX, PanelFormat.formatFloat(box.expandX()), ID_EXP_X, force);
                setIfChanged(expandY, PanelFormat.formatFloat(box.expandY()), ID_EXP_Y, force);
                setIfChanged(expandZ, PanelFormat.formatFloat(box.expandZ()), ID_EXP_Z, force);
                setIfChanged(texOffX, Integer.toString(box.texOffX()), ID_TEX_X, force);
                setIfChanged(texOffY, Integer.toString(box.texOffY()), ID_TEX_Y, force);
            }
            finally
            {
                suppressUpdates = false;
            }
        }

        private void setIfChanged(ElementTextField field, String value, String fieldKey, boolean force)
        {
            if(!force && fieldKey.equals(activeField))
            {
                return;
            }
            if(!field.getText().equals(value))
            {
                field.setText(value);
            }
        }

        private static TblBox withName(TblBox b, String name)
        {
            return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                    b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                    b.identifier(), name, b.unknownFields());
        }

        private static TblBox withDim(TblBox b, float x, float y, float z)
        {
            return new TblBox(b.posX(), b.posY(), b.posZ(), x, y, z,
                    b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                    b.identifier(), b.name(), b.unknownFields());
        }

        private static TblBox withPos(TblBox b, float x, float y, float z)
        {
            return new TblBox(x, y, z, b.dimX(), b.dimY(), b.dimZ(),
                    b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                    b.identifier(), b.name(), b.unknownFields());
        }

        private static TblBox withExpand(TblBox b, float x, float y, float z)
        {
            return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                    x, y, z, b.texOffX(), b.texOffY(),
                    b.identifier(), b.name(), b.unknownFields());
        }

        private static TblBox withTexOff(TblBox b, int x, int y)
        {
            return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                    b.expandX(), b.expandY(), b.expandZ(), x, y,
                    b.identifier(), b.name(), b.unknownFields());
        }

        @FunctionalInterface
        private interface IntUpdater
        {
            TblBox apply(TblBox box, int value);
        }

        @FunctionalInterface
        private interface FloatUpdater
        {
            TblBox apply(TblBox box, float value);
        }
    }
}
