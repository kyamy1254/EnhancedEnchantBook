package net.akabox.enhancedenchantbook.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class AimingUpgradeTest {
    @TempDir Path directory;
    private ConfigFiles.Loaded read(String contents) throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),contents);
        return ConfigFiles.read(directory,"enchantments.yml");
    }
    @Test void stockDistanceUpgradesOnceButCustomAndVersionThreeValuesStay() throws Exception {
        assertEquals(64,read("settings-version: 2\nenchantments:\n  homing_shot:\n    lock-range: 32\n").yaml().getInt("enchantments.homing_shot.lock-range"));
        assertEquals(48,read("settings-version: 2\nenchantments:\n  homing_shot:\n    lock-range: 48\n").yaml().getInt("enchantments.homing_shot.lock-range"));
        var loaded=read("settings-version: 3\nenchantments:\n  homing_shot:\n    lock-range: 32\n");
        assertEquals(32,loaded.yaml().getInt("enchantments.homing_shot.lock-range"));
        ConfigFiles.save(loaded);
        assertFalse(ConfigFiles.read(directory,"enchantments.yml").changed());
    }
    @Test void unsafeParticlePayloadsAndUnboundedDensityNeverOverwriteSettings() throws Exception {
        for(String field:new String[]{"preview-particle: DUST","preview-particle: UNKNOWN","preview-point-spacing: 0","preview-max-points: 129","preview-max-points: 1.5","impact-radius: 3"}) {
            String input="settings-version: 3\nenchantments:\n  trajectory_view:\n    "+field+"\n";
            assertThrows(IllegalArgumentException.class,()->read(input));
            assertEquals(input,Files.readString(directory.resolve("enchantments.yml")));
        }
        assertThrows(IllegalArgumentException.class,()->read("enchantments:\n  homing_shot:\n    dragon-target-part: TAIL\n"));
    }
    @Test void stockVersionOneUpgradesOnceWithNewNameLevelsAndCones() throws Exception {
        var loaded=read("settings-version: 1\nenchantments:\n  trajectory_view:\n    name: 弾道観測\n  homing_shot:\n    max-level: 1\n    lock-cone-degrees: 8\n    turn-degrees-per-tick: 6\n");
        var config=loaded.yaml();
        assertEquals("弾道予測",config.getString("enchantments.trajectory_view.name"));
        assertEquals(3,config.getInt("enchantments.homing_shot.max-level"));
        assertEquals(12,config.getDouble("enchantments.homing_shot.lock-cone-degrees"));
        assertEquals(27,config.getDouble("enchantments.homing_shot.lock-retain-cone-degrees"));
        assertEquals(4,config.getDouble("enchantments.trajectory_view.preview-min-distance"));
        assertFalse(config.contains("enchantments.homing_shot.turn-degrees-per-tick",true));
        for(int level=1;level<=3;level++) assertEquals(3*level,config.getDouble("enchantments.homing_shot.turn-degrees-per-tick-lv"+level));
        ConfigFiles.save(loaded);assertFalse(ConfigFiles.read(directory,"enchantments.yml").changed());
        try(var files=Files.walk(directory.resolve("config-backups"))) { assertEquals(1,files.filter(Files::isRegularFile).count()); }
    }
    @Test void customNamesLevelCapsAndCorrectionArePreserved() throws Exception {
        var config=read("settings-version: 1\nenchantments:\n  trajectory_view:\n    name: 私の予測\n    preview-range: 2\n  homing_shot:\n    max-level: 2\n    lock-cone-degrees: 30\n    turn-degrees-per-tick: 8\n    turn-degrees-per-tick-lv2: 11.0\n").yaml();
        assertEquals("私の予測",config.getString("enchantments.trajectory_view.name"));
        assertEquals(2,config.getInt("enchantments.homing_shot.max-level"));
        assertEquals(30,config.getDouble("enchantments.homing_shot.lock-retain-cone-degrees"));
        assertEquals(.5,config.getDouble("enchantments.trajectory_view.preview-min-distance"));
        assertEquals(4,config.getDouble("enchantments.homing_shot.turn-degrees-per-tick-lv1"));
        assertEquals(11,config.getDouble("enchantments.homing_shot.turn-degrees-per-tick-lv2"));
        assertEquals(12,config.getDouble("enchantments.homing_shot.turn-degrees-per-tick-lv3"));
    }
    @Test void invalidConesNearClipsAndLegacyCorrectionNeverOverwriteFiles() throws Exception {
        for(String contents:new String[]{
                "enchantments:\n  homing_shot:\n    turn-degrees-per-tick: nope\n",
                "enchantments:\n  homing_shot:\n    lock-cone-degrees: 20\n    lock-retain-cone-degrees: 10\n",
                "enchantments:\n  trajectory_view:\n    preview-min-distance: 10\n    preview-range: 5\n",
                "enchantments:\n  homing_shot:\n    turn-degrees-per-tick-lv3: 1000\n"}) {
            assertThrows(IllegalArgumentException.class,()->read(contents));
            assertEquals(contents,Files.readString(directory.resolve("enchantments.yml")));
        }
        assertFalse(Files.exists(directory.resolve("config-backups")));
    }
    @Test void versionTwoDoesNotForceAnOperatorBackToStockLevelsOrNames() throws Exception {
        var loaded=read("settings-version: 2\nenchantments:\n  trajectory_view:\n    name: 弾道観測\n  homing_shot:\n    max-level: 1\n    lock-cone-degrees: 8\n");
        assertEquals("弾道観測",loaded.yaml().getString("enchantments.trajectory_view.name"));
        assertEquals(1,loaded.yaml().getInt("enchantments.homing_shot.max-level"));
        assertEquals(8,loaded.yaml().getDouble("enchantments.homing_shot.lock-cone-degrees"));
    }
}
