/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.config;

import ichunport.ichunutil.common.core.EventHandlerServer;
import ichunport.ichunutil.common.util.WatchServiceThread;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Merged Fabric config handler and loader (formerly ConfigHandler, ConfigHandlerFabric, and FabricConfigLoader).
 */
public final class ConfigHandler
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    private static final Set<ConfigHandler> SERVER_CONFIGS = Collections.synchronizedSet(new HashSet<>());
    private static final Map<ConfigBase.Type, ArrayList<ConfigBase>> REGISTERED_CONFIGS = Collections.synchronizedMap(new EnumMap<>(ConfigBase.Type.class));

    private static volatile Path configDirOverride = null;
    private static volatile boolean watchFilesEnabled = true;
    private static boolean serverBootstrapped = false;

    public final ConfigBase config;

    public ConfigHandler(ConfigBase config)
    {
        this.config = config;

        this.config.compile();

        init();

        if(this.config.getConfigType() == ConfigBase.Type.SERVER)
        {
            SERVER_CONFIGS.add(this);
        }
    }

    public void init()
    {
        ArrayList<ConfigBase> configBases = REGISTERED_CONFIGS.computeIfAbsent(config.getConfigType(), k -> new ArrayList<>());
        if(!configBases.contains(config))
        {
            configBases.add(config);
        }

        loadOrCreateConfig(config, false);
    }

    public static synchronized void bootstrapServer()
    {
        if(!serverBootstrapped)
        {
            serverBootstrapped = true;
            EventHandlerServer.init();
            ServerLifecycleEvents.SERVER_STARTING.register(ConfigHandler::onServerStarting);
            ServerLifecycleEvents.SERVER_STOPPED.register(ConfigHandler::onServerStopped);
            ServerPlayConnectionEvents.JOIN.register(ConfigHandler::sendServerConfigs);
        }
    }

    public static <T extends ConfigBase> T registerConfig(T config)
    {
        new ConfigHandler(config);
        return config;
    }

    public static void setConfigDirOverride(@Nullable Path dir)
    {
        configDirOverride = dir;
    }

    public static void setWatchFilesEnabled(boolean enabled)
    {
        watchFilesEnabled = enabled;
    }

    @NotNull
    public static Path getConfigDir()
    {
        Path override = configDirOverride;
        if(override != null)
        {
            return override;
        }
        try
        {
            return FabricLoader.getInstance().getConfigDir();
        }
        catch(RuntimeException e)
        {
            return Path.of("config");
        }
    }

    @NotNull
    public static Path getPathForConfig(ConfigBase config)
    {
        return getConfigDir().resolve(config.getFileName());
    }

    public static void loadOrCreateConfig(ConfigBase config, boolean isReload)
    {
        loadOrCreateConfig(config, getPathForConfig(config), isReload);
    }

    public static boolean loadExistingConfig(ConfigBase config, Path configPath)
    {
        if(config.categories.isEmpty())
        {
            config.compile();
        }
        if(!(Files.exists(configPath) && Files.isRegularFile(configPath)))
        {
            LOGGER.warn("Config file {} is missing; using default values and creating default file.", configPath);
            config.resetToDefaults();
            try
            {
                writeConfigAtomically(configPath, ConfigToToml.convertToToml(config, false));
            }
            catch(IOException e)
            {
                LOGGER.warn("Error writing default config file {}", configPath, e);
            }
            return false;
        }
        return loadOrCreateConfig(config, configPath, false);
    }

    public static boolean loadOrCreateConfig(ConfigBase config, Path configPath, boolean isReload)
    {
        if(configPath == null)
        {
            LOGGER.error("Config path is null, something went wrong here.");
            return false;
        }

        if(config.categories.isEmpty())
        {
            config.compile();
        }

        boolean loadSuccessful = false;
        boolean fileExisted = false;
        try
        {
            if(Files.exists(configPath) && Files.isRegularFile(configPath))
            {
                fileExisted = true;
                try
                {
                    String content = Files.readString(configPath, StandardCharsets.UTF_8);
                    loadSuccessful = ConfigToToml.readTomlFromString(config, content, isReload);
                    if(!loadSuccessful)
                    {
                        LOGGER.warn("Issues or out-of-range values detected in config file {}. Rewriting corrected config.", configPath);
                    }
                    else if(!isReload)
                    {
                        LOGGER.info("Loaded config file {}", configPath.getFileName());
                    }
                }
                catch(IOException | IllegalStateException | IllegalAccessException e)
                {
                    LOGGER.warn("Errors detected loading up config file {}. Restoring defaults and recreating config.", configPath, e);
                    config.resetToDefaults();
                }
            }
            else
            {
                config.resetToDefaults();
                if(isReload)
                {
                    LOGGER.warn("Config file {} missing during reload; restoring default values.", configPath);
                }
            }

            if(!loadSuccessful)
            {
                String tomlString = ConfigToToml.convertToToml(config, false);
                writeConfigAtomically(configPath, tomlString);
                if(!fileExisted && !isReload)
                {
                    LOGGER.info("Created default config file {}", configPath.getFileName());
                }
            }

            if(watchFilesEnabled && configPath.getParent() != null && Files.exists(configPath.getParent()))
            {
                Path watchDir = configPath.getParent();
                WatchServiceThread.watchFile(configPath, fileName -> onFileChanged(watchDir.resolve(fileName)));
            }

            config.setSaveMethod(() -> {
                try
                {
                    String tomlString = ConfigToToml.convertToToml(config, false);
                    writeConfigAtomically(configPath, tomlString);
                }
                catch(IOException e)
                {
                    LOGGER.error("Error saving config file {}", config.getFileName(), e);
                }
            });

            if(!isReload)
            {
                config.onConfigLoaded();
            }
        }
        catch(IOException e)
        {
            LOGGER.warn("Something went wrong loading up config {} {}; using defaults.", config.getConfigName(), config.getConfigType(), e);
            config.resetToDefaults();
        }
        return loadSuccessful;
    }

    public static void writeConfigAtomically(Path configPath, String tomlString) throws IOException
    {
        Path parent = configPath.toAbsolutePath().getParent();
        if(parent != null && !Files.exists(parent))
        {
            Files.createDirectories(parent);
        }
        Path tempDir = parent != null ? parent : Path.of(".");
        Path tempFile = Files.createTempFile(tempDir, configPath.getFileName().toString() + ".", ".tmp");
        try
        {
            Files.writeString(tempFile, tomlString, StandardCharsets.UTF_8);
            try
            {
                Files.move(tempFile, configPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch(AtomicMoveNotSupportedException e)
            {
                Files.move(tempFile, configPath, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally
        {
            Files.deleteIfExists(tempFile);
        }
    }

    static void onFileChanged(Path changedPath)
    {
        if(changedPath == null)
        {
            return;
        }
        Path normalizedChanged = changedPath.toAbsolutePath().normalize();
        REGISTERED_CONFIGS.forEach((k, v) -> v.forEach(c -> {
            Path configPath = getPathForConfig(c).toAbsolutePath().normalize();
            if(configPath.equals(normalizedChanged))
            {
                loadOrCreateConfig(c, true);
            }
        }));
    }

    private static void onServerStarting(MinecraftServer server)
    {
        ArrayList<ConfigBase> serverConfigs = REGISTERED_CONFIGS.get(ConfigBase.Type.SERVER);
        if(serverConfigs != null)
        {
            for(ConfigBase config : serverConfigs)
            {
                Path configPath = getPathForConfig(config);
                if(!(Files.exists(configPath) && Files.isRegularFile(configPath)))
                {
                    Path configDirParent = getConfigDir().toAbsolutePath().getParent();
                    if(configDirParent != null)
                    {
                        Path defaultConfigPath = configDirParent.resolve("defaultconfigs").resolve(config.getFileName());
                        if(Files.exists(defaultConfigPath) && Files.isRegularFile(defaultConfigPath))
                        {
                            try
                            {
                                if(configPath.getParent() != null && !Files.exists(configPath.getParent()))
                                {
                                    Files.createDirectories(configPath.getParent());
                                }
                                Files.copy(defaultConfigPath, configPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                            }
                            catch(IOException e)
                            {
                                LOGGER.warn("Error copying default config for config {}", config.getFileName(), e);
                            }
                        }
                    }
                }
                loadOrCreateConfig(config, false);
            }
        }
    }

    private static void onServerStopped(MinecraftServer server)
    {
        // Keep config files in configDir accessible; nothing to tear down on dedicated/integrated stop.
    }

    private static void sendServerConfigs(ServerGamePacketListenerImpl handler, PacketSender sender, MinecraftServer server)
    {
        ArrayList<ConfigBase> configBases = REGISTERED_CONFIGS.get(ConfigBase.Type.SERVER);
        if(configBases != null)
        {
            for(ConfigBase configBase : configBases)
            {
                byte[] syncedBytes = configBase.serializeSynced();
                // TODO(P2-NET): send synced server config payload (configBase.getFileName(), syncedBytes) to handler.getPlayer()
                if(syncedBytes.length == 0)
                {
                    LOGGER.debug("Skipping empty server config sync for {}", configBase.getFileName());
                }
            }
        }
    }

    public static void receiveServerConfig(String fileName, String tomlString)
    {
        ArrayList<ConfigBase> configBases = REGISTERED_CONFIGS.get(ConfigBase.Type.SERVER);
        if(configBases != null)
        {
            for(ConfigBase configBase : configBases)
            {
                if(configBase.getFileName().equals(fileName))
                {
                    configBase.applySynced(tomlString.getBytes(StandardCharsets.UTF_8));
                }
            }
        }
    }

    public static void onServerConnect()
    {
        for(ConfigHandler handler : SERVER_CONFIGS)
        {
            handler.config.cache();
        }
    }

    public static void onServerDisconnect()
    {
        for(ConfigHandler handler : SERVER_CONFIGS)
        {
            handler.config.restoreFromCache();
        }
    }
}
