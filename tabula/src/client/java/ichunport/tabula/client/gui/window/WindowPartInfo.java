/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Docked Part Info inspector panel (TAB-04): name, texture dimensions + matchProject, texture offset + mirror,
 * rotation point (rotPX/Y/Z), and rotation angles (rotAX/Y/Z) with compact sliders. Live edits merge per field
 * so one typing/drag session is one undo step; Enter and focus loss end the merge cleanly.
 */
package ichunport.tabula.client.gui.window;

import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementSharedSpace;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggle;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.client.gui.element.EditorNumberInput;
import ichunport.tabula.client.gui.element.EditorTextField;
import ichunport.tabula.client.gui.element.PanelFormat;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

@SuppressWarnings("unchecked")
public class WindowPartInfo extends Window<WorkspaceTabula, WindowPartInfo.ViewPartInfo>
{
    public static final String ID_WINDOW = "tabula_window_part_info";
    public static final String ID_PART_NAME = "tabula_part_name";
    public static final String ID_TEX_WIDTH = "tabula_part_tex_w";
    public static final String ID_TEX_HEIGHT = "tabula_part_tex_h";
    public static final String ID_MATCH_PROJECT = "tabula_part_match";
    public static final String ID_TEX_OFF_X = "tabula_part_uv_x";
    public static final String ID_TEX_OFF_Y = "tabula_part_uv_y";
    public static final String ID_MIRROR = "tabula_part_mirror";
    public static final String ID_POS_X = "tabula_part_px";
    public static final String ID_POS_Y = "tabula_part_py";
    public static final String ID_POS_Z = "tabula_part_pz";
    public static final String ID_ROT_X = "tabula_part_rx";
    public static final String ID_ROT_Y = "tabula_part_ry";
    public static final String ID_ROT_Z = "tabula_part_rz";

    @SuppressWarnings("this-escape")
    public WindowPartInfo(@NotNull WorkspaceTabula parent)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewPartInfo(this));
        size(152, 108);
        disableUndocking();
        disableDrag();
    }

    public static class ViewPartInfo extends View<WindowPartInfo>
    {
        private final EditorTextField partName;
        private final EditorNumberInput texWidth;
        private final EditorNumberInput texHeight;
        private final ElementToggle matchProject;
        private final EditorNumberInput texOffX;
        private final EditorNumberInput texOffY;
        private final ElementToggle mirror;
        private final EditorNumberInput posX;
        private final EditorNumberInput posY;
        private final EditorNumberInput posZ;
        private final EditorNumberInput rotX;
        private final EditorNumberInput rotY;
        private final EditorNumberInput rotZ;
        private final ElementScrollBar sliderX;
        private final ElementScrollBar sliderY;
        private final ElementScrollBar sliderZ;

        private EditorSession session;
        private final Runnable sessionListener = () -> refresh(false);
        private boolean initialized;
        private boolean suppressUpdates;
        @Nullable
        private String activeField;
        @Nullable
        private String boundPartId;

        @SuppressWarnings("this-escape")
        public ViewPartInfo(@NotNull WindowPartInfo parent)
        {
            super(parent, "tabula.gui.window.partInfo");
            WorkspaceTabula workspace = parent.parent;
            this.session = workspace.session();

            int labelWidth = 27;
            int rowHeight = 13;
            int y = 1;
            int step = 15;

            // Row 1: Name
            addRowLabel("tabula.gui.part.name", y, labelWidth);
            partName = new EditorTextField(this);
            partName.setId(ID_PART_NAME);
            partName.setMaxStringLength(256);
            partName.setSize(114, rowHeight);
            partName.setConstraint(new Constraint(partName)
                    .left(this, Constraint.Property.Type.LEFT, labelWidth + 1)
                    .right(this, Constraint.Property.Type.RIGHT, 1)
                    .top(this, Constraint.Property.Type.TOP, y));
            partName.setResponder(s -> editPart("partName", "name", part -> withName(part, s), true));
            partName.setEnterResponder(s -> commitTextField("partName", "name", part -> withName(part, s)));
            partName.setFocusLostHandler(() -> commitTextField("partName", "name", part -> withName(part, partName.getText())));
            elements.add(partName);
            y += step;

            // Row 2: Tex W / H / Match
            addRowLabel("tabula.gui.part.tex", y, labelWidth);
            ElementSharedSpace texRow = addSharedRow(y, rowHeight, labelWidth);
            texWidth = intField(texRow, ID_TEX_WIDTH, 1, null, "texWidth", (part, val) -> withTexDims(part, Math.max(1, val), part.texHeight()));
            texHeight = intField(texRow, ID_TEX_HEIGHT, 1, null, "texHeight", (part, val) -> withTexDims(part, part.texWidth(), Math.max(1, val)));
            matchProject = new ElementToggle(texRow, "tabula.gui.part.match", (btn, mx, my) -> {
                editPart("match", "matchProject", part -> withMatchProject(part, btn.toggleState), false);
                session.endMerge();
                refresh(false);
            });
            matchProject.setTooltip(I18n.get("tabula.gui.part.match.tooltip"));
            matchProject.setId(ID_MATCH_PROJECT);
            matchProject.setSize(38, rowHeight);
            matchProject.setConstraint(new Constraint(matchProject).left(texHeight, Constraint.Property.Type.RIGHT, 0).top(texRow, Constraint.Property.Type.TOP, 0));
            texRow.addElement(matchProject);
            y += step;

            // Row 3: UV X / Y / Mirror
            addRowLabel("tabula.gui.part.uv", y, labelWidth);
            ElementSharedSpace uvRow = addSharedRow(y, rowHeight, labelWidth);
            texOffX = intField(uvRow, ID_TEX_OFF_X, null, null, "texOffX", (part, val) -> withTexOff(part, val, part.texOffY()));
            texOffY = intField(uvRow, ID_TEX_OFF_Y, null, null, "texOffY", (part, val) -> withTexOff(part, part.texOffX(), val));
            mirror = new ElementToggle(uvRow, "tabula.gui.part.mirror", (btn, mx, my) -> {
                editPart("mirror", "mirror", part -> withMirror(part, btn.toggleState), false);
                session.endMerge();
            });
            mirror.setTooltip(I18n.get("tabula.gui.part.mirror.tooltip"));
            mirror.setId(ID_MIRROR);
            mirror.setSize(38, rowHeight);
            mirror.setConstraint(new Constraint(mirror).left(texOffY, Constraint.Property.Type.RIGHT, 0).top(uvRow, Constraint.Property.Type.TOP, 0));
            uvRow.addElement(mirror);
            y += step;

            // Row 4: Rot point X / Y / Z
            addRowLabel("tabula.gui.part.pos", y, labelWidth);
            ElementSharedSpace posRow = addSharedRow(y, rowHeight, labelWidth);
            posX = floatField(posRow, ID_POS_X, null, null, "rotPX", (part, val) -> withRotPoint(part, val, part.rotPY(), part.rotPZ()));
            posY = floatField(posRow, ID_POS_Y, null, null, "rotPY", (part, val) -> withRotPoint(part, part.rotPX(), val, part.rotPZ()));
            posZ = floatField(posRow, ID_POS_Z, null, null, "rotPZ", (part, val) -> withRotPoint(part, part.rotPX(), part.rotPY(), val));
            y += step;

            // Row 5: Rot angle X / Y / Z
            addRowLabel("tabula.gui.part.rot", y, labelWidth);
            ElementSharedSpace rotRow = addSharedRow(y, rowHeight, labelWidth);
            rotX = floatField(rotRow, ID_ROT_X, -180D, 180D, "rotAX", (part, val) -> withRotAngle(part, Mth.clamp(val, -180F, 180F), part.rotAY(), part.rotAZ()));
            rotY = floatField(rotRow, ID_ROT_Y, -180D, 180D, "rotAY", (part, val) -> withRotAngle(part, part.rotAX(), Mth.clamp(val, -180F, 180F), part.rotAZ()));
            rotZ = floatField(rotRow, ID_ROT_Z, -180D, 180D, "rotAZ", (part, val) -> withRotAngle(part, part.rotAX(), part.rotAY(), Mth.clamp(val, -180F, 180F)));
            y += step;

            // Row 6: Rotation sliders X / Y / Z
            ElementSharedSpace sliderRow = addSharedRow(y, 14, labelWidth);
            sliderX = rotSlider(sliderRow, null, "sliderX", "rotAX", (part, deg) -> withRotAngle(part, deg, part.rotAY(), part.rotAZ()));
            sliderY = rotSlider(sliderRow, sliderX, "sliderY", "rotAY", (part, deg) -> withRotAngle(part, part.rotAX(), deg, part.rotAZ()));
            sliderZ = rotSlider(sliderRow, sliderY, "sliderZ", "rotAZ", (part, deg) -> withRotAngle(part, part.rotAX(), part.rotAY(), deg));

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

        private EditorNumberInput intField(ElementSharedSpace row, String id, @Nullable Integer min, @Nullable Integer max,
                String propKey, IntUpdater updater)
        {
            EditorNumberInput input = new EditorNumberInput(row, false);
            if(min != null)
            {
                input.setMin(min);
            }
            if(max != null)
            {
                input.setMax(max);
            }
            input.setId(id);
            input.setSize(38, 13);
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
                    editPart(id, propKey, part -> updater.apply(part, clampInt(parsed, min, max)), true);
                }
            });
            input.setEnterResponder(s -> commitIntField(input, id, propKey, min, max, updater));
            input.setFocusLostHandler(() -> commitIntField(input, id, propKey, min, max, updater));
            row.addElement(input);
            return input;
        }

        private EditorNumberInput floatField(ElementSharedSpace row, String id, @Nullable Double min, @Nullable Double max,
                String propKey, FloatUpdater updater)
        {
            EditorNumberInput input = new EditorNumberInput(row, true);
            input.setMaxDec(3);
            if(min != null)
            {
                input.setMin(min);
            }
            if(max != null)
            {
                input.setMax(max);
            }
            input.setId(id);
            input.setSize(38, 13);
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
                    editPart(id, propKey, part -> updater.apply(part, clampFloat(parsed, min, max)), true);
                }
            });
            input.setEnterResponder(s -> commitFloatField(input, id, propKey, min, max, updater));
            input.setFocusLostHandler(() -> commitFloatField(input, id, propKey, min, max, updater));
            row.addElement(input);
            return input;
        }

        private ElementScrollBar rotSlider(ElementSharedSpace row, @Nullable ElementScrollBar after, String sliderKey, String propKey, FloatUpdater updater)
        {
            ElementScrollBar bar = new ElementScrollBar(row, ElementScrollBar.Orientation.HORIZONTAL, 0.12F)
            {
                @Override
                public boolean mouseReleased(MouseButtonEvent event)
                {
                    boolean res = super.mouseReleased(event);
                    session.endMerge();
                    return res;
                }
            };
            bar.setScrollProg(0.5F);
            bar.setSize(38, 14);
            Constraint c = new Constraint(bar).top(row, Constraint.Property.Type.TOP, 0);
            c = after == null ? c.left(row, Constraint.Property.Type.LEFT, 0) : c.left(after, Constraint.Property.Type.RIGHT, 0);
            bar.setConstraint(c);
            bar.setCallback(scroll -> {
                if(!suppressUpdates && boundPartId != null)
                {
                    float deg = Math.round(((scroll.scrollProg * 360F) - 180F) * 10F) / 10F;
                    editPart(sliderKey, propKey, part -> updater.apply(part, Mth.clamp(deg, -180F, 180F)), true);
                }
            });
            row.addElement(bar);
            return bar;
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

        private void commitTextField(String fieldKey, String propKey, UnaryOperator<TblPart> op)
        {
            if(suppressUpdates)
            {
                return;
            }
            editPart(fieldKey, propKey, op, true);
            session.endMerge();
            refresh(false);
        }

        private void commitIntField(EditorNumberInput field, String fieldKey, String propKey,
                @Nullable Integer min, @Nullable Integer max, IntUpdater updater)
        {
            if(suppressUpdates)
            {
                return;
            }
            Integer parsed = PanelFormat.parseInt(field.getText());
            if(parsed != null)
            {
                editPart(fieldKey, propKey, part -> updater.apply(part, clampInt(parsed, min, max)), true);
            }
            else if(field.getText().isEmpty())
            {
                int fallback = min != null && min > 0 ? min : 0;
                editPart(fieldKey, propKey, part -> updater.apply(part, fallback), true);
            }
            session.endMerge();
            refresh(false);
        }

        private void commitFloatField(EditorNumberInput field, String fieldKey, String propKey,
                @Nullable Double min, @Nullable Double max, FloatUpdater updater)
        {
            if(suppressUpdates)
            {
                return;
            }
            Float parsed = PanelFormat.parseFloat(field.getText());
            if(parsed != null)
            {
                editPart(fieldKey, propKey, part -> updater.apply(part, clampFloat(parsed, min, max)), true);
            }
            else if(field.getText().isEmpty())
            {
                editPart(fieldKey, propKey, part -> updater.apply(part, clampFloat(0F, min, max)), true);
            }
            session.endMerge();
            refresh(false);
        }

        private void editPart(String fieldKey, String propKey, UnaryOperator<TblPart> update, boolean merge)
        {
            if(suppressUpdates || boundPartId == null)
            {
                return;
            }
            TblPart current = ProjectEdits.findPart(session.project(), boundPartId).orElse(null);
            if(current == null)
            {
                return;
            }
            TblPart next = update.apply(current);
            if(next.equals(current))
            {
                return;
            }
            String id = current.identifier();
            String mergeKey = merge ? "field:" + id + ":" + propKey : null;
            activeField = fieldKey;
            try
            {
                session.edit("Edit part", p -> ProjectEdits.updatePart(p, id, update), mergeKey);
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
            TblProject project = session.project();
            TblPart part = session.selectedOrOwningPart().orElse(null);
            boundPartId = part != null ? part.identifier() : null;

            suppressUpdates = true;
            try
            {
                boolean hasPart = part != null;
                partName.setEditable(hasPart);
                boolean customTex = hasPart && !part.matchProject();
                texWidth.setEditable(customTex);
                texHeight.setEditable(customTex);
                matchProject.setDisabled(!hasPart);
                texOffX.setEditable(hasPart);
                texOffY.setEditable(hasPart);
                mirror.setDisabled(!hasPart);
                posX.setEditable(hasPart);
                posY.setEditable(hasPart);
                posZ.setEditable(hasPart);
                rotX.setEditable(hasPart);
                rotY.setEditable(hasPart);
                rotZ.setEditable(hasPart);

                if(part == null)
                {
                    setIfChanged(partName, "", "partName", force);
                    setIfChanged(texWidth, "", ID_TEX_WIDTH, force);
                    setIfChanged(texHeight, "", ID_TEX_HEIGHT, force);
                    matchProject.setToggled(false);
                    setIfChanged(texOffX, "", ID_TEX_OFF_X, force);
                    setIfChanged(texOffY, "", ID_TEX_OFF_Y, force);
                    mirror.setToggled(false);
                    setIfChanged(posX, "", ID_POS_X, force);
                    setIfChanged(posY, "", ID_POS_Y, force);
                    setIfChanged(posZ, "", ID_POS_Z, force);
                    setIfChanged(rotX, "", ID_ROT_X, force);
                    setIfChanged(rotY, "", ID_ROT_Y, force);
                    setIfChanged(rotZ, "", ID_ROT_Z, force);
                    sliderX.setScrollProg(0.5F);
                    sliderY.setScrollProg(0.5F);
                    sliderZ.setScrollProg(0.5F);
                    return;
                }

                setIfChanged(partName, part.name(), "partName", force);
                int effectiveW = part.matchProject() ? project.texWidth() : part.texWidth();
                int effectiveH = part.matchProject() ? project.texHeight() : part.texHeight();
                setIfChanged(texWidth, Integer.toString(effectiveW), ID_TEX_WIDTH, force);
                setIfChanged(texHeight, Integer.toString(effectiveH), ID_TEX_HEIGHT, force);
                matchProject.setToggled(part.matchProject());
                setIfChanged(texOffX, Integer.toString(part.texOffX()), ID_TEX_OFF_X, force);
                setIfChanged(texOffY, Integer.toString(part.texOffY()), ID_TEX_OFF_Y, force);
                mirror.setToggled(part.mirror());
                setIfChanged(posX, PanelFormat.formatFloat(part.rotPX()), ID_POS_X, force);
                setIfChanged(posY, PanelFormat.formatFloat(part.rotPY()), ID_POS_Y, force);
                setIfChanged(posZ, PanelFormat.formatFloat(part.rotPZ()), ID_POS_Z, force);
                setIfChanged(rotX, PanelFormat.formatFloat(part.rotAX()), ID_ROT_X, force);
                setIfChanged(rotY, PanelFormat.formatFloat(part.rotAY()), ID_ROT_Y, force);
                setIfChanged(rotZ, PanelFormat.formatFloat(part.rotAZ()), ID_ROT_Z, force);
                if(!"sliderX".equals(activeField))
                {
                    sliderX.setScrollProg(Mth.clamp((part.rotAX() + 180F) / 360F, 0F, 1F));
                }
                if(!"sliderY".equals(activeField))
                {
                    sliderY.setScrollProg(Mth.clamp((part.rotAY() + 180F) / 360F, 0F, 1F));
                }
                if(!"sliderZ".equals(activeField))
                {
                    sliderZ.setScrollProg(Mth.clamp((part.rotAZ() + 180F) / 360F, 0F, 1F));
                }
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

        private static int clampInt(int v, @Nullable Integer min, @Nullable Integer max)
        {
            if(min != null && v < min)
            {
                v = min;
            }
            if(max != null && v > max)
            {
                v = max;
            }
            return v;
        }

        private static float clampFloat(float v, @Nullable Double min, @Nullable Double max)
        {
            if(min != null && v < min)
            {
                v = min.floatValue();
            }
            if(max != null && v > max)
            {
                v = max.floatValue();
            }
            return v;
        }

        private static TblPart withName(TblPart p, String name)
        {
            return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                    p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                    p.boxes(), p.children(), p.identifier(), name, p.unknownFields());
        }

        private static TblPart withTexDims(TblPart p, int w, int h)
        {
            return new TblPart(p.notes(), w, h, p.matchProject(), p.texOffX(), p.texOffY(),
                    p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                    p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
        }

        private static TblPart withMatchProject(TblPart p, boolean match)
        {
            return new TblPart(p.notes(), p.texWidth(), p.texHeight(), match, p.texOffX(), p.texOffY(),
                    p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                    p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
        }

        private static TblPart withTexOff(TblPart p, int x, int y)
        {
            return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), x, y,
                    p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                    p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
        }

        private static TblPart withMirror(TblPart p, boolean m)
        {
            return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                    p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), m, p.showModel(),
                    p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
        }

        private static TblPart withRotPoint(TblPart p, float x, float y, float z)
        {
            return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                    x, y, z, p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                    p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
        }

        private static TblPart withRotAngle(TblPart p, float x, float y, float z)
        {
            return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                    p.rotPX(), p.rotPY(), p.rotPZ(), x, y, z, p.mirror(), p.showModel(),
                    p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
        }

        @FunctionalInterface
        private interface IntUpdater
        {
            TblPart apply(TblPart part, int value);
        }

        @FunctionalInterface
        private interface FloatUpdater
        {
            TblPart apply(TblPart part, float value);
        }
    }
}
