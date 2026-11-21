/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Redesigned Tabula editor screen (Cobble M3 / ADR-010 / ADR-011):
 * toolbar menus, outliner tree, centre 3D viewport, inspector with ScrubLabels,
 * texture UV panel, and SDL3-safe keyboard shortcuts.
 */
package ichunport.tabula.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiScreen;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.ConfirmDialog;
import ichunport.ichunutil.client.gui.ui.widget.IconButton;
import ichunport.ichunutil.client.gui.ui.widget.NumberField;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.ScrubLabel;
import ichunport.ichunutil.client.gui.ui.widget.Tabs;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.ichunutil.client.gui.ui.widget.Toggle;
import ichunport.ichunutil.client.gui.ui.widget.UiToast;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import ichunport.ichunutil.client.render.RenderHelper;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.editor.TabulaPaths;
import ichunport.tabula.client.editor.TabulaProjectIo;
import ichunport.tabula.client.render.TabulaModel;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.DoubleConsumer;

public final class TabulaEditorScreen extends UiScreen
{
    private static final int TOOLBAR_H = 24;
    private static final int NARROW_BREAKPOINT = 420;

    private record SectionLabel(Component text, int x, int y, int width) {}

    private final @Nullable Screen lastScreen;
    private final TabulaModel textureModel = new TabulaModel();
    private final Set<String> collapsedPartIds = new HashSet<>();
    private final Set<String> lockedIds = new HashSet<>();
    private final Runnable sessionListener = this::onSessionChanged;

    private EditorSession session;
    private EditorViewport viewport;
    private @Nullable TabulaProjectIo.ClipboardItem clipboard;
    private @Nullable Path loadedTextureFile;
    private boolean loadedUpdateDims = true;

    private int inspectorTab; // 0 = Part, 1 = Box
    private int narrowTab;    // 0 = Viewport, 1 = Outliner, 2 = Inspector, 3 = Texture
    private @Nullable String lastSelectedId;

    // Layout geometry updated on init()
    private boolean wideMode = true;
    private int titleX, titleW;
    private ScreenRectangle inspectorRect = ScreenRectangle.empty();
    private ScreenRectangle textureCanvasRect = ScreenRectangle.empty();

    // Active widgets & labels for partial updates
    private final List<TextButton> menuButtons = new ArrayList<>();
    private final Map<EditorViewport.GizmoMode, TextButton> gizmoButtons = new LinkedHashMap<>();
    private @Nullable TextButton compactGizmoButton;
    private @Nullable OutlinerList outliner;
    private @Nullable TextButton addPartButton;
    private @Nullable TextButton addBoxButton;
    private @Nullable IconButton deleteButton;
    private @Nullable TextButton rootButton;
    private @Nullable TextButton saveButton;

    private final List<AbstractWidget> inspectorWidgets = new ArrayList<>();
    private final List<SectionLabel> inspectorLabels = new ArrayList<>();
    private final Map<String, TextField> inspectorFields = new LinkedHashMap<>();
    private final Map<AbstractWidget, Integer> inspectorBaseY = new LinkedHashMap<>();
    private @Nullable Tabs inspectorTabsWidget;
    private @Nullable String boundTargetId;
    private boolean boundBoxMode;
    private boolean suppressInspectorCallbacks;
    private int inspectorScroll;
    private int inspectorMaxScroll;
    private int inspectorViewTop;
    private int inspectorViewBottom;
    private boolean inspectorDraggingBar;

    // Inline outliner rename state
    private @Nullable String renamingId;
    private @Nullable TextField renamingField;
    private boolean suppressInlineRenameBlurCommit;

    public TabulaEditorScreen(@Nullable Screen lastScreen, EditorSession session)
    {
        super(Component.translatable("tabula.gui.title"));
        this.lastScreen = lastScreen;
        this.session = session;
        this.viewport = new EditorViewport(0, 0, 100, 100, session);
        this.viewport.setLockCheck(this::isEffectivelyLocked);
        this.session.addListener(sessionListener);
    }

    public EditorSession session()
    {
        return session;
    }

    public EditorViewport viewport()
    {
        return viewport;
    }

    public @Nullable OutlinerList outliner()
    {
        return outliner;
    }

    public @Nullable TextField inspectorField(String key)
    {
        return inspectorFields.get(key);
    }

    public boolean isLocked(String id)
    {
        return lockedIds.contains(id);
    }

    public boolean isEffectivelyLocked(@Nullable String id)
    {
        if(id == null)
        {
            return false;
        }
        if(lockedIds.contains(id))
        {
            return true;
        }
        TblProject project = session.project();
        String partId = ProjectEdits.findPart(project, id).isPresent()
                ? id
                : ProjectEdits.parentOf(project, id).map(TblPart::identifier).orElse(null);
        if(partId == null)
        {
            return false;
        }
        for(TblPart ancestor : ProjectEdits.pathTo(project, partId))
        {
            if(lockedIds.contains(ancestor.identifier()))
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    protected void init()
    {
        session.removeListener(sessionListener);
        session.addListener(sessionListener);
        menuButtons.clear();
        gizmoButtons.clear();
        compactGizmoButton = null;
        inspectorWidgets.clear();
        inspectorLabels.clear();
        inspectorFields.clear();
        inspectorBaseY.clear();
        inspectorTabsWidget = null;
        inspectorMaxScroll = 0;
        inspectorViewTop = 0;
        inspectorViewBottom = 0;
        inspectorDraggingBar = false;
        outliner = null;
        addPartButton = null;
        addBoxButton = null;
        deleteButton = null;
        rootButton = null;
        saveButton = null;
        renamingId = null;
        renamingField = null;
        textureCanvasRect = ScreenRectangle.empty();
        inspectorRect = ScreenRectangle.empty();

        wideMode = width >= NARROW_BREAKPOINT;

        buildToolbar();

        if(wideMode)
        {
            int bodyY = TOOLBAR_H;
            int bodyH = Math.max(64, height - bodyY);
            int leftW = Math.clamp(width / 5, 122, 176);
            int rightW = Math.clamp(width / 3, 180, 224);
            int centerW = Math.max(80, width - leftW - rightW);
            int texH = Math.clamp(bodyH / 3, 74, 128);
            int viewH = Math.max(40, bodyH - texH);

            buildOutlinerPanel(0, bodyY, leftW, bodyH);

            viewport.setPosition(leftW, bodyY);
            viewport.setSize(centerW, viewH);
            addRenderableWidget(viewport);

            buildTexturePanel(leftW, bodyY + viewH, centerW, texH);
            buildInspectorPanel(leftW + centerW, bodyY, rightW, bodyH);
        }
        else
        {
            int tabY = TOOLBAR_H + 1;
            Tabs narrowTabs = new Tabs(
                    UiTokens.XS, tabY, width - 2 * UiTokens.XS,
                    Component.translatable("tabula.editor.sections"),
                    List.of(
                            Component.translatable("tabula.gui.window.viewport"),
                            Component.translatable("tabula.editor.outliner"),
                            Component.translatable("tabula.editor.inspector"),
                            Component.translatable("tabula.gui.window.texture")
                    ),
                    narrowTab,
                    idx -> {
                        commitFocusedField();
                        narrowTab = idx;
                        rebuildWidgets();
                    });
            addRenderableWidget(narrowTabs);

            int pageY = tabY + narrowTabs.getHeight() + 1;
            int pageH = Math.max(48, height - pageY);
            switch(narrowTab)
            {
                case 1 -> buildOutlinerPanel(0, pageY, width, pageH);
                case 2 -> buildInspectorPanel(0, pageY, width, pageH);
                case 3 -> buildTexturePanel(0, pageY, width, pageH);
                default -> {
                    viewport.setPosition(0, pageY);
                    viewport.setSize(width, pageH);
                    addRenderableWidget(viewport);
                }
            }
        }

        syncAllFromSession();
    }

    private void buildToolbar()
    {
        Panel toolbar = new Panel(0, 0, width, TOOLBAR_H, null).setDocked(true);
        addRenderableOnly(toolbar);

        int bx = UiTokens.XS;
        int by = (TOOLBAR_H - UiTokens.CONTROL_HEIGHT) / 2;

        String[] menuKeys = {
                "tabula.editor.menu.file",
                "tabula.editor.menu.edit",
                "tabula.editor.menu.view",
                "tabula.editor.menu.tools"
        };
        for(int i = 0; i < menuKeys.length; i++)
        {
            int menuIdx = i;
            Component label = Component.translatable(menuKeys[i]);
            int bw = Math.max(30, font.width(label) + 2 * UiTokens.XS + 4);
            TextButton btn = new TextButton(bx, by, bw, UiTokens.CONTROL_HEIGHT, label, TextButton.Variant.SECONDARY, b -> openMenu(menuIdx));
            menuButtons.add(btn);
            addRenderableWidget(btn);
            bx += bw + 2;
        }

        IconButton closeBtn = new IconButton(width - UiTokens.XS - UiTokens.CONTROL_HEIGHT, by, UiTokens.CONTROL_HEIGHT,
                UiIcon.CLOSE, CommonComponents.GUI_DONE, b -> onClose());
        closeBtn.setTooltip(Tooltip.create(Component.translatable("tabula.editor.close")));

        Component saveLabel = Component.translatable("tabula.gui.button.save");
        int saveW = Math.max(38, font.width(saveLabel) + 2 * UiTokens.SM);
        saveButton = new TextButton(closeBtn.getX() - UiTokens.XS - saveW, by, saveW, UiTokens.CONTROL_HEIGHT,
                saveLabel, TextButton.Variant.PRIMARY, b -> onSave());
        addRenderableWidget(saveButton);
        addRenderableWidget(closeBtn);

        int rightEdge = saveButton.getX() - UiTokens.XS;

        if(width >= 640)
        {
            EditorViewport.GizmoMode[] modes = EditorViewport.GizmoMode.values();
            int gx = rightEdge;
            for(int i = modes.length - 1; i >= 0; i--)
            {
                EditorViewport.GizmoMode mode = modes[i];
                Component label = gizmoModeLabel(mode);
                int mw = Math.max(34, font.width(label) + 2 * UiTokens.XS + 2);
                gx -= mw + 2;
                TextButton gBtn = new TextButton(gx, by, mw, UiTokens.CONTROL_HEIGHT, label,
                        TextButton.Variant.SECONDARY, b -> setGizmoMode(mode))
                {
                    @Override
                    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
                    {
                        super.extractContents(g, mouseX, mouseY, a);
                        if(viewport.gizmoMode() == mode)
                        {
                            g.fill(getX() + 3, getBottom() - 3, getRight() - 3, getBottom() - 1, Cobble.FMT_GOLD);
                        }
                    }
                };
                gizmoButtons.put(mode, gBtn);
                addRenderableWidget(gBtn);
            }
            rightEdge = gx - UiTokens.XS;
        }
        else
        {
            int maxW = 44;
            for(EditorViewport.GizmoMode m : EditorViewport.GizmoMode.values())
            {
                maxW = Math.max(maxW, font.width(gizmoModeLabel(m)) + 2 * UiTokens.XS + 2);
            }
            if(rightEdge - bx >= maxW + UiTokens.XS)
            {
                int gx = rightEdge - maxW;
                compactGizmoButton = new TextButton(gx, by, maxW, UiTokens.CONTROL_HEIGHT,
                        gizmoModeLabel(viewport.gizmoMode()), TextButton.Variant.SECONDARY, b -> cycleGizmoMode())
                {
                    @Override
                    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
                    {
                        super.extractContents(g, mouseX, mouseY, a);
                        g.fill(getX() + 3, getBottom() - 3, getRight() - 3, getBottom() - 1, Cobble.FMT_GOLD);
                    }
                };
                addRenderableWidget(compactGizmoButton);
                rightEdge = gx - UiTokens.XS;
            }
        }
        updateGizmoToolbarState();

        titleX = bx + UiTokens.XS;
        titleW = Math.max(0, rightEdge - titleX);
    }

    private void buildOutlinerPanel(int x, int y, int w, int h)
    {
        Panel panel = new Panel(x, y, w, h, Component.translatable("tabula.editor.outliner")).setDocked(true);
        addRenderableOnly(panel);
        ScreenRectangle c = panel.content();

        int btnY = c.bottom() - UiTokens.CONTROL_HEIGHT;
        int listH = Math.max(24, btnY - c.top() - UiTokens.XS);

        outliner = OutlinerList.create(c.left(), c.top(), c.width(), listH,
                Component.translatable("tabula.editor.outliner"), new OutlinerList.Callbacks()
                {
                    @Override
                    public void onSelect(String id)
                    {
                        cancelInlineRename(false);
                        session.select(id);
                    }

                    @Override
                    public void onToggleExpand(String partId)
                    {
                        if(!collapsedPartIds.add(partId))
                        {
                            collapsedPartIds.remove(partId);
                        }
                        syncOutliner();
                    }

                    @Override
                    public void onToggleVisibility(String partId)
                    {
                        toggleVisibility(partId);
                    }

                    @Override
                    public void onToggleLock(String id)
                    {
                        if(!lockedIds.add(id))
                        {
                            lockedIds.remove(id);
                        }
                        syncOutliner();
                        updateOutlinerButtons();
                        rebuildInspectorControls(true);
                    }

                    @Override
                    public void onRename(String id)
                    {
                        startInlineRename(id);
                    }

                    @Override
                    public void onDropOnNode(String draggedId, String targetId)
                    {
                        reparentToNode(draggedId, targetId);
                    }

                    @Override
                    public void onDropToRoot(String draggedId)
                    {
                        reparentToRoot(draggedId);
                    }
                });
        outliner.emptyText(Component.translatable("tabula.editor.outliner.empty"));
        addRenderableWidget(outliner);

        int bx = c.left();
        int addPartW = c.width() < 130 ? 24 : Math.min(32, Math.max(24, (c.width() - 56) / 2));
        addPartButton = new TextButton(bx, btnY, addPartW, UiTokens.CONTROL_HEIGHT,
                Component.translatable("tabula.gui.tree.addPart"), TextButton.Variant.SECONDARY, b -> addPartSafe());
        addPartButton.setTooltip(Tooltip.create(Component.translatable("tabula.gui.button.addPart")));
        addRenderableWidget(addPartButton);
        bx += addPartW + 2;

        addBoxButton = new TextButton(bx, btnY, addPartW, UiTokens.CONTROL_HEIGHT,
                Component.translatable("tabula.gui.tree.addBox"), TextButton.Variant.SECONDARY, b -> addBoxSafe());
        addBoxButton.setTooltip(Tooltip.create(Component.translatable("tabula.gui.button.addBox")));
        addRenderableWidget(addBoxButton);
        bx += addPartW + 2;

        deleteButton = new IconButton(bx, btnY, UiTokens.CONTROL_HEIGHT, UiIcon.TRASH,
                Component.translatable("tabula.gui.button.delete"), b -> deleteSelected());
        addRenderableWidget(deleteButton);
        bx += UiTokens.CONTROL_HEIGHT + 2;

        int rem = c.right() - bx;
        if(rem >= 26)
        {
            rootButton = new TextButton(bx, btnY, rem, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.gui.tree.root"), TextButton.Variant.SECONDARY, b -> unparentSelected());
            rootButton.setTooltip(Tooltip.create(Component.translatable("tabula.gui.tree.root.tooltip")));
            addRenderableWidget(rootButton);
        }
    }

    private void buildTexturePanel(int x, int y, int w, int h)
    {
        TblProject p = session.project();
        Component title = Component.translatable("tabula.editor.texture.title", p.texWidth(), p.texHeight());
        Panel panel = new Panel(x, y, w, h, title).setDocked(true);
        addRenderableOnly(panel);
        ScreenRectangle c = panel.content();

        boolean wideButtons = c.width() >= 180;
        if(wideButtons && c.height() >= UiTokens.CONTROL_HEIGHT * 2 + UiTokens.XS + UiTokens.LINE_HEIGHT)
        {
            int btnW = Math.min(72, (c.width() - UiTokens.SM) / 2);
            int canvasSide = Math.max(24, Math.min(c.height(), c.width() - btnW - UiTokens.SM));
            textureCanvasRect = new ScreenRectangle(c.left(), c.top() + (c.height() - canvasSide) / 2, canvasSide, canvasSide);

            int colX = c.left() + canvasSide + UiTokens.SM;
            int colW = Math.max(40, c.right() - colX);
            TextButton loadBtn = new TextButton(colX, c.top(), Math.min(colW, 84), UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.editor.texture.load"), TextButton.Variant.SECONDARY, b -> openLoadTexture());
            loadBtn.setTooltip(Tooltip.create(Component.translatable("tabula.gui.texture.load.tooltip")));
            addRenderableWidget(loadBtn);

            int row2Y = c.top() + UiTokens.CONTROL_HEIGHT + UiTokens.XS;
            int halfW = Math.max(20, (Math.min(colW, 84) - 2) / 2);
            TextButton reloadBtn = new TextButton(colX, row2Y, halfW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.gui.texture.reload"), TextButton.Variant.SECONDARY, b -> reloadTexture());
            reloadBtn.setTooltip(Tooltip.create(Component.translatable("tabula.gui.texture.reload.tooltip")));
            addRenderableWidget(reloadBtn);

            TextButton clearBtn = new TextButton(colX + halfW + 2, row2Y, halfW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.gui.texture.clear"), TextButton.Variant.SECONDARY, b -> clearTexture());
            clearBtn.setTooltip(Tooltip.create(Component.translatable("tabula.gui.texture.clear.tooltip")));
            addRenderableWidget(clearBtn);
        }
        else
        {
            int colW = Math.min(52, Math.max(44, c.width() / 2));
            int canvasW = Math.max(20, c.width() - colW - UiTokens.XS);
            int canvasH = Math.max(20, c.height());
            textureCanvasRect = new ScreenRectangle(c.left(), c.top(), canvasW, canvasH);

            int colX = c.right() - colW;
            TextButton loadBtn = new TextButton(colX, c.top(), colW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.editor.texture.load"), TextButton.Variant.SECONDARY, b -> openLoadTexture());
            loadBtn.setTooltip(Tooltip.create(Component.translatable("tabula.gui.texture.load.tooltip")));
            addRenderableWidget(loadBtn);

            int row2Y = Math.min(c.bottom() - UiTokens.CONTROL_HEIGHT, c.top() + UiTokens.CONTROL_HEIGHT + 2);
            if(row2Y >= c.top() + UiTokens.CONTROL_HEIGHT)
            {
                IconButton reloadBtn = new IconButton(colX, row2Y, UiTokens.CONTROL_HEIGHT, UiIcon.ROTATE,
                        Component.translatable("tabula.gui.texture.reload.tooltip"), b -> reloadTexture());
                IconButton clearBtn = new IconButton(colX + UiTokens.CONTROL_HEIGHT + 2, row2Y, UiTokens.CONTROL_HEIGHT, UiIcon.TRASH,
                        Component.translatable("tabula.gui.texture.clear.tooltip"), b -> clearTexture());
                addRenderableWidget(reloadBtn);
                addRenderableWidget(clearBtn);
            }
        }
    }

    private void buildInspectorPanel(int x, int y, int w, int h)
    {
        Panel panel = new Panel(x, y, w, h, Component.translatable("tabula.editor.inspector")).setDocked(true);
        addRenderableOnly(panel);
        inspectorRect = panel.content();

        inspectorTabsWidget = new Tabs(
                inspectorRect.left(), inspectorRect.top(), inspectorRect.width(),
                Component.translatable("tabula.editor.inspector.tabs"),
                List.of(
                        Component.translatable("tabula.editor.inspector.tab.part"),
                        Component.translatable("tabula.editor.inspector.tab.box")
                ),
                inspectorTab,
                idx -> {
                    commitFocusedField();
                    inspectorTab = idx;
                    rebuildInspectorControls(true);
                });
        addRenderableWidget(inspectorTabsWidget);
        rebuildInspectorControls(true);
    }

    private void clearInspectorWidgets()
    {
        for(AbstractWidget w : inspectorWidgets)
        {
            removeWidget(w);
        }
        inspectorWidgets.clear();
        inspectorLabels.clear();
        inspectorFields.clear();
        inspectorBaseY.clear();
        inspectorMaxScroll = 0;
        inspectorDraggingBar = false;
    }

    private void rebuildInspectorControls(boolean force)
    {
        if(inspectorTabsWidget == null || inspectorRect.height() <= 0)
        {
            return;
        }
        TblPart part = session.selectedOrOwningPart().orElse(null);
        TblBox box = session.selectedBox().orElse(null);
        boolean useBox = inspectorTab == 1 || (box != null && inspectorTab != 0);
        if(box == null && inspectorTab == 1 && part != null)
        {
            useBox = false;
        }
        String targetId = useBox ? (box != null ? box.identifier() : null) : (part != null ? part.identifier() : null);

        if(!force && Objects.equals(targetId, boundTargetId) && useBox == boundBoxMode && !inspectorWidgets.isEmpty())
        {
            syncInspectorValues();
            return;
        }

        boolean targetChanged = !Objects.equals(targetId, boundTargetId) || useBox != boundBoxMode;
        clearInspectorWidgets();
        boundTargetId = targetId;
        boundBoxMode = useBox;
        if(targetChanged)
        {
            inspectorScroll = 0;
        }

        inspectorViewTop = inspectorTabsWidget.getBottom() + 2;
        inspectorViewBottom = inspectorRect.bottom();
        int startY = inspectorViewTop + 1;
        int x = inspectorRect.left();
        int w = inspectorRect.width();
        int step = UiTokens.LINE_HEIGHT + 1 + UiTokens.CONTROL_HEIGHT + 2;
        int availH = inspectorViewBottom - startY;
        boolean compactRows = availH < 158 && w >= 220;

        if(targetId == null)
        {
            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.none"), x, startY + 8, w));
            return;
        }

        int rowStep = compactRows ? UiTokens.CONTROL_HEIGHT + 3 : step;
        int projectedHeight = compactRows ? 5 * UiTokens.CONTROL_HEIGHT + 4 * 3 : 5 * step - 2;
        if(projectedHeight > availH)
        {
            w = Math.max(80, w - VirtualGrid.SCROLLBAR_W - 2);
        }

        boolean locked = isEffectivelyLocked(targetId) || (part != null && isEffectivelyLocked(part.identifier()));
        int y = startY;
        int rowLabelW = compactRows ? Math.min(72, Math.max(54, w / 5)) : w;
        int rowX = compactRows ? x + rowLabelW + 4 : x;
        int rowW = compactRows ? Math.max(80, w - rowLabelW - 4) : w;
        int rowLabelYOff = compactRows ? (UiTokens.CONTROL_HEIGHT - UiTokens.LINE_HEIGHT) / 2 : 0;
        int rowFieldYOff = compactRows ? 0 : UiTokens.LINE_HEIGHT + 1;

        if(useBox && box != null)
        {
            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.gui.box.name"), x, y + rowLabelYOff, rowLabelW));
            TextField nameField = new TextField(rowX, y + rowFieldYOff, rowW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.gui.box.name"));
            nameField.setMaxLength(256);
            nameField.hint(Component.translatable("tabula.editor.inspector.nameHint"));
            nameField.setText(box.name());
            nameField.onCommit(s -> commitBoxEdit(targetId, "name", b -> withBoxName(b, s)));
            nameField.active = !locked;
            nameField.setEditable(!locked);
            addInspectorControl("box.name", nameField);
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.position"), x, y + rowLabelYOff, rowLabelW));
            addAxis3Row(rowX, y + rowFieldYOff, rowW, !locked,
                    new String[] { "box.posX", "box.posY", "box.posZ" },
                    new String[] { "X", "Y", "Z" },
                    new double[] { box.posX(), box.posY(), box.posZ() },
                    -10000D, 10000D, 0.5D, 3,
                    (axis, val) -> commitBoxEdit(targetId, "pos" + axis, b -> switch(axis)
                    {
                        case 0 -> withBoxPos(b, (float)val, b.posY(), b.posZ());
                        case 1 -> withBoxPos(b, b.posX(), (float)val, b.posZ());
                        default -> withBoxPos(b, b.posX(), b.posY(), (float)val);
                    }));
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.size"), x, y + rowLabelYOff, rowLabelW));
            addAxis3Row(rowX, y + rowFieldYOff, rowW, !locked,
                    new String[] { "box.dimX", "box.dimY", "box.dimZ" },
                    new String[] { "X", "Y", "Z" },
                    new double[] { box.dimX(), box.dimY(), box.dimZ() },
                    0D, 10000D, 1D, 3,
                    (axis, val) -> commitBoxEdit(targetId, "dim" + axis, b -> switch(axis)
                    {
                        case 0 -> withBoxDim(b, (float)val, b.dimY(), b.dimZ());
                        case 1 -> withBoxDim(b, b.dimX(), (float)val, b.dimZ());
                        default -> withBoxDim(b, b.dimX(), b.dimY(), (float)val);
                    }));
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.expand"), x, y + rowLabelYOff, rowLabelW));
            addAxis3Row(rowX, y + rowFieldYOff, rowW, !locked,
                    new String[] { "box.expandX", "box.expandY", "box.expandZ" },
                    new String[] { "X", "Y", "Z" },
                    new double[] { box.expandX(), box.expandY(), box.expandZ() },
                    -1000D, 1000D, 0.1D, 3,
                    (axis, val) -> commitBoxEdit(targetId, "expand" + axis, b -> switch(axis)
                    {
                        case 0 -> withBoxExpand(b, (float)val, b.expandY(), b.expandZ());
                        case 1 -> withBoxExpand(b, b.expandX(), (float)val, b.expandZ());
                        default -> withBoxExpand(b, b.expandX(), b.expandY(), (float)val);
                    }));
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.texOffset"), x, y + rowLabelYOff, rowLabelW));
            addAxis2Row(rowX, y + rowFieldYOff, rowW, !locked,
                    new String[] { "box.texOffX", "box.texOffY" },
                    new String[] { "U", "V" },
                    new double[] { box.texOffX(), box.texOffY() },
                    -8192D, 8192D, 1D, 0,
                    (axis, val) -> commitBoxEdit(targetId, "uv" + axis, b -> axis == 0
                            ? withBoxUv(b, (int)Math.round(val), b.texOffY())
                            : withBoxUv(b, b.texOffX(), (int)Math.round(val))));
        }
        else if(part != null)
        {
            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.gui.part.name"), x, y + rowLabelYOff, rowLabelW));
            TextField nameField = new TextField(rowX, y + rowFieldYOff, rowW, UiTokens.CONTROL_HEIGHT,
                    Component.translatable("tabula.gui.part.name"));
            nameField.setMaxLength(256);
            nameField.hint(Component.translatable("tabula.editor.inspector.nameHint"));
            nameField.setText(part.name());
            nameField.onCommit(s -> commitPartEdit(targetId, "name", p -> withPartName(p, s)));
            nameField.active = !locked;
            nameField.setEditable(!locked);
            addInspectorControl("part.name", nameField);
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.pivot"), x, y + rowLabelYOff, rowLabelW));
            addAxis3Row(rowX, y + rowFieldYOff, rowW, !locked,
                    new String[] { "part.rotPX", "part.rotPY", "part.rotPZ" },
                    new String[] { "X", "Y", "Z" },
                    new double[] { part.rotPX(), part.rotPY(), part.rotPZ() },
                    -10000D, 10000D, 0.5D, 3,
                    (axis, val) -> commitPartEdit(targetId, "pivot" + axis, p -> switch(axis)
                    {
                        case 0 -> withPartPivot(p, (float)val, p.rotPY(), p.rotPZ());
                        case 1 -> withPartPivot(p, p.rotPX(), (float)val, p.rotPZ());
                        default -> withPartPivot(p, p.rotPX(), p.rotPY(), (float)val);
                    }));
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.rotation"), x, y + rowLabelYOff, rowLabelW));
            addAxis3Row(rowX, y + rowFieldYOff, rowW, !locked,
                    new String[] { "part.rotAX", "part.rotAY", "part.rotAZ" },
                    new String[] { "X", "Y", "Z" },
                    new double[] { part.rotAX(), part.rotAY(), part.rotAZ() },
                    -180D, 180D, 1D, 2,
                    (axis, val) -> commitPartEdit(targetId, "rot" + axis, p -> switch(axis)
                    {
                        case 0 -> withPartRot(p, (float)val, p.rotAY(), p.rotAZ());
                        case 1 -> withPartRot(p, p.rotAX(), (float)val, p.rotAZ());
                        default -> withPartRot(p, p.rotAX(), p.rotAY(), (float)val);
                    }));
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.texOffset"), x, y + rowLabelYOff, rowLabelW));
            int fyUv = y + rowFieldYOff;
            int toggleW = Math.min(68, Math.max(54, rowW / 3 + 8));
            int uvAreaW = Math.max(40, rowW - toggleW - 4);
            addAxis2Row(rowX, fyUv, uvAreaW, !locked,
                    new String[] { "part.texOffX", "part.texOffY" },
                    new String[] { "U", "V" },
                    new double[] { part.texOffX(), part.texOffY() },
                    -8192D, 8192D, 1D, 0,
                    (axis, val) -> commitPartEdit(targetId, "puv" + axis, p -> axis == 0
                            ? withPartUv(p, (int)Math.round(val), p.texOffY())
                            : withPartUv(p, p.texOffX(), (int)Math.round(val))));
            Toggle mirrorToggle = new Toggle(rowX + rowW - toggleW, fyUv, toggleW,
                    Component.translatable("tabula.editor.inspector.mirror"), part.mirror(),
                    (t, val) -> {
                        commitPartEdit(targetId, "mirror", p -> withPartMirror(p, val));
                        session.endMerge();
                    });
            mirrorToggle.active = !locked;
            mirrorToggle.setTooltip(Tooltip.create(Component.translatable("tabula.gui.part.mirror.tooltip")));
            addInspectorWidget(mirrorToggle);
            y += rowStep;

            inspectorLabels.add(new SectionLabel(Component.translatable("tabula.editor.inspector.texSize"), x, y + rowLabelYOff, rowLabelW));
            int fySize = y + rowFieldYOff;
            TblProject proj = session.project();
            int effW = part.matchProject() ? proj.texWidth() : part.texWidth();
            int effH = part.matchProject() ? proj.texHeight() : part.texHeight();
            addAxis2Row(rowX, fySize, uvAreaW, !locked && !part.matchProject(),
                    new String[] { "part.texW", "part.texH" },
                    new String[] { "W", "H" },
                    new double[] { effW, effH },
                    1D, 4096D, 1D, 0,
                    (axis, val) -> commitPartEdit(targetId, "tex" + axis, p -> axis == 0
                            ? withPartTex(p, Math.max(1, (int)Math.round(val)), p.texHeight())
                            : withPartTex(p, p.texWidth(), Math.max(1, (int)Math.round(val)))));
            Toggle matchToggle = new Toggle(rowX + rowW - toggleW, fySize, toggleW,
                    Component.translatable("tabula.gui.part.match"), part.matchProject(),
                    (t, val) -> {
                        commitPartEdit(targetId, "match", p -> withPartMatch(p, val));
                        session.endMerge();
                        rebuildInspectorControls(true);
                    });
            matchToggle.active = !locked;
            matchToggle.setTooltip(Tooltip.create(Component.translatable("tabula.gui.part.match.tooltip")));
            addInspectorWidget(matchToggle);
        }

        int contentBottom = startY;
        for(AbstractWidget widget : inspectorWidgets)
        {
            contentBottom = Math.max(contentBottom, widget.getBottom());
        }
        int viewH = Math.max(1, inspectorViewBottom - inspectorViewTop);
        int contentH = Math.max(0, contentBottom - inspectorViewTop);
        inspectorMaxScroll = Math.max(0, contentH - viewH);
        inspectorScroll = Math.clamp(inspectorScroll, 0, inspectorMaxScroll);
        applyInspectorScroll();
    }

    @FunctionalInterface
    private interface AxisConsumer
    {
        void accept(int axis, double value);
    }

    private void addAxis3Row(int x, int y, int width, boolean editable,
            String[] keys, String[] axisLabels, double[] values,
            double min, double max, double step, int decimals, AxisConsumer onValue)
    {
        int gap = 2;
        int cellW = Math.max(32, (width - 2 * gap) / 3);
        int labelW = 9;
        for(int i = 0; i < 3; i++)
        {
            int ax = x + i * (cellW + gap);
            int idx = i;
            NumberField nf = createNumberField(ax + labelW, y, cellW - labelW,
                    Component.translatable("tabula.editor.inspector.axis", axisLabels[i]),
                    editable, min, max, step, decimals, values[i], v -> onValue.accept(idx, v));
            ScrubLabel sl = new ScrubLabel(ax, y, labelW, Component.literal(axisLabels[i]), nf)
            {
                @Override
                public void onRelease(MouseButtonEvent event)
                {
                    super.onRelease(event);
                    session.endMerge();
                }
            };
            sl.active = editable;
            addInspectorWidget(sl);
            addInspectorControl(keys[i], nf);
        }
    }

    private void addAxis2Row(int x, int y, int width, boolean editable,
            String[] keys, String[] axisLabels, double[] values,
            double min, double max, double step, int decimals, AxisConsumer onValue)
    {
        int gap = 2;
        int cellW = Math.max(28, (width - gap) / 2);
        int labelW = 9;
        for(int i = 0; i < 2; i++)
        {
            int ax = x + i * (cellW + gap);
            int idx = i;
            NumberField nf = createNumberField(ax + labelW, y, cellW - labelW,
                    Component.translatable("tabula.editor.inspector.axis", axisLabels[i]),
                    editable, min, max, step, decimals, values[i], v -> onValue.accept(idx, v));
            ScrubLabel sl = new ScrubLabel(ax, y, labelW, Component.literal(axisLabels[i]), nf)
            {
                @Override
                public void onRelease(MouseButtonEvent event)
                {
                    super.onRelease(event);
                    session.endMerge();
                }
            };
            sl.active = editable;
            addInspectorWidget(sl);
            addInspectorControl(keys[i], nf);
        }
    }

    private NumberField createNumberField(int x, int y, int width, Component narration, boolean editable,
            double min, double max, double step, int decimals, double value, DoubleConsumer onValue)
    {
        NumberField nf = new NumberField(x, y, width, narration, min, max, step, decimals, value, v -> {
            if(!suppressInspectorCallbacks)
            {
                onValue.accept(v);
            }
        });
        nf.active = editable;
        nf.setEditable(editable);
        return nf;
    }

    private void addInspectorWidget(AbstractWidget widget)
    {
        inspectorWidgets.add(widget);
        inspectorBaseY.put(widget, widget.getY());
        addRenderableWidget(widget);
    }

    private void addInspectorControl(String key, TextField field)
    {
        inspectorFields.put(key, field);
        addInspectorWidget(field);
    }

    private void applyInspectorScroll()
    {
        for(Map.Entry<AbstractWidget, Integer> entry : inspectorBaseY.entrySet())
        {
            AbstractWidget widget = entry.getKey();
            int wy = entry.getValue() - inspectorScroll;
            widget.setY(wy);
            widget.visible = wy >= inspectorViewTop && wy + widget.getHeight() <= inspectorViewBottom;
        }
    }

    private int inspectorBarHeight()
    {
        int viewH = Math.max(1, inspectorViewBottom - inspectorViewTop);
        int contentH = viewH + inspectorMaxScroll;
        return Math.max(16, Math.min(viewH, viewH * viewH / Math.max(1, contentH)));
    }

    private void scrollInspectorToBar(double mouseY)
    {
        int viewH = Math.max(1, inspectorViewBottom - inspectorViewTop);
        int barH = inspectorBarHeight();
        double t = (mouseY - inspectorViewTop - barH / 2D) / Math.max(1, viewH - barH);
        inspectorScroll = Math.clamp((int)Math.round(t * inspectorMaxScroll), 0, inspectorMaxScroll);
        applyInspectorScroll();
    }

    private void syncInspectorValues()
    {
        if(boundTargetId == null)
        {
            return;
        }
        suppressInspectorCallbacks = true;
        try
        {
            if(boundBoxMode)
            {
                TblBox box = ProjectEdits.findBox(session.project(), boundTargetId).orElse(null);
                if(box == null)
                {
                    rebuildInspectorControls(true);
                    return;
                }
                setFieldText("box.name", box.name());
                setNumberValue("box.posX", box.posX());
                setNumberValue("box.posY", box.posY());
                setNumberValue("box.posZ", box.posZ());
                setNumberValue("box.dimX", box.dimX());
                setNumberValue("box.dimY", box.dimY());
                setNumberValue("box.dimZ", box.dimZ());
                setNumberValue("box.expandX", box.expandX());
                setNumberValue("box.expandY", box.expandY());
                setNumberValue("box.expandZ", box.expandZ());
                setNumberValue("box.texOffX", box.texOffX());
                setNumberValue("box.texOffY", box.texOffY());
            }
            else
            {
                TblPart part = ProjectEdits.findPart(session.project(), boundTargetId).orElse(null);
                if(part == null)
                {
                    rebuildInspectorControls(true);
                    return;
                }
                TblProject proj = session.project();
                setFieldText("part.name", part.name());
                setNumberValue("part.rotPX", part.rotPX());
                setNumberValue("part.rotPY", part.rotPY());
                setNumberValue("part.rotPZ", part.rotPZ());
                setNumberValue("part.rotAX", part.rotAX());
                setNumberValue("part.rotAY", part.rotAY());
                setNumberValue("part.rotAZ", part.rotAZ());
                setNumberValue("part.texOffX", part.texOffX());
                setNumberValue("part.texOffY", part.texOffY());
                setNumberValue("part.texW", part.matchProject() ? proj.texWidth() : part.texWidth());
                setNumberValue("part.texH", part.matchProject() ? proj.texHeight() : part.texHeight());
            }
        }
        finally
        {
            suppressInspectorCallbacks = false;
        }
    }

    private void setFieldText(String key, String value)
    {
        TextField tf = inspectorFields.get(key);
        if(tf != null && !tf.isFocused() && !tf.getValue().equals(value))
        {
            tf.setText(value);
        }
    }

    private void setNumberValue(String key, double value)
    {
        TextField tf = inspectorFields.get(key);
        if(tf instanceof NumberField nf && !nf.isFocused())
        {
            nf.setNumber(value);
        }
    }

    // ---- session sync ------------------------------------------------------------------------------------------------

    private void onSessionChanged()
    {
        String currentSel = session.selected();
        if(!Objects.equals(currentSel, lastSelectedId))
        {
            lastSelectedId = currentSel;
            if(session.selectedBox().isPresent())
            {
                inspectorTab = 1;
            }
            else if(session.selectedPart().isPresent())
            {
                inspectorTab = 0;
            }
            if(inspectorTabsWidget != null && inspectorTabsWidget.selected() != inspectorTab)
            {
                inspectorTabsWidget.select(inspectorTab);
            }
        }
        syncAllFromSession();
    }

    private void syncAllFromSession()
    {
        syncOutliner();
        updateOutlinerButtons();
        if(inspectorTabsWidget != null)
        {
            rebuildInspectorControls(false);
        }
    }

    private void syncOutliner()
    {
        if(outliner == null)
        {
            return;
        }
        List<OutlinerNode> nodes = collectOutlinerNodes(session.project());
        outliner.setNodes(nodes, session.selected());
    }

    private void updateOutlinerButtons()
    {
        String sel = session.selected();
        boolean hasSel = sel != null;
        boolean ownerLocked = session.selectedOrOwningPart()
                .map(TblPart::identifier)
                .map(this::isEffectivelyLocked)
                .orElse(false);
        if(addPartButton != null)
        {
            addPartButton.active = !ownerLocked;
        }
        if(addBoxButton != null)
        {
            addBoxButton.active = !ownerLocked;
        }
        if(deleteButton != null)
        {
            deleteButton.active = hasSel && !isEffectivelyLocked(sel);
        }
        if(rootButton != null)
        {
            boolean canRoot = session.selectedPart().isPresent()
                    && !isEffectivelyLocked(sel)
                    && ProjectEdits.parentOf(session.project(), sel).isPresent();
            rootButton.active = canRoot;
        }
    }

    private List<OutlinerNode> collectOutlinerNodes(TblProject project)
    {
        List<OutlinerNode> out = new ArrayList<>();
        for(TblPart part : project.parts())
        {
            appendOutlinerPart(part, null, 0, true, out);
        }
        return List.copyOf(out);
    }

    private void appendOutlinerPart(TblPart part, @Nullable String parentId, int depth, boolean parentVisible, List<OutlinerNode> out)
    {
        boolean visible = parentVisible && part.showModel();
        boolean hasChildren = !part.boxes().isEmpty() || !part.children().isEmpty();
        boolean expanded = !collapsedPartIds.contains(part.identifier());
        out.add(new OutlinerNode(part.identifier(), parentId, true, depth, visible, part.showModel(),
                isLocked(part.identifier()), hasChildren, expanded, part.name()));
        if(expanded)
        {
            for(TblBox box : part.boxes())
            {
                out.add(new OutlinerNode(box.identifier(), part.identifier(), false, depth + 1, visible, true,
                        isLocked(box.identifier()), false, false, box.name()));
            }
            for(TblPart child : part.children())
            {
                appendOutlinerPart(child, part.identifier(), depth + 1, visible, out);
            }
        }
    }

    // ---- inline rename -----------------------------------------------------------------------------------------------

    public void startInlineRename(String id)
    {
        if(outliner == null || isEffectivelyLocked(id))
        {
            if(isEffectivelyLocked(id))
            {
                UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            }
            return;
        }
        cancelInlineRename(false);
        int idx = outliner.indexOf(id);
        if(idx < 0)
        {
            return;
        }
        OutlinerNode node = outliner.items().get(idx);
        int[] bounds = outliner.rowBounds(id);
        if(bounds == null)
        {
            return;
        }
        int offset = outliner.labelStartOffset(node);
        int rightReserve = node.isPart() ? 28 : 15;
        int fx = bounds[0] + offset - 2;
        int fw = Math.max(44, bounds[2] - offset - rightReserve + 2);
        int fy = Math.max(outliner.getY(), Math.min(bounds[1] - 1, outliner.getBottom() - 18));

        renamingId = id;
        renamingField = new TextField(fx, fy, fw, 18, Component.translatable("tabula.editor.outliner.rename"));
        renamingField.setMaxLength(256);
        renamingField.setText(node.name());
        renamingField.onCommit(s -> finishInlineRename(id, s, true));
        addRenderableWidget(renamingField);
        setFocused(renamingField);
    }

    private void finishInlineRename(String id, String nextName, boolean restoreOutlinerFocus)
    {
        if(!Objects.equals(renamingId, id))
        {
            return;
        }
        renamingId = null;
        if(renamingField != null)
        {
            removeWidget(renamingField);
            renamingField = null;
        }
        TblPart part = ProjectEdits.findPart(session.project(), id).orElse(null);
        if(part != null)
        {
            if(!part.name().equals(nextName))
            {
                session.edit("Rename part", pr -> ProjectEdits.updatePart(pr, id, p -> withPartName(p, nextName)));
                session.endMerge();
            }
        }
        else
        {
            TblBox box = ProjectEdits.findBox(session.project(), id).orElse(null);
            if(box != null && !box.name().equals(nextName))
            {
                session.edit("Rename box", pr -> ProjectEdits.updateBox(pr, id, b -> withBoxName(b, nextName)));
                session.endMerge();
            }
        }
        if(restoreOutlinerFocus)
        {
            if(outliner != null)
            {
                setFocused(outliner);
            }
            else
            {
                setFocused(null);
            }
        }
    }

    private void cancelInlineRename(boolean restoreTreeFocus)
    {
        renamingId = null;
        if(renamingField != null)
        {
            TextField old = renamingField;
            renamingField = null;
            removeWidget(old);
            if(getFocused() == old)
            {
                setFocused(restoreTreeFocus && outliner != null ? outliner : null);
            }
        }
    }

    // ---- tree & model edits ------------------------------------------------------------------------------------------

    private void toggleVisibility(String partId)
    {
        session.edit("Toggle visibility", pr -> ProjectEdits.updatePart(pr, partId, p -> new TblPart(
                p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(),
                p.mirror(), !p.showModel(), p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields())));
        session.endMerge();
    }

    private void addPartSafe()
    {
        boolean ownerLocked = session.selectedOrOwningPart()
                .map(TblPart::identifier)
                .map(this::isEffectivelyLocked)
                .orElse(false);
        if(ownerLocked)
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        session.addPart();
    }

    private void addBoxSafe()
    {
        boolean ownerLocked = session.selectedOrOwningPart()
                .map(TblPart::identifier)
                .map(this::isEffectivelyLocked)
                .orElse(false);
        if(ownerLocked)
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        session.addBox();
    }

    private void reparentToRoot(String id)
    {
        if(isEffectivelyLocked(id))
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        if(ProjectEdits.findPart(session.project(), id).isPresent()
                && ProjectEdits.parentOf(session.project(), id).isPresent())
        {
            session.edit("Reparent part", p -> ProjectEdits.reparent(p, id, null));
            session.endMerge();
        }
    }

    private void reparentToNode(String draggedId, String targetId)
    {
        if(draggedId.equals(targetId))
        {
            return;
        }
        if(isEffectivelyLocked(draggedId))
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        TblProject project = session.project();
        String targetPartId = ProjectEdits.findPart(project, targetId).isPresent()
                ? targetId
                : ProjectEdits.parentOf(project, targetId).map(TblPart::identifier).orElse(null);
        if(targetPartId == null)
        {
            return;
        }
        if(isEffectivelyLocked(targetPartId))
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        if(ProjectEdits.findPart(project, draggedId).isPresent())
        {
            if(draggedId.equals(targetPartId))
            {
                return;
            }
            if(ProjectEdits.pathTo(project, targetPartId).stream().anyMatch(p -> p.identifier().equals(draggedId)))
            {
                return;
            }
            session.edit("Reparent part", p -> ProjectEdits.reparent(p, draggedId, targetPartId));
            session.endMerge();
        }
        else if(ProjectEdits.findBox(project, draggedId).isPresent())
        {
            String currentParent = ProjectEdits.parentOf(project, draggedId).map(TblPart::identifier).orElse(null);
            if(targetPartId.equals(currentParent))
            {
                return;
            }
            session.edit("Move box", p -> ProjectEdits.moveBox(p, draggedId, targetPartId));
            session.endMerge();
        }
    }

    private void unparentSelected()
    {
        TblPart part = session.selectedPart().orElse(null);
        if(part != null)
        {
            reparentToRoot(part.identifier());
        }
    }

    private void deleteSelected()
    {
        String sel = session.selected();
        if(sel == null)
        {
            return;
        }
        if(isEffectivelyLocked(sel))
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        session.deleteSelected();
    }

    private void copySelected()
    {
        String sel = session.selected();
        if(sel == null)
        {
            return;
        }
        TblPart part = ProjectEdits.findPart(session.project(), sel).orElse(null);
        if(part != null)
        {
            clipboard = new TabulaProjectIo.ClipboardItem.PartItem(part);
            return;
        }
        TblBox box = ProjectEdits.findBox(session.project(), sel).orElse(null);
        if(box != null)
        {
            clipboard = new TabulaProjectIo.ClipboardItem.BoxItem(box);
        }
    }

    private void pasteClipboard()
    {
        if(clipboard == null)
        {
            return;
        }
        TabulaProjectIo.ClipboardItem item = clipboard;
        String targetParent = session.selectedOrOwningPart().map(TblPart::identifier).orElse(null);
        if(targetParent != null && isEffectivelyLocked(targetParent))
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        String[] pastedId = new String[1];
        session.edit("Paste", p -> {
            ProjectEdits.Result res = TabulaProjectIo.paste(p, item, targetParent, session.random());
            pastedId[0] = res.id();
            return res.project();
        });
        session.endMerge();
        if(pastedId[0] != null)
        {
            session.select(pastedId[0]);
        }
    }

    private void duplicateSelected()
    {
        String sel = session.selected();
        if(sel == null)
        {
            return;
        }
        boolean parentLocked = ProjectEdits.parentOf(session.project(), sel)
                .map(TblPart::identifier)
                .map(this::isEffectivelyLocked)
                .orElse(false);
        if(parentLocked)
        {
            UiToast.show(UiToast.Kind.INFO, Component.translatable("tabula.editor.locked.title"), null);
            return;
        }
        session.duplicateSelected();
    }

    private static Component gizmoModeLabel(EditorViewport.GizmoMode mode)
    {
        return switch(mode)
        {
            case MOVE -> Component.translatable("tabula.editor.gizmo.move");
            case ROTATE -> Component.translatable("tabula.editor.gizmo.rotate");
            case SCALE -> Component.translatable("tabula.editor.gizmo.scale");
        };
    }

    private void cycleGizmoMode()
    {
        EditorViewport.GizmoMode[] modes = EditorViewport.GizmoMode.values();
        setGizmoMode(modes[(viewport.gizmoMode().ordinal() + 1) % modes.length]);
    }

    private void setGizmoMode(EditorViewport.GizmoMode mode)
    {
        viewport.setGizmoMode(mode);
        updateGizmoToolbarState();
    }

    private void updateGizmoToolbarState()
    {
        EditorViewport.GizmoMode active = viewport.gizmoMode();
        for(Map.Entry<EditorViewport.GizmoMode, TextButton> entry : gizmoButtons.entrySet())
        {
            Component label = gizmoModeLabel(entry.getKey());
            entry.getValue().setTooltip(entry.getKey() == active
                    ? Tooltip.create(Component.translatable("tabula.editor.gizmo.active", label))
                    : null);
        }
        if(compactGizmoButton != null)
        {
            Component label = gizmoModeLabel(active);
            compactGizmoButton.setMessage(label);
            compactGizmoButton.setTooltip(Tooltip.create(Component.translatable("tabula.editor.gizmo.active", label)));
        }
    }

    private void commitPartEdit(String partId, String propKey, java.util.function.UnaryOperator<TblPart> updater)
    {
        if(isEffectivelyLocked(partId))
        {
            return;
        }
        TblPart current = ProjectEdits.findPart(session.project(), partId).orElse(null);
        if(current == null)
        {
            return;
        }
        TblPart next = updater.apply(current);
        if(next.equals(current))
        {
            return;
        }
        session.edit("Edit part", p -> ProjectEdits.updatePart(p, partId, updater), "ui:" + partId + ":" + propKey);
    }

    private void commitBoxEdit(String boxId, String propKey, java.util.function.UnaryOperator<TblBox> updater)
    {
        if(isEffectivelyLocked(boxId))
        {
            return;
        }
        TblBox current = ProjectEdits.findBox(session.project(), boxId).orElse(null);
        if(current == null)
        {
            return;
        }
        TblBox next = updater.apply(current);
        if(next.equals(current))
        {
            return;
        }
        session.edit("Edit box", p -> ProjectEdits.updateBox(p, boxId, updater), "ui:" + boxId + ":" + propKey);
    }

    // ---- file / dialog actions ---------------------------------------------------------------------------------------

    private void openMenu(int menuIndex)
    {
        if(menuIndex < 0 || menuIndex >= menuButtons.size())
        {
            return;
        }
        TextButton anchor = menuButtons.get(menuIndex);
        List<MenuPopup.Entry> entries = switch(menuIndex)
        {
            case 0 -> buildFileMenu();
            case 1 -> buildEditMenu();
            case 2 -> buildViewMenu();
            default -> buildToolsMenu();
        };
        minecraft.gui.setScreen(new MenuPopup(
                this, anchor.getMessage(),
                anchor.getX(), anchor.getBottom() + 1,
                entries,
                delta -> openMenu(Math.floorMod(menuIndex + delta, menuButtons.size()))));
    }

    private List<MenuPopup.Entry> buildFileMenu()
    {
        return List.of(
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.new"), "Ctrl+N", null, true, this::onNewProject),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.newHat"), null, null, true, this::onNewHat),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.open"), "Ctrl+O", null, true, this::onOpenProject),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.gui.button.save"), "Ctrl+S", null, true, this::onSave),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.saveAs"), null, null, true, this::onSaveAs),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.exportHats"), null, null, true, this::onExportToHats)
        );
    }

    private List<MenuPopup.Entry> buildEditMenu()
    {
        boolean canUndo = session.history().canUndo();
        boolean canRedo = session.history().canRedo();
        String sel = session.selected();
        boolean hasSel = sel != null;
        boolean unlocked = hasSel && !isEffectivelyLocked(sel);
        boolean ownerLocked = session.selectedOrOwningPart()
                .map(TblPart::identifier)
                .map(this::isEffectivelyLocked)
                .orElse(false);
        boolean parentLocked = hasSel && ProjectEdits.parentOf(session.project(), sel)
                .map(TblPart::identifier)
                .map(this::isEffectivelyLocked)
                .orElse(false);
        return List.of(
                new MenuPopup.Entry.Item(Component.translatable("tabula.gui.button.undo"), "Ctrl+Z", null, canUndo, () -> session.undo()),
                new MenuPopup.Entry.Item(Component.translatable("tabula.gui.button.redo"), "Ctrl+Y", null, canRedo, () -> session.redo()),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.copy"), "Ctrl+C", null, hasSel, this::copySelected),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.paste"), "Ctrl+V", null, clipboard != null && !ownerLocked, this::pasteClipboard),
                new MenuPopup.Entry.Item(Component.translatable("tabula.gui.button.duplicate"), "Ctrl+D", null, hasSel && !parentLocked, this::duplicateSelected),
                new MenuPopup.Entry.Item(Component.translatable("tabula.gui.button.delete"), "Del", null, unlocked, this::deleteSelected)
        );
    }

    private List<MenuPopup.Entry> buildViewMenu()
    {
        EditorViewport.GizmoMode mode = viewport.gizmoMode();
        return List.of(
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.gizmo.move"), "G", mode == EditorViewport.GizmoMode.MOVE, true,
                        () -> setGizmoMode(EditorViewport.GizmoMode.MOVE)),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.gizmo.rotate"), "R", mode == EditorViewport.GizmoMode.ROTATE, true,
                        () -> setGizmoMode(EditorViewport.GizmoMode.ROTATE)),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.gizmo.scale"), "S", mode == EditorViewport.GizmoMode.SCALE, true,
                        () -> setGizmoMode(EditorViewport.GizmoMode.SCALE)),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.front"), "1", null, true,
                        () -> viewport.setView(EditorViewport.View.FRONT)),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.side"), "2", null, true,
                        () -> viewport.setView(EditorViewport.View.SIDE)),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.top"), "3", null, true,
                        () -> viewport.setView(EditorViewport.View.TOP)),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.iso"), "4", null, true,
                        () -> viewport.setView(EditorViewport.View.ISO)),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.grid"), null, viewport.showGrid(), true,
                        () -> viewport.setShowGrid(!viewport.showGrid())),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.hatRef"), null, viewport.showHatReference(), true,
                        () -> viewport.setShowHatReference(!viewport.showHatReference())),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.view.focus"), "F", null, true,
                        () -> viewport.focusSelection())
        );
    }

    private List<MenuPopup.Entry> buildToolsMenu()
    {
        return List.of(
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.projectProps"), null, null, true, this::onEditProject),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.reloadTexture"), null, null, true, this::reloadTexture),
                new MenuPopup.Entry.Separator(),
                new MenuPopup.Entry.Item(Component.translatable("tabula.editor.menu.shortcuts"), "?", null, true, this::openShortcuts)
        );
    }

    public void replaceSession(EditorSession next, boolean hatReference)
    {
        session.removeListener(sessionListener);
        EditorViewport.GizmoMode mode = viewport.gizmoMode();
        boolean grid = viewport.showGrid();
        session = next;
        session.addListener(sessionListener);
        loadedTextureFile = null;
        lockedIds.clear();
        collapsedPartIds.clear();
        lastSelectedId = null;

        viewport.close();
        viewport = new EditorViewport(viewport.getX(), viewport.getY(), viewport.getWidth(), viewport.getHeight(), session);
        viewport.setLockCheck(this::isEffectivelyLocked);
        viewport.setGizmoMode(mode);
        viewport.setShowGrid(grid);
        viewport.setShowHatReference(hatReference);
        rebuildWidgets();
    }

    public void onNewProject()
    {
        confirmDiscardThen(() -> minecraft.gui.setScreen(new TabulaProjectPropsScreen(
                this, false, null, res -> {
                    TblProject next = new TblProject(
                            res.author(), TblProject.PROJ_VERSION, res.notes(),
                            res.scaleX(), res.scaleY(), res.scaleZ(), res.texWidth(), res.texHeight(),
                            null, null, List.of(), 0,
                            ProjectEdits.newIdentifier(new SecureRandom()), res.name(), null, Map.of());
                    replaceSession(new EditorSession(next, null), false);
                })));
    }

    public void onEditProject()
    {
        commitFocusedField();
        session.endMerge();
        minecraft.gui.setScreen(new TabulaProjectPropsScreen(
                this, true, session.project(), res -> {
                    session.edit("Edit project", p -> new TblProject(
                            res.author(), p.projVersion(), res.notes(),
                            res.scaleX(), res.scaleY(), res.scaleZ(), res.texWidth(), res.texHeight(),
                            p.textureFile(), p.textureFileMd5(), p.parts(), p.partCountProjectLife(),
                            p.identifier(), res.name(), p.texture(), p.unknownFields()));
                    session.endMerge();
                }));
    }

    public void onNewHat()
    {
        confirmDiscardThen(() -> {
            try
            {
                TblProject hat = TabulaProjectIo.loadHatTemplate();
                replaceSession(new EditorSession(hat, null), true);
            }
            catch(IOException e)
            {
                showErrorToast("tabula.gui.popup.openFailed", e);
            }
        });
    }

    public void onOpenProject()
    {
        confirmDiscardThen(() -> minecraft.gui.setScreen(new TabulaFileBrowserScreen(
                this,
                Component.translatable("tabula.gui.window.openProject"),
                TabulaPaths.projectsDir(),
                ".tbl",
                Component.literal("tabula/projects/"),
                Component.translatable("tabula.gui.button.open"),
                null,
                false,
                (file, flag) -> openProjectFile(file))));
    }

    public void openProjectFile(Path file)
    {
        try
        {
            replaceSession(EditorSession.open(file), viewport.showHatReference());
        }
        catch(IOException e)
        {
            showErrorToast("tabula.gui.popup.openFailed", e);
        }
    }

    public void onSave()
    {
        commitFocusedField();
        session.endMerge();
        Path currentFile = session.file();
        if(currentFile != null)
        {
            saveToPath(currentFile);
        }
        else
        {
            onSaveAs();
        }
    }

    public void onSaveAs()
    {
        commitFocusedField();
        session.endMerge();
        Path existing = session.file();
        String suggested = existing != null
                ? TabulaPaths.stripExtension(existing.getFileName().toString(), ".tbl")
                : TabulaPaths.sanitizeSuggestedName(session.project().name(), "model");
        minecraft.gui.setScreen(new TabulaNamePromptScreen(
                this,
                Component.translatable("tabula.gui.window.saveAs"),
                Component.translatable("tabula.gui.prompt.saveAs"),
                suggested,
                Component.translatable("tabula.gui.button.save"),
                rawName -> {
                    Path target = TabulaPaths.projectsDir().resolve(TabulaPaths.ensureExtension(rawName, ".tbl"));
                    if(Files.exists(target))
                    {
                        minecraft.gui.setScreen(new ConfirmDialog(
                                this,
                                Component.translatable("tabula.gui.popup.overwriteTitle"),
                                Component.translatable("tabula.gui.popup.overwriteBody", target.getFileName().toString()),
                                Component.translatable("tabula.gui.button.save"),
                                false,
                                ok -> {
                                    if(ok) saveToPath(target);
                                }));
                    }
                    else
                    {
                        saveToPath(target);
                    }
                }));
    }

    private void saveToPath(Path target)
    {
        try
        {
            Files.createDirectories(target.getParent());
            session.save(target);
            UiToast.show(UiToast.Kind.SUCCESS, Component.translatable("tabula.editor.toast.saved"),
                    Component.literal(target.getFileName().toString()));
        }
        catch(IOException e)
        {
            showErrorToast("tabula.gui.popup.saveFailed", e);
        }
    }

    public void onExportToHats()
    {
        commitFocusedField();
        session.endMerge();
        Path existing = session.file();
        String suggested = existing != null
                ? TabulaPaths.stripExtension(existing.getFileName().toString(), ".tbl")
                : TabulaPaths.sanitizeSuggestedName(session.project().name(), "hat");
        minecraft.gui.setScreen(new TabulaNamePromptScreen(
                this,
                Component.translatable("tabula.gui.window.exportHats"),
                Component.translatable("tabula.gui.prompt.exportHats"),
                suggested,
                Component.translatable("tabula.gui.button.export"),
                rawName -> {
                    String hatName = TabulaPaths.stripExtension(rawName.trim(), ".tbl");
                    if(!TabulaPaths.isValidFileName(hatName))
                    {
                        UiToast.show(UiToast.Kind.ERROR, Component.translatable("tabula.gui.popup.error"),
                                Component.translatable("tabula.gui.error.invalidFilename"));
                        return;
                    }
                    Path target = TabulaPaths.hatsDir().resolve(hatName + ".tbl");
                    if(Files.exists(target))
                    {
                        minecraft.gui.setScreen(new ConfirmDialog(
                                this,
                                Component.translatable("tabula.gui.popup.overwriteTitle"),
                                Component.translatable("tabula.gui.popup.overwriteBody", target.getFileName().toString()),
                                Component.translatable("tabula.gui.button.export"),
                                false,
                                ok -> {
                                    if(ok) exportHatToPath(target);
                                }));
                    }
                    else
                    {
                        exportHatToPath(target);
                    }
                }));
    }

    private void exportHatToPath(Path target)
    {
        try
        {
            TabulaProjectIo.exportHatToPath(session.project(), target);
            UiToast.show(UiToast.Kind.SUCCESS, Component.translatable("tabula.gui.popup.exportedTitle"),
                    Component.translatable("tabula.gui.popup.exportedBody", target.getFileName().toString()));
        }
        catch(IOException e)
        {
            showErrorToast("tabula.gui.popup.exportFailed", e);
        }
    }

    public void openLoadTexture()
    {
        minecraft.gui.setScreen(new TabulaFileBrowserScreen(
                this,
                Component.translatable("tabula.gui.window.loadTexture"),
                TabulaPaths.texturesDir(),
                ".png",
                Component.literal("tabula/textures/"),
                Component.translatable("tabula.gui.texture.load"),
                Component.translatable("tabula.gui.texture.updateDims"),
                true,
                this::loadTextureFile));
    }

    public void loadTextureFile(Path file, boolean updateDims)
    {
        try
        {
            TabulaProjectIo.LoadedTexture loaded = TabulaProjectIo.loadTexture(file);
            loadedTextureFile = file;
            loadedUpdateDims = updateDims;
            session.edit("Load texture", p -> new TblProject(
                    p.author(), p.projVersion(), p.notes(), p.scaleX(), p.scaleY(), p.scaleZ(),
                    updateDims ? loaded.width() : p.texWidth(), updateDims ? loaded.height() : p.texHeight(),
                    loaded.fileName(), loaded.md5(), p.parts(), p.partCountProjectLife(),
                    p.identifier(), p.name(), loaded.texture(), p.unknownFields()));
            session.endMerge();
            rebuildWidgets();
        }
        catch(IOException e)
        {
            showErrorToast("tabula.gui.popup.error", e);
        }
    }

    private void reloadTexture()
    {
        if(loadedTextureFile != null)
        {
            loadTextureFile(loadedTextureFile, loadedUpdateDims);
            return;
        }
        String existingName = session.project().textureFile();
        if(existingName != null && !existingName.isBlank())
        {
            Path candidate = TabulaPaths.texturesDir().resolve(Path.of(existingName).getFileName());
            if(Files.isRegularFile(candidate))
            {
                loadTextureFile(candidate, false);
                return;
            }
        }
        UiToast.show(UiToast.Kind.ERROR, Component.translatable("tabula.gui.popup.error"),
                Component.translatable("tabula.gui.texture.noReloadFile"));
    }

    private void clearTexture()
    {
        loadedTextureFile = null;
        if(session.project().texture() == null && session.project().textureFile() == null)
        {
            return;
        }
        session.edit("Clear texture", p -> new TblProject(
                p.author(), p.projVersion(), p.notes(), p.scaleX(), p.scaleY(), p.scaleZ(),
                p.texWidth(), p.texHeight(), null, null, p.parts(), p.partCountProjectLife(),
                p.identifier(), p.name(), null, p.unknownFields()));
        session.endMerge();
    }

    public void openShortcuts()
    {
        if(!(minecraft.gui.screen() instanceof TabulaShortcutsScreen))
        {
            minecraft.gui.setScreen(new TabulaShortcutsScreen(this));
        }
    }

    private void confirmDiscardThen(Runnable action)
    {
        commitFocusedField();
        session.endMerge();
        if(!session.isDirty())
        {
            action.run();
            return;
        }
        minecraft.gui.setScreen(new ConfirmDialog(
                this,
                Component.translatable("tabula.gui.popup.unsavedTitle"),
                Component.translatable("tabula.editor.dialog.discardBody"),
                Component.translatable("tabula.editor.dialog.discardConfirm"),
                true,
                ok -> {
                    if(ok) action.run();
                }));
    }

    @Override
    public void onClose()
    {
        if(renamingField != null)
        {
            cancelInlineRename(true);
            return;
        }
        confirmDiscardThen(() -> minecraft.gui.setScreen(lastScreen));
    }

    @Override
    public void removed()
    {
        session.removeListener(sessionListener);
        textureModel.close();
        viewport.close(); //the model rebakes on the next frame if this screen comes back from a dialog
        super.removed();
    }

    // ---- focus & input -----------------------------------------------------------------------------------------------

    private void commitFocusedField()
    {
        if(getFocused() instanceof EditBox eb)
        {
            if(eb == renamingField && renamingId != null)
            {
                finishInlineRename(renamingId, renamingField.getValue(), false);
                super.setFocused(null);
            }
            else
            {
                setFocused(null);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(getFocused() instanceof EditBox eb && eb != renamingField && !eb.isMouseOver(event.x(), event.y()))
        {
            setFocused(null);
        }
        if(renamingField != null && renamingField.isMouseOver(event.x(), event.y()))
        {
            if(renamingField.mouseClicked(event, doubleClick))
            {
                super.setFocused(renamingField);
                if(event.button() == InputConstants.MOUSE_BUTTON_LEFT)
                {
                    setDragging(true);
                }
                return true;
            }
        }
        if(inspectorMaxScroll > 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && event.x() >= inspectorRect.right() - VirtualGrid.SCROLLBAR_W - 2
                && event.x() < inspectorRect.right()
                && event.y() >= inspectorViewTop && event.y() < inspectorViewBottom)
        {
            inspectorDraggingBar = true;
            scrollInspectorToBar(event.y());
            return true;
        }
        boolean hadRename = renamingField != null;
        suppressInlineRenameBlurCommit = !hadRename;
        boolean handled;
        try
        {
            handled = super.mouseClicked(event, doubleClick);
        }
        finally
        {
            suppressInlineRenameBlurCommit = false;
        }
        if(!hadRename && renamingField != null && getFocused() != renamingField)
        {
            super.setFocused(renamingField);
        }
        return handled;
    }

    /** Vanilla only forwards left-button drags; the viewport also orbits (right) and pans (middle). */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if(inspectorDraggingBar)
        {
            scrollInspectorToBar(event.y());
            return true;
        }
        if(viewport.capturing())
        {
            return viewport.mouseDragged(event, dx, dy);
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if(inspectorDraggingBar)
        {
            inspectorDraggingBar = false;
            setDragging(false);
            return true;
        }
        if(viewport.capturing())
        {
            viewport.mouseReleased(event);
            setDragging(false);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(super.mouseScrolled(mouseX, mouseY, scrollX, scrollY))
        {
            return true;
        }
        if(inspectorMaxScroll > 0 && inspectorRect.width() > 0
                && mouseX >= inspectorRect.left() && mouseX < inspectorRect.right()
                && mouseY >= inspectorViewTop && mouseY < inspectorViewBottom)
        {
            inspectorScroll = Math.clamp(inspectorScroll - (int)Math.round(scrollY * 16D), 0, inspectorMaxScroll);
            applyInspectorScroll();
            return true;
        }
        return false;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused)
    {
        GuiEventListener prev = getFocused();
        if(suppressInlineRenameBlurCommit && renamingField != null && prev == renamingField && focused != renamingField)
        {
            return;
        }
        if(prev == renamingField && renamingField != null && renamingId != null
                && !suppressInlineRenameBlurCommit && focused != renamingField)
        {
            finishInlineRename(renamingId, renamingField.getValue(), false);
        }
        if(focused instanceof AbstractWidget w && inspectorBaseY.containsKey(w))
        {
            int baseY = inspectorBaseY.get(w);
            if(baseY - inspectorScroll < inspectorViewTop)
            {
                inspectorScroll = Math.clamp(baseY - inspectorViewTop, 0, inspectorMaxScroll);
                applyInspectorScroll();
            }
            else if(baseY + w.getHeight() - inspectorScroll > inspectorViewBottom)
            {
                inspectorScroll = Math.clamp(baseY + w.getHeight() - inspectorViewBottom, 0, inspectorMaxScroll);
                applyInspectorScroll();
            }
        }
        super.setFocused(focused);
        if(prev instanceof EditBox && focused != prev)
        {
            session.endMerge();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(renamingField != null)
        {
            if(event.isEscape())
            {
                cancelInlineRename(true);
                return true;
            }
            return super.keyPressed(event);
        }

        if(getFocused() instanceof EditBox)
        {
            return super.keyPressed(event);
        }

        boolean ctrl = event.hasControlDownWithQuirk() || shortcutModifierDown();
        boolean shift = event.hasShiftDown() || minecraft.hasShiftDown();
        int key = event.key();

        if(ctrl)
        {
            if(key == InputConstants.KEY_Z)
            {
                if(shift) session.redo();
                else session.undo();
                return true;
            }
            if(key == InputConstants.KEY_Y)
            {
                session.redo();
                return true;
            }
            if(key == InputConstants.KEY_C)
            {
                copySelected();
                return true;
            }
            if(key == InputConstants.KEY_V)
            {
                pasteClipboard();
                return true;
            }
            if(key == InputConstants.KEY_D)
            {
                duplicateSelected();
                return true;
            }
            if(key == InputConstants.KEY_S)
            {
                if(shift) onSaveAs();
                else onSave();
                return true;
            }
            if(key == InputConstants.KEY_O)
            {
                onOpenProject();
                return true;
            }
            if(key == InputConstants.KEY_N)
            {
                onNewProject();
                return true;
            }
            return super.keyPressed(event);
        }

        if(key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE)
        {
            if(session.selected() != null)
            {
                deleteSelected();
                return true;
            }
        }
        if(!event.hasAltDown())
        {
            if(key == InputConstants.KEY_F2 && session.selected() != null)
            {
                String sel = session.selected();
                if(!wideMode && narrowTab != 1)
                {
                    narrowTab = 1;
                    rebuildWidgets();
                }
                startInlineRename(sel);
                return true;
            }
            if(key == InputConstants.KEY_G)
            {
                setGizmoMode(EditorViewport.GizmoMode.MOVE);
                return true;
            }
            if(key == InputConstants.KEY_R)
            {
                setGizmoMode(EditorViewport.GizmoMode.ROTATE);
                return true;
            }
            if(key == InputConstants.KEY_S)
            {
                setGizmoMode(EditorViewport.GizmoMode.SCALE);
                return true;
            }
            if(key == InputConstants.KEY_F)
            {
                viewport.focusSelection();
                return true;
            }
            if(key == InputConstants.KEY_1)
            {
                viewport.setView(EditorViewport.View.FRONT);
                return true;
            }
            if(key == InputConstants.KEY_2)
            {
                viewport.setView(EditorViewport.View.SIDE);
                return true;
            }
            if(key == InputConstants.KEY_3)
            {
                viewport.setView(EditorViewport.View.TOP);
                return true;
            }
            if(key == InputConstants.KEY_4)
            {
                viewport.setView(EditorViewport.View.ISO);
                return true;
            }
            if(key == InputConstants.KEY_SLASH && shift)
            {
                openShortcuts();
                return true;
            }
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        if(renamingField != null || getFocused() instanceof EditBox)
        {
            return super.charTyped(event);
        }
        if(event.codepoint() == '?')
        {
            openShortcuts();
            return true;
        }
        return super.charTyped(event);
    }

    private static boolean shortcutModifierDown()
    {
        return InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY
                ? InputConstants.isKeyDown(InputConstants.KEY_LGUI) || InputConstants.isKeyDown(InputConstants.KEY_RGUI)
                : InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
    }

    // ---- rendering ---------------------------------------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(g, mouseX, mouseY, a);
        UiTokens t = UiTheme.tokens();

        if(titleW > 12)
        {
            String name = session.project().name().isEmpty() ? "Untitled" : session.project().name();
            String dirty = session.isDirty() ? "*" : "";
            String modeSuffix = width < 640 && compactGizmoButton == null ? " [" + viewport.gizmoMode().name().charAt(0) + "]" : "";
            UiDraw.label(g, Component.literal(name + dirty + modeSuffix), titleX, (TOOLBAR_H - 8) / 2, titleW, t.textPrimary(), mouseX, mouseY);
        }

        if(!inspectorLabels.isEmpty() && inspectorRect.width() > 0 && inspectorViewBottom > inspectorViewTop)
        {
            g.enableScissor(inspectorRect.left(), inspectorViewTop, inspectorRect.right(), inspectorViewBottom);
            for(SectionLabel label : inspectorLabels)
            {
                int ly = label.y() - inspectorScroll;
                if(ly + UiTokens.LINE_HEIGHT >= inspectorViewTop && ly <= inspectorViewBottom)
                {
                    UiDraw.label(g, label.text(), label.x(), ly, label.width(), t.textSecondary(), mouseX, mouseY);
                }
            }
            g.disableScissor();
        }
        if(inspectorMaxScroll > 0 && inspectorViewBottom > inspectorViewTop)
        {
            int bx = inspectorRect.right() - VirtualGrid.SCROLLBAR_W;
            int viewH = inspectorViewBottom - inspectorViewTop;
            int barH = inspectorBarHeight();
            int by = inspectorViewTop + Math.round((viewH - barH) * (inspectorScroll / (float)inspectorMaxScroll));
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Cobble.SCROLLER_BACKGROUND, bx, inspectorViewTop, VirtualGrid.SCROLLBAR_W, viewH);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Cobble.SCROLLER, bx, by, VirtualGrid.SCROLLBAR_W, barH);
        }

        if(textureCanvasRect.width() > 0 && textureCanvasRect.height() > 0)
        {
            renderTextureCanvas(g, textureCanvasRect);
        }
    }

    private void renderTextureCanvas(GuiGraphicsExtractor g, ScreenRectangle rect)
    {
        UiTokens t = UiTheme.tokens();
        UiDraw.sunken(g, rect.left(), rect.top(), rect.width(), rect.height(), t.slot());

        TblProject project = session.project();
        int texW = Math.max(1, project.texWidth());
        int texH = Math.max(1, project.texHeight());
        int innerX = rect.left() + 1;
        int innerY = rect.top() + 1;
        int innerW = Math.max(1, rect.width() - 2);
        int innerH = Math.max(1, rect.height() - 2);

        double scale = Math.min(innerW / (double)texW, innerH / (double)texH);
        double w1 = texW * scale;
        double h1 = texH * scale;
        double offX = innerX + (innerW - w1) / 2D;
        double offY = innerY + (innerH - h1) / 2D;

        UiDraw.rect(g, (int)Math.floor(offX), (int)Math.floor(offY),
                Math.max(1, (int)Math.ceil(w1)), Math.max(1, (int)Math.ceil(h1)), 0, t.surfaceRaised());

        if(project.texture() != null)
        {
            textureModel.update(project);
            Identifier texId = textureModel.texture();
            if(texId != null)
            {
                RenderHelper.draw(g, texId, offX, offY, w1, h1, 0D);
            }
        }

        String selectedId = session.selected();
        g.enableScissor((int)Math.floor(offX), (int)Math.floor(offY),
                (int)Math.ceil(offX + w1), (int)Math.ceil(offY + h1));
        for(TblPart part : project.parts())
        {
            drawPartUvs(g, project, part, selectedId, offX, offY, w1, h1, t);
        }
        g.disableScissor();
    }

    private static void drawPartUvs(GuiGraphicsExtractor g, TblProject project, TblPart part,
            @Nullable String selectedId, double offX, double offY, double w1, double h1, UiTokens t)
    {
        int partTexW = Math.max(1, part.matchProject() ? project.texWidth() : part.texWidth());
        int partTexH = Math.max(1, part.matchProject() ? project.texHeight() : part.texHeight());
        double ratioX = w1 / (double)partTexW;
        double ratioY = h1 / (double)partTexH;
        boolean partSelected = part.identifier().equals(selectedId);

        for(TblBox box : part.boxes())
        {
            boolean boxSelected = partSelected || box.identifier().equals(selectedId);
            int alpha = boxSelected ? 150 : 45;
            double u = part.texOffX() + box.texOffX();
            double v = part.texOffY() + box.texOffY();
            double dx = Math.max(0D, box.dimX());
            double dy = Math.max(0D, box.dimY());
            double dz = Math.max(0D, box.dimZ());

            uvFace(g, offX + u * ratioX, offY + (v + dz) * ratioY, dz * ratioX, dy * ratioY,
                    ARGB.color(alpha, Cobble.FMT_AQUA & 0xFFFFFF), boxSelected ? t.focusRing() : 0);
            uvFace(g, offX + (u + dz) * ratioX, offY + (v + dz) * ratioY, dx * ratioX, dy * ratioY,
                    ARGB.color(alpha, Cobble.FMT_RED & 0xFFFFFF), boxSelected ? t.focusRing() : 0);
            uvFace(g, offX + (u + dz + dx) * ratioX, offY + (v + dz) * ratioY, dz * ratioX, dy * ratioY,
                    ARGB.color(alpha, t.rarityColor(2) & 0xFFFFFF), boxSelected ? t.focusRing() : 0);
            uvFace(g, offX + (u + dz * 2D + dx) * ratioX, offY + (v + dz) * ratioY, dx * ratioX, dy * ratioY,
                    ARGB.color(alpha, t.rarityColor(4) & 0xFFFFFF), boxSelected ? t.focusRing() : 0);
            uvFace(g, offX + (u + dz) * ratioX, offY + v * ratioY, dx * ratioX, dz * ratioY,
                    ARGB.color(alpha, t.success() & 0xFFFFFF), boxSelected ? t.focusRing() : 0);
            uvFace(g, offX + (u + dz + dx) * ratioX, offY + v * ratioY, dx * ratioX, dz * ratioY,
                    ARGB.color(alpha, t.accent() & 0xFFFFFF), boxSelected ? t.focusRing() : 0);
        }

        for(TblPart child : part.children())
        {
            drawPartUvs(g, project, child, selectedId, offX, offY, w1, h1, t);
        }
    }

    private static void uvFace(GuiGraphicsExtractor g, double x, double y, double w, double h, int fill, int outline)
    {
        if(w <= 0D || h <= 0D)
        {
            return;
        }
        int ix = (int)Math.round(x);
        int iy = (int)Math.round(y);
        int iw = Math.max(1, (int)Math.round(w));
        int ih = Math.max(1, (int)Math.round(h));
        g.fill(ix, iy, ix + iw, iy + ih, fill);
        if(outline != 0 && iw >= 2 && ih >= 2)
        {
            g.outline(ix, iy, iw, ih, outline);
        }
    }

    private static void showErrorToast(String titleKey, IOException e)
    {
        String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
        UiToast.show(UiToast.Kind.ERROR, Component.translatable(titleKey), Component.literal(msg));
    }

    // ---- immutable record updaters -----------------------------------------------------------------------------------

    private static TblPart withPartName(TblPart p, String name)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                p.boxes(), p.children(), p.identifier(), name, p.unknownFields());
    }

    private static TblPart withPartPivot(TblPart p, float x, float y, float z)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                x, y, z, p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
    }

    private static TblPart withPartRot(TblPart p, float x, float y, float z)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                p.rotPX(), p.rotPY(), p.rotPZ(), x, y, z, p.mirror(), p.showModel(),
                p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
    }

    private static TblPart withPartUv(TblPart p, int u, int v)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), u, v,
                p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
    }

    private static TblPart withPartMirror(TblPart p, boolean mirror)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), p.matchProject(), p.texOffX(), p.texOffY(),
                p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), mirror, p.showModel(),
                p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
    }

    private static TblPart withPartTex(TblPart p, int w, int h)
    {
        return new TblPart(p.notes(), w, h, p.matchProject(), p.texOffX(), p.texOffY(),
                p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
    }

    private static TblPart withPartMatch(TblPart p, boolean match)
    {
        return new TblPart(p.notes(), p.texWidth(), p.texHeight(), match, p.texOffX(), p.texOffY(),
                p.rotPX(), p.rotPY(), p.rotPZ(), p.rotAX(), p.rotAY(), p.rotAZ(), p.mirror(), p.showModel(),
                p.boxes(), p.children(), p.identifier(), p.name(), p.unknownFields());
    }

    private static TblBox withBoxName(TblBox b, String name)
    {
        return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                b.identifier(), name, b.unknownFields());
    }

    private static TblBox withBoxPos(TblBox b, float x, float y, float z)
    {
        return new TblBox(x, y, z, b.dimX(), b.dimY(), b.dimZ(),
                b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                b.identifier(), b.name(), b.unknownFields());
    }

    private static TblBox withBoxDim(TblBox b, float x, float y, float z)
    {
        return new TblBox(b.posX(), b.posY(), b.posZ(), x, y, z,
                b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                b.identifier(), b.name(), b.unknownFields());
    }

    private static TblBox withBoxExpand(TblBox b, float x, float y, float z)
    {
        return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                x, y, z, b.texOffX(), b.texOffY(),
                b.identifier(), b.name(), b.unknownFields());
    }

    private static TblBox withBoxUv(TblBox b, int u, int v)
    {
        return new TblBox(b.posX(), b.posY(), b.posZ(), b.dimX(), b.dimY(), b.dimZ(),
                b.expandX(), b.expandY(), b.expandZ(), u, v,
                b.identifier(), b.name(), b.unknownFields());
    }
}
