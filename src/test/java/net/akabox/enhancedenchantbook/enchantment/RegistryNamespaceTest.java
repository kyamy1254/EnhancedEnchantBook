package net.akabox.enhancedenchantbook.enchantment;

import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegistryNamespaceTest {
    @Test void allTwentyFourEnchantmentsResolveThroughTheirCurrentKeys() {
        var registry=new EnchantmentRegistry(null);registry.registerAll();
        assertEquals(26,registry.getAllEnchants().size());
        for(var enchant:registry.getAllEnchants()) {
            assertEquals(CustomEnchant.NAMESPACE,enchant.getKey().getNamespace());
            assertSame(enchant,registry.getEnchant(enchant.getId()));
            assertSame(enchant,registry.getEnchant(enchant.getKey()));
            assertSame(enchant,registry.getEnchant(enchant.getKey().toString()));
        }
    }
    @Test void anotherNamespaceCannotResolveTheSameEnchantId() {
        var registry=new EnchantmentRegistry(null);registry.registerAll();
        for(var enchant:registry.getAllEnchants())
            assertNull(registry.getEnchant(new NamespacedKey("another_plugin",enchant.getId())));
        assertNull(registry.getEnchant((String)null));assertNull(registry.getEnchant((NamespacedKey)null));
        assertNull(registry.getEnchant("unknown"));
    }
}
