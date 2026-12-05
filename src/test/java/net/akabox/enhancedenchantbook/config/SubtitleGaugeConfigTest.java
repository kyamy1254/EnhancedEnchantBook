package net.akabox.enhancedenchantbook.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class SubtitleGaugeConfigTest {
    @TempDir Path directory;
    private ConfigFiles.Loaded read(String fields) throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),"settings-version: 3\nenchantments:\n  homing_shot:\n"+fields);
        return ConfigFiles.read(directory,"enchantments.yml");
    }
    @Test void operatorStyleSymbolColorsAndVisibilitySurviveReload() throws Exception {
        var loaded=read("    charge-gauge: false\n    charge-gauge-style: BOSS_BAR\n    charge-gauge-symbol: ◆\n    charge-gauge-active-color: '#123456'\n    charge-gauge-display-ticks: 20\n");
        ConfigFiles.save(loaded);
        var reload=ConfigFiles.read(directory,"enchantments.yml");
        assertFalse(reload.changed());
        assertFalse(reload.yaml().getBoolean("enchantments.homing_shot.charge-gauge"));
        assertEquals("BOSS_BAR",reload.yaml().getString("enchantments.homing_shot.charge-gauge-style"));
        assertEquals("◆",reload.yaml().getString("enchantments.homing_shot.charge-gauge-symbol"));
        assertEquals("#123456",reload.yaml().getString("enchantments.homing_shot.charge-gauge-active-color"));
        assertEquals(20,reload.yaml().getInt("enchantments.homing_shot.charge-gauge-display-ticks"));
    }
    @Test void invalidGaugeValuesAreRejectedBeforeSaving() throws Exception {
        for(String field:new String[]{"charge-gauge-style: TITLE","charge-gauge-active-color: unknown","charge-gauge-complete-color: '#fff'","charge-gauge-display-ticks: 0","charge-gauge-display-ticks: 101","charge-gauge-symbol: abcde","charge-gauge-symbol: ' '"}) {
            assertThrows(IllegalArgumentException.class,()->read("    "+field+"\n"));
            assertTrue(Files.readString(directory.resolve("enchantments.yml")).contains(field));
        }
    }
}
