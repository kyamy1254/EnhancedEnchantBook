package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 跳躍 (leaping): ブーツ装備時に跳躍力上昇効果を常時付与
 */
public class LeapingEnchant extends CustomEnchant {

    public LeapingEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "leaping", "跳躍", "Leaping",
                "ブーツ装備時、ジャンプ初速を強化します。高さの目安はLv1で1.5倍、Lv2で2倍です。",
                "Increases native jump strength; approximately 1.5x / 2x jump height at levels I / II.",
                2, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_BOOTS");
    }
}
