/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: values are pushed into BnsSettings (the BNS framework reads those, so it
 * has no dependency on the config system); theme files are loaded through ResourceHelper.
 */
package ichunport.ichunutil.client.core;

import ichunport.ichunutil.client.gui.bns.BnsSettings;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementDropdownContextMenu;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.CategoryDivider;
import ichunport.ichunutil.common.config.annotations.Prop;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

public class ConfigClient extends ConfigBase
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    @CategoryDivider(name = "bns")
    @Prop(min = 0, max = 2)
    public int bnsMinecraftStyle = 0;

    @Prop(min = 0, max = 50)
    public int bnsDockPadding = 0;

    @Prop(min = 1)
    public int bnsDockBorder = 8;

    @Prop(min = 1)
    public int bnsDoubleClickSpeed = 10;

    @Prop(min = 0, max = 6000) // 5 minutes before tooltips show (but why tho)
    public int bnsTooltipCooldown = 10;

    @Prop(guiElementOverride = "iChunUtil:bnsTheme")
    public String bnsTheme = "default";

    @CategoryDivider(name = "ui")
    @Prop
    public String uiTheme = UiTheme.DEFAULT;

    @Prop
    public boolean uiAnimations = false;

    @Override
    public boolean addToSubfolder()
    {
        return true;
    }

    @Override
    public void registerGuiElementOverrides()
    {
        guiElementOverrides.put("iChunUtil:bnsTheme", (entry, itemObj) -> {
            if(!(itemObj instanceof ElementList.Item<?> item))
            {
                return false;
            }
            Field field = entry.field;
            Object o;
            try
            {
                o = field.get(this);
            }
            catch(IllegalAccessException e)
            {
                LOGGER.error("Error accessing config field {} when creating config. Skipping creation of this config option.", field.getName(), e);
                return true;
            }

            ArrayList<Path> files = new ArrayList<>();
            Path themesDir = ResourceHelper.getThemesDir();
            if(themesDir != null)
            {
                try(Stream<Path> paths = Files.list(themesDir))
                {
                    files.addAll(paths.filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(".json")).toList());
                }
                catch(IOException e)
                {
                    LOGGER.warn("Error reading themes folder {}", themesDir, e);
                }
            }
            Collections.sort(files);

            ElementDropdownContextMenu<Path> input = new ElementDropdownContextMenu<>(item, o.toString(), files, (menu, listItem) -> {
                if(listItem.selected)
                {
                    String name = themeName(listItem.getObject());
                    menu.text = name;
                    if(ResourceHelper.loadTheme(name))
                    {
                        try
                        {
                            field.set(this, name);
                            save(); // Port fix: ViewValues#save skips this row (the dropdown is not a text control), so the original never wrote a theme-only change to disk.
                        }
                        catch(IllegalAccessException e)
                        {
                            LOGGER.error("Error setting config field {}", field.getName(), e);
                        }
                    }
                }
            }).setNameProvider(path -> List.of(themeName(path)));
            input.setSize(80, 14);
            input.setConstraint(new Constraint(input).top(item, Constraint.Property.Type.TOP, 3).bottom(item, Constraint.Property.Type.BOTTOM, 3).right(item, Constraint.Property.Type.RIGHT, 8));
            item.addElement(input);
            return true;
        });
    }

    private static String themeName(Path path)
    {
        String file = path.getFileName().toString();
        return file.substring(0, file.length() - ".json".length());
    }

    @Override
    public void onConfigLoaded()
    {
        applyToBns();
        ResourceHelper.loadTheme(bnsTheme);
        applyToUi();
    }

    @Override
    public void onPropertyChanged(boolean file, String name, Field field, Object oldObj, Object newObj)
    {
        applyToBns();
        if(name.equals("bnsTheme"))
        {
            ResourceHelper.loadTheme(String.valueOf(newObj));
        }
        applyToUi();
    }

    /** The modern UI kit (ADR-010) reads its theme and the animation switch from UiTheme. */
    private void applyToUi()
    {
        UiTheme.select(uiTheme);
        UiTheme.setAnimations(uiAnimations);
    }

    private void applyToBns()
    {
        BnsSettings.minecraftStyle = bnsMinecraftStyle;
        BnsSettings.dockPadding = bnsDockPadding;
        BnsSettings.dockBorder = bnsDockBorder;
        BnsSettings.doubleClickSpeed = bnsDoubleClickSpeed;
        BnsSettings.tooltipCooldown = bnsTooltipCooldown;
    }

    @NotNull
    @Override
    public String getModId()
    {
        return "ichunutil_port";
    }

    @NotNull
    @Override
    public String getConfigName()
    {
        return "iChunUtil";
    }

    @Override
    public Type getConfigType()
    {
        return Type.CLIENT;
    }
}
