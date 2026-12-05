package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigEditorTest {

    @TempDir
    Path directory;

    private ConfigEditor createEditor() throws Exception {
        var configLoaded = ConfigFiles.read(directory, "config.yml");
        var enchantsLoaded = ConfigFiles.read(directory, "enchantments.yml");
        var limitsLoaded = ConfigFiles.read(directory, "vanilla_limits.yml");
        var lootLoaded = ConfigFiles.read(directory, "loot.yml");
        ConfigFiles.save(configLoaded);
        ConfigFiles.save(enchantsLoaded);
        ConfigFiles.save(limitsLoaded);
        ConfigFiles.save(lootLoaded);
        return new ConfigEditor(
                directory,
                configLoaded.yaml(),
                enchantsLoaded.yaml(),
                limitsLoaded.yaml(),
                lootLoaded.yaml()
        );
    }

    @Test
    void listsAllEditableKeysAndProvidesDescriptionsAndDefaults() throws Exception {
        ConfigEditor editor = createEditor();
        List<String> keys = editor.allKeys();

        assertTrue(keys.contains("config.anvil.max-anvil-cost"));
        assertTrue(keys.contains("enchantments.grappler.max-range"));
        assertTrue(keys.contains("vanilla_limits.limits.sharpness"));
        assertTrue(keys.contains("loot.chests.chance"));
        assertFalse(keys.contains("config.balance-version"));
        assertFalse(keys.contains("enchantments.settings-version"));

        for (String key : keys) {
            var jaInfo = editor.inspect(key, "ja").orElseThrow();
            var enInfo = editor.inspect(key, "en").orElseThrow();
            assertNotNull(jaInfo.description());
            assertFalse(jaInfo.description().isBlank(), "Missing ja description for " + key);
            assertNotNull(enInfo.description());
            assertFalse(enInfo.description().isBlank(), "Missing en description for " + key);
        }

        var grapplerRange = editor.inspect("enchantments.grappler.max-range", "ja").orElseThrow();
        assertEquals(30.0, ((Number) grapplerRange.defaultValue()).doubleValue());
        assertFalse(grapplerRange.restartRequired());

        var maxLevel = editor.inspect("enchantments.grappler.max-level", "ja").orElseThrow();
        assertTrue(maxLevel.restartRequired());
    }

    @Test
    void tempEditDoesNotModifyDiskWhileSavePersistsOnlySavedChanges() throws Exception {
        ConfigEditor editor = createEditor();

        var tempEdit = editor.edit("config.anvil.max-anvil-cost", "75", ConfigEditor.PersistenceMode.TEMP, "ja");
        assertEquals(50, ((Number) tempEdit.previousValue()).intValue());
        assertEquals(75, ((Number) tempEdit.info().currentValue()).intValue());
        assertTrue(tempEdit.info().temporary());
        assertTrue(tempEdit.info().modifiedFromDefault());

        // 一時変更のみではファイルは元の値のまま
        YamlConfiguration onDiskAfterTemp = ConfigFiles.read(directory, "config.yml").yaml();
        assertEquals(50, onDiskAfterTemp.getInt("anvil.max-anvil-cost"));

        // 同一ファイル内の別項目を SAVE しても一時変更中の項目はファイルへ漏れない
        var savedEdit = editor.edit("config.debug", "true", ConfigEditor.PersistenceMode.SAVE, "ja");
        assertFalse(savedEdit.info().temporary());
        assertTrue(savedEdit.info().modifiedFromDefault());

        YamlConfiguration onDiskAfterPartialSave = ConfigFiles.read(directory, "config.yml").yaml();
        assertTrue(onDiskAfterPartialSave.getBoolean("debug"));
        assertEquals(50, onDiskAfterPartialSave.getInt("anvil.max-anvil-cost"));

        // 一時変更はまだメモリ上に維持されている
        assertEquals(75, ((Number) editor.inspect("config.anvil.max-anvil-cost", "ja").orElseThrow().currentValue()).intValue());
        assertTrue(editor.inspect("config.anvil.max-anvil-cost", "ja").orElseThrow().temporary());
        assertEquals(2, editor.diff("ja").size());

        // 一括保存でメモリ上の一時変更をファイルへ確定
        var saveResult = editor.saveTemporary("config");
        assertEquals(List.of("config.yml"), saveResult.savedFiles());
        assertEquals(1, saveResult.savedKeyCount());
        assertFalse(editor.hasTemporaryChanges());

        YamlConfiguration onDiskAfterSaveAll = ConfigFiles.read(directory, "config.yml").yaml();
        assertEquals(75, onDiskAfterSaveAll.getInt("anvil.max-anvil-cost"));
        try (var backups = Files.walk(directory.resolve("config-backups"))) {
            assertTrue(backups.anyMatch(Files::isRegularFile));
        }
    }

    @Test
    void invalidEditsAreRejectedWithoutMutatingMemoryOrDisk() throws Exception {
        ConfigEditor editor = createEditor();

        assertThrows(IllegalArgumentException.class, () ->
                editor.edit("config.language", "fr", ConfigEditor.PersistenceMode.SAVE, "ja"));
        assertThrows(IllegalArgumentException.class, () ->
                editor.edit("vanilla_limits.limits.sharpness", "999", ConfigEditor.PersistenceMode.TEMP, "ja"));
        assertThrows(IllegalArgumentException.class, () ->
                editor.edit("vanilla_limits.limits.sharpness", "3.5", ConfigEditor.PersistenceMode.TEMP, "ja"));
        assertThrows(IllegalArgumentException.class, () ->
                editor.edit("enchantments.homing_shot.lock-retain-cone-degrees", "5", ConfigEditor.PersistenceMode.TEMP, "ja"));
        assertThrows(IllegalArgumentException.class, () ->
                editor.edit("enchantments.flight.durability-interval-ticks", "0", ConfigEditor.PersistenceMode.TEMP, "ja"));

        assertEquals("ja", editor.inspect("config.language", "ja").orElseThrow().currentValue());
        assertEquals(10, ((Number) editor.inspect("vanilla_limits.limits.sharpness", "ja").orElseThrow().currentValue()).intValue());
        assertEquals(27.0, ((Number) editor.inspect("enchantments.homing_shot.lock-retain-cone-degrees", "ja").orElseThrow().currentValue()).doubleValue());
    }

    @Test
    void listEditingResetAndValueSuggestionsWork() throws Exception {
        ConfigEditor editor = createEditor();

        var added = editor.edit("loot.chests.tables", "+minecraft:chests/nether_bridge", ConfigEditor.PersistenceMode.TEMP, "ja");
        @SuppressWarnings("unchecked")
        List<String> afterAdd = (List<String>) added.info().currentValue();
        assertTrue(afterAdd.contains("minecraft:chests/nether_bridge"));

        var removed = editor.edit("loot.chests.tables", "-minecraft:chests/nether_bridge", ConfigEditor.PersistenceMode.TEMP, "ja");
        @SuppressWarnings("unchecked")
        List<String> afterRemove = (List<String>) removed.info().currentValue();
        assertFalse(afterRemove.contains("minecraft:chests/nether_bridge"));

        editor.edit("enchantments.grappler.max-range", "64", ConfigEditor.PersistenceMode.SAVE, "ja");
        assertEquals(64.0, ((Number) ConfigFiles.read(directory, "enchantments.yml").yaml().get("enchantments.grappler.max-range")).doubleValue());

        var resetResult = editor.reset("enchantments.grappler.max-range", ConfigEditor.PersistenceMode.SAVE, "ja");
        assertEquals(30.0, ((Number) resetResult.info().currentValue()).doubleValue());
        assertFalse(resetResult.info().modifiedFromDefault());
        assertFalse(resetResult.info().temporary());
        assertEquals(30.0, ((Number) ConfigFiles.read(directory, "enchantments.yml").yaml().get("enchantments.grappler.max-range")).doubleValue());

        assertEquals(List.of("true", "false"), editor.suggestValues("config.debug"));
        assertEquals(List.of("ja", "en"), editor.suggestValues("config.language"));
        assertTrue(editor.suggestValues("enchantments.grappler.tier").contains("MYTHIC"));
        assertEquals(List.of("ALWAYS", "SNEAK", "NOT_SNEAK"), editor.suggestValues("enchantments.lumberjack.activation-mode"));
    }
}
