/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.config;

import ichunport.ichunutil.common.config.annotations.CategoryDivider;
import ichunport.ichunutil.common.config.annotations.Prop;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigSystemTest
{
    @TempDir
    Path tempDir;

    public enum SampleMode
    {
        FAST,
        FANCY,
        FALLBACK
    }

    public static class SampleConfig extends ConfigBase
    {
        @CategoryDivider(name = "general", comment = "General test settings")
        @Prop(min = -10, max = 50, comment = "Bounded integer property")
        public int boundedInt = 20;

        @Prop(intBool = true, comment = "Integer boolean property (0 or 1)")
        public int intBoolProp = 1;

        @Prop(min = 0.0D, max = 1.0D, comment = "Probability between 0 and 1")
        public double probability = 0.25D;

        @Prop(comment = "Boolean flag")
        public boolean enabled = true;

        @CategoryDivider(name = "advanced", comment = "Advanced test settings")
        @Prop(values = {"ALPHA", "BETA", "GAMMA"}, comment = "Constrained string choice")
        public String choice = "ALPHA";

        @Prop(comment = "Enum mode setting")
        public SampleMode mode = SampleMode.FANCY;

        @Prop(comment = "String list setting")
        public List<String> tags = new ArrayList<>(List.of("one", "two"));

        @Prop(comment = "Integer list setting")
        public List<Integer> weights = new ArrayList<>(List.of(10, 20, 30));

        public SampleConfig()
        {
            super("sample_test.toml");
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
            return "SampleTestConfig";
        }
    }

    @BeforeEach
    void setUp()
    {
        ConfigHandler.setWatchFilesEnabled(false);
        ConfigHandler.setConfigDirOverride(tempDir);
    }

    @AfterEach
    void tearDown()
    {
        ConfigHandler.setConfigDirOverride(null);
        ConfigHandler.setWatchFilesEnabled(true);
    }

    @Test
    void testConfigRoundTripAndSyncBridge() throws Exception
    {
        SampleConfig cfg = ConfigHandler.registerConfig(new SampleConfig());
        Path configFile = tempDir.resolve("sample_test.toml");
        assertTrue(Files.exists(configFile), "Default config file should be created on registration");

        // Modify all field types and save
        cfg.boundedInt = 42;
        cfg.intBoolProp = 0;
        cfg.probability = 0.85D;
        cfg.enabled = false;
        cfg.choice = "GAMMA";
        cfg.mode = SampleMode.FALLBACK;
        cfg.tags = new ArrayList<>(List.of("hat_a", "hat_b", "hat_c"));
        cfg.weights = new ArrayList<>(List.of(5, 15, 25));
        cfg.save();

        // Load into a brand new SampleConfig instance from disk
        SampleConfig loaded = new SampleConfig();
        loaded.compile();
        boolean clean = ConfigHandler.loadOrCreateConfig(loaded, configFile, false);
        assertTrue(clean, "Round-trip load of valid config should be error-free");

        assertEquals(42, loaded.boundedInt);
        assertEquals(0, loaded.intBoolProp);
        assertEquals(0.85D, loaded.probability, 1e-9);
        assertFalse(loaded.enabled);
        assertEquals("GAMMA", loaded.choice);
        assertEquals(SampleMode.FALLBACK, loaded.mode);
        assertEquals(List.of("hat_a", "hat_b", "hat_c"), loaded.tags);
        assertEquals(List.of(5, 15, 25), loaded.weights);

        // Verify ConfigSyncBridge round-trip and cache restore
        SampleConfig clientCfg = new SampleConfig();
        clientCfg.compile();
        byte[] syncedBytes = loaded.serializeSynced();
        clientCfg.applySynced(syncedBytes);

        assertEquals(42, clientCfg.boundedInt);
        assertEquals("GAMMA", clientCfg.choice);
        assertEquals(SampleMode.FALLBACK, clientCfg.mode);

        // Restore from pre-sync cache
        clientCfg.restoreFromCache();
        assertEquals(20, clientCfg.boundedInt);
        assertEquals("ALPHA", clientCfg.choice);
        assertEquals(SampleMode.FANCY, clientCfg.mode);
    }

    @Test
    void testMissingFileFallsBackToDefaults()
    {
        Path missingPath = tempDir.resolve("non_existent_config.toml");
        assertFalse(Files.exists(missingPath));

        SampleConfig cfg = new SampleConfig();
        cfg.compile();
        // Mutate fields away from defaults before loading missing file
        cfg.boundedInt = -9;
        cfg.probability = 0.99D;
        cfg.enabled = false;
        cfg.choice = "BETA";

        boolean existedAndClean = ConfigHandler.loadExistingConfig(cfg, missingPath);
        assertFalse(existedAndClean, "Loading a missing file should return false and fall back to defaults");

        // Verify defaults were restored and default file was written
        assertEquals(20, cfg.boundedInt);
        assertEquals(1, cfg.intBoolProp);
        assertEquals(0.25D, cfg.probability, 1e-9);
        assertTrue(cfg.enabled);
        assertEquals("ALPHA", cfg.choice);
        assertEquals(SampleMode.FANCY, cfg.mode);
        assertEquals(List.of("one", "two"), cfg.tags);
        assertEquals(List.of(10, 20, 30), cfg.weights);
        assertTrue(Files.exists(missingPath), "Default config file should be written atomically when missing");
    }

    @Test
    void testCorruptFileFallsBackToDefaults() throws IOException
    {
        Path corruptPath = tempDir.resolve("sample_test.toml");

        // 1. Totally malformed TOML syntax
        Files.writeString(corruptPath, "<<<CORRUPT_GARBAGE_NOT_TOML===\n[unclosed_section\nboundedInt = \"unclosed", StandardCharsets.UTF_8);

        SampleConfig cfg = new SampleConfig();
        cfg.compile();
        cfg.boundedInt = 35;
        cfg.enabled = false;

        boolean clean = ConfigHandler.loadOrCreateConfig(cfg, corruptPath, false);
        assertFalse(clean, "Corrupt TOML syntax must report non-clean load");

        // Must never crash and must reset all fields to their defaults
        assertEquals(20, cfg.boundedInt);
        assertEquals(1, cfg.intBoolProp);
        assertEquals(0.25D, cfg.probability, 1e-9);
        assertTrue(cfg.enabled);
        assertEquals("ALPHA", cfg.choice);
        assertEquals(SampleMode.FANCY, cfg.mode);
        assertEquals(List.of("one", "two"), cfg.tags);

        // 2. Syntactically valid TOML with invalid types / disallowed choice / invalid enum
        String invalidValuesToml = """
            [general]
            boundedInt = "not_an_int"
            intBoolProp = "bad"
            probability = "not_a_double"
            enabled = 123
            [advanced]
            choice = "DISALLOWED_VALUE"
            mode = "INVALID_ENUM"
            tags = 999
            weights = "not_a_list"
            """;
        Files.writeString(corruptPath, invalidValuesToml, StandardCharsets.UTF_8);

        boolean clean2 = ConfigHandler.loadOrCreateConfig(cfg, corruptPath, false);
        assertFalse(clean2, "Invalid value types must report non-clean load");

        assertEquals(20, cfg.boundedInt);
        assertEquals(1, cfg.intBoolProp);
        assertEquals(0.25D, cfg.probability, 1e-9);
        assertTrue(cfg.enabled);
        assertEquals("ALPHA", cfg.choice);
        assertEquals(SampleMode.FANCY, cfg.mode);
        assertEquals(List.of("one", "two"), cfg.tags);
        assertEquals(List.of(10, 20, 30), cfg.weights);
    }

    @Test
    void testValueRangeClampingPerAnnotations() throws Exception
    {
        Path configPath = tempDir.resolve("sample_test.toml");

        // Test clamping above maximums
        String aboveMaxToml = """
            [general]
            boundedInt = 500
            intBoolProp = 9
            probability = 4.5
            enabled = true
            [advanced]
            choice = "BETA"
            mode = "FAST"
            tags = ["a"]
            weights = [1]
            """;
        Files.writeString(configPath, aboveMaxToml, StandardCharsets.UTF_8);

        SampleConfig cfg = new SampleConfig();
        cfg.compile();
        boolean cleanHigh = ConfigHandler.loadOrCreateConfig(cfg, configPath, false);
        assertFalse(cleanHigh, "Out-of-range values should trigger clamping and rewrite");

        assertEquals(50, cfg.boundedInt, "boundedInt > 50 should clamp to max 50");
        assertEquals(1, cfg.intBoolProp, "intBoolProp > 1 should clamp to 1");
        assertEquals(1.0D, cfg.probability, 1e-9, "probability > 1.0 should clamp to max 1.0");

        // Test clamping below minimums
        String belowMinToml = """
            [general]
            boundedInt = -999
            intBoolProp = -5
            probability = -2.0
            enabled = true
            [advanced]
            choice = "BETA"
            mode = "FAST"
            tags = ["a"]
            weights = [1]
            """;
        Files.writeString(configPath, belowMinToml, StandardCharsets.UTF_8);

        boolean cleanLow = ConfigHandler.loadOrCreateConfig(cfg, configPath, false);
        assertFalse(cleanLow, "Below-minimum values should trigger clamping and rewrite");

        assertEquals(-10, cfg.boundedInt, "boundedInt < -10 should clamp to min -10");
        assertEquals(0, cfg.intBoolProp, "intBoolProp < 0 should clamp to 0");
        assertEquals(0.0D, cfg.probability, 1e-9, "probability < 0.0 should clamp to min 0.0");

        // Reloading the rewritten file should now be clean and preserve the clamped values
        SampleConfig reloaded = new SampleConfig();
        reloaded.compile();
        assertTrue(ConfigHandler.loadOrCreateConfig(reloaded, configPath, false));
        assertEquals(-10, reloaded.boundedInt);
        assertEquals(0, reloaded.intBoolProp);
        assertEquals(0.0D, reloaded.probability, 1e-9);
    }
}
