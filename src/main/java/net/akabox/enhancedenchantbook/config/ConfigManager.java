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
    private String language = "ja";

    public ConfigManager(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadConfigs() {
        // config.yml
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();

        this.language = config.getString("language", "ja");

        // enchantments.yml
        this.enchantmentsConfig = loadYaml("enchantments.yml");

        // vanilla_limits.yml
        this.vanillaLimitsConfig = loadYaml("vanilla_limits.yml");

        // loot.yml
        this.lootConfig = loadYaml("loot.yml");

        // messages
        String msgFile = "messages_" + language.toLowerCase() + ".yml";
        if (plugin.getResource(msgFile) == null) {
            msgFile = "messages_ja.yml";
        }
        this.messagesConfig = loadYaml(msgFile);
    }

    private FileConfiguration loadYaml(String fileName) {
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            plugin.saveResource(fileName, false);
        }
        FileConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        // デフォルト値の同期
        InputStream defaultStream = plugin.getResource(fileName);
        if (defaultStream != null) {
            yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(defaultStream, StandardCharsets.UTF_8)));
        }
        return yaml;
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

    public String getMessage(String key) {
        if (messagesConfig != null && messagesConfig.contains(key)) {
            return messagesConfig.getString(key);
        }
        return key;
    }
}
