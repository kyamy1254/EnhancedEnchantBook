package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 暗視 (night_vision): ヘルメット装備時に暗視効果を常時付与
 */
public class NightVisionEnchant extends CustomEnchant {

    public NightVisionEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "night_vision", "暗視", "Night Vision",
                "ヘルメット装備時、暗闇や深海でも周囲を鮮明に見渡せる暗視効果を常時付与します。",
                "Grants continuous Night Vision effect while wearing enchanted helmet.",
                1, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_HELMET");
    }
}
