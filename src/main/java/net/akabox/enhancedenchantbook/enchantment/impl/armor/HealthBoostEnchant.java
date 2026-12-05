package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 体力増強 (health_boost): チェストプレート装備時、最大体力を1レベルごとに2ハート分(+4HP)増加させる
 */
public class HealthBoostEnchant extends CustomEnchant {

    public HealthBoostEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "health_boost", "体力増強", "Health Boost",
                "チェストプレート装備時、最大体力を1レベルごとに2ハート分（+4HP）増加させます（Lv5で+10ハート）。",
                "Increases maximum health by 2 hearts (+4 HP) per level while wearing an enchanted chestplate (up to +10 hearts at Lv5).",
                5, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material != null && material.name().endsWith("_CHESTPLATE");
    }

    /** 1レベルあたりの最大体力増加量（標準 4.0 = ハート2個分）を返す。 */
    public double getHealthPerLevel() {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return 4.0;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments." + id + ".health-per-level", 4.0);
    }

    /** 指定レベルにおける最大体力増加量を返す。 */
    public double getHealthBonus(int level) {
        int clamped = Math.max(1, Math.min(5, level));
        return clamped * getHealthPerLevel();
    }
}
