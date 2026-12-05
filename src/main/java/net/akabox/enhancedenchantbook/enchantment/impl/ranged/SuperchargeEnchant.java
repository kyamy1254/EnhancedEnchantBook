package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * スーパーチャージ (supercharge): 弓専用。
 * 通常最大チャージ（20tick）後さらに引き続けることで強化射撃。
 * Lv1: 追加20tick（合計40t）で初速1.5倍・重力軽減40%
 * Lv2: 追加40tick（合計60t）で初速2.0倍・重力軽減70%
 * Lv3: 追加60tick（合計80t）で初速2.5倍・重力軽減90%・盾ガード1.5秒無効化
 */
public class SuperchargeEnchant extends CustomEnchant {

    /** 弓の標準最大チャージtick数 */
    public static final int BASE_CHARGE_TICKS = 20;

    public SuperchargeEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "supercharge", "スーパーチャージ", "Supercharge",
                "弓専用。通常チャージ限界を超えて引き続けると初速・貫通力が上昇する。Lv3では盾ガードを一時無効化。",
                "Bow only. Overcharging beyond the normal limit boosts velocity and penetration. Lv3 bypasses shields.",
                3, EnchantmentTier.EPIC);
        // バーストと爆発弾は同時付与不可
        addConflict("burst");
        addConflict("bomb_shot");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.BOW;
    }

    /**
     * このレベルで必要な追加チャージtick数（通常20tick後の追加分）を返す。
     * @param level エンチャントレベル
     * @return 追加tick数（Lv1=20, Lv2=40, Lv3=60）
     */
    public int getExtraChargeTicks(int level) {
        int bounded = Math.max(1, Math.min(3, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return bounded * 20;
        }
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments.supercharge.extra-ticks-lv" + bounded, bounded * 20);
    }

    /**
     * このレベルでの速度倍率を返す。
     * @param level エンチャントレベル
     * @return 速度倍率（Lv1=1.5, Lv2=2.0, Lv3=2.5）
     */
    public double getVelocityMultiplier(int level) {
        int bounded = Math.max(1, Math.min(3, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return 1.0 + bounded * 0.5;
        }
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.supercharge.velocity-multiplier-lv" + bounded, 1.0 + bounded * 0.5);
    }

    /**
     * このレベルでの重力軽減率を返す（0.0=変化なし、1.0=完全無重力）。
     * @param level エンチャントレベル
     * @return 重力軽減率（Lv1=0.4, Lv2=0.7, Lv3=0.9）
     */
    public double getGravityReduction(int level) {
        int bounded = Math.max(1, Math.min(3, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return switch (bounded) { case 1 -> 0.4; case 2 -> 0.7; default -> 0.9; };
        }
        double defaultVal = switch (bounded) { case 1 -> 0.4; case 2 -> 0.7; default -> 0.9; };
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.supercharge.gravity-reduction-lv" + bounded, defaultVal);
    }

    /**
     * 現在のチャージtick数から、発動するスーパーチャージのレベル（1〜最大付与レベル）を返す。
     * 未達の場合は 0 を返す。
     *
     * @param enchantLevel 付与されているレベル
     * @param usedTicks 弓を引いたtick数
     * @return 発動レベル（0=未達, 1〜3）
     */
    public int getActiveLevel(int enchantLevel, int usedTicks) {
        int maxLvl = Math.max(1, Math.min(3, enchantLevel));
        for (int l = maxLvl; l >= 1; l--) {
            if (usedTicks >= BASE_CHARGE_TICKS + getExtraChargeTicks(l)) {
                return l;
            }
        }
        return 0;
    }

    /**
     * スーパーチャージが発動している（十分にオーバーチャージされている）かどうか。
     * @param level エンチャントレベル
     * @param usedTicks 弓を引いたtick数（getActiveItemUsedTime()の値）
     * @return 発動するかどうか
     */
    public boolean isActivated(int level, int usedTicks) {
        return getActiveLevel(level, usedTicks) > 0;
    }

    /**
     * 盾ガード無効化（Lv3かつ設定有効時）かどうか。
     * @param level エンチャントレベル
     * @return 盾ガード無効化が有効なら true
     */
    public boolean canBypassShield(int level) {
        if (level < 3) return false;
        if (plugin == null || plugin.getConfigManager() == null) return true;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getBoolean("enchantments.supercharge.shield-bypass-lv3", true);
    }
}
