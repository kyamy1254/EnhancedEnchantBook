package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 跳躍 (leaping): レギンスまたはブーツ装備時に跳躍力上昇効果を常時付与
 */
public class LeapingEnchant extends CustomEnchant {

    public LeapingEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "leaping", "跳躍", "Leaping",
                "レギンスまたはブーツ装備時、跳躍力上昇効果(Lv1: 跳躍I, Lv2: 跳躍II)を常時付与します。",
                "Grants continuous Jump Boost effect while wearing enchanted leggings or boots.",
                2, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS");
    }
}
