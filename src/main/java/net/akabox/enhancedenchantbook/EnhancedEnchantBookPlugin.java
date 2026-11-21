package net.akabox.enhancedenchantbook;

import net.akabox.enhancedenchantbook.anvil.AnvilCombineListener;
import net.akabox.enhancedenchantbook.command.EnhancedEnchantCommand;
import net.akabox.enhancedenchantbook.config.ConfigManager;
import net.akabox.enhancedenchantbook.datapack.DatapackExporter;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentRegistry;
import net.akabox.enhancedenchantbook.enchanting.EnchantingTableListener;
import net.akabox.enhancedenchantbook.extractor.EnchantExtractor;
import net.akabox.enhancedenchantbook.gui.EnchantmentMenuGUI;
import net.akabox.enhancedenchantbook.listener.EnchantEventListener;
import net.akabox.enhancedenchantbook.loot.LootInjectListener;
import net.akabox.enhancedenchantbook.loot.MobDropListener;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * EnhancedEnchantBook メインプラグインクラス
 */
public class EnhancedEnchantBookPlugin extends JavaPlugin {

    private static EnhancedEnchantBookPlugin instance;
    private ConfigManager configManager;
    private EnchantmentRegistry registry;
    private AnvilCombineListener anvilListener;
    private EnchantExtractor extractor;
    private EnchantmentMenuGUI menuGUI;
    private LootInjectListener lootListener;
    private MobDropListener mobDropListener;
    private EnchantEventListener eventListener;
    private EnchantingTableListener enchantingTableListener;
    private DatapackExporter datapackExporter;

    @Override
    public void onLoad() {
        instance = this;

        // 1. 設定ファイルのロード
        this.configManager = new ConfigManager(this);
        this.configManager.loadConfigs();

        // 2. カスタムエンチャントの登録
        this.registry = new EnchantmentRegistry(this);
        this.registry.registerAll();

        // Datapack discovery/export happens earlier in EnhancedEnchantBootstrap.
        this.datapackExporter = new DatapackExporter(this);
    }

    @Override
    public void onEnable() {
        instance = this;

        if (this.configManager == null) {
            this.configManager = new ConfigManager(this);
            this.configManager.loadConfigs();
        }
        if (this.registry == null) {
            this.registry = new EnchantmentRegistry(this);
            this.registry.registerAll();
        }
        if (this.datapackExporter == null) {
            this.datapackExporter = new DatapackExporter(this);
        }

        for (var enchant : registry.getAllEnchants()) {
            if (org.bukkit.enchantments.Enchantment.getByKey(enchant.getKey()) == null) {
                throw new IllegalStateException("Missing startup enchantment: " + enchant.getKey()
                        + ". Check datapack errors in the startup log and restart the server.");
            }
        }

        // 3. 各種モジュールの初期化
        this.anvilListener = new AnvilCombineListener(this);
        this.extractor = new EnchantExtractor(this);
        this.menuGUI = new EnchantmentMenuGUI(this);
        this.lootListener = new LootInjectListener(this);
        this.mobDropListener = new MobDropListener(this);
        this.eventListener = new EnchantEventListener(this);
        this.enchantingTableListener = new EnchantingTableListener(this);

        // 4. イベントリスナーの登録
        getServer().getPluginManager().registerEvents(this.anvilListener, this);
        getServer().getPluginManager().registerEvents(this.menuGUI, this);
        getServer().getPluginManager().registerEvents(this.lootListener, this);
        getServer().getPluginManager().registerEvents(this.mobDropListener, this);
        getServer().getPluginManager().registerEvents(this.eventListener, this);
        getServer().getPluginManager().registerEvents(this.enchantingTableListener, this);

        // 5. コマンドの登録
        EnhancedEnchantCommand command = new EnhancedEnchantCommand(this);
        registerCommand("enhancedenchantbook", "EnhancedEnchantBook メインコマンド",
                java.util.List.of("eeb", "enchantbook"), command);

        // 6. 防具効果（暗視等）の継続維持タスク (1秒ごと)
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
                this.eventListener.updatePlayerModifiers(player);
            }
        }, 20L, 20L);
        // Held, newly acquired and fired crossbows all share the same reload path.
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
                this.eventListener.updateAutoReload(player);
            }
        }, 1L, 1L);

        getLogger().info("=================================================");
        if (configManager.getConfig().getBoolean("debug", false)) {
            getLogger().info("Debug: server=" + getServer().getVersion() + ", pack=" + datapackExporter.getDatapackDir()
                    + ", enabled-enchants=" + registry.getEnabledEnchants().size());
        }
        if (configManager.getVanillaLimitsConfig().isSet("display-color"))
            getLogger().warning("vanilla_limits.yml display-color is obsolete: native enchantment tooltip colors belong to the client resource pack.");
        getLogger().info(" EnhancedEnchantBook v" + getPluginMeta().getVersion() + " has been ENABLED!");
        getLogger().info(" Registered " + registry.getAllEnchants().size() + " custom enchantments.");
        getLogger().info(" Level-breaking vanilla limit system: ACTIVE");
        getLogger().info("=================================================");
    }

    @Override
    public void onDisable() {
        if (eventListener != null) eventListener.shutdown();
        instance = null;
        getLogger().info("EnhancedEnchantBook has been disabled.");
    }

    public void reload() {
        configManager.reload();
        registry.registerAll();
        datapackExporter = new DatapackExporter(this);
        datapackExporter.exportDatapack();
        getLogger().info("Settings reloaded. Datapack definitions (max-level, tier, table tags) require a server restart.");
    }

    public static EnhancedEnchantBookPlugin getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public EnchantmentRegistry getRegistry() {
        return registry;
    }

    public AnvilCombineListener getAnvilListener() {
        return anvilListener;
    }
    public EnchantEventListener getEventListener() { return eventListener; }

    public EnchantExtractor getExtractor() {
        return extractor;
    }

    public EnchantmentMenuGUI getMenuGUI() {
        return menuGUI;
    }

    public DatapackExporter getDatapackExporter() {
        return datapackExporter;
    }
}
