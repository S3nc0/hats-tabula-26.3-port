/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * New in the port: a dev-only BNS sample screen. It exercises the widgets the config editor, Hats and Tabula
 * depend on (dock, list + scroll bars, text field, number input, checkbox, popup window), and the client gametest
 * drives it with real input. Not reachable from normal gameplay.
 */
package ichunport.ichunutil.client.gui.bns.demo;

import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementCheckbox;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementNumberInput;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewPopup;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("unchecked") // inherits getWorkspace, which implements Rectangle's raw generic <W extends Workspace> W getWorkspace() (original BNS design)
public class WorkspaceBnsDemo extends Workspace<WorkspaceBnsDemo>
{
    public static final String ID_LIST = "demo_list";
    public static final String ID_LIST_SCROLL = "demo_list_scroll";
    public static final String ID_TEXT = "demo_text";
    public static final String ID_NUMBER = "demo_number";
    public static final String ID_CHECKBOX = "demo_checkbox";
    public static final String ID_POPUP_BUTTON = "demo_popup_button";

    public String lastText = "";
    public int popupsOpened;
    public int checkboxClicks;
    public @Nullable String lastSelected;

    @SuppressWarnings("this-escape") // BNS builds child windows in the constructor (original design)
    public WorkspaceBnsDemo(@Nullable Screen lastScreen)
    {
        super(lastScreen, Component.literal("BNS demo"));

        WindowGeneric<WorkspaceBnsDemo, ViewList> list = WindowGeneric.create(this, ViewList::new);
        addToDock(list, Constraint.Property.Type.LEFT);

        WindowGeneric<WorkspaceBnsDemo, ViewControls> controls = WindowGeneric.create(this, ViewControls::new);
        addWindow(controls);
    }

    public static class ViewList extends View<WindowGeneric<WorkspaceBnsDemo, ViewList>>
    {
        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewList(@NotNull WindowGeneric<WorkspaceBnsDemo, ViewList> parent)
        {
            super(parent, "Items");

            ElementButton done = new ElementButton(this, "gui.done", (btn, mouseX, mouseY) -> parent.parent.onClose());
            done.setSize(60, 20);
            done.setConstraint(new Constraint(done).left(this, Constraint.Property.Type.LEFT, 5).right(this, Constraint.Property.Type.RIGHT, 5).bottom(this, Constraint.Property.Type.BOTTOM, 5));
            elements.add(done);

            ElementScrollBar sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            sv.setId(ID_LIST_SCROLL);
            sv.setConstraint(new Constraint(sv).top(this, Constraint.Property.Type.TOP, 0).bottom(done, Constraint.Property.Type.TOP, 5).right(this, Constraint.Property.Type.RIGHT, 0));
            elements.add(sv);

            ElementList<ViewList, String> list = new ElementList<>(this);
            list.setId(ID_LIST);
            list.setScrollVertical(sv).setConstraint(new Constraint(list).left(this, Constraint.Property.Type.LEFT, 0).bottom(done, Constraint.Property.Type.TOP, 5).top(this, Constraint.Property.Type.TOP, 0).right(sv, Constraint.Property.Type.LEFT, 0));
            for(int i = 1; i <= 60; i++)
            {
                String name = "Item " + i;
                list.addItem(name).addTextWrapper(name).setSelectionHandler(item -> {
                    if(item.selected)
                    {
                        parent.parent.lastSelected = item.getObject();
                    }
                });
            }
            elements.add(list);
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.size(120, 300);
            window.disableUndocking();
            window.disableDrag();
            window.disableBringToFront();
        }
    }

    public static class ViewControls extends View<WindowGeneric<WorkspaceBnsDemo, ViewControls>>
    {
        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewControls(@NotNull WindowGeneric<WorkspaceBnsDemo, ViewControls> parent)
        {
            super(parent, "Controls");

            ElementTextField text = new ElementTextField(this);
            text.setId(ID_TEXT);
            text.setResponder(s -> parent.parent.lastText = s);
            text.setHeight(14);
            text.setConstraint(new Constraint(text).left(this, Constraint.Property.Type.LEFT, 10).right(this, Constraint.Property.Type.RIGHT, 10).top(this, Constraint.Property.Type.TOP, 10));
            elements.add(text);

            ElementNumberInput number = new ElementNumberInput(this, false);
            number.setId(ID_NUMBER);
            number.setMin(0).setMax(10);
            number.setDefaultText("5");
            number.setHeight(14);
            number.setConstraint(new Constraint(number).left(this, Constraint.Property.Type.LEFT, 10).right(this, Constraint.Property.Type.RIGHT, 10).top(text, Constraint.Property.Type.BOTTOM, 6));
            elements.add(number);

            ElementCheckbox checkbox = new ElementCheckbox(this, "Checkbox", (box, mouseX, mouseY) -> parent.parent.checkboxClicks++);
            checkbox.setId(ID_CHECKBOX);
            checkbox.setConstraint(new Constraint(checkbox).left(this, Constraint.Property.Type.LEFT, 10).top(number, Constraint.Property.Type.BOTTOM, 6));
            elements.add(checkbox);

            ElementButton popup = new ElementButton(this, "Popup", (btn, mouseX, mouseY) -> {
                parent.parent.popupsOpened++;
                ViewPopup.popup(parent.parent, 0.5D, 0.5D, null, "Popup from the BNS demo");
            });
            popup.setId(ID_POPUP_BUTTON);
            popup.setSize(60, 20);
            popup.setConstraint(new Constraint(popup).left(this, Constraint.Property.Type.LEFT, 10).top(checkbox, Constraint.Property.Type.BOTTOM, 6));
            elements.add(popup);
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.pos(180, 30);
            window.size(180, 140);
        }
    }
}
