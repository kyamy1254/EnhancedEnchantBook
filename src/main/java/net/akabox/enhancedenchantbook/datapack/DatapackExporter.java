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
 * - 厳格なアイテムタグ定義 (誤付与の完全防止)
 */
public class DatapackExporter {

    private final EnhancedEnchantBookPlugin plugin;
    private File datapackDir;
    private boolean newlyExported = false;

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
        this.datapackDir = new File(worldDir, "datapacks/" + folderName);

        if (!datapackDir.exists()) {
            datapackDir.mkdirs();
            newlyExported = true;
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

        // 1. pack.mcmeta の生成 (1.21〜26.1+ 全バージョン両対応: min 48 〜 max 105)
        File packMetaFile = new File(datapackDir, "pack.mcmeta");
        String packMetaContent = """
                {
                  "pack": {
                    "pack_format": 48,
                    "supported_formats": {
                      "min_inclusive": 48,
                      "max_inclusive": 105
                    },
                    "description": "EnhancedEnchantBook Custom Enchantments Datapack"
                  }
                }
                """;
        writeFileIfChanged(packMetaFile, packMetaContent);

        // 2. カスタムアイテムタグの出力 (対象外アイテムへの付与を完全にブロック)
        exportItemTags(datapackDir);

        // 3. 各カスタムエンチャントの JSON 出力 (enhancedenchantbook 名前空間)
        for (CustomEnchant enchant : plugin.getRegistry().getAllEnchants()) {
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
        var tableEnchants = plugin.getRegistry().getAllEnchants().stream()
                .filter(e -> !e.getId().equals("soulbound"))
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

        plugin.getLogger().info("Datapack exported to " + datapackDir.getPath());
    }

    private void exportItemTags(File datapackDir) {
        // pickaxes_and_shovels
        writeFileIfChanged(new File(datapackDir, "data/enhancedenchantbook/tags/item/pickaxes_and_shovels.json"), """
                {
                  "replace": false,
                  "values": [
                    "#minecraft:pickaxes",
                    "#minecraft:shovels"
                  ]
                }
                """);

        // mowing_tools
        writeFileIfChanged(new File(datapackDir, "data/enhancedenchantbook/tags/item/mowing_tools.json"), """
                {
                  "replace": false,
                  "values": [
                    "#minecraft:hoes",
                    "minecraft:shears"
                  ]
                }
                """);

        // swords_and_axes
        writeFileIfChanged(new File(datapackDir, "data/enhancedenchantbook/tags/item/swords_and_axes.json"), """
                {
                  "replace": false,
                  "values": [
                    "#minecraft:swords",
                    "#minecraft:axes"
                  ]
                }
                """);

        // shields
        writeFileIfChanged(new File(datapackDir, "data/enhancedenchantbook/tags/item/shields.json"), """
                {
                  "replace": false,
                  "values": [
                    "minecraft:shield"
                  ]
                }
                """);
    }

    private String generateEnchantmentJson(CustomEnchant enchant) {
        String id = enchant.getId();
        String name = enchant.getName("ja");
        int maxLvl = enchant.getMaxLevel();
        String targetTag = getSupportedItemTag(id);

        return String.format("""
                {
                  "description": {
                    "translate": "enchantment.enhancedenchantbook.%s",
                    "fallback": "%s"
                  },
                  "supported_items": "%s",
                  "primary_items": "%s",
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
                """, id, name, targetTag, targetTag, enchant.getTier().getDefaultWeight(), maxLvl);
    }

    private String getSupportedItemTag(String id) {
        return switch (id) {
            case "lumberjack" -> "#minecraft:axes";
            case "wide_mining", "experience_boost" -> "#enhancedenchantbook:pickaxes_and_shovels";
            case "smelting_touch" -> "#minecraft:pickaxes";
            case "telepathy" -> "#minecraft:enchantable/mining";
            case "wide_harvesting", "auto_plant", "wide_plowing" -> "#minecraft:hoes";
            case "wide_mowing" -> "#enhancedenchantbook:mowing_tools";
            case "auto_shot" -> "#minecraft:enchantable/crossbow";
            case "burst", "bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot" -> "#minecraft:enchantable/bow";
            case "bloodsucking" -> "#enhancedenchantbook:swords_and_axes";
            case "shield_of_thorn" -> "#enhancedenchantbook:shields";
            case "deflection", "anti_venom" -> "#minecraft:chest_armor";
            case "agility", "antigravity" -> "#minecraft:foot_armor";
            case "leaping" -> "#minecraft:leg_armor";
            case "night_vision" -> "#minecraft:head_armor";
            case "soulbound" -> "#minecraft:enchantable/durability";
            default -> "#minecraft:enchantable/durability";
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
                newlyExported = true;
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to write datapack file: " + file.getPath() + " (" + e.getMessage() + ")");
        }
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

        // ツール・武器・防具
        sb.append("give @s diamond_pickaxe[enchantments={levels:{\"enhancedenchantbook:wide_mining\":1,\"enhancedenchantbook:smelting_touch\":1,\"enhancedenchantbook:telepathy\":1,\"enhancedenchantbook:experience_boost\":3}}] 1\n");
        sb.append("give @s diamond_shovel[enchantments={levels:{\"enhancedenchantbook:wide_mining\":1,\"enhancedenchantbook:smelting_touch\":1,\"enhancedenchantbook:telepathy\":1}}] 1\n");
        sb.append("give @s diamond_axe[enchantments={levels:{\"enhancedenchantbook:lumberjack\":1,\"enhancedenchantbook:smelting_touch\":1,\"enhancedenchantbook:telepathy\":1}}] 1\n");
        sb.append("give @s diamond_hoe[enchantments={levels:{\"enhancedenchantbook:wide_harvesting\":1,\"enhancedenchantbook:auto_plant\":1,\"enhancedenchantbook:wide_mowing\":1,\"enhancedenchantbook:wide_plowing\":1}}] 1\n");
        sb.append("give @s netherite_sword[enchantments={levels:{\"enhancedenchantbook:bloodsucking\":3,\"enhancedenchantbook:telepathy\":1,\"enhancedenchantbook:experience_boost\":3}}] 1\n");
        sb.append("give @s shield[enchantments={levels:{\"enhancedenchantbook:shield_of_thorn\":3}}] 1\n");
        sb.append("give @s netherite_chestplate[enchantments={levels:{\"enhancedenchantbook:deflection\":3,\"enhancedenchantbook:anti_venom\":1,\"enhancedenchantbook:soulbound\":1}}] 1\n");
        sb.append("give @s crossbow[enchantments={levels:{\"enhancedenchantbook:auto_shot\":2,\"enhancedenchantbook:burst\":3,\"enhancedenchantbook:bomb_shot\":1,\"enhancedenchantbook:poison_shot\":2,\"enhancedenchantbook:frozen_shot\":2,\"enhancedenchantbook:harpoon_shot\":1}}] 1\n");
        sb.append("give @s bow[enchantments={levels:{\"enhancedenchantbook:burst\":3,\"enhancedenchantbook:bomb_shot\":1,\"enhancedenchantbook:poison_shot\":2,\"enhancedenchantbook:frozen_shot\":2,\"enhancedenchantbook:harpoon_shot\":1}}] 1\n");
        sb.append("give @s netherite_helmet[enchantments={levels:{\"enhancedenchantbook:night_vision\":1}}] 1\n");
        sb.append("give @s netherite_leggings[enchantments={levels:{\"enhancedenchantbook:leaping\":2}}] 1\n");
        sb.append("give @s netherite_boots[enchantments={levels:{\"enhancedenchantbook:agility\":2,\"enhancedenchantbook:leaping\":2,\"enhancedenchantbook:antigravity\":1}}] 1\n");
        sb.append("give @s arrow 64\n");
        sb.append("give @s firework_rocket 64\n\n");

        // 全24種のエンチャント本
        sb.append("# 全24種カスタムエンチャント本\n");
        for (CustomEnchant enchant : plugin.getRegistry().getAllEnchants()) {
            sb.append("give @s enchanted_book[stored_enchantments={levels:{\"enhancedenchantbook:")
                    .append(enchant.getId()).append("\":").append(enchant.getMaxLevel()).append("}}] 1\n");
        }

        sb.append("\ntellraw @s {\"text\":\"[EnhancedEnchantBook] テストキットの付与が完了しました！\",\"color\":\"green\"}\n");
        writeFileIfChanged(funcFile, sb.toString());
    }

    /**
     * Paper DatapackManager を用いてデータパックを自動認識・有効化
     * @return サーバーデータのリロード (reloadData) が必要かどうか
     */
    public boolean syncAndEnableDatapack() {
        if (!plugin.getConfigManager().getConfig().getBoolean("datapack.auto-export", true)) {
            return false;
        }

        String packName = getDatapackPackName();
        boolean needsReload = newlyExported;

        try {
            var datapackManager = plugin.getServer().getDatapackManager();
            datapackManager.refreshPacks();

            var pack = datapackManager.getPack(packName);
            if (pack != null) {
                if (!pack.isEnabled()) {
                    pack.setEnabled(true);
                    plugin.getLogger().info("[Datapack] データパック '" + packName + "' を自動的に有効化しました。");
                    needsReload = true;
                } else {
                    plugin.getLogger().info("[Datapack] データパック '" + packName + "' は既に有効化されています。");
                }
            } else {
                plugin.getLogger().warning("[Datapack] PackRepositoryに '" + packName + "' が見つかりませんでした。コンソールコマンドでの有効化を試みます。");
                plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "datapack enable \"" + packName + "\"");
                needsReload = true;
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[Datapack] DatapackManager APIの実行中に例外が発生しました: " + t.getMessage());
            try {
                plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "datapack enable \"" + packName + "\"");
                needsReload = true;
            } catch (Throwable ignored) {
            }
        }

        return needsReload;
    }

    public boolean isNewlyExported() {
        return newlyExported;
    }

    public File getDatapackDir() {
        return datapackDir;
    }

    public String getDatapackPackName() {
        String folderName = plugin.getConfigManager().getConfig().getString("datapack.folder-name", "enhanced_enchantments");
        return "file/" + folderName;
    }
}
