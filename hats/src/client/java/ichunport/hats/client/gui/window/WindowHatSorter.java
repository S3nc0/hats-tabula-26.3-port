package ichunport.hats.client.gui.window;

import ichunport.hats.HatsMod;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.client.gui.sort.HatSorter;
import ichunport.hats.client.gui.sort.SortHandler;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggleTextured;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@SuppressWarnings("unchecked")
public class WindowHatSorter extends Window<WorkspaceHats, WindowHatSorter.ViewHatSorter>
{
    public static final String ID_OK = "sorter_ok";
    public static final String ID_CANCEL = "sorter_cancel";

    @SuppressWarnings("this-escape")
    public WindowHatSorter(@NotNull WorkspaceHats parent)
    {
        super(parent);

        disableDockingEntirely();
        disableDrag();
        disableTitle();

        setView(new ViewHatSorter(this));
    }

    @Override
    public void resize(Minecraft mc, int parentW, int parentH)
    {
        int targetW = Math.min(Math.max(120, parentW - 6), Math.max(344, (int)(parentW * 0.78F)));
        int targetH = Math.min(Math.max(80, parentH - 6), Math.max(190, (int)(parentH * 0.78F)));
        setWidth(targetW);
        setHeight(targetH);
        setPos((parentW - targetW) / 2, (parentH - targetH) / 2);
        super.resize(mc, parentW, parentH);
    }

    public static class ViewHatSorter extends View<WindowHatSorter>
    {
        private static final Identifier TEX_CANCEL = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/cancel.png");
        private static final Identifier TEX_RESET = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/reset.png");
        private static final Identifier TEX_CONFIRM = Identifier.fromNamespaceAndPath(HatsMod.MOD_ID, "textures/icon/confirm.png");

        public final ElementList<ViewHatSorter, HatSorter> filters;
        public final ElementList<ViewHatSorter, HatSorter> sorters;
        private final ElementButton btnCancel;
        private final ElementButton btnOk;
        private final ElementButton btnTip;

        @SuppressWarnings("this-escape")
        public ViewHatSorter(@NotNull WindowHatSorter parent)
        {
            super(parent, "hats.gui.window.sorter.title");
            WorkspaceHats workspace = parent.parent;

            int padding = 6;

            btnCancel = new ElementButton(this, "gui.cancel", (btn, mx, my) -> workspace.closeModalWindow(parent));
            btnCancel.setId(ID_CANCEL);
            btnCancel.setSize(56, 18);
            btnCancel.setConstraint(new Constraint(btnCancel).bottom(this, Constraint.Property.Type.BOTTOM, padding).right(this, Constraint.Property.Type.RIGHT, padding));
            elements.add(btnCancel);

            btnOk = new ElementButton(this, "gui.ok", (btn, mx, my) -> saveAndClose());
            btnOk.setId(ID_OK);
            btnOk.setSize(56, 18);
            btnOk.setConstraint(new Constraint(btnOk).right(btnCancel, Constraint.Property.Type.LEFT, padding).bottom(this, Constraint.Property.Type.BOTTOM, padding));
            elements.add(btnOk);

            btnTip = new ElementButton(this, "?", (btn, mx, my) -> {});
            btnTip.setSize(18, 18);
            btnTip.setTooltip(I18n.get("hats.gui.window.sorter.dragTip"));
            btnTip.setConstraint(new Constraint(btnTip).left(this, Constraint.Property.Type.LEFT, padding).bottom(this, Constraint.Property.Type.BOTTOM, padding));
            elements.add(btnTip);

            ElementTextWrapper textFilters = new ElementTextWrapper(this);
            textFilters.setText(I18n.get("hats.gui.window.sorter.filters"));
            textFilters.setConstraint(new Constraint(textFilters)
                    .left(this, Constraint.Property.Type.LEFT, padding)
                    .top(this, Constraint.Property.Type.TOP, 4)
                    .width(this, Constraint.Property.Type.WIDTH, 45));
            elements.add(textFilters);

            ElementScrollBar svFilters = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            filters = new ElementList<ViewHatSorter, HatSorter>(this).setScrollVertical(svFilters);
            filters.setConstraint(new Constraint(filters)
                    .top(textFilters, Constraint.Property.Type.BOTTOM, 2)
                    .left(this, Constraint.Property.Type.LEFT, padding)
                    .bottom(btnCancel, Constraint.Property.Type.TOP, padding)
                    .width(this, Constraint.Property.Type.WIDTH, 44));
            svFilters.setConstraint(new Constraint(svFilters)
                    .top(filters, Constraint.Property.Type.TOP, 0)
                    .bottom(filters, Constraint.Property.Type.BOTTOM, 0)
                    .left(filters, Constraint.Property.Type.RIGHT, 1));
            elements.add(filters);
            elements.add(svFilters);

            ElementScrollBar svSorters = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            svSorters.setConstraint(new Constraint(svSorters)
                    .top(filters, Constraint.Property.Type.TOP, 0)
                    .bottom(filters, Constraint.Property.Type.BOTTOM, 0)
                    .right(this, Constraint.Property.Type.RIGHT, padding));
            sorters = new ElementList<ViewHatSorter, HatSorter>(this)
                    .setScrollVertical(svSorters)
                    .setDragHandler((i, j) -> {})
                    .setRearrangeHandler((i, j) -> {});
            sorters.setConstraint(new Constraint(sorters)
                    .left(svFilters, Constraint.Property.Type.RIGHT, padding)
                    .top(filters, Constraint.Property.Type.TOP, 0)
                    .bottom(filters, Constraint.Property.Type.BOTTOM, 0)
                    .right(svSorters, Constraint.Property.Type.LEFT, 1));
            elements.add(svSorters);
            elements.add(sorters);

            ElementTextWrapper textSorters = new ElementTextWrapper(this);
            textSorters.setText(I18n.get("hats.gui.window.sorter.sorters"));
            textSorters.setConstraint(new Constraint(textSorters)
                    .left(sorters, Constraint.Property.Type.LEFT, 0)
                    .bottom(sorters, Constraint.Property.Type.TOP, 2)
                    .right(this, Constraint.Property.Type.RIGHT, padding));
            elements.add(textSorters);

            List<HatSorter> active = SortHandler.parse(HatsClient.configClient.filterSorterConfig);
            for(HatSorter activeSorter : active)
            {
                addHatSorterToList(activeSorter.isFilter() ? filters : sorters, activeSorter, activeSorter.isInverse ? 2 : 1);
            }

            for(Supplier<HatSorter> supplier : SortHandler.SORTERS.values())
            {
                HatSorter sorter = supplier.get();
                ElementList<ViewHatSorter, HatSorter> targetList = sorter.isFilter() ? filters : sorters;
                boolean alreadyAdded = false;
                for(ElementList.Item<HatSorter> item : targetList.items)
                {
                    if(item.getObject().type().equals(sorter.type()))
                    {
                        alreadyAdded = true;
                        break;
                    }
                }
                if(!alreadyAdded)
                {
                    addHatSorterToList(targetList, sorter, 0);
                }
            }
        }

        private void saveAndClose()
        {
            List<HatSorter> newSorters = new ArrayList<>();
            collectEnabled(filters, newSorters);
            collectEnabled(sorters, newSorters);

            HatsClient.configClient.filterSorterConfig = new ArrayList<>(SortHandler.serialize(newSorters));
            HatsClient.configClient.save();

            WorkspaceHats workspace = parent.parent;
            workspace.refreshHats();
            workspace.closeModalWindow(parent);
        }

        private static void collectEnabled(ElementList<ViewHatSorter, HatSorter> list, List<HatSorter> out)
        {
            for(ElementList.Item<HatSorter> item : list.items)
            {
                ElementToggleTextured btnDisabled = item.getById("btnDisabled");
                if(btnDisabled != null && !btnDisabled.toggleState)
                {
                    out.add(item.getObject());
                }
            }
        }

        public void addHatSorterToList(ElementList<ViewHatSorter, HatSorter> list, HatSorter filterSorter, int state)
        {
            ElementList.Item<HatSorter> item = list.addItem(filterSorter);

            ElementToggleTextured btnDisabled = new ElementToggleTextured(item, I18n.get("hats.gui.window.sorter.disabled"), TEX_CANCEL, (btn, mx, my) -> {
                selectOnly(item, btn);
                item.getObject().isInverse = false;
            });
            btnDisabled.setId("btnDisabled");
            btnDisabled.setSize(14, 14);
            btnDisabled.setToggled(state == 0);
            btnDisabled.setConstraint(new Constraint(btnDisabled).right(item, Constraint.Property.Type.RIGHT, item.getBorderSize()));
            item.addElement(btnDisabled);

            ElementToggleTextured btnInverse = new ElementToggleTextured(item, I18n.get("hats.gui.window.sorter.enabledInverse"), TEX_RESET, (btn, mx, my) -> {
                selectOnly(item, btn);
                item.getObject().isInverse = true;
            });
            btnInverse.setId("btnInverse");
            btnInverse.setSize(14, 14);
            btnInverse.setToggled(state == 2);
            btnInverse.setConstraint(new Constraint(btnInverse).right(btnDisabled, Constraint.Property.Type.LEFT, item.getBorderSize()));
            item.addElement(btnInverse);

            ElementToggleTextured btnEnabled = new ElementToggleTextured(item, I18n.get("hats.gui.window.sorter.enabled"), TEX_CONFIRM, (btn, mx, my) -> {
                selectOnly(item, btn);
                item.getObject().isInverse = false;
            });
            btnEnabled.setId("btnEnabled");
            btnEnabled.setSize(14, 14);
            btnEnabled.setToggled(state == 1);
            btnEnabled.setConstraint(new Constraint(btnEnabled).right(btnInverse, Constraint.Property.Type.LEFT, item.getBorderSize()));
            item.addElement(btnEnabled);

            ElementTextWrapper wrapper = new ElementTextWrapper(item).setText(I18n.get("hats.gui.sorter." + filterSorter.type() + ".name"));
            wrapper.setConstraint(Constraint.matchParent(wrapper, item, item.getBorderSize())
                    .right(btnEnabled, Constraint.Property.Type.LEFT, item.getBorderSize())
                    .bottom(null, Constraint.Property.Type.BOTTOM, 0));
            item.addElement(wrapper);
        }

        private static void selectOnly(ElementList.Item<HatSorter> item, ElementToggleTextured activeBtn)
        {
            for(Element<?> element : item.elements)
            {
                if(element instanceof ElementToggleTextured toggle && toggle != activeBtn)
                {
                    toggle.toggleState = false;
                }
            }
            activeBtn.toggleState = true;
        }
    }
}
