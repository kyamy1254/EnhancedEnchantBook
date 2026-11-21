package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 偏向 (deflection): チェストプレート装備時、飛び道具ダメージを確率で完全無効化＆カウンタークリティカル矢を射出
 */
public class DeflectionEnchant extends CustomEnchant {

    public DeflectionEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "deflection", "偏向", "Deflection",
                "チェストプレート装備時、飛来する矢や弾幕を確率(Lv1: 10%, Lv2: 20%, Lv3: 30%)で無効化し、上限4/5/6HPの反撃矢を返します。標準1秒の再発動待ちがあります。",
                "Grants a chance to completely deflect incoming projectiles and fire a critical counter-arrow back at the shooter.",
                3, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_CHESTPLATE");
    }

    public double getDeflectChance(int level) {
        return switch (level) {
            case 1 -> plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv1", 0.10);
            case 2 -> plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv2", 0.20);
            default -> plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv3", 0.30);
        };
    }
}
