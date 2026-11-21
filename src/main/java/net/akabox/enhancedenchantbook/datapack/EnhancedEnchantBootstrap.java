package net.akabox.enhancedenchantbook.datapack;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentRegistry;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Logger;

/** Registers the pack before Minecraft builds and freezes its enchantment registry. */
public final class EnhancedEnchantBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, event -> {
            discoverDatapack(context.getDataDirectory(), event.registrar(), context.getLogger(), context.getConfiguration().getName());
        });
    }

    static void discoverDatapack(Path dataDirectory, io.papermc.paper.datapack.DatapackRegistrar registrar,
                                 net.kyori.adventure.text.logger.slf4j.ComponentLogger logger, String pluginName) {
        try {
            YamlConfiguration config = loadConfig(dataDirectory, "config.yml");
            if (!config.getBoolean("datapack.auto-export", true)) return;
            YamlConfiguration enchantments = loadConfig(dataDirectory, "enchantments.yml");
            EnchantmentRegistry registry = new EnchantmentRegistry(null);
            registry.registerAll();
            DatapackExporter exporter = new DatapackExporter(config, enchantments, registry.getAllEnchants(),
                    dataDirectory.toFile(), Logger.getLogger(pluginName));
            exporter.exportDatapack();

            var discovered = registrar.discoverPack(exporter.getDatapackDir().toPath(),
                    DatapackExporter.validatedFolderName(config), options -> options.autoEnableOnServerStart(true));
            if (discovered == null) {
                throw new IOException("Paper could not discover " + exporter.getDatapackDir());
            }
            logger.info("Registered startup datapack: {}", discovered.getName());
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException("Cannot prepare EnhancedEnchantBook datapack", ex);
        }
    }

    static YamlConfiguration loadConfig(Path dataDirectory, String name) throws IOException {
        var loaded=net.akabox.enhancedenchantbook.config.ConfigFiles.read(dataDirectory,name);
        net.akabox.enhancedenchantbook.config.ConfigFiles.save(loaded);
        return loaded.yaml();
    }
}
