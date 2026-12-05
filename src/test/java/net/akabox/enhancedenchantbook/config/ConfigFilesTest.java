package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ConfigFilesTest {
    @Test void tableStrengthSettingsAreAddedOnceWithoutOverwritingTheOperatorsGlobalChance() throws Exception {
        String original="balance-version: 1\nenchanting_table:\n  custom-chance: 0.02\n  overlevel-chance: 0.01\n  custom-tier-chance-multipliers:\n    EPIC: 0.08\n";
        Files.writeString(directory.resolve("config.yml"),original);
        var loaded=ConfigFiles.read(directory,"config.yml");ConfigFiles.save(loaded);
        assertEquals(.02,loaded.yaml().getDouble("enchanting_table.custom-chance"));
        assertEquals(.01,loaded.yaml().getDouble("enchanting_table.overlevel-chance"));
        assertEquals(.08,loaded.yaml().getDouble("enchanting_table.custom-tier-chance-multipliers.EPIC"));
        assertEquals(.35,loaded.yaml().getDouble("enchanting_table.overlevel-chance-multipliers.power"));
        assertFalse(ConfigFiles.read(directory,"config.yml").changed());
        try(var files=Files.walk(directory.resolve("config-backups"))) {
            assertTrue(files.filter(Files::isRegularFile).anyMatch(file->{try{return original.equals(Files.readString(file));}catch(Exception ex){return false;}}));
        }
    }
    @TempDir Path directory;
    @Test void upgradePersistsMissingValuesPreservesCustomValuesAndBacksUpOriginal() throws Exception {
        String original="# custom comment\nlanguage: en\ndebug: true\neffects:\n  sounds: false\noperator-key: keep\n";
        Files.writeString(directory.resolve("config.yml"),original);
        var loaded=ConfigFiles.read(directory,"config.yml"); ConfigFiles.save(loaded);
        var saved=YamlConfiguration.loadConfiguration(directory.resolve("config.yml").toFile());
        assertFalse(saved.getBoolean("effects.sounds")); assertTrue(saved.getBoolean("debug"));
        assertEquals("en",saved.getString("language")); assertEquals("keep",saved.getString("operator-key"));
        assertTrue(saved.contains("datapack.auto-export",true));
        assertTrue(Files.readString(loaded.path()).contains("custom comment"));
        try(var files=Files.walk(directory.resolve("config-backups"))) {
            var backups=files.filter(Files::isRegularFile).toList(); assertEquals(1,backups.size());
            assertEquals(original,Files.readString(backups.getFirst()));
        }
        assertFalse(ConfigFiles.read(directory,"config.yml").changed());
    }
    @Test void invalidYamlAndInvalidSectionNeverOverwriteOriginal() throws Exception {
        for(String original:List.of("bad: [unclosed","effects: wrong","debug: nope")) {
            Path file=directory.resolve("config.yml"); Files.writeString(file,original);
            assertThrows(Exception.class,()->ConfigFiles.read(directory,"config.yml"));
            assertEquals(original,Files.readString(file));
        }
        assertFalse(Files.exists(directory.resolve("config-backups")));
    }
    @Test void editsDuringUpgradeCannotBeOverwritten() throws Exception {
        Path file=directory.resolve("config.yml"); Files.writeString(file,"debug: false\n");
        var loaded=ConfigFiles.read(directory,"config.yml"); Files.writeString(file,"debug: true\n");
        assertThrows(java.io.IOException.class,()->ConfigFiles.save(loaded));
        assertEquals("debug: true\n",Files.readString(file));
    }
    @Test void requestedStockNameAndLevelUpdatesPersistOnceWithBackup() throws Exception {
        String original = "enchantments:\n  telepathy:\n    name: 精神感応 # keep comment\n  auto_shot:\n    max-level: 2\n    cooldown-ms: 1200\n";
        Files.writeString(directory.resolve("enchantments.yml"),original);
        var loaded=ConfigFiles.read(directory,"enchantments.yml");ConfigFiles.save(loaded);
        assertEquals("自動回収",loaded.yaml().getString("enchantments.telepathy.name"));
        assertEquals(3,loaded.yaml().getInt("enchantments.auto_shot.max-level"));
        assertEquals(1200,loaded.yaml().getLong("enchantments.auto_shot.cooldown-ms"));
        assertTrue(Files.readString(loaded.path()).contains("keep comment"));
        assertFalse(ConfigFiles.read(directory,"enchantments.yml").changed());
        try(var files=Files.walk(directory.resolve("config-backups"))) {
            var backups=files.filter(Files::isRegularFile).toList();assertEquals(1,backups.size());
            assertEquals(original,Files.readString(backups.getFirst()));
        }
    }
    @Test void customNamesSurviveAndLegacyAutoCapUpdatesOnce() throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),"enchantments:\n  telepathy:\n    name: 私の回収\n  auto_shot:\n    max-level: 1\n");
        var loaded=ConfigFiles.read(directory,"enchantments.yml");ConfigFiles.save(loaded);
        assertEquals("私の回収",loaded.yaml().getString("enchantments.telepathy.name"));
        assertEquals(3,loaded.yaml().getInt("enchantments.auto_shot.max-level"));
        // Once the update has run, an operator can intentionally choose Lv2 again.
        loaded.yaml().set("enchantments.auto_shot.max-level",2);
        loaded.yaml().save(loaded.path().toFile());
        var edited=ConfigFiles.read(directory,"enchantments.yml");
        assertEquals(2,edited.yaml().getInt("enchantments.auto_shot.max-level"));
        assertFalse(edited.changed());
    }
    @Test void explicitListsAndDisabledEnchantmentsSurviveNewDefaults() throws Exception {
        var yaml=new YamlConfiguration(); var defaults=new YamlConfiguration();
        yaml.set("list",List.of("user")); yaml.set("enchantments.burst.enabled",false);
        defaults.set("list",List.of("bundled")); defaults.set("enchantments.burst.enabled",true);
        defaults.set("enchantments.burst.delay-ticks",2);
        assertTrue(ConfigFiles.mergeMissing(yaml,defaults));
        assertEquals(List.of("user"),yaml.getStringList("list")); assertFalse(yaml.getBoolean("enchantments.burst.enabled"));
        assertEquals(2,yaml.getInt("enchantments.burst.delay-ticks"));
        assertFalse(ConfigFiles.mergeMissing(yaml,defaults));
    }
}
