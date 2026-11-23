package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 浮遊弾 (levitation_arrow): 弓・クロスボウ専用。
 * 命中した敵に Levitation 効果を付与して浮き上がらせる。
 * Lv1: Levitation I / 60tick(3秒) / Lv2: Levitation II / 100tick(5秒)
 */
public class LevitationArrowEnchant extends CustomEnchant {

    public LevitationArrowEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "levitation_arrow", "浮遊弾", "Levitation Arrow",
                "命中した敵を浮遊（Levitation）させる。Lv1: 3秒 Lv2: 5秒浮上。爆弾弾・ハープーンとは同時付与不可。",
                "Inflicts Levitation on hit enemies. Lv1: 3s, Lv2: 5s. Incompatible with bomb_shot and harpoon_shot.",
                2, EnchantmentTier.EPIC);
        // 爆弾弾・ハープーンと排他（命中時の特殊処理が競合）
        addConflict("bomb_shot");
        addConflict("harpoon_shot");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.BOW || material == Material.CROSSBOW;
    }

    /**
     * このレベルの Levitation エフェクトの増幅値（0=Levitation I）を返す。
     * @param level エンチャントレベル
     * @return amplifier（Lv1=0, Lv2=1）
     */
    public int getLevitationAmplifier(int level) {
        int bounded = Math.max(1, Math.min(2, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return bounded - 1;
        }
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments.levitation_arrow.levitation-amplifier-lv" + bounded, bounded - 1);
    }

    /**
     * このレベルの Levitation 持続tick数を返す。
     * @param level エンチャントレベル
     * @return tick数（Lv1=60, Lv2=100）
     */
    public int getLevitationDurationTicks(int level) {
        int bounded = Math.max(1, Math.min(2, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return bounded == 1 ? 60 : 100;
        }
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments.levitation_arrow.levitation-duration-ticks-lv" + bounded,
                        bounded == 1 ? 60 : 100);
    }
}
