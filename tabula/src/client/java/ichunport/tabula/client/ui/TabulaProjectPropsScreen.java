/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Project properties & Hats metadata editor OverlayScreen (New Project / Project Properties).
 */
package ichunport.tabula.client.ui;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.Dropdown;
import ichunport.ichunutil.client.gui.ui.widget.NumberField;
import ichunport.ichunutil.client.gui.ui.widget.OverlayScreen;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.ScrubLabel;
import ichunport.ichunutil.client.gui.ui.widget.Tabs;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.tabula.format.HatNotes;
import ichunport.tabula.format.TblProject;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TabulaProjectPropsScreen extends OverlayScreen
{
    public record Result(
            String name,
            String author,
            int texWidth,
            int texHeight,
            float scaleX,
            float scaleY,
            float scaleZ,
            List<String> notes
    ) {}

    @FunctionalInterface
    public interface ApplyCallback
    {
        void onApply(Result result);
    }

    private enum TierOption
    {
        NONE(null),
        COMMON(HatNotes.Rarity.COMMON),
        UNCOMMON(HatNotes.Rarity.UNCOMMON),
        RARE(HatNotes.Rarity.RARE),
        EPIC(HatNotes.Rarity.EPIC),
        LEGENDARY(HatNotes.Rarity.LEGENDARY);

        final @Nullable HatNotes.Rarity rarity;

        TierOption(@Nullable HatNotes.Rarity rarity)
        {
            this.rarity = rarity;
        }

        Component label()
        {
            if(rarity == null)
            {
                return Component.translatable("tabula.editor.props.tier.none");
            }
            return Component.translatable("tabula.editor.props.tier." + rarity.name().toLowerCase(Locale.ROOT));
        }

        static TierOption from(@Nullable HatNotes.Rarity r)
        {
            if(r == null)
            {
                return NONE;
            }
            for(TierOption opt : values())
            {
                if(opt.rarity == r)
                {
                    return opt;
                }
            }
            return NONE;
        }
    }

    private record FieldLabel(Component text, int x, int y, int width) {}

    private final boolean editExisting;
    private final List<String> baseNotes;
    private final ApplyCallback callback;

    private int activeTab;
    private String projName;
    private String projAuthor;
    private int texW;
    private int texH;
    private float scaleX;
    private float scaleY;
    private float scaleZ;

    private TierOption hatTier;
    private String hatPool;
    private int hatWorth;
    private String hatDescription;

    private final List<FieldLabel> labels = new ArrayList<>();
    private Tabs tabs;
    private @Nullable TextField nameField;
    private @Nullable TextField poolField;

    public TabulaProjectPropsScreen(
            Screen parent,
            boolean editExisting,
            @Nullable TblProject initial,
            ApplyCallback callback)
    {
        super(parent, Component.translatable(editExisting ? "tabula.gui.window.editProject" : "tabula.gui.window.newProject"), true);
        this.editExisting = editExisting;
        this.callback = callback;

        if(initial != null)
        {
            this.projName = initial.name();
            this.projAuthor = initial.author();
            this.texW = Math.max(1, initial.texWidth());
            this.texH = Math.max(1, initial.texHeight());
            this.scaleX = Math.max(0.01F, initial.scaleX());
            this.scaleY = Math.max(0.01F, initial.scaleY());
            this.scaleZ = Math.max(0.01F, initial.scaleZ());
            HatNotes parsed = HatNotes.parse(initial);
            this.hatTier = TierOption.from(parsed.rarity());
            this.hatPool = parsed.pool() != null ? parsed.pool() : "";
            this.hatWorth = parsed.worth() != null ? parsed.worth() : 0;
            this.hatDescription = parsed.description() != null ? parsed.description() : "";
            this.baseNotes = initial.notes();
        }
        else
        {
            this.projName = "New Project";
            this.projAuthor = System.getProperty("user.name", "");
            this.texW = 64;
            this.texH = 32;
            this.scaleX = 1F;
            this.scaleY = 1F;
            this.scaleZ = 1F;
            this.hatTier = TierOption.NONE;
            this.hatPool = "";
            this.hatWorth = 0;
            this.hatDescription = "";
            this.baseNotes = List.of();
        }
    }

    @Override
    protected void init()
    {
        labels.clear();
        nameField = null;
        poolField = null;

        int boxW = Math.min(300, width - 2 * UiTokens.SM);
        int boxH = Math.min(220, height - 2 * UiTokens.SM);
        int boxX = (width - boxW) / 2;
        int boxY = (height - boxH) / 2;

        Panel panel = new Panel(boxX, boxY, boxW, boxH, getTitle());
        addRenderableOnly(panel);
        ScreenRectangle c = panel.content();

        tabs = new Tabs(c.left(), c.top(), c.width(),
                Component.translatable("tabula.editor.props.tabs"),
                List.of(
                        Component.translatable("tabula.editor.props.tab.project"),
                        Component.translatable("tabula.editor.props.tab.hat")
                ),
                activeTab,
                idx -> {
                    commitFocusedField();
                    activeTab = idx;
                    rebuildWidgets();
                });
        addRenderableWidget(tabs);

        int y = tabs.getBottom() + UiTokens.XS;
        int btnY = c.bottom() - UiTokens.CONTROL_HEIGHT;
        int availH = btnY - UiTokens.XS - y;
        boolean compact = availH < 134 && c.width() >= 200;
        if(activeTab == 0)
        {
            buildProjectTab(c, y, compact);
        }
        else
        {
            buildHatTab(c, y, compact);
        }

        TextButton cancel = new TextButton(CommonComponents.GUI_CANCEL, TextButton.Variant.SECONDARY, b -> onClose());
        TextButton ok = new TextButton(
                Component.translatable(editExisting ? "tabula.editor.props.apply" : "tabula.editor.props.create"),
                TextButton.Variant.PRIMARY,
                b -> submit());
        cancel.setPosition(c.right() - cancel.getWidth(), btnY);
        ok.setPosition(cancel.getX() - UiTokens.XS - ok.getWidth(), btnY);
        addRenderableWidget(ok);
        addRenderableWidget(cancel);

        if(nameField != null)
        {
            setInitialFocus(nameField);
        }
        else if(poolField != null)
        {
            setInitialFocus(poolField);
        }
    }

    private void buildProjectTab(ScreenRectangle c, int startY, boolean compact)
    {
        int y = startY;
        int step = UiTokens.LINE_HEIGHT + 1 + UiTokens.CONTROL_HEIGHT + 3;

        int colGap = UiTokens.SM;
        int halfW = (c.width() - colGap) / 2;
        int nameW = compact ? halfW : c.width();
        int authorX = compact ? c.left() + halfW + colGap : c.left();
        int authorY = compact ? y : y + step;
        int authorW = compact ? c.right() - authorX : c.width();

        labels.add(new FieldLabel(Component.translatable("tabula.gui.project.name"), c.left(), y, nameW));
        nameField = new TextField(c.left(), y + UiTokens.LINE_HEIGHT + 1, nameW, UiTokens.CONTROL_HEIGHT,
                Component.translatable("tabula.gui.project.name"));
        nameField.setMaxLength(128);
        nameField.hint(Component.translatable("tabula.editor.props.nameHint"));
        nameField.setText(projName);
        nameField.onChange(s -> projName = s);
        nameField.onCommit(s -> projName = s);
        addRenderableWidget(nameField);

        labels.add(new FieldLabel(Component.translatable("tabula.gui.project.author"), authorX, authorY, authorW));
        TextField authorField = new TextField(authorX, authorY + UiTokens.LINE_HEIGHT + 1, authorW, UiTokens.CONTROL_HEIGHT,
                Component.translatable("tabula.gui.project.author"));
        authorField.setMaxLength(128);
        authorField.hint(Component.translatable("tabula.editor.props.authorHint"));
        authorField.setText(projAuthor);
        authorField.onChange(s -> projAuthor = s);
        authorField.onCommit(s -> projAuthor = s);
        addRenderableWidget(authorField);
        y += compact ? step : step * 2;

        int texAreaW = compact ? (c.width() - colGap) * 44 / 100 : c.width();
        int scaleAreaX = compact ? c.left() + texAreaW + colGap : c.left();
        int scaleAreaY = compact ? y : y + step;
        int scaleAreaW = compact ? c.right() - scaleAreaX : c.width();

        labels.add(new FieldLabel(Component.translatable("tabula.gui.project.texSize"), c.left(), y, texAreaW));
        int texCellW = (texAreaW - UiTokens.XS) / 2;
        int fyTex = y + UiTokens.LINE_HEIGHT + 1;
        NumberField wField = new NumberField(c.left() + 12, fyTex, texCellW - 12,
                Component.translatable("tabula.editor.props.texW"), 1, 4096, 1, 0, texW, v -> texW = (int)Math.round(v));
        addRenderableWidget(new ScrubLabel(c.left(), fyTex, 10, Component.literal("W"), wField));
        addRenderableWidget(wField);
        int x2 = c.left() + texCellW + UiTokens.XS;
        NumberField hField = new NumberField(x2 + 12, fyTex, texCellW - 12,
                Component.translatable("tabula.editor.props.texH"), 1, 4096, 1, 0, texH, v -> texH = (int)Math.round(v));
        addRenderableWidget(new ScrubLabel(x2, fyTex, 10, Component.literal("H"), hField));
        addRenderableWidget(hField);

        labels.add(new FieldLabel(Component.translatable("tabula.gui.project.scale"), scaleAreaX, scaleAreaY, scaleAreaW));
        int scaleGap = compact ? 2 : UiTokens.XS;
        int scaleCellW = (scaleAreaW - 2 * scaleGap) / 3;
        int fyScale = scaleAreaY + UiTokens.LINE_HEIGHT + 1;
        String[] axisNames = { "X", "Y", "Z" };
        float[] scales = { scaleX, scaleY, scaleZ };
        for(int i = 0; i < 3; i++)
        {
            int ax = scaleAreaX + i * (scaleCellW + scaleGap);
            int idx = i;
            NumberField sf = new NumberField(ax + 10, fyScale, scaleCellW - 10,
                    Component.translatable("tabula.editor.props.scaleAxis", axisNames[i]),
                    0.01D, 100D, 0.1D, 3, scales[i],
                    v -> {
                        if(idx == 0) scaleX = (float)v;
                        else if(idx == 1) scaleY = (float)v;
                        else scaleZ = (float)v;
                    });
            addRenderableWidget(new ScrubLabel(ax, fyScale, 9, Component.literal(axisNames[i]), sf));
            addRenderableWidget(sf);
        }
    }

    private void buildHatTab(ScreenRectangle c, int startY, boolean compact)
    {
        int y = startY;
        int step = UiTokens.LINE_HEIGHT + 1 + UiTokens.CONTROL_HEIGHT + 3;

        int colGap = UiTokens.SM;
        int halfW = (c.width() - colGap) / 2;
        int tierW = compact ? halfW : c.width();
        int poolX = compact ? c.left() + halfW + colGap : c.left();
        int poolY = compact ? y : y + step;
        int poolW = compact ? c.right() - poolX : c.width();

        labels.add(new FieldLabel(Component.translatable("tabula.editor.props.tier"), c.left(), y, tierW));
        List<TierOption> tiers = List.of(TierOption.values());
        Dropdown<TierOption> tierDrop = new Dropdown<>(
                c.left(), y + UiTokens.LINE_HEIGHT + 1, tierW,
                Component.translatable("tabula.editor.props.tier"),
                tiers, hatTier.ordinal(), TierOption::label,
                (i, opt) -> hatTier = opt);
        addRenderableWidget(tierDrop);

        labels.add(new FieldLabel(Component.translatable("tabula.editor.props.pool"), poolX, poolY, poolW));
        poolField = new TextField(poolX, poolY + UiTokens.LINE_HEIGHT + 1, poolW, UiTokens.CONTROL_HEIGHT,
                Component.translatable("tabula.editor.props.pool"));
        poolField.setMaxLength(128);
        poolField.hint(Component.translatable("tabula.editor.props.poolHint"));
        poolField.setText(hatPool);
        poolField.onChange(s -> hatPool = s);
        poolField.onCommit(s -> hatPool = s);
        addRenderableWidget(poolField);
        y += compact ? step : step * 2;

        int worthW = compact ? Math.min(88, (c.width() - colGap) / 3) : c.width();
        int descX = compact ? c.left() + worthW + colGap : c.left();
        int descY = compact ? y : y + step;
        int descW = compact ? c.right() - descX : c.width();

        labels.add(new FieldLabel(Component.translatable("tabula.editor.props.worth"), c.left(), y, worthW));
        int worthY = y + UiTokens.LINE_HEIGHT + 1;
        NumberField worthField = new NumberField(c.left() + 12, worthY, worthW - 12,
                Component.translatable("tabula.editor.props.worth"),
                0D, 1_000_000D, 1D, 0, hatWorth, v -> hatWorth = (int)Math.round(v));
        addRenderableWidget(new ScrubLabel(c.left(), worthY, 10, Component.literal("#"), worthField));
        addRenderableWidget(worthField);

        labels.add(new FieldLabel(Component.translatable("tabula.editor.props.description"), descX, descY, descW));
        TextField descField = new TextField(descX, descY + UiTokens.LINE_HEIGHT + 1, descW, UiTokens.CONTROL_HEIGHT,
                Component.translatable("tabula.editor.props.description"));
        descField.setMaxLength(256);
        descField.hint(Component.translatable("tabula.editor.props.descHint"));
        descField.setText(hatDescription);
        descField.onChange(s -> hatDescription = s);
        descField.onCommit(s -> hatDescription = s);
        addRenderableWidget(descField);
    }

    private void commitFocusedField()
    {
        if(getFocused() instanceof EditBox)
        {
            setFocused(null);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(getFocused() instanceof EditBox eb && !eb.isMouseOver(event.x(), event.y()))
        {
            setFocused(null);
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void submit()
    {
        commitFocusedField();
        String finalName = projName.trim().isEmpty() ? "New Project" : projName.trim();
        String finalAuthor = projAuthor.trim();
        List<String> updatedNotes = buildUpdatedNotes();
        minecraft.gui.setScreen(parent);
        callback.onApply(new Result(finalName, finalAuthor, Math.max(1, texW), Math.max(1, texH),
                Math.max(0.01F, scaleX), Math.max(0.01F, scaleY), Math.max(0.01F, scaleZ), updatedNotes));
    }

    private List<String> buildUpdatedNotes()
    {
        List<String> out = new ArrayList<>();
        for(String note : baseNotes)
        {
            if(note == null)
            {
                continue;
            }
            if(note.startsWith("hats-rarity:") || note.startsWith("hats-pool:")
                    || note.startsWith("hats-worth:") || note.startsWith("hats-description:"))
            {
                continue;
            }
            out.add(note);
        }
        if(hatTier.rarity != null)
        {
            out.add("hats-rarity:" + hatTier.rarity.name());
        }
        if(!hatPool.trim().isEmpty())
        {
            out.add("hats-pool:" + hatPool.trim());
        }
        if(hatWorth > 0)
        {
            out.add("hats-worth:" + hatWorth);
        }
        if(!hatDescription.trim().isEmpty())
        {
            out.add("hats-description:" + hatDescription.trim());
        }
        return List.copyOf(out);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(g, mouseX, mouseY, a);
        UiTokens t = UiTheme.tokens();
        for(FieldLabel label : labels)
        {
            UiDraw.label(g, label.text(), label.x(), label.y(), label.width(), t.textSecondary(), mouseX, mouseY);
        }
    }
}
