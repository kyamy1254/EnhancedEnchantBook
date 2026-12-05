package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 追い打ち (executioner): 瀕死の敵（残りHP30%/40%以下）に追加ダメージを与える
 * Lv1: HP 30%以下で+30%ダメージ / Lv2: HP 40%以下で+50%ダメージ
 */
public class ExecutionerEnchant extends CustomEnchant {

    public ExecutionerEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "executioner", "追い打ち", "Executioner",
                "瀕死の敵（残りHP Lv1:30%/Lv2:40%以下）に追加ダメージを与える（+Lv1:30%/Lv2:50%）",
                "Deal bonus damage to enemies below Lv1:30%/Lv2:40% HP (+Lv1:30%/Lv2:50%).",
                2, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_SWORD") || name.endsWith("_AXE");
    }

    /**
     * このレベルでのHP閾値（割合）を返す。
     * @param level エンチャントレベル
     * @return HP閾値（0.0〜1.0）
     */
    public double getThreshold(int level) {
        int bounded = Math.max(1, Math.min(2, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return bounded == 1 ? 0.30 : 0.40;
        }
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.executioner.threshold-lv" + bounded,
                        bounded == 1 ? 0.30 : 0.40);
    }

    /**
     * このレベルでのダメージ倍率を返す（追加分のみ、1.0=等倍）。
     * @param level エンチャントレベル
     * @return ダメージ乗数（例: 1.3 = 30%増し）
     */
    public double getDamageMultiplier(int level) {
        int bounded = Math.max(1, Math.min(2, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return bounded == 1 ? 1.30 : 1.50;
        }
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.executioner.multiplier-lv" + bounded,
                        bounded == 1 ? 1.30 : 1.50);
    }
}
