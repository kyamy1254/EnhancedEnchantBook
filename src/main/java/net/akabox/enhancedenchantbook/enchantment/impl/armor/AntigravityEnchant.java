package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 反重力 (antigravity): ブーツ装備時に重力を約1/3に低減し、落下ダメージを完全無効化
 */
public class AntigravityEnchant extends CustomEnchant {
    public static boolean prevents(org.bukkit.NamespacedKey type) {
        return type.equals(org.bukkit.NamespacedKey.minecraft("fall")) || type.equals(org.bukkit.NamespacedKey.minecraft("stalagmite"));
    }

    public AntigravityEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "antigravity", "反重力", "Antigravity",
                "ブーツ装備時、重力が極めて小さくなり空中を優雅に滑空・滞空可能になり、落下ダメージを完全に無効化します。",
                "Drastically reduces gravity and completely negates fall damage while wearing boots.",
                1, EnchantmentTier.EPIC);
        addConflict("acrobatics");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_BOOTS");
    }

    public double getGravityValue() {
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.antigravity.gravity-value", 0.025);
    }
}
