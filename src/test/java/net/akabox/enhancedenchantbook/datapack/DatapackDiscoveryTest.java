package net.akabox.enhancedenchantbook.datapack;

import io.papermc.paper.datapack.DatapackRegistrar;
import io.papermc.paper.datapack.DiscoveredDatapack;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class DatapackDiscoveryTest {
    @TempDir Path data;

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    @Test void firstDiscoveryAndRediscoveryRegisterCompletePackAndAutoEnableIt() {
        List<String> actions = new ArrayList<>();
        DatapackRegistrar.Configurer options = proxy(DatapackRegistrar.Configurer.class, (self, method, args) -> {
            if (method.getName().equals("autoEnableOnServerStart")) {
                assertEquals(true, args[0]);
                actions.add("auto-enable");
            }
            return self;
        });
        DiscoveredDatapack pack = proxy(DiscoveredDatapack.class, (self, method, args) -> "EnhancedEnchantBook/enhanced_enchantments");
        DatapackRegistrar registrar = proxy(DatapackRegistrar.class, (self, method, args) -> {
            if (method.getName().equals("discoverPack")) {
                Path folder = (Path) args[0];
                assertTrue(Files.exists(folder.resolve("pack.mcmeta")));
                try (var definitions = Files.list(folder.resolve("data/enhancedenchantbook/enchantment"))) {
                    assertEquals(30, definitions.count());
                }
                assertEquals("enhanced_enchantments", args[1]);
                ((Consumer<DatapackRegistrar.Configurer>) args[2]).accept(options);
                actions.add("discover");
                return pack;
            }
            throw new AssertionError("Unexpected registrar call: " + method);
        });
        ComponentLogger logger = proxy(ComponentLogger.class, (self, method, args) -> null);
        EnhancedEnchantBootstrap.discoverDatapack(data, registrar, logger, "EnhancedEnchantBook");
        EnhancedEnchantBootstrap.discoverDatapack(data, registrar, logger, "EnhancedEnchantBook");
        assertEquals(List.of("auto-enable", "discover", "auto-enable", "discover"), actions);
    }

    @Test void disabledExportDoesNotDiscoverOrDisableAnyPack() throws Exception {
        Files.writeString(data.resolve("config.yml"), "datapack:\n  auto-export: false\n");
        DatapackRegistrar registrar = proxy(DatapackRegistrar.class, (self, method, args) -> {
            throw new AssertionError("Disabled export must not call registrar");
        });
        EnhancedEnchantBootstrap.discoverDatapack(data, registrar,
                proxy(ComponentLogger.class, (self, method, args) -> null), "EnhancedEnchantBook");
        assertFalse(Files.exists(data.resolve("datapacks")));
    }

    @Test void discoveryFailureIsNotReportedAsSuccess() {
        DatapackRegistrar registrar = proxy(DatapackRegistrar.class, (self, method, args) -> {
            return null;
        });
        assertThrows(java.io.UncheckedIOException.class, () -> EnhancedEnchantBootstrap.discoverDatapack(data, registrar,
                proxy(ComponentLogger.class, (self, method, args) -> { throw new AssertionError("No success log on failure"); }),
                "EnhancedEnchantBook"));
    }
    @Test void legacyAutoCapsUpgradeBeforeStartupDefinitionsAreExported() throws Exception {
        for(int oldCap:new int[]{1,2}) {
            Path legacy=data.resolve("legacy-"+oldCap);Files.createDirectories(legacy);
            Files.writeString(legacy.resolve("enchantments.yml"),"settings-version: 3\nenchantments:\n  auto_shot:\n    max-level: "+oldCap+"\n");
            var config=EnhancedEnchantBootstrap.loadConfig(legacy,"config.yml");
            var enchants=EnhancedEnchantBootstrap.loadConfig(legacy,"enchantments.yml");
            var registry=new net.akabox.enhancedenchantbook.enchantment.EnchantmentRegistry(null);registry.registerAll();
            var exporter=new DatapackExporter(config,enchants,registry.getAllEnchants(),legacy.toFile(),java.util.logging.Logger.getLogger("AutoUpgradeTest"));
            exporter.exportDatapack();
            var json=com.google.gson.JsonParser.parseString(Files.readString(exporter.getDatapackDir().toPath().resolve("data/enhancedenchantbook/enchantment/auto_shot.json"))).getAsJsonObject();
            assertEquals(3,json.get("max_level").getAsInt());
            assertEquals(3,enchants.getInt("enchantments.auto_shot.max-level"));
            assertEquals(4,enchants.getInt("settings-version"));
        }
    }
}
