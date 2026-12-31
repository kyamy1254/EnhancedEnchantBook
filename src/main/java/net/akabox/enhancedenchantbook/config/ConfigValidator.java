package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.ConfigurationSection;
import net.akabox.enhancedenchantbook.listener.AimingGauge;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import java.util.*;

/** Reject invalid types and unsafe ranges rather than silently using fallback values. */
public final class ConfigValidator {
    private ConfigValidator() {}
    public static void validate(String file, ConfigurationSection config, ConfigurationSection defaults) {
        List<String> errors = new ArrayList<>();
        for (String key : defaults.getKeys(true)) {
            Object expected = defaults.get(key), value = config.get(key);
            if (expected instanceof ConfigurationSection) continue;
            if (expected instanceof Boolean && !(value instanceof Boolean)) errors.add(key + " must be true/false");
            else if (expected instanceof Number) {
                if (!(value instanceof Number n) || !Double.isFinite(n.doubleValue())) { errors.add(key + " must be a finite number"); continue; }
                double number = n.doubleValue();
                double min = 0, max = 1_000_000;
                if ((key.contains("chance") || key.contains("ratio") || key.contains("reduction") || key.contains("penalty")) && !key.contains("duration")) max = 1;
                if(key.contains("duration-ticks")) { min = 1; max = 12000; }
                if(key.contains("parry-reflect-ratio")) max=4;
                if(key.endsWith("guard-half-angle")) {min=1;max=89;}
                if(key.endsWith("parry-window-ticks")) {min=1;max=40;}
                if(key.endsWith("cooldown-ticks")) {min=1;max=12000;}
                if(key.endsWith("self-recoil-cooldown-ticks")) {min=0;max=200;}
                if(key.endsWith("jump-grace-ticks")) {min=0;max=40;}
                if(key.endsWith("jump-grace-max-height")) {min=0;max=6;}
                if(key.endsWith("airborne-max-shots")) {min=0;max=10;}
                if(key.endsWith("airborne-max-multiplier")) {min=0;max=10;}
                if(key.contains("tier-base-price")) {min=1;max=64;}
                if(key.contains("tier-max-uses")) {min=1;max=64;}
                if(key.endsWith("extra-ammo-per-volley") || key.endsWith("extra-durability-per-volley")) {min=0;max=64;}
                if(key.endsWith("max-extra-levels")) {min=0;max=16;}
                if(key.endsWith("minimum-volley-interval-ticks")) {min=1;max=200;}
                if(key.contains("max-blocks-lv")) {min=1;max=512;}
                if(key.endsWith("extra-charge-seconds")) {min=0.25;max=30;}
                if(key.endsWith("max-arrows")) {min=2;max=128;}
                if(key.endsWith("shots-per-tick")) {min=1;max=8;}
                if(key.endsWith("interval-ticks") && !key.endsWith("durability-interval-ticks")) {min=1;max=20;}
                if(key.endsWith("durability-interval-ticks")) {min=1;max=12000;}
                if(key.endsWith("durability-every-n-arrows")) {min=1;max=64;}
                if (key.endsWith("max-level") || key.startsWith("limits.")) { min = 1; max = 255; }
                if (key.endsWith("max-bookshelves")) max = 128;
                if (key.endsWith("max-level-cost")) { min = 3; max = 255; }
                if (key.contains("radius")) max = 8;
                if (key.endsWith("item-hit-radius")) { min = 0.1; max = 4.0; }
                if (key.endsWith("entity-damage")) { min = 0; max = 20; }
                if (key.endsWith("decay-per-block")) { min = 0; max = 1; }
                if (key.contains("level-multiplier-lv")) { min = 0; max = 10; }
                if (key.endsWith("max-logs")) { min = 1; max = 4096; }
                if (key.endsWith("max-books-per-chest")) max = 27;
                if (key.endsWith("tick-limit-ms")) { min = .05; max = 10; }
                if (key.endsWith("gravity-value")) max = 1;
                if (key.endsWith("power")) max = 10;
                if (key.endsWith("spread")) max = 45;
                if (key.contains("height-multiplier")) { min = 1; max = 8; }
                if (key.endsWith("speed")) { min = .01; max = 10; }
                if (key.endsWith("cooldown-ms")) { min = 50; max = 60000; }
                if (key.endsWith("message-cooldown-ms")) min = 0;
                if (key.endsWith("delay-ticks")) { min = 1; max = 200; }
                if(key.endsWith("lock-stage-ticks")) { min=1;max=100; }
                if(key.endsWith("preview-ticks")) { min=2;max=100; }
                if(key.endsWith("preview-steps")) { min=1;max=64; }
                if(key.endsWith("preview-min-distance")) { min=0;max=16; }
                if(key.endsWith("charge-gauge-display-ticks")) { min=4;max=100; }
                if(key.endsWith("preview-point-spacing")) { min=.25;max=4; }
                if(key.endsWith("preview-max-points")) { min=1;max=128; }
                if(key.endsWith("impact-radius")) { min=.05;max=2; }
                if(key.endsWith("-range")) { min=1;max=128; }
                if(key.endsWith("lock-cone-degrees") || key.endsWith("lock-retain-cone-degrees")) { min=1;max=60; }
                if(key.contains("turn-degrees-per-tick")) { min=.1;max=30; }
                if(key.endsWith("damage-multiplier")) { min=0;max=1; }
                if (key.endsWith("lifetime-ticks")) { min = 1; max = 12000; }
                if (number < min || number > max) errors.add(key + " must be in [" + min + ", " + max + "]");
                if ((expected instanceof Integer || expected instanceof Long) && !key.endsWith("tick-limit-ms")
                        && number != Math.rint(number)) errors.add(key + " must be an integer");
            } else if (expected instanceof String) {
                if (!(value instanceof String text) || text.isBlank()) { errors.add(key + " must be non-empty text"); continue; }
                if (key.equals("datapack.folder-name") && !text.matches("[a-z0-9][a-z0-9_-]*")) errors.add(key + " has an unsafe folder name");
                if(key.endsWith("charge-gauge-style") && !Set.of("SUBTITLE","BOSS_BAR").contains(text)) errors.add(key+" must be SUBTITLE/BOSS_BAR");
                if(key.contains(".charge-gauge-") && key.endsWith("-color") && AimingGauge.color(text)==null) errors.add(key+" must be a named color or #RRGGBB");
                if(key.endsWith("charge-gauge-symbol") && (text.codePointCount(0,text.length())>4 || text.codePoints().anyMatch(Character::isISOControl))) errors.add(key+" must contain 1-4 visible characters without control codes");
                if(key.endsWith("preview-particle") && !Set.of("HAPPY_VILLAGER","END_ROD","ELECTRIC_SPARK").contains(text)) errors.add(key+" must be HAPPY_VILLAGER/END_ROD/ELECTRIC_SPARK");
                if(key.endsWith("dragon-target-part") && !Set.of("HEAD","BODY").contains(text)) errors.add(key+" must be HEAD/BODY");
                if (key.endsWith(".tier")) {
                    try { EnchantmentTier.valueOf(text.toUpperCase(Locale.ROOT)); }
                    catch (IllegalArgumentException ex) { errors.add(key + " has an unknown tier"); }
                }
                if (key.endsWith("activation-mode") && !Set.of("ALWAYS", "SNEAK", "NOT_SNEAK").contains(text)) errors.add(key + " must be ALWAYS/SNEAK/NOT_SNEAK");
                if (key.equals("language") && !Set.of("ja", "en").contains(text)) errors.add(key + " must be ja/en");
                if (key.equals("display-color") && !text.matches("(?:&[0-9a-fk-or])+")) errors.add(key + " must use & color codes");
            } else if (expected instanceof List) {
                String pattern = "[a-z0-9_.-]+:[a-z0-9/_.-]+";
                if (!(value instanceof List<?> list) || list.stream().anyMatch(v -> !(v instanceof String text) || !text.matches(pattern))) errors.add(key + " must be a list of valid keys/folders");
            }
        }
        if(file.equals("config.yml")) {
            validateChanceMap(config,"enchanting_table.custom-tier-chance-multipliers",true,errors);
            validateChanceMap(config,"enchanting_table.overlevel-chance-multipliers",false,errors);
        }
        if(file.equals("enchantments.yml")) {
            if(config.contains("enchantments.homing_shot.lock-retain-cone-degrees",true) && config.getDouble("enchantments.homing_shot.lock-retain-cone-degrees",27)<config.getDouble("enchantments.homing_shot.lock-cone-degrees",12))
                errors.add("homing_shot retention cone must be at least as wide as acquisition cone");
            if(config.contains("enchantments.trajectory_view.preview-min-distance",true) && config.getDouble("enchantments.trajectory_view.preview-min-distance",4)>=config.getDouble("enchantments.trajectory_view.preview-range",32))
                errors.add("trajectory_view preview-min-distance must be less than preview-range");
        }
        // User-added vanilla limits also need validation.
        ConfigurationSection limits = config.getConfigurationSection("limits");
        if (limits != null) for (String key : limits.getKeys(false)) {
            Object v = limits.get(key);
            if (!(v instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue()) || n.intValue() < 1 || n.intValue() > 255)
                errors.add("limits." + key + " must be an integer in [1,255]");
        }
        if (!errors.isEmpty()) throw new IllegalArgumentException(file + ": " + String.join("; ", errors));
    }
    private static void validateChanceMap(ConfigurationSection config,String path,boolean tiers,List<String> errors) {
        if(config.contains(path) && !config.isConfigurationSection(path)) {errors.add(path+" must be an object");return;}
        var map=config.getConfigurationSection(path);if(map==null)return;
        for(String key:map.getKeys(false)) {
            if(tiers) {
                try {EnchantmentTier.valueOf(key);} catch(IllegalArgumentException ex) {errors.add(path+"."+key+" has an unknown tier");}
            } else if(!key.matches("[a-z0-9_]+")) errors.add(path+"."+key+" must use a vanilla enchantment ID");
            Object value=map.get(key);
            if(!(value instanceof Number n) || !Double.isFinite(n.doubleValue()) || n.doubleValue()<0 || n.doubleValue()>1) errors.add(path+"."+key+" must be a finite number in [0,1]");
        }
    }

}
