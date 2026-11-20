/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: lang keys renamed to gui.ichunutil_port.*; the KeyBind button helper was
 * dropped because the port's config system has no KeyBind field type (key bindings live in vanilla Controls).
 */
package ichunport.ichunutil.client.gui.config;

import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.config.view.ViewConfigs;
import ichunport.ichunutil.client.gui.config.view.ViewValues;
import ichunport.ichunutil.common.config.ConfigBase;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeSet;

@SuppressWarnings("unchecked") // inherits getWorkspace, which implements Rectangle's raw generic <W extends Workspace> W getWorkspace() (original BNS design)
public class WorkspaceConfigs extends Workspace<WorkspaceConfigs>
{
    public final LinkedHashMap<String, TreeSet<ConfigBase>> modToConfig = new LinkedHashMap<>();

    public ViewConfigs viewConfigs;
    public @Nullable ViewValues viewValues;

    @Nullable
    public String selectedModId;

    @SuppressWarnings("this-escape") // BNS builds child windows in the constructor (original design)
    public WorkspaceConfigs(@Nullable Screen lastScreen, @Nullable String selectedModId)
    {
        super(lastScreen, Component.translatable("gui.ichunutil_port.configs.title"));

        List<ConfigBase> configs;
        synchronized(ConfigBase.CONFIGS)
        {
            configs = new ArrayList<>(ConfigBase.CONFIGS);
        }
        for(ConfigBase config : configs)
        {
            modToConfig.computeIfAbsent(config.getConfigName(), key -> new TreeSet<>(Comparator.naturalOrder())).add(config);
        }

        WindowGeneric<WorkspaceConfigs, ViewConfigs> window = WindowGeneric.create(this, windowGeneric -> new ViewConfigs(windowGeneric, "gui.ichunutil_port.configs.configs"));
        viewConfigs = window.getCurrentView();
        addToDock(window, Constraint.Property.Type.LEFT);

        this.selectedModId = selectedModId;
    }

    @Override
    protected void init()
    {
        boolean hasInit = hasInit();
        super.init();

        if(!hasInit && selectedModId != null)
        {
            for(ElementList.Item<TreeSet<ConfigBase>> item : viewConfigs.modsList.items)
            {
                TreeSet<ConfigBase> configs = item.getObject();
                if(configs.getFirst().getModId().equals(selectedModId))
                {
                    item.parent.setFocused(item);
                    item.selected = true;
                    item.triggerSelectionHandler();
                    break;
                }
            }
        }
    }

    @Override
    public void onClose()
    {
        if(viewValues != null)
        {
            viewValues.save();
        }
        super.onClose();
    }
}
