/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Docked Texture panel (TAB-05): shows the project texture and selected/all box UV nets, and lets the user
 * Load (from tabula/textures/*.png up to 4096x4096), Reload, or Clear the project's embedded texture.
 */
package ichunport.tabula.client.gui.window;

import com.mojang.blaze3d.platform.NativeImage;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewPopup;
import ichunport.ichunutil.client.render.RenderHelper;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.editor.TabulaPaths;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblTexture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@SuppressWarnings("unchecked")
public class WindowTexture extends Window<WorkspaceTabula, WindowTexture.ViewTexture>
{
    public static final String ID_WINDOW = "tabula_window_texture";
    public static final String ID_CANVAS = "tabula_tex_canvas";
    public static final String ID_STATUS = "tabula_tex_status";
    public static final String ID_BTN_LOAD = "tabula_tex_load";
    public static final String ID_BTN_RELOAD = "tabula_tex_reload";
    public static final String ID_BTN_CLEAR = "tabula_tex_clear";
    public static final int MAX_TEXTURE_PIXELS = 4096;

    @SuppressWarnings("this-escape")
    public WindowTexture(@NotNull WorkspaceTabula parent)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewTexture(this));
        size(116, 90);
        disableUndocking();
        disableDrag();
    }

    public static class ViewTexture extends View<WindowTexture>
    {
        private final ElementTextWrapper statusLabel;
        private EditorSession session;
        private final Runnable sessionListener = this::updateStatus;
        @Nullable
        private Path loadedTextureFile;
        private boolean loadedUpdateDims = true;
        private boolean initialized;

        @SuppressWarnings("this-escape")
        public ViewTexture(@NotNull WindowTexture parent)
        {
            super(parent, "tabula.gui.window.texture");
            WorkspaceTabula workspace = parent.parent;
            this.session = workspace.session();

            int bottomHeight = 29;

            ElementProjectTexture canvas = new ElementProjectTexture(this, workspace);
            canvas.setId(ID_CANVAS);
            canvas.setConstraint(new Constraint(canvas)
                    .top(this, Constraint.Property.Type.TOP, 1)
                    .left(this, Constraint.Property.Type.LEFT, 1)
                    .right(this, Constraint.Property.Type.RIGHT, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, bottomHeight));
            elements.add(canvas);

            statusLabel = new ElementTextWrapper(this)
            {
                @Override
                public int getMinWidth()
                {
                    return 4;
                }
            };
            statusLabel.setId(ID_STATUS);
            statusLabel.setNoWrap().setText("");
            statusLabel.setSize(104, 11);
            statusLabel.setConstraint(new Constraint(statusLabel)
                    .left(this, Constraint.Property.Type.LEFT, 2)
                    .right(this, Constraint.Property.Type.RIGHT, 2)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 16));
            elements.add(statusLabel);

            ElementButton loadBtn = new ElementButton(this, "tabula.gui.texture.load", (b, mx, my) -> openLoadBrowser());
            loadBtn.setTooltip(I18n.get("tabula.gui.texture.load.tooltip"));
            loadBtn.setId(ID_BTN_LOAD);
            loadBtn.setSize(31, 14);
            loadBtn.setConstraint(new Constraint(loadBtn)
                    .left(this, Constraint.Property.Type.LEFT, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(loadBtn);

            ElementButton reloadBtn = new ElementButton(this, "tabula.gui.texture.reload", (b, mx, my) -> reloadTexture());
            reloadBtn.setTooltip(I18n.get("tabula.gui.texture.reload.tooltip"));
            reloadBtn.setId(ID_BTN_RELOAD);
            reloadBtn.setSize(41, 14);
            reloadBtn.setConstraint(new Constraint(reloadBtn)
                    .left(loadBtn, Constraint.Property.Type.RIGHT, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(reloadBtn);

            ElementButton clearBtn = new ElementButton(this, "tabula.gui.texture.clear", (b, mx, my) -> clearTexture());
            clearBtn.setTooltip(I18n.get("tabula.gui.texture.clear.tooltip"));
            clearBtn.setId(ID_BTN_CLEAR);
            clearBtn.setSize(32, 14);
            clearBtn.setConstraint(new Constraint(clearBtn)
                    .left(reloadBtn, Constraint.Property.Type.RIGHT, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(clearBtn);

            session.addListener(sessionListener);
            workspace.addSessionListener(this::rebindSession);
        }

        @Override
        public void init()
        {
            super.init();
            initialized = true;
            updateStatus();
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

        private void rebindSession(EditorSession next)
        {
            session.removeListener(sessionListener);
            session = next;
            loadedTextureFile = null;
            session.addListener(sessionListener);
            updateStatus();
        }

        private void openLoadBrowser()
        {
            WorkspaceTabula workspace = parent.parent;
            WindowFileBrowser.open(
                    workspace,
                    "tabula.gui.window.loadTexture",
                    TabulaPaths.texturesDir(),
                    ".png",
                    "tabula/textures/",
                    "tabula.gui.texture.load",
                    "tabula.gui.texture.updateDims",
                    true,
                    this::loadTextureFile
            );
        }

        public void loadTextureFile(Path file, boolean updateDims)
        {
            WorkspaceTabula workspace = parent.parent;
            byte[] bytes;
            try
            {
                bytes = Files.readAllBytes(file);
            }
            catch(IOException e)
            {
                String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
                ViewPopup.popup(workspace, 270, 124, "tabula.gui.popup.error", null, msg);
                return;
            }

            int width;
            int height;
            try(NativeImage image = NativeImage.read(bytes))
            {
                width = image.getWidth();
                height = image.getHeight();
            }
            catch(IOException | RuntimeException e)
            {
                ViewPopup.popup(workspace, 270, 124, "tabula.gui.popup.error", null,
                        I18n.get("tabula.gui.error.invalidTexture", file.getFileName().toString()));
                return;
            }

            if(width <= 0 || height <= 0 || width > MAX_TEXTURE_PIXELS || height > MAX_TEXTURE_PIXELS)
            {
                ViewPopup.popup(workspace, 270, 124, "tabula.gui.popup.error", null,
                        I18n.get("tabula.gui.error.textureTooLarge", width, height, MAX_TEXTURE_PIXELS));
                return;
            }

            String md5 = md5Hex(bytes);
            TblTexture texture = new TblTexture(bytes, width, height);
            loadedTextureFile = file;
            loadedUpdateDims = updateDims;
            String fileName = file.getFileName().toString();
            session.edit("Load texture", p -> new TblProject(
                    p.author(), p.projVersion(), p.notes(), p.scaleX(), p.scaleY(), p.scaleZ(),
                    updateDims ? width : p.texWidth(), updateDims ? height : p.texHeight(),
                    fileName, md5, p.parts(), p.partCountProjectLife(), p.identifier(), p.name(), texture, p.unknownFields()
            ));
            session.endMerge();
            updateStatus();
        }

        private void reloadTexture()
        {
            WorkspaceTabula workspace = parent.parent;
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
            ViewPopup.popup(workspace, 270, 124, "tabula.gui.popup.error", null, I18n.get("tabula.gui.texture.noReloadFile"));
        }

        private void clearTexture()
        {
            loadedTextureFile = null;
            if(session.project().texture() == null && session.project().textureFile() == null)
            {
                updateStatus();
                return;
            }
            session.edit("Clear texture", p -> new TblProject(
                    p.author(), p.projVersion(), p.notes(), p.scaleX(), p.scaleY(), p.scaleZ(),
                    p.texWidth(), p.texHeight(), null, null, p.parts(), p.partCountProjectLife(),
                    p.identifier(), p.name(), null, p.unknownFields()
            ));
            session.endMerge();
            updateStatus();
        }

        private void updateStatus()
        {
            if(!initialized)
            {
                return;
            }
            TblProject project = session.project();
            String label;
            if(loadedTextureFile != null && project.texture() != null)
            {
                label = loadedTextureFile.getFileName().toString();
            }
            else if(project.textureFile() != null && !project.textureFile().isBlank())
            {
                label = project.textureFile();
            }
            else if(project.texture() != null)
            {
                label = I18n.get("tabula.gui.texture.embedded");
            }
            else
            {
                label = I18n.get("tabula.gui.texture.none");
            }
            statusLabel.setText(label);
            statusLabel.init();
        }

        private static String md5Hex(byte[] bytes)
        {
            try
            {
                return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(bytes));
            }
            catch(NoSuchAlgorithmException e)
            {
                throw new AssertionError("MD5 unavailable", e);
            }
        }
    }

    public static class ElementProjectTexture extends Element<ViewTexture>
    {
        private final WorkspaceTabula workspace;

        public ElementProjectTexture(@NotNull ViewTexture parent, WorkspaceTabula workspace)
        {
            super(parent);
            this.workspace = workspace;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
        {
            EditorSession session = workspace.session();
            TblProject project = session.project();
            int texW = Math.max(1, project.texWidth());
            int texH = Math.max(1, project.texHeight());

            double max = Math.min(width / (double)texW, height / (double)texH);
            double w1 = texW * max;
            double h1 = texH * max;
            double offX = getLeft() + (width - w1) / 2D;
            double offY = getTop() + (height - h1) / 2D;

            RenderHelper.drawColour(graphics, 200, 200, 200, 255, offX, offY, w1, h1, 0D);

            if(project.texture() != null)
            {
                workspace.viewport().model.update(project);
                Identifier texId = workspace.viewport().model.texture();
                if(texId != null)
                {
                    RenderHelper.draw(graphics, texId, offX, offY, w1, h1, 0D);
                }
            }

            String selectedId = session.selected();
            RenderHelper.startGlScissor(graphics, (int)Math.floor(offX), (int)Math.floor(offY),
                    (int)Math.ceil(w1), (int)Math.ceil(h1));
            try
            {
                for(TblPart part : project.parts())
                {
                    drawPartUvs(graphics, project, part, selectedId, offX, offY, w1, h1);
                }
            }
            finally
            {
                RenderHelper.endGlScissor(graphics);
            }
        }

        private static void drawPartUvs(GuiGraphicsExtractor graphics, TblProject project, TblPart part,
                @Nullable String selectedId, double offX, double offY, double w1, double h1)
        {
            int partTexW = Math.max(1, part.matchProject() ? project.texWidth() : part.texWidth());
            int partTexH = Math.max(1, part.matchProject() ? project.texHeight() : part.texHeight());
            double ratioX = w1 / (double)partTexW;
            double ratioY = h1 / (double)partTexH;
            boolean partSelected = part.identifier().equals(selectedId);

            for(TblBox box : part.boxes())
            {
                boolean boxSelected = partSelected || box.identifier().equals(selectedId);
                int alpha = boxSelected ? 140 : 35;
                double u = part.texOffX() + box.texOffX();
                double v = part.texOffY() + box.texOffY();
                double dx = Math.max(0D, box.dimX());
                double dy = Math.max(0D, box.dimY());
                double dz = Math.max(0D, box.dimZ());

                // Standard Minecraft cube UV net: Left, Front, Right, Back, Top, Bottom.
                RenderHelper.drawColour(graphics, 0, 0, 255, alpha,
                        offX + u * ratioX, offY + (v + dz) * ratioY, dz * ratioX, dy * ratioY, 0D);
                RenderHelper.drawColour(graphics, 255, 0, 0, alpha,
                        offX + (u + dz) * ratioX, offY + (v + dz) * ratioY, dx * ratioX, dy * ratioY, 0D);
                RenderHelper.drawColour(graphics, 0, 0, 170, alpha,
                        offX + (u + dz + dx) * ratioX, offY + (v + dz) * ratioY, dz * ratioX, dy * ratioY, 0D);
                RenderHelper.drawColour(graphics, 170, 0, 0, alpha,
                        offX + (u + dz * 2D + dx) * ratioX, offY + (v + dz) * ratioY, dx * ratioX, dy * ratioY, 0D);
                RenderHelper.drawColour(graphics, 0, 255, 0, alpha,
                        offX + (u + dz) * ratioX, offY + v * ratioY, dx * ratioX, dz * ratioY, 0D);
                RenderHelper.drawColour(graphics, 0, 170, 0, alpha,
                        offX + (u + dz + dx) * ratioX, offY + v * ratioY, dx * ratioX, dz * ratioY, 0D);
            }

            for(TblPart child : part.children())
            {
                drawPartUvs(graphics, project, child, selectedId, offX, offY, w1, h1);
            }
        }
    }
}
