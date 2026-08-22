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
import org.bukkit.command.PluginCommand;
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

        // 3. データパックのエクスポート (ワールドロード・PackRepository読み込み前に配置)
        this.datapackExporter = new DatapackExporter(this);
        this.datapackExporter.exportDatapack();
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
            this.datapackExporter.exportDatapack();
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
        PluginCommand cmd = getCommand("enhancedenchantbook");
        if (cmd != null) {
            cmd.setExecutor(command);
            cmd.setTabCompleter(command);
        }

        // 6. 防具効果（暗視等）の継続維持タスク (1秒ごと)
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
                this.eventListener.updatePlayerModifiers(player);
            }
        }, 20L, 20L);

        getLogger().info("=================================================");
        getLogger().info(" EnhancedEnchantBook v" + getPluginMeta().getVersion() + " has been ENABLED!");
        getLogger().info(" Registered " + registry.getAllEnchants().size() + " custom enchantments.");
        getLogger().info(" Level-breaking vanilla limit system: ACTIVE");
        getLogger().info("=================================================");
    }

    @Override
    public void onDisable() {
        getLogger().info("EnhancedEnchantBook has been disabled.");
    }

    public void reload() {
        configManager.reload();
        registry.registerAll();
        datapackExporter.exportDatapack();
        getLogger().info("EnhancedEnchantBook reloaded successfully.");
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
