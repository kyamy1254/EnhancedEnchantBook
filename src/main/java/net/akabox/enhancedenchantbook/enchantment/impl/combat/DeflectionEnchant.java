package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 偏向 (deflection): チェストプレートまたは盾装備時、飛来する飛び道具を無効化し相手へ撃ち返す
 * 盾に付与されている場合は、レベルに関わらず確定（100%）で跳ね返す。
 */
public class DeflectionEnchant extends CustomEnchant {

    public DeflectionEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "deflection", "偏向", "Deflection",
                "チェストプレートまたは盾装備時、飛来する矢や弾幕を無効化し相手へ反射する。盾で正面ガード中はレベルに関わらず確定（100%）で跳ね返す。",
                "Deflects incoming projectiles back at the shooter. Guarantees 100% deflection while blocking incoming frontal projectiles with an enchanted shield.",
                3, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_CHESTPLATE") || material == Material.SHIELD;
    }

    public double getDeflectChance(int level) {
        return switch (level) {
            case 1 -> plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv1", 0.10);
            case 2 -> plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv2", 0.20);
            default -> plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.deflection.chance-lv3", 0.30);
        };
    }
}
