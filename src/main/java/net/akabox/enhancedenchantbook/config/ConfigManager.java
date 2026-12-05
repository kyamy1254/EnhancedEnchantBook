package net.akabox.enhancedenchantbook.config;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 各種設定ファイルの管理クラス
 */
public class ConfigManager {

    private final EnhancedEnchantBookPlugin plugin;
    private FileConfiguration config;
    private FileConfiguration enchantmentsConfig;
    private FileConfiguration vanillaLimitsConfig;
    private FileConfiguration lootConfig;
    private FileConfiguration messagesConfig;
    private FileConfiguration japaneseMessages;
    private FileConfiguration englishMessages;
    private ConfigEditor configEditor;
    private String language = "ja";

    public ConfigManager(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadConfigs() {
        java.util.List<ConfigFiles.Loaded> upgrades = new java.util.ArrayList<>();
        // Commit a complete, validated snapshot. Failed reloads preserve the current settings.
        YamlConfiguration nextConfig = loadYaml("config.yml", upgrades);
        YamlConfiguration nextEnchants = loadYaml("enchantments.yml", upgrades);
        YamlConfiguration nextLimits = loadYaml("vanilla_limits.yml", upgrades);
        YamlConfiguration nextLoot = loadYaml("loot.yml", upgrades);
        String nextLanguage = nextConfig.getString("language", "ja");
        YamlConfiguration japanese = loadYaml("messages_ja.yml", upgrades);
        YamlConfiguration english = loadYaml("messages_en.yml", upgrades);
        FileConfiguration nextMessages = "en".equals(nextLanguage) ? english : japanese;
        // No files are changed until the complete snapshot has passed validation.
        try {
            for (var upgrade : upgrades) {
                ConfigFiles.save(upgrade);
                if(upgrade.changed()) plugin.getLogger().info("Updated missing settings: " + upgrade.path().getFileName());
            }
        } catch(java.io.IOException ex) { throw new IllegalArgumentException("Cannot update config files", ex); }
        config = nextConfig;
        enchantmentsConfig = nextEnchants;
        vanillaLimitsConfig = nextLimits;
        lootConfig = nextLoot;
        japaneseMessages = japanese;
        englishMessages = english;
        messagesConfig = nextMessages;
        language = nextLanguage;
        configEditor = new ConfigEditor(
                plugin.getDataFolder().toPath(),
                nextConfig,
                nextEnchants,
                nextLimits,
                nextLoot
        );
    }

    private YamlConfiguration loadYaml(String fileName, java.util.List<ConfigFiles.Loaded> upgrades) {
        File file = new File(plugin.getDataFolder(), fileName);
        try {
            var loaded=ConfigFiles.read(plugin.getDataFolder().toPath(),fileName);
            upgrades.add(loaded);
            var yaml=loaded.yaml();
            var defaults=yaml.getDefaults();
            if (!fileName.startsWith("messages_")) for (String key : yaml.getKeys(true)) {
                if (!(yaml.get(key) instanceof org.bukkit.configuration.ConfigurationSection)
                        && !defaults.contains(key) && !key.startsWith("limits.") && !key.equals("display-color"))
                    plugin.getLogger().warning(fileName + ": unknown setting " + key);
            }
            return yaml;
        } catch (java.io.IOException ex) {
            throw new IllegalArgumentException("Cannot load " + file, ex);
        }
    }

    public void reload() {
        loadConfigs();
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public FileConfiguration getEnchantmentsConfig() {
        return enchantmentsConfig;
    }

    public FileConfiguration getVanillaLimitsConfig() {
        return vanillaLimitsConfig;
    }

    public FileConfiguration getLootConfig() {
        return lootConfig;
    }

    public String getLanguage() {
        return language;
    }

    /** 言語設定の変更をメッセージ束へ即時反映する。 */
    public void applyLanguage(String nextLanguage) {
        if ("en".equalsIgnoreCase(nextLanguage)) {
            this.language = "en";
            if (this.englishMessages != null) {
                this.messagesConfig = this.englishMessages;
            }
        } else {
            this.language = "ja";
            if (this.japaneseMessages != null) {
                this.messagesConfig = this.japaneseMessages;
            }
        }
    }

    /** 設定エディタを取得する。 */
    public ConfigEditor getConfigEditor() {
        return configEditor;
    }

    public String getMessage(String key) {
        if (messagesConfig != null && messagesConfig.contains(key)) {
            return messagesConfig.getString(key);
        }
        return key;
    }
}
