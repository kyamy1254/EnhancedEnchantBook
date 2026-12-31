package net.akabox.enhancedenchantbook.datapack;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentRegistry;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DatapackIntegrityTest {
    @TempDir Path data;

    private DatapackExporter exporter(YamlConfiguration config, YamlConfiguration enchants) {
        EnchantmentRegistry registry = new EnchantmentRegistry(null);
        registry.registerAll();
        return new DatapackExporter(config, enchants, registry.getAllEnchants(), data.toFile(), Logger.getAnonymousLogger());
    }

    private JsonObject json(DatapackExporter exporter, String relative) throws IOException {
        return JsonParser.parseString(Files.readString(exporter.getDatapackDir().toPath().resolve(relative))).getAsJsonObject();
    }

    @Test void firstBootCreatesCompletePackWithoutBukkitServerOrExistingWorld() throws IOException {
        YamlConfiguration config = EnhancedEnchantBootstrap.loadConfig(data, "config.yml");
        var enchants = EnhancedEnchantBootstrap.loadConfig(data, "enchantments.yml");
        DatapackExporter exporter = exporter(config, enchants);
        exporter.exportDatapack();
        assertTrue(exporter.isNewlyExported());
        assertEquals("EnhancedEnchantBook/enhanced_enchantments", exporter.getDatapackPackName());
        assertTrue(exporter.getDatapackDir().toPath().startsWith(data));
        Path definitions = exporter.getDatapackDir().toPath().resolve("data/enhancedenchantbook/enchantment");
        try (var paths = Files.list(definitions)) { assertEquals(38, paths.count()); }
        assertFalse(Files.exists(exporter.getDatapackDir().toPath().resolve("data/rppacks/enchantment")));
        try (var paths = Files.walk(exporter.getDatapackDir().toPath())) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                var parsed=JsonParser.parseString(Files.readString(path));
                assertTrue(path.getFileName().toString().equals(".eeb-managed-files.json") ? parsed.isJsonArray() : parsed.isJsonObject(),path.toString());
            }
        }
        String function = Files.readString(exporter.getDatapackDir().toPath().resolve("data/enhancedenchantbook/function/test_all.mcfunction"));
        try(var bundled=DatapackIntegrityTest.class.getResourceAsStream("/datapack/data/enhancedenchantbook/function/test_all.mcfunction")) {
            assertNotNull(bundled);
            assertEquals(function,new String(bundled.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8),"bundled test function must match startup generation");
        }
        EnchantmentRegistry registry = new EnchantmentRegistry(null);
        registry.registerAll();
        for (var enchant : registry.getAllEnchants()) {
            assertTrue(function.contains("enchanted_book[stored_enchantments={\"enhancedenchantbook:" + enchant.getId()));
        }
    }

    @Test void metadataCoversSupportedVersions() throws IOException {
        var exporter = exporter(new YamlConfiguration(), new YamlConfiguration());
        exporter.exportDatapack();
        var pack = json(exporter, "pack.mcmeta").getAsJsonObject("pack");
        assertEquals(101, pack.getAsJsonArray("min_format").get(0).getAsInt());
        assertEquals(0, pack.getAsJsonArray("min_format").get(1).getAsInt());
        assertEquals(129, pack.getAsJsonArray("max_format").get(0).getAsInt());
        assertEquals(0, pack.getAsJsonArray("max_format").get(1).getAsInt());
    }

    @Test void onlyCurrentDefinitionsAreProducedDespiteUnusedConfiguration() throws IOException {
        var config=new YamlConfiguration();
        config.set("datapack.register-legacy-enchantments", true);
        var exporter=exporter(config,new YamlConfiguration());exporter.exportDatapack();
        try(var paths=Files.walk(exporter.getDatapackDir().toPath().resolve("data"))) {
            var definitions=paths.filter(p->p.toString().contains("enchantment") && p.getFileName().toString().endsWith(".json")
                    && !p.toString().contains("tags")).toList();
            assertEquals(38,definitions.size());
            assertTrue(definitions.stream().allMatch(p->p.getParent().getParent().getFileName().toString().equals("enhancedenchantbook")));
        }
        var overloadJson = json(exporter, "data/enhancedenchantbook/enchantment/overload.json");
        var chargeTime = overloadJson.getAsJsonObject("effects")
                .getAsJsonObject("minecraft:crossbow_charge_time");
        assertEquals("minecraft:add", chargeTime.get("type").getAsString());
        assertEquals(3.75, chargeTime.getAsJsonObject("value").get("base").getAsDouble(), 1e-6);

        var veinExclusive = json(exporter, "data/enhancedenchantbook/enchantment/vein_mining.json")
                .getAsJsonArray("exclusive_set").toString();
        assertTrue(veinExclusive.contains("enhancedenchantbook:wide_mining"));
        var wideExclusive = json(exporter, "data/enhancedenchantbook/enchantment/wide_mining.json")
                .getAsJsonArray("exclusive_set").toString();
        assertTrue(wideExclusive.contains("enhancedenchantbook:vein_mining"));
        var acroExclusive = json(exporter, "data/enhancedenchantbook/enchantment/acrobatics.json")
                .getAsJsonArray("exclusive_set").toString();
        assertTrue(acroExclusive.contains("enhancedenchantbook:antigravity"));
        var antiExclusive = json(exporter, "data/enhancedenchantbook/enchantment/antigravity.json")
                .getAsJsonArray("exclusive_set").toString();
        assertTrue(antiExclusive.contains("enhancedenchantbook:acrobatics"));
    }

    @Test void repeatedExportIsUnchangedAndConfigEditsAreDetected() throws IOException {
        var config = new YamlConfiguration();
        var enchants = new YamlConfiguration();
        var exporter = exporter(config, enchants);
        exporter.exportDatapack();
        exporter.exportDatapack();
        assertFalse(exporter.isNewlyExported());
        enchants.set("enchantments.agility.max-level", 4);
        exporter.exportDatapack();
        assertTrue(exporter.isNewlyExported());
        assertEquals(4, json(exporter, "data/enhancedenchantbook/enchantment/agility.json").get("max_level").getAsInt());
    }

    @Test void disabledEnchantAndTreasureAreExcludedFromTableTagButRemainRegistered() throws IOException {
        var enchants = new YamlConfiguration();
        enchants.set("enchantments.agility.enabled", false);
        var exporter = exporter(new YamlConfiguration(), enchants);
        exporter.exportDatapack();
        var tag = json(exporter, "data/minecraft/tags/enchantment/in_enchanting_table.json").getAsJsonArray("values");
        assertEquals(36, tag.size());
        assertFalse(tag.toString().contains("agility"));
        assertFalse(tag.toString().contains("soulbound"));
        assertNotNull(json(exporter, "data/enhancedenchantbook/enchantment/agility.json"));
    }

    @Test void disabledTableHasNoCustomTableEntries() throws IOException {
        var config = new YamlConfiguration();
        config.set("enchanting_table.enabled", false);
        var exporter = exporter(config, new YamlConfiguration());
        exporter.exportDatapack();
        assertEquals(0, json(exporter, "data/minecraft/tags/enchantment/in_enchanting_table.json").getAsJsonArray("values").size());
    }

    @Test void automaticExportCanBeDisabled() {
        var config = new YamlConfiguration();
        config.set("datapack.auto-export", false);
        var exporter = exporter(config, new YamlConfiguration());
        exporter.exportDatapack();
        assertFalse(exporter.getDatapackDir().exists());
    }

    @Test void unsafeFolderNamesCannotEscapePluginDirectory() {
        for (String value : new String[]{"../outside", "..\\outside", "E:\\outside", "/absolute", "", "name\""}) {
            var config = new YamlConfiguration();
            config.set("datapack.folder-name", value);
            assertThrows(IllegalArgumentException.class, () -> exporter(config, new YamlConfiguration()), value);
        }
    }

    @Test void brokenYamlAndWriteFailureAreNotReportedAsSuccessfulExports() throws IOException {
        Files.writeString(data.resolve("config.yml"), "bad: [unclosed");
        assertThrows(IOException.class, () -> EnhancedEnchantBootstrap.loadConfig(data, "config.yml"));
        Files.writeString(data.resolve("datapacks"), "blocks directory creation");
        var exporter = exporter(new YamlConfiguration(), new YamlConfiguration());
        assertThrows(java.io.UncheckedIOException.class, exporter::exportDatapack);
    }

    @Test void itemTagsMatchPluginApplicabilityForCrossbowsBootsAndTools() throws IOException {
        var exporter = exporter(new YamlConfiguration(), new YamlConfiguration());
        exporter.exportDatapack();
        assertTrue(json(exporter, "data/enhancedenchantbook/tags/item/ranged_weapons.json").toString().contains("minecraft:crossbow"));
        var leapingItems = json(exporter, "data/enhancedenchantbook/tags/item/leaping_armor.json").getAsJsonArray("values");
        assertEquals(1, leapingItems.size());
        assertEquals("#minecraft:foot_armor", leapingItems.get(0).getAsString());
        assertEquals("#minecraft:pickaxes", json(exporter, "data/enhancedenchantbook/tags/item/smelting_tools.json").getAsJsonArray("values").get(0).getAsString());
        assertEquals(1,json(exporter, "data/enhancedenchantbook/tags/item/smelting_tools.json").getAsJsonArray("values").size());
        assertTrue(json(exporter, "data/enhancedenchantbook/tags/item/tools_and_weapons.json").toString().contains("#minecraft:swords"));
        assertEquals("#enhancedenchantbook:ranged_weapons", json(exporter, "data/enhancedenchantbook/enchantment/burst.json").get("supported_items").getAsString());
        assertEquals("#minecraft:enchantable/bow", json(exporter, "data/enhancedenchantbook/enchantment/supercharge.json").get("supported_items").getAsString());
        assertEquals("#minecraft:enchantable/crossbow", json(exporter, "data/enhancedenchantbook/enchantment/grappler.json").get("supported_items").getAsString());
        assertEquals("#minecraft:chest_armor", json(exporter, "data/enhancedenchantbook/enchantment/deflection.json").get("supported_items").getAsString());
        assertEquals("#enhancedenchantbook:shields", json(exporter, "data/enhancedenchantbook/enchantment/reflection.json").get("supported_items").getAsString());
        assertEquals("#enhancedenchantbook:shields", json(exporter, "data/enhancedenchantbook/enchantment/light_shield.json").get("supported_items").getAsString());
        assertEquals("#minecraft:foot_armor", json(exporter, "data/enhancedenchantbook/enchantment/flight.json").get("supported_items").getAsString());
        assertEquals("#minecraft:chest_armor", json(exporter, "data/enhancedenchantbook/enchantment/health_boost.json").get("supported_items").getAsString());
        assertEquals("#minecraft:foot_armor", json(exporter, "data/enhancedenchantbook/enchantment/acrobatics.json").get("supported_items").getAsString());
        assertEquals("#minecraft:pickaxes", json(exporter, "data/enhancedenchantbook/enchantment/vein_mining.json").get("supported_items").getAsString());
        assertEquals("#minecraft:enchantable/crossbow", json(exporter, "data/enhancedenchantbook/enchantment/overload.json").get("supported_items").getAsString());
        var mowingItems=json(exporter,"data/enhancedenchantbook/tags/item/mowing_tools.json").getAsJsonArray("values");
        assertEquals(1,mowingItems.size());assertEquals("#minecraft:hoes",mowingItems.get(0).getAsString());
        assertEquals("#enhancedenchantbook:leaping_armor", json(exporter, "data/enhancedenchantbook/enchantment/leaping.json").get("supported_items").getAsString());
    }

    @Test void nativeConflictsAndLevelBoundsAreExported() throws IOException {
        var enchants = new YamlConfiguration();
        enchants.set("enchantments.agility.max-level", 0);
        enchants.set("enchantments.burst.max-level", 1000);
        var exporter = exporter(new YamlConfiguration(), enchants);
        exporter.exportDatapack();
        assertEquals(1, json(exporter, "data/enhancedenchantbook/enchantment/agility.json").get("max_level").getAsInt());
        var burst = json(exporter, "data/enhancedenchantbook/enchantment/burst.json");
        assertEquals(255, burst.get("max_level").getAsInt());
        assertEquals("enhancedenchantbook:bomb_shot", burst.getAsJsonArray("exclusive_set").get(0).getAsString());
    }

    @Test void functionWeaponsAndNativeConflictsMatchTheRuntimeRules() throws IOException {
        var registry=new EnchantmentRegistry(null); registry.registerAll();
        var exporter=exporter(new YamlConfiguration(),new YamlConfiguration()); exporter.exportDatapack();
        for(var enchant:registry.getAllEnchants()) {
            var exclusive=json(exporter,"data/enhancedenchantbook/enchantment/"+enchant.getId()+".json").getAsJsonArray("exclusive_set");
            var keys=new java.util.HashSet<String>(); exclusive.forEach(e->keys.add(e.getAsString()));
            var expected=new java.util.HashSet<String>();
            enchant.getConflicts().forEach(c->expected.add("enhancedenchantbook:"+c));
            enchant.getVanillaConflicts().forEach(v->expected.add("minecraft:"+v));
            assertEquals(expected,keys);
        }
        var autoShotExclusive = json(exporter, "data/enhancedenchantbook/enchantment/auto_shot.json").getAsJsonArray("exclusive_set").toString();
        assertTrue(autoShotExclusive.contains("minecraft:quick_charge"));
        var grapplerExclusive = json(exporter, "data/enhancedenchantbook/enchantment/grappler.json").getAsJsonArray("exclusive_set").toString();
        assertFalse(grapplerExclusive.contains("enhancedenchantbook:auto_shot"));
        assertFalse(grapplerExclusive.contains("minecraft:quick_charge"));
        String function=Files.readString(exporter.getDatapackDir().toPath().resolve("data/enhancedenchantbook/function/test_all.mcfunction"));
        assertEquals(30,function.lines().filter(s->s.startsWith("give @s bow[") || s.startsWith("give @s crossbow[")).count());
        var pattern=java.util.regex.Pattern.compile("\"enhancedenchantbook:([a-z_]+)\":(\\d+)");
        for(String line:function.lines().filter(s->s.startsWith("give @s ") && !s.contains("enchanted_book[")).toList()) {
            String material=line.substring("give @s ".length()).split("[\\[ ]",2)[0];
            var matcher=pattern.matcher(line); var found=new java.util.ArrayList<String>();
            while(matcher.find()) {
                var enchant=registry.getEnchant(matcher.group(1));
                assertTrue(enchant.canEnchantMaterial(org.bukkit.Material.valueOf(material.toUpperCase())),line);
                for(String prior:found) assertFalse(enchant.conflictsWith(registry.getEnchant(prior)),line);
                found.add(enchant.getId());
            }
        }
    }
    @Test void upgradeArchivesOnlyRetiredManagedFilesAndRegeneratesOldDefinitions() throws IOException {
        var exporter=exporter(new YamlConfiguration(),new YamlConfiguration()); exporter.exportDatapack();
        Path root=exporter.getDatapackDir().toPath(), obsolete=root.resolve("data/retired_namespace/enchantment/retired.json"), custom=root.resolve("operator.json");
        Files.createDirectories(obsolete.getParent());
        Files.writeString(obsolete,"{}"); Files.writeString(custom,"{}");
        Path manifest=root.resolve(".eeb-managed-files.json");
        var list=JsonParser.parseString(Files.readString(manifest)).getAsJsonArray(); list.add("data/retired_namespace/enchantment/retired.json");
        Files.writeString(manifest,list.toString());
        Files.writeString(root.resolve("data/enhancedenchantbook/enchantment/smelting_touch.json"),"{}");
        exporter.exportDatapack();
        assertFalse(Files.exists(obsolete)); assertTrue(Files.exists(custom));
        assertEquals("#enhancedenchantbook:smelting_tools",json(exporter,"data/enhancedenchantbook/enchantment/smelting_touch.json").get("supported_items").getAsString());
        try(var files=Files.walk(data.resolve("datapack-backups"))) { assertEquals(1,files.filter(Files::isRegularFile).count()); }
        exporter.exportDatapack(); assertFalse(exporter.isNewlyExported());
    }
    @Test void corruptManagedManifestCannotMoveFilesOutsideThePack() throws IOException {
        var exporter=exporter(new YamlConfiguration(),new YamlConfiguration());exporter.exportDatapack();
        Path outside=data.resolve("keep.txt");Files.writeString(outside,"operator data");
        Files.writeString(exporter.getDatapackDir().toPath().resolve(".eeb-managed-files.json"),"[\"../../keep.txt\"]");
        assertThrows(java.io.UncheckedIOException.class,exporter::exportDatapack);
        assertEquals("operator data",Files.readString(outside));
    }
    @Test void soulboundNativeTagExactlyMatchesRuntimeEquipmentWithoutServer() throws IOException {
        var exporter=exporter(new YamlConfiguration(),new YamlConfiguration());exporter.exportDatapack();
        var actual=new java.util.HashSet<String>();
        json(exporter,"data/enhancedenchantbook/tags/item/soulbound_equipment.json")
                .getAsJsonArray("values").forEach(value->assertTrue(actual.add(value.getAsString())));
        var enchant=new net.akabox.enhancedenchantbook.enchantment.impl.combat.SoulboundEnchant(null);
        for(var material:org.bukkit.Material.values()) {
            assertEquals(enchant.canEnchantMaterial(material),actual.contains("minecraft:"+material.name().toLowerCase(java.util.Locale.ROOT)),material.name());
        }
        var definition=json(exporter,"data/enhancedenchantbook/enchantment/soulbound.json");
        assertEquals("#enhancedenchantbook:soulbound_equipment",definition.get("supported_items").getAsString());
        assertEquals(definition.get("supported_items"),definition.get("primary_items"));
    }
}
