package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CounterLifetimeConfigTest {
    @TempDir Path directory;
    @Test void upgradeAddsTenSecondLifetimeWithoutChangingCustomSpeedAndBacksUp() throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),"enchantments:\n  deflection:\n    counter-arrow-speed: 2.5\n");
        var read=ConfigFiles.read(directory,"enchantments.yml");ConfigFiles.save(read);
        assertEquals(200,read.yaml().getInt("enchantments.deflection.counter-arrow-lifetime-ticks"));
        assertEquals(2.5,read.yaml().getDouble("enchantments.deflection.counter-arrow-speed"));
        assertTrue(Files.isDirectory(directory.resolve("config-backups")));
        assertFalse(ConfigFiles.read(directory,"enchantments.yml").changed());
    }
    @Test void lifetimeRejectsNegativeZeroFractionalOverlongAndNonfiniteValues() {
        var defaults=new YamlConfiguration(); defaults.set("enchantments.deflection.counter-arrow-lifetime-ticks",200);
        for (Number value : List.of(-1,0,.5,12001,Double.NaN)) {
            var config=new YamlConfiguration();config.set("enchantments.deflection.counter-arrow-lifetime-ticks",value);
            assertThrows(IllegalArgumentException.class,()->ConfigValidator.validate("enchantments.yml",config,defaults));
        }
        for (int value : new int[]{1,200,12000}) {
            var config=new YamlConfiguration();config.set("enchantments.deflection.counter-arrow-lifetime-ticks",value);
            assertDoesNotThrow(()->ConfigValidator.validate("enchantments.yml",config,defaults));
        }
    }
}
