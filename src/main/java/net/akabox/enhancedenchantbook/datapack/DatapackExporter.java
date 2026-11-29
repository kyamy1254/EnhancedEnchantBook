package net.akabox.enhancedenchantbook.datapack;

import net.akabox.enhancedenchantbook.command.TestKitLayout;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.Material;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.SoulboundEnchant;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * Minecraft 26.1.2 / 26.2 向けデータパック自動エクスポートクラス
 * - カスタムエンチャント (enhancedenchantbook:*)
 * - 厳格なアイテムタグ定義 (誤付与の完全防止)
 */
public class DatapackExporter {

    private final FileConfiguration config;
    private final FileConfiguration enchantmentsConfig;
    private final Collection<CustomEnchant> enchants;
    private final Logger logger;
    private final File dataFolder;
    private File datapackDir;
    private boolean newlyExported = false;
    private final java.util.Set<String> managedFiles=new java.util.TreeSet<>();

    public DatapackExporter(EnhancedEnchantBookPlugin plugin) {
        this(plugin.getConfigManager().getConfig(), plugin.getConfigManager().getEnchantmentsConfig(),
                plugin.getRegistry().getAllEnchants(), plugin.getDataFolder(), plugin.getLogger());
    }

    public DatapackExporter(FileConfiguration config, FileConfiguration enchantmentsConfig,
                            Collection<CustomEnchant> enchants, File dataFolder, Logger logger) {
        this.config = config;
        this.enchantmentsConfig = enchantmentsConfig;
        this.enchants = enchants;
        this.dataFolder = dataFolder;
        this.logger = logger;
        this.datapackDir = new File(dataFolder, "datapacks/" + validatedFolderName(config));
    }

    static String validatedFolderName(FileConfiguration config) {
        String name = config.getString("datapack.folder-name", "enhanced_enchantments");
        if (name == null || !name.matches("[a-z0-9][a-z0-9_-]*")) {
            throw new IllegalArgumentException("datapack.folder-name must contain only lowercase letters, digits, '_' or '-'");
        }
        return name;
    }

    public void exportDatapack() {
        newlyExported = false;
        managedFiles.clear();
        if (!config.getBoolean("datapack.auto-export", true)) {
            return;
        }

        // 1. pack.mcmeta: 26.1.2 (101.0) through 26.2 (107.1).
        File packMetaFile = new File(datapackDir, "pack.mcmeta");
        String packMetaContent = """
                {
                  "pack": {
                    "pack_format": 101,
                    "min_format": [101, 0],
                    "max_format": [107, 1],
                    "description": "EnhancedEnchantBook Custom Enchantments Datapack"
                  }
                }
                """;
        writeFileIfChanged(packMetaFile, packMetaContent);

        // 2. カスタムアイテムタグの出力 (対象外アイテムへの付与を完全にブロック)
        exportItemTags();

        // 3. 各カスタムエンチャントの JSON 出力 (enhancedenchantbook 名前空間)
        for (CustomEnchant enchant : enchants) {
            String json = generateEnchantmentJson(enchant);
            File enchantFile = new File(datapackDir, "data/enhancedenchantbook/enchantment/" + enchant.getId() + ".json");
            writeFileIfChanged(enchantFile, json);
        }

        // 4. エンチャントテーブル出現タグ (トレジャーエンチャント soulbound は除外)
        File enchantTableTag = new File(datapackDir, "data/minecraft/tags/enchantment/in_enchanting_table.json");
        StringBuilder tableJson = new StringBuilder("""
                {
                  "replace": false,
                  "values": [
                """);
        int idx = 0;
        var tableEnchants = enchants.stream()
                .filter(e -> !e.getId().equals("soulbound")
                        && enchantmentsConfig.getBoolean("enchantments." + e.getId() + ".enabled", true)
                        && config.getBoolean("enchanting_table.enabled", true))
                .toList();

        for (CustomEnchant enchant : tableEnchants) {
            tableJson.append("    {\n");
            tableJson.append("      \"id\": \"enhancedenchantbook:").append(enchant.getId()).append("\",\n");
            tableJson.append("      \"required\": false\n");
            tableJson.append("    }");
            if (++idx < tableEnchants.size()) {
                tableJson.append(",");
            }
            tableJson.append("\n");
        }
        tableJson.append("  ]\n}");
        writeFileIfChanged(enchantTableTag, tableJson.toString());

        // 5. テスト用 mcfunction の出力 (enhancedenchantbook:test_all)
        exportTestFunction(datapackDir);
        updateManagedManifest();

        logger.info("Datapack exported to " + datapackDir.getPath());
    }

    private void exportItemTags() {
        writeItemTag("smelting_tools", "#minecraft:pickaxes");
        writeItemTag("tools_and_weapons", "#minecraft:pickaxes", "#minecraft:shovels", "#minecraft:axes",
                "#minecraft:hoes", "#minecraft:swords", "minecraft:bow", "minecraft:crossbow");
        writeItemTag("ranged_weapons", "minecraft:bow", "minecraft:crossbow");
        writeItemTag("leaping_armor", "#minecraft:foot_armor");
        writeItemTag("pickaxes_and_shovels", "#minecraft:pickaxes", "#minecraft:shovels");
        writeItemTag("mowing_tools", "#minecraft:hoes");
        writeItemTag("swords_and_axes", "#minecraft:swords", "#minecraft:axes");
        writeItemTag("shields", "minecraft:shield");
        writeItemTag("chestplates_and_shields", "#minecraft:chest_armor", "minecraft:shield");
        writeItemTag("soulbound_equipment", java.util.Arrays.stream(Material.values())
                .filter(SoulboundEnchant::isEquipment)
                .map(material -> "minecraft:" + material.name().toLowerCase(Locale.ROOT))
                .toArray(String[]::new));
    }

    private void writeItemTag(String id, String... values) {
        String json = "{\"replace\":false,\"values\":[\"" + String.join("\",\"", values) + "\"]}\n";
        writeFileIfChanged(new File(datapackDir, "data/enhancedenchantbook/tags/item/" + id + ".json"), json);
    }

    private String generateEnchantmentJson(CustomEnchant enchant) {
        String id = enchant.getId();
        String name = enchantmentsConfig.getString("enchantments." + id + ".name", enchant.getName("ja"));
        int maxLvl = Math.max(1, Math.min(255, enchantmentsConfig.getInt("enchantments." + id + ".max-level", enchant.getMaxLevel())));
        EnchantmentTier tier;
        try {
            tier = EnchantmentTier.valueOf(enchantmentsConfig.getString("enchantments." + id + ".tier", enchant.getTier().name()).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            tier = enchant.getTier();
        }
        String targetTag = getSupportedItemTag(id);
        var exclusive = new java.util.TreeSet<String>();
        for (String conflict : enchant.getConflicts()) exclusive.add(CustomEnchant.NAMESPACE + ":" + conflict);
        for (String vanillaConflict : enchant.getVanillaConflicts()) exclusive.add("minecraft:" + vanillaConflict);

        return String.format("""
                {
                  "description": {
                    "translate": "enchantment.enhancedenchantbook.%s",
                    "fallback": %s
                  },
                  "supported_items": "%s",
                  "primary_items": "%s",
                  "exclusive_set": [%s],
                  "weight": %d,
                  "max_level": %d,
                  "min_cost": {
                    "base": 10,
                    "per_level_above_first": 5
                  },
                  "max_cost": {
                    "base": 50,
                    "per_level_above_first": 5
                  },
                  "anvil_cost": 4,
                  "slots": [
                    "any"
                  ]
                }
                """, id, new com.google.gson.Gson().toJson(name), targetTag, targetTag,
                exclusive.stream().map(c -> "\"" + c + "\"")
                        .collect(java.util.stream.Collectors.joining(",")), Math.max(1,tier.getDefaultWeight()/20), maxLvl);
    }

    private String getSupportedItemTag(String id) {
        return switch (id) {
            case "lumberjack" -> "#minecraft:axes";
            case "wide_mining" -> "#enhancedenchantbook:pickaxes_and_shovels";
            case "smelting_touch" -> "#enhancedenchantbook:smelting_tools";
            case "telepathy", "experience_boost" -> "#enhancedenchantbook:tools_and_weapons";
            case "wide_harvesting", "auto_plant", "wide_plowing" -> "#minecraft:hoes";
            case "wide_mowing" -> "#enhancedenchantbook:mowing_tools";
            case "auto_shot", "grappler" -> "#minecraft:enchantable/crossbow";
            case "homing_shot", "supercharge" -> "#minecraft:enchantable/bow";
            case "trajectory_view", "burst", "bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot",
                     "recoil", "levitation_arrow" -> "#enhancedenchantbook:ranged_weapons";
            case "executioner" -> "#enhancedenchantbook:swords_and_axes";
            case "bloodsucking" -> "#enhancedenchantbook:swords_and_axes";
            case "shield_of_thorn" -> "#enhancedenchantbook:shields";
            case "deflection" -> "#enhancedenchantbook:chestplates_and_shields";
            case "anti_venom" -> "#minecraft:chest_armor";
            case "agility", "antigravity" -> "#minecraft:foot_armor";
            case "leaping" -> "#enhancedenchantbook:leaping_armor";
            case "night_vision" -> "#minecraft:head_armor";
            case "soulbound" -> "#enhancedenchantbook:soulbound_equipment";
            default -> "#minecraft:enchantable/durability";
        };
    }

    private void writeFileIfChanged(File file, String content) {
        String relative=datapackDir.toPath().toAbsolutePath().normalize().relativize(file.toPath().toAbsolutePath().normalize()).toString().replace('\\','/');
        if(!relative.equals(".eeb-managed-files.json")) managedFiles.add(relative);
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                java.nio.file.Files.createDirectories(parent.toPath());
            }

            if (file.exists()) {
                String existing = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                if (existing.equals(content)) {
                    return;
                }
            }

            var temporary=java.nio.file.Files.createTempFile(parent.toPath(),"eeb-pack-",".tmp");
            try {
                java.nio.file.Files.writeString(temporary,content,StandardCharsets.UTF_8);
                try { java.nio.file.Files.move(temporary,file.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                catch(java.nio.file.AtomicMoveNotSupportedException ex) { java.nio.file.Files.move(temporary,file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                newlyExported=true;
            } finally { java.nio.file.Files.deleteIfExists(temporary); }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("Failed to write datapack file: " + file.getPath(), e);
        }
    }

    /** Retired generated files are archived; unrelated operator files remain untouched. */
    private void updateManagedManifest() {
        var root=datapackDir.toPath().toAbsolutePath().normalize();
        var manifest=root.resolve(".eeb-managed-files.json");
        try {
            if(java.nio.file.Files.exists(manifest)) {
                var previous=com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(manifest,StandardCharsets.UTF_8)).getAsJsonArray();
                java.util.List<java.nio.file.Path> retired=new java.util.ArrayList<>();
                for(var entry:previous) {
                    String name=entry.getAsString();
                    var path=root.resolve(name).normalize();
                    // The manifest records generated ownership; retired namespaces need no compatibility branch.
                    boolean owned=name.equals("pack.mcmeta") || name.matches(
                            "data/[a-z0-9_.-]+/(?:enchantment|tags/(?:item|enchantment)|function)/[a-z0-9_./-]+\\.(?:json|mcfunction)");
                    if(!owned || name.contains("\\") || !path.startsWith(root) || path.equals(root))
                        throw new IOException("Unsafe generated datapack manifest entry: "+name);
                    if(!managedFiles.contains(name) && java.nio.file.Files.isRegularFile(path)) retired.add(path);
                }
                if(!retired.isEmpty()) {
                    var backup=dataFolder.toPath().resolve("datapack-backups").resolve(java.util.UUID.randomUUID().toString());
                    for(var path:retired) {
                        var target=backup.resolve(root.relativize(path)); java.nio.file.Files.createDirectories(target.getParent());
                        java.nio.file.Files.move(path,target); newlyExported=true;
                    }
                }
            }
            writeFileIfChanged(manifest.toFile(),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(managedFiles)+"\n");
        } catch(IOException | com.google.gson.JsonParseException ex) { throw new java.io.UncheckedIOException("Cannot update generated datapack manifest",ex instanceof IOException io?io:new IOException(ex)); }
    }

    /**
     * 全エンチャント検証用の Minecraft ファンクション (.mcfunction) を出力
     */
    private void exportTestFunction(File datapackDir) {
        File funcFile = new File(datapackDir, "data/enhancedenchantbook/function/test_all.mcfunction");
        StringBuilder sb = new StringBuilder();
        sb.append("# ==============================================================================\n");
        sb.append("# EnhancedEnchantBook 全エンチャントテスト用ファンクション\n");
        sb.append("# 実行方法: /function enhancedenchantbook:test_all\n");
        sb.append("# ==============================================================================\n\n");
        sb.append("tellraw @s {\"text\":\"[EnhancedEnchantBook] 全エンチャントテストキットを付与します...\",\"color\":\"aqua\"}\n\n");

        // ツール・武器・防具 (Minecraft 1.21.5+ / 26.1+ コンポーネント構文)
        sb.append("give @s diamond_pickaxe[enchantments={\"enhancedenchantbook:wide_mining\":1,\"enhancedenchantbook:smelting_touch\":1,\"enhancedenchantbook:telepathy\":1,\"enhancedenchantbook:experience_boost\":3}] 1\n");
        sb.append("give @s diamond_shovel[enchantments={\"enhancedenchantbook:wide_mining\":1,\"enhancedenchantbook:telepathy\":1}] 1\n");
        sb.append("give @s diamond_axe[enchantments={\"enhancedenchantbook:lumberjack\":1,\"enhancedenchantbook:telepathy\":1}] 1\n");
        sb.append("give @s diamond_hoe[enchantments={\"enhancedenchantbook:wide_harvesting\":1,\"enhancedenchantbook:auto_plant\":1,\"enhancedenchantbook:wide_mowing\":1,\"enhancedenchantbook:wide_plowing\":1}] 1\n");
        sb.append("give @s netherite_sword[enchantments={\"enhancedenchantbook:bloodsucking\":3,\"enhancedenchantbook:executioner\":2,\"enhancedenchantbook:telepathy\":1,\"enhancedenchantbook:experience_boost\":3}] 1\n");
        sb.append("give @s shield[enchantments={\"enhancedenchantbook:shield_of_thorn\":3,\"enhancedenchantbook:deflection\":3}] 1\n");
        sb.append("give @s netherite_chestplate[enchantments={\"enhancedenchantbook:deflection\":3,\"enhancedenchantbook:anti_venom\":1,\"enhancedenchantbook:soulbound\":1}] 1\n");
        for(var weapon:TestKitLayout.ranged()) {
            var levels=new java.util.TreeMap<String,Integer>();
            weapon.custom().forEach((id,level)->levels.put("enhancedenchantbook:"+id,Math.min(level,
                    enchantmentsConfig.getInt("enchantments."+id+".max-level",level))));
            weapon.vanilla().forEach((id,level)->levels.put("minecraft:"+id,level));
            sb.append("give @s ").append(weapon.material().name().toLowerCase(Locale.ROOT));
            sb.append("[custom_name={text:").append(new com.google.gson.Gson().toJson("[EEB検証] "+weapon.name())).append("}");
            if(!levels.isEmpty()) {
                sb.append(",enchantments={"); int count=0;
                for(var entry:levels.entrySet()) {
                    if(count++>0) sb.append(',');
                    sb.append('"').append(entry.getKey()).append("\":").append(entry.getValue());
                }
                sb.append('}');
            }
            sb.append("] 1\n");
        }
        sb.append("give @s netherite_helmet[enchantments={\"enhancedenchantbook:night_vision\":1}] 1\n");
        sb.append("give @s netherite_leggings 1\n");
        sb.append("give @s netherite_boots[enchantments={\"enhancedenchantbook:agility\":2,\"enhancedenchantbook:leaping\":2,\"enhancedenchantbook:antigravity\":1}] 1\n");
        sb.append("give @s arrow 64\n");
        sb.append("give @s spectral_arrow 16\n");
        sb.append("give @s tipped_arrow[potion_contents={potion:\"minecraft:healing\"}] 16\n");
        sb.append("give @s firework_rocket[fireworks={flight_duration:1,explosions:[{shape:\"large_ball\",colors:[I;16711680,16753920],has_trail:true}]}] 32\n\n");

        // 全31種のエンチャント本
        sb.append("# 全31種カスタムエンチャント本\n");
        for (CustomEnchant enchant : enchants) {
            sb.append("give @s enchanted_book[stored_enchantments={\"enhancedenchantbook:")
                    .append(enchant.getId()).append("\":")
                    .append(Math.max(1, Math.min(255, enchantmentsConfig.getInt("enchantments." + enchant.getId() + ".max-level", enchant.getMaxLevel()))))
                    .append("}] 1\n");
        }

        sb.append("\ntellraw @s {\"text\":\"[EnhancedEnchantBook] テストキットの付与が完了しました！\",\"color\":\"green\"}\n");
        writeFileIfChanged(funcFile, sb.toString());
    }

    public boolean isNewlyExported() {
        return newlyExported;
    }

    public File getDatapackDir() {
        return datapackDir;
    }

    public String getDatapackPackName() {
        return "EnhancedEnchantBook/" + validatedFolderName(config);
    }
}
