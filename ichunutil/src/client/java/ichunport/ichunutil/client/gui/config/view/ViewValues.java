/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port:
 * - 26.3 input events (MouseButtonEvent; SDL3 button numbers via InputConstants).
 * - The SERVER-config check uses Minecraft#getSingleplayerServer (was a loader delegate) and no longer NPEs when no
 *   integrated server exists; the rule is unchanged: SERVER configs are editable only in a single-player world.
 * - Lang keys renamed to gui.ichunutil_port.* / config.ichunutil_port.*; localisation via I18n.
 * - Raw types replaced with generics; list edits always build a new ArrayList (config lists may be immutable).
 * - KeyBind fields are not supported by the port's config system, so that control was dropped.
 */
package ichunport.ichunutil.client.gui.config.view;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementDropdownContextMenu;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementNumberInput;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementPadding;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggle;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementToggleTextable;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewEditList;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewPopup;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.Prop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public class ViewValues extends View<WindowGeneric<WorkspaceConfigs, ViewValues>>
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    public static final String ID_CONFIG_TYPE = "configType";
    public static final String ID_VALUES_LIST = "configs_values_list";

    public final TreeSet<ConfigBase> configs;
    public final ElementList<ViewValues, ConfigBase.ConfigItem> list;

    @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
    public ViewValues(@NotNull WindowGeneric<WorkspaceConfigs, ViewValues> parent, @NotNull String s, TreeSet<ConfigBase> configs)
    {
        super(parent, s);

        this.configs = configs;

        ElementToggle lastRotatable = null;
        int i = 0;
        for(ConfigBase config : configs)
        {
            ElementToggle rotatable = new ElementToggle(this, config.getConfigTypeName(), (b, mouseX, mouseY) -> {
                if(b.toggleState)
                {
                    b.toggleState = false; //disable it temporarily
                    save(); //Save our old config if any values have been changed

                    elements.stream().filter(element -> ID_CONFIG_TYPE.equals(element.id)).forEach(e -> ((ElementToggle)e).toggleState = false);
                    b.toggleState = true; //set it back to marked

                    populateList();
                }
                else
                {
                    b.toggleState = true;
                }
            });
            rotatable.setSize(60, 14).setId(ID_CONFIG_TYPE);
            rotatable.setTooltip(config.getFileName());
            rotatable.setConstraint(new Constraint(rotatable).left(lastRotatable != null ? lastRotatable : this, lastRotatable != null ? Constraint.Property.Type.RIGHT : Constraint.Property.Type.LEFT, 0).top(this, Constraint.Property.Type.TOP, 0));
            if(i == 0)
            {
                rotatable.setToggled(true);
            }
            elements.add(rotatable);
            lastRotatable = rotatable;
            i++;
        }

        ElementScrollBar sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
        sv.setConstraint(new Constraint(sv).top(lastRotatable, Constraint.Property.Type.BOTTOM, 0).bottom(this, Constraint.Property.Type.BOTTOM, 0).right(this, Constraint.Property.Type.RIGHT, 0));
        elements.add(sv);

        this.list = new ElementList<>(this);
        list.setId(ID_VALUES_LIST);
        list.setScrollVertical(sv).setConstraint(new Constraint(list).left(this, Constraint.Property.Type.LEFT, 0).bottom(this, Constraint.Property.Type.BOTTOM, 0).top(lastRotatable, Constraint.Property.Type.BOTTOM, 0).right(sv, Constraint.Property.Type.LEFT, 0));

        populateList();

        elements.add(list);
    }

    /** Original rule: a SERVER config may only be edited from inside a single-player world with one player. */
    private static boolean canEditServerConfig(Minecraft mc)
    {
        MinecraftServer server = mc.getSingleplayerServer();
        return mc.player != null && server != null && server.isSingleplayer() && server.getPlayerList().getPlayerCount() <= 1;
    }

    public void populateList()
    {
        ConfigBase config = getCurrentConfig();
        if(config != null)
        {
            list.setFocused(null);
            list.items.clear();

            if(config.getConfigType().equals(ConfigBase.Type.SERVER) && !canEditServerConfig(getMinecraft())) //Trying to edit a SERVER config in a non-singerplayer world environment.
            {
                ViewPopup.popup(parent.parent, 0.6D, 140, null, I18n.get("gui.ichunutil_port.configs.noEditingServerConfig"));
                return;
            }

            ConfigBase.Category hasHiddenCategoryToNotify = null;
            for(ConfigBase.Category category : config.categories)
            {
                if(!category.showInGui && category.notifyIfHidden)
                {
                    hasHiddenCategoryToNotify = category;
                    break;
                }
            }

            if(hasHiddenCategoryToNotify != null)
            {
                addCategoryHeader(config, hasHiddenCategoryToNotify);
            }

            for(ConfigBase.Category category : config.categories)
            {
                if(!category.showInGui)
                {
                    continue;
                }

                addCategoryHeader(config, category);

                for(ConfigBase.Category.Entry entry : category.getEntries())
                {
                    ElementList.Item<ConfigBase.ConfigItem> item = list.addItem(entry).setBorderSize(0);
                    item.setId(entry.field.getName());
                    item.setSelectionHandler(itemObj -> {
                        if(itemObj.selected)
                        {
                            itemObj.selected = false;

                            Element<?> e = getControlElement(itemObj);
                            if(e != null)
                            {
                                e.parent.setFocused(e);
                                if(e instanceof ElementTextField text)
                                {
                                    text.focus();
                                }
                                else
                                {
                                    MouseButtonEvent click = new MouseButtonEvent(e.getCenterX(), e.getCenterY(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                                    e.mouseClicked(click, false);
                                    e.mouseReleased(click);
                                }
                            }

                            save(); // prompts a restart button and also lets us save every time a config is changed.
                        }
                    });
                    String name = config.getLocalisedName(entry, false);
                    ElementTextWrapper wrapper = new ElementTextWrapper(item).setText(name != null ? name : entry.field.getName());
                    wrapper.setConstraint(new Constraint(wrapper).left(item, Constraint.Property.Type.LEFT, 8).right(item, Constraint.Property.Type.RIGHT, 90));
                    String desc = config.getLocalisedName(entry, true);
                    wrapper.setTooltip(desc);
                    item.setTooltip(desc);
                    item.addElement(wrapper);

                    addItemPadding(item);

                    addControlFor(config, entry, item);
                }
            }

            list.init();
        }
    }

    public void addCategoryHeader(ConfigBase config, ConfigBase.Category category)
    {
        ElementList.Item<ConfigBase.ConfigItem> item = list.addItem(category).setBorderSize(0);
        String categoryText = config.getLocalisedName(category, false);
        String desc = config.getLocalisedName(category, true);
        int colour = 0xffff55;
        if(!category.showInGui && category.notifyIfHidden)
        {
            categoryText = I18n.get("config.ichunutil_port.cat.hiddenNotify");
            desc = I18n.get("config.ichunutil_port.cat.hiddenNotify.tooltip");
            colour = 0x55ff55;
        }
        ElementTextWrapper wrapper = new ElementTextWrapper(item).setText(categoryText != null ? categoryText : category.name).setColor(colour);
        wrapper.setConstraint(new Constraint(wrapper).left(item, Constraint.Property.Type.LEFT, 3).right(item, Constraint.Property.Type.RIGHT, 3));
        wrapper.setTooltip(desc);
        item.setTooltip(desc);
        item.addElement(wrapper);

        addItemPadding(item);
    }

    private void addItemPadding(ElementList.Item<ConfigBase.ConfigItem> item)
    {
        //Padding gives height to the list
        ElementPadding padding = new ElementPadding(item, 0, 20);
        padding.setConstraint(new Constraint(padding).right(item, Constraint.Property.Type.RIGHT, 0));
        item.addElement(padding);
    }

    public @Nullable ConfigBase getCurrentConfig()
    {
        for(ConfigBase config : configs)
        {
            boolean selected = elements.stream().anyMatch(element -> ID_CONFIG_TYPE.equals(element.id) && element instanceof ElementToggle toggle && toggle.toggleState && toggle.text.equals(config.getConfigTypeName()));
            if(selected)
            {
                return config;
            }
        }
        return null;
    }

    public @Nullable Element<?> getControlElement(ElementList.Item<ConfigBase.ConfigItem> item)
    {
        for(Element<?> element : item.elements)
        {
            if(element instanceof ElementTextWrapper || element instanceof ElementPadding)
            {
                continue;
            }
            return element;
        }
        return null;
    }

    public void save()
    {
        ConfigBase config = getCurrentConfig();
        if(config == null)
        {
            return;
        }

        boolean isDirty = false;
        for(ElementList.Item<ConfigBase.ConfigItem> item : list.items)
        {
            Element<?> e = getControlElement(item);
            if(e != null && item.getObject() instanceof ConfigBase.Category.Entry entry) // we have the control element
            {
                Field field = entry.field;
                Class<?> clz = field.getType();
                try
                {
                    Object o = field.get(config);

                    if(clz == int.class && e instanceof ElementNumberInput number)
                    {
                        field.set(config, number.getInt());
                    }
                    else if(clz == double.class && e instanceof ElementNumberInput number)
                    {
                        field.set(config, number.getDouble());
                    }
                    else if(clz == boolean.class && e instanceof ElementToggleTextable toggle)
                    {
                        field.set(config, toggle.toggleState);
                    }
                    else if(clz == String.class && e instanceof ElementTextField text)
                    {
                        String newValue = text.getText();
                        boolean invalid = config.isStringValid(entry, newValue);

                        if(!invalid)
                        {
                            field.set(config, newValue);
                        }
                        else
                        {
                            text.setText(String.valueOf(field.get(config)));
                            ViewPopup.popup(parent.parent, 300, 140, null, I18n.get("gui.ichunutil_port.configs.invalidValue", newValue));
                        }
                    }
                    else if(clz.isEnum() && e instanceof ElementDropdownContextMenu<?> dropdown) //enum!
                    {
                        for(Object en : clz.getEnumConstants())
                        {
                            if(en.toString().equals(dropdown.text))
                            {
                                field.set(config, en);
                                break;
                            }
                        }
                    }
                    //Lists are set by the list editor (see addControlFor).

                    Object newObj = field.get(config);
                    if(o != null && !o.equals(newObj))
                    {
                        if(entry.prop.needsRestart())
                        {
                            parent.parent.viewConfigs.createRestartAlertButton();
                        }
                        isDirty = true;

                        config.onPropertyChanged(false, field.getName(), field, o, newObj);
                    }
                }
                catch(IllegalAccessException ex)
                {
                    LOGGER.error("Error accessing field {} for config {} of type {}", field.getName(), config.getConfigName(), config.getConfigType(), ex);
                }
            }
        }
        if(isDirty)
        {
            config.save();
        }
    }

    public void addControlFor(ConfigBase config, final ConfigBase.Category.Entry entry, ElementList.Item<ConfigBase.ConfigItem> item)
    {
        Field field = entry.field;
        Class<?> clz = field.getType();
        Prop props = entry.prop;

        Object o;
        try
        {
            o = field.get(config);
        }
        catch(IllegalAccessException e)
        {
            return;
        }
        if(o == null)
        {
            return;
        }

        if(!props.guiElementOverride().isEmpty())
        {
            BiFunction<ConfigBase.Category.Entry, Object, Boolean> entryGuiOverride = config.guiElementOverrides.get(props.guiElementOverride());
            if(entryGuiOverride != null && entryGuiOverride.apply(entry, item))
            {
                return;
            }
        }

        String entryName = config.getLocalisedName(entry, false);
        if(entryName == null)
        {
            entryName = field.getName();
        }
        if(clz == int.class)
        {
            ElementNumberInput input = new ElementNumberInput(item, false);
            input.setMin(props.min() == -Double.MAX_VALUE ? Integer.MIN_VALUE : (int)props.min());
            input.setMax(props.max() == Double.MAX_VALUE ? Integer.MAX_VALUE : (int)props.max());
            input.setDefaultText(o.toString());
            addControl(item, input);
        }
        else if(clz == double.class)
        {
            ElementNumberInput input = new ElementNumberInput(item, true);
            input.setMin(props.min());
            input.setMax(props.max());
            input.setMaxDec(2);
            input.setDefaultText(o.toString());
            addControl(item, input);
        }
        else if(clz == boolean.class)
        {
            ElementToggleTextable toggle = new ElementToggleTextable(item, entryName, (e, mouseX, mouseY) -> {}).setToggled((boolean)o);
            addControl(item, toggle);
        }
        else if(clz == String.class)
        {
            ElementTextField input = new ElementTextField(item);
            input.setDefaultText(o.toString());
            addControl(item, input);
        }
        else if(clz.isEnum()) //enum!
        {
            ElementDropdownContextMenu<Object> input = new ElementDropdownContextMenu<>(item, o.toString(), Arrays.asList((Object[])clz.getEnumConstants()), (menu, listItem) -> {
                if(listItem.selected)
                {
                    menu.text = listItem.getObject().toString();
                }
            });
            addControl(item, input);
        }
        else if(o instanceof List<?> current) //lists
        {
            addListControl(config, entry, item, entryName, current);
        }
    }

    private static void addControl(ElementList.Item<ConfigBase.ConfigItem> item, Element<?> control)
    {
        control.setSize(80, 14);
        control.setConstraint(new Constraint(control).top(item, Constraint.Property.Type.TOP, 3).bottom(item, Constraint.Property.Type.BOTTOM, 3).right(item, Constraint.Property.Type.RIGHT, 8));
        item.addElement(control);
    }

    private void addListControl(ConfigBase config, ConfigBase.Category.Entry entry, ElementList.Item<ConfigBase.ConfigItem> item, String entryName, List<?> current)
    {
        Prop props = entry.prop;
        String joined = String.join("\n", current.stream().map(String::valueOf).toList());

        ElementButton button = new ElementButton(item, "selectWorld.edit", (btn, mouseX, mouseY) -> {
            Type typefield = entry.field.getGenericType();
            if(!(typefield instanceof ParameterizedType type) || type.getActualTypeArguments().length != 1)
            {
                return;
            }
            Type elementType = type.getActualTypeArguments()[0];

            Predicate<String> validator; //get which kind of validator we should use
            if(elementType == String.class)
            {
                validator = str -> true;
            }
            else if(elementType == Double.class)
            {
                validator = ElementTextField.NUMBERS;
            }
            else if(elementType == Integer.class)
            {
                validator = ElementTextField.INTEGERS;
            }
            else
            {
                return;
            }

            if(!(props.values().length == 1 && props.values()[0].isEmpty()))
            {
                String[] values = props.values();
                validator = validator.and(s -> {
                    for(String value1 : values)
                    {
                        if(value1.startsWith(s))
                        {
                            return true;
                        }
                    }
                    return false;
                });
            }

            List<Object> editable = new ArrayList<>(current);
            Predicate<String> finalValidator = validator;
            WindowGeneric<WorkspaceConfigs, ViewEditList<WindowGeneric<WorkspaceConfigs, ?>, Object>> window = createEditListWindow(entryName, editable, finalValidator, list1 -> {
                List<Object> listToUse = new ArrayList<>(); //We need to use a new list because sometimes it's an immutable list
                for(ElementList.Item<?> item1 : list1.items)
                {
                    if(!(item1.elements.getFirst() instanceof ElementTextField oriText) || oriText.getText().isEmpty())
                    {
                        continue;
                    }
                    try
                    {
                        if(elementType == String.class)
                        {
                            listToUse.add(oriText.getText());
                        }
                        else if(elementType == Double.class)
                        {
                            listToUse.add(Double.parseDouble(oriText.getText()));
                        }
                        else
                        {
                            listToUse.add(Integer.parseInt(oriText.getText()));
                        }
                    }
                    catch(NumberFormatException ignored) {} // partial input such as "-" or "." passes the typing filter
                }

                if(!(props.validator().equals("undefined") || props.validator().isEmpty()))
                {
                    listToUse.removeIf(listObj -> {
                        boolean invalid = !config.validate(config.getValidatorMethod(props.validator()), listObj);
                        if(invalid)
                        {
                            ViewPopup.popup(parent.parent, 300, 140, null, I18n.get("gui.ichunutil_port.configs.invalidValue", listObj));
                        }
                        return invalid;
                    });
                }

                try
                {
                    Object old = entry.field.get(config);
                    entry.field.set(config, listToUse);
                    if(props.needsRestart())
                    {
                        parent.parent.viewConfigs.createRestartAlertButton();
                    }
                    config.onPropertyChanged(false, entry.field.getName(), entry.field, old, listToUse);
                    config.save();
                }
                catch(IllegalAccessException ex)
                {
                    LOGGER.error("Error setting list field {} for config {}", entry.field.getName(), config.getConfigName(), ex);
                }

                populateList(); // repopulates the config list so the new list object can be captured.
            });
            parent.parent.openWindowInCenter(window, 0.6D, 0.8D, true);
            window.init();//reinit cause we're using lists and they're weird
        });
        button.setTooltip(joined.isEmpty() ? I18n.get("gui.ichunutil_port.element.empty") : joined);
        addControl(item, button);
    }

    // WindowGeneric's view type cannot name ViewEditList's own window type without a self-referential generic, so the
    // original used raw types here. One unchecked cast keeps it contained.
    @SuppressWarnings({"unchecked", "rawtypes"})
    private WindowGeneric<WorkspaceConfigs, ViewEditList<WindowGeneric<WorkspaceConfigs, ?>, Object>> createEditListWindow(String title, List<Object> values, Predicate<String> validator, java.util.function.Consumer<ElementList<ViewEditList<WindowGeneric<WorkspaceConfigs, ?>, Object>, Object>> responder)
    {
        return (WindowGeneric)WindowGeneric.create(parent.parent, windowGeneric -> (ViewEditList)new ViewEditList<>((WindowGeneric<WorkspaceConfigs, ?>)windowGeneric, title, values, validator, responder));
    }

    @Override
    public void setWindowGenericProperties(WindowGeneric<?, ?> window)
    {
        window.pos(20, 20);
        window.size(200, 300);
        window.disableUndocking();
        window.disableDrag();
        window.disableBringToFront();
    }
}
