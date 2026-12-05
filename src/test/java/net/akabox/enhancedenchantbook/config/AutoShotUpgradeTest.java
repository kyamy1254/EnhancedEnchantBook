package net.akabox.enhancedenchantbook.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class AutoShotUpgradeTest {
    @TempDir Path directory;
    private ConfigFiles.Loaded read(int version,int cap) throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),"settings-version: "+version+"\nenchantments:\n  auto_shot:\n    max-level: "+cap+"\n    cooldown-ms: 1200\n");
        return ConfigFiles.read(directory,"enchantments.yml");
    }
    @Test void allEarlierSettingsVersionsUpgradeBothLegacyCapsToThreeWithoutChangingDelay() throws Exception {
        for(int version=0;version<=3;version++) for(int cap:new int[]{1,2}) {
            var loaded=read(version,cap);
            assertEquals(3,loaded.yaml().getInt("enchantments.auto_shot.max-level"));
            assertEquals(4,loaded.yaml().getInt("settings-version"));
            assertEquals(1200,loaded.yaml().getLong("enchantments.auto_shot.cooldown-ms"));
            assertTrue(loaded.changed());
        }
    }
    @Test void upgradedOperatorsCanChooseACapAgainAndHigherCustomCapsSurvive() throws Exception {
        assertEquals(4,read(3,4).yaml().getInt("enchantments.auto_shot.max-level"));
        for(int cap:new int[]{1,2,4}) {
            var loaded=read(4,cap);ConfigFiles.save(loaded);
            var reload=ConfigFiles.read(directory,"enchantments.yml");
            assertEquals(cap,reload.yaml().getInt("enchantments.auto_shot.max-level"));
            assertFalse(reload.changed());
        }
    }
}
