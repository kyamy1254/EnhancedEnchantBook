package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class ConfigValidatorTest {
    @Test void validatesUserAddedProbabilityMultipliersAndRejectsMalformedMaps() {
        for(Object[] change:new Object[][]{{"custom-tier-chance-multipliers.EPICC",.1},
                {"overlevel-chance-multipliers.fortune",1.1},{"overlevel-chance-multipliers.fortune",Double.NaN},
                {"overlevel-chance-multipliers.fortune","0.1"},{"overlevel-chance-multipliers.fortune",-.1},
                {"custom-tier-chance-multipliers",false},{"level-chance-multiplier",1.1}}) {
            var bundled=defaults("config.yml");var config=new YamlConfiguration();config.setDefaults(bundled);
            config.set("enchanting_table."+change[0],change[1]);
            assertThrows(IllegalArgumentException.class,()->ConfigValidator.validate("config.yml",config,bundled));
        }
    }
    private YamlConfiguration defaults(String file) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(getClass().getResourceAsStream("/" + file), StandardCharsets.UTF_8));
    }
    @Test void bundledConfigsAreValid() {
        for (String file : new String[]{"config.yml", "enchantments.yml", "loot.yml", "vanilla_limits.yml"}) {
            var defaults = defaults(file);
            assertDoesNotThrow(() -> ConfigValidator.validate(file, defaults, defaults));
        }
    }
    @Test void reportsWrongBooleanTypeInsteadOfSilentlyUsingDefault() {
        var defaults = defaults("config.yml"); var config = new YamlConfiguration(); config.setDefaults(defaults);
        config.set("effects.sounds", "false");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> ConfigValidator.validate("config.yml", config, defaults)).getMessage().contains("effects.sounds"));
    }
    @Test void rejectsUnsafeNumericAndEnumValues() {
        for (Object[] change : new Object[][]{{"enchantments.lumberjack.max-logs", -1}, {"enchantments.lumberjack.scan-tick-limit-ms", 0},
                {"enchantments.wide_mowing.radius-xz", 500}, {"enchantments.anti_venom.debuff-reduction", 1.1},
                {"enchantments.burst.spread", Double.NaN}, {"enchantments.agility.max-level", 1.5},
                {"enchantments.agility.tier", "UNKNOWN"}, {"enchantments.lumberjack.activation-mode", "BAD"}}) {
            var defaults = defaults("enchantments.yml"); var config = new YamlConfiguration(); config.setDefaults(defaults);
            config.set((String) change[0], change[1]);
            assertThrows(IllegalArgumentException.class, () -> ConfigValidator.validate("enchantments.yml", config, defaults), change[0].toString());
        }
    }
    @Test void rejectsPathTraversalAndBadLootKeys() {
        var defaults = defaults("config.yml"); var config = new YamlConfiguration(); config.setDefaults(defaults);
        config.set("datapack.folder-name", "../world");
        assertThrows(IllegalArgumentException.class, () -> ConfigValidator.validate("config.yml", config, defaults));
        var lootDefaults = defaults("loot.yml"); var loot = new YamlConfiguration(); loot.setDefaults(lootDefaults);
        loot.set("chests.tables", java.util.List.of("bad key"));
        assertThrows(IllegalArgumentException.class, () -> ConfigValidator.validate("loot.yml", loot, lootDefaults));
    }
}
