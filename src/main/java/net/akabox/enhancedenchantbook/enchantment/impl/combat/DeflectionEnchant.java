package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 偏向 (deflection): チェストプレート装備時、飛来する飛び道具を無効化し相手へ撃ち返す
 */
public class DeflectionEnchant extends CustomEnchant {

    public DeflectionEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "deflection", "偏向", "Deflection",
                "チェストプレート装備時、飛来する矢や弾幕を確率（10% / 20% / 30%）で無効化し相手へ反射します。",
                "Chance (10% / 20% / 30%) to deflect incoming projectiles back at the shooter while wearing an enchanted chestplate.",
                3, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material != null && material.name().endsWith("_CHESTPLATE");
    }

    public double getDeflectChance(int level) {
        int clamped = Math.max(1, Math.min(3, level));
        double fallback = switch (clamped) {
            case 1 -> 0.10;
            case 2 -> 0.20;
            default -> 0.30;
        };
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return fallback;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv" + clamped, fallback);
    }
}
