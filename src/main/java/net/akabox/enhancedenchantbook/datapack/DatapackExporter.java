package net.akabox.enhancedenchantbook.datapack;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Minecraft 1.21+ / 26.1+ 向けデータパック自動エクスポートクラス
 * - カスタムエンチャント (enhancedenchantbook:*)
 * ※ バニラエンチャント (minecraft:*) は上書きせずそのまま保持
 */
public class DatapackExporter {

    private final EnhancedEnchantBookPlugin plugin;

    public DatapackExporter(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    public void exportDatapack() {
        if (!plugin.getConfigManager().getConfig().getBoolean("datapack.auto-export", true)) {
            return;
        }

        String worldName = resolveLevelName();
        String folderName = plugin.getConfigManager().getConfig().getString("datapack.folder-name", "enhanced_enchantments");
        File worldDir = new File(worldName);
        if (!worldDir.exists()) {
            File containerDir = plugin.getServer().getWorldContainer();
            if (containerDir != null) {
                File candidate = new File(containerDir, worldName);
                if (candidate.exists()) {
                    worldDir = candidate;
                }
            }
        }
        File datapackDir = new File(worldDir, "datapacks/" + folderName);

        if (!datapackDir.exists()) {
            datapackDir.mkdirs();
        }

        // 旧バージョンの rppacks ディレクトリが存在する場合は重複を防ぐため削除
        File legacyDir = new File(datapackDir, "data/rppacks");
        if (legacyDir.exists()) {
            deleteRecursively(legacyDir);
        }

        // バニラエンチャントの不要な上書きフォルダが存在する場合は削除
        File vanillaDir = new File(datapackDir, "data/minecraft/enchantment");
        if (vanillaDir.exists()) {
            deleteRecursively(vanillaDir);
        }

        // pack.mcmeta の生成 (1.21〜26.1+ 全バージョン両対応: min 48 〜 max 105)
        File packMetaFile = new File(datapackDir, "pack.mcmeta");
        String packMetaContent = """
                {
                  "pack": {
                    "pack_format": 101,
                    "min_format": 101,
                    "max_format": 101,
                    "description": "EnhancedEnchantBook Custom Enchantments Datapack"
                  }
                }
                """;
        writeFileIfChanged(packMetaFile, packMetaContent);

        // 1. 各カスタムエンチャントの JSON 出力 (enhancedenchantbook 名前空間のみ)
        for (CustomEnchant enchant : plugin.getRegistry().getAllEnchants()) {
            String json = generateEnchantmentJson(enchant);
            File enchantFile = new File(datapackDir, "data/enhancedenchantbook/enchantment/" + enchant.getId() + ".json");
            writeFileIfChanged(enchantFile, json);
        }

        // 2. エンチャントテーブル出現タグ (replace: false, required: false)
        File enchantTableTag = new File(datapackDir, "data/minecraft/tags/enchantment/in_enchanting_table.json");
        StringBuilder tableJson = new StringBuilder("""
                {
                  "replace": false,
                  "values": [
                """);
        int idx = 0;
        for (CustomEnchant enchant : plugin.getRegistry().getAllEnchants()) {
            tableJson.append("    {\n");
            tableJson.append("      \"id\": \"enhancedenchantbook:").append(enchant.getId()).append("\",\n");
            tableJson.append("      \"required\": false\n");
            tableJson.append("    }");
            if (++idx < plugin.getRegistry().getAllEnchants().size()) {
                tableJson.append(",");
            }
            tableJson.append("\n");
        }
        tableJson.append("  ]\n}");
        writeFileIfChanged(enchantTableTag, tableJson.toString());

        plugin.getLogger().info("Datapack exported to " + datapackDir.getPath());
    }

    private String generateEnchantmentJson(CustomEnchant enchant) {
        String id = enchant.getId();
        String name = enchant.getName("ja");
        int maxLvl = enchant.getMaxLevel();

        return String.format("""
                {
                  "description": {
                    "translate": "enchantment.enhancedenchantbook.%s",
                    "fallback": "%s"
                  },
                  "supported_items": "#minecraft:enchantable/%s",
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
                    "mainhand"
                  ]
                }
                """, id, name, getSupportedItemTag(id), enchant.getTier().getDefaultWeight(), maxLvl);
    }

    private String getSupportedItemTag(String id) {
        return switch (id) {
            case "lumberjack" -> "mining_loot";
            case "wide_mining", "smelting_touch", "telepathy", "experience_boost" -> "mining";
            case "wide_harvesting", "auto_plant", "wide_mowing", "wide_plowing" -> "durability";
            case "auto_shot" -> "crossbow";
            case "burst", "bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot" -> "bow";
            case "bloodsucking" -> "weapon";
            case "shield_of_thorn" -> "durability";
            case "deflection", "anti_venom" -> "chest_armor";
            case "agility", "antigravity" -> "foot_armor";
            case "leaping" -> "leg_armor";
            case "night_vision" -> "head_armor";
            case "soulbound" -> "durability";
            default -> "durability";
        };
    }

    private String resolveLevelName() {
        File propertiesFile = new File("server.properties");
        if (propertiesFile.exists()) {
            Properties properties = new Properties();
            try (FileInputStream in = new FileInputStream(propertiesFile)) {
                properties.load(in);
                return properties.getProperty("level-name", "world");
            } catch (IOException ignored) {
            }
        }
        return "world";
    }

    private void deleteRecursively(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }

    private void writeFileIfChanged(File file, String content) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            if (file.exists()) {
                String existing = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                if (existing.equals(content)) {
                    return;
                }
            }

            try (FileWriter writer = new FileWriter(file, StandardCharsets.UTF_8)) {
                writer.write(content);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to write datapack file: " + file.getPath() + " (" + e.getMessage() + ")");
        }
    }
}
