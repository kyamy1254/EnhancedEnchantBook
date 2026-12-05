package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.util.Vector;

/**
 * 反動 (recoil): 弓・クロスボウ専用。
 * 通常射撃時は反動で射手を発射方向と逆向きに吹き飛ばす（ロケットジャンプ・立体機動）。
 * Lv1: ×1.2 / Lv2: ×1.8 / Lv3: ×2.5（event.getForce()でスケール）
 * スニーク時は射手はノックバックせず、代わりに命中した敵を大きく吹き飛ばす。
 * エリトラ中は最大0.5倍、水中は0.6倍上限。
 */
public class RecoilEnchant extends CustomEnchant {

    public RecoilEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "recoil", "反動", "Recoil",
                "射撃の反動で逆方向に吹き飛ばされる。スニークしながら撃つと自分はノックバックせず、命中した相手を大きく吹き飛ばす。エリトラ中に使うと立体機動が可能。",
                "Shooting blasts you backward. Crouching prevents self-recoil and blasts the hit target away instead. Great for aerial elytra maneuvers.",
                3, EnchantmentTier.EPIC);
        // 排他なし（他のエンチャントと組み合わせ可能）
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.BOW || material == Material.CROSSBOW;
    }

    /**
     * このレベルの反動力倍率（event.getForce()=1.0時の基準値）を返す。
     * @param level エンチャントレベル
     * @return 反動力（Lv1=1.2, Lv2=1.8, Lv3=2.5）
     */
    public double getForceMultiplier(int level) {
        int bounded = Math.max(1, Math.min(3, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return switch (bounded) { case 1 -> 1.2; case 2 -> 1.8; default -> 2.5; };
        }
        double defaultVal = switch (bounded) { case 1 -> 1.2; case 2 -> 1.8; default -> 2.5; };
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.force-multiplier-lv" + bounded, defaultVal);
    }

    /**
     * スニーク時の反動軽減率（0.0=なし、1.0=完全キャンセル）を返す。
     * @return スニーク時軽減率（デフォルト0.5=50%減）
     */
    public double getSneakMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.5;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.sneak-multiplier", 0.5);
    }

    /**
     * エリトラ滑空中の最大反動倍率を返す。
     * @return エリトラ中の最大倍率（デフォルト0.5）
     */
    public double getGlidingMaxMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.5;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.gliding-max-multiplier", 0.5);
    }

    /**
     * 水中時の最大反動倍率を返す。
     * @return 水中の最大倍率（デフォルト0.6）
     */
    public double getSwimmingMaxMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.6;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.swimming-max-multiplier", 0.6);
    }

    /**
     * スニーク射撃時に対象へ与える吹き飛ばし倍率を返す。
     * @return 対象吹き飛ばし倍率（デフォルト1.0）
     */
    public double getTargetKnockbackMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 1.0;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.target-knockback-multiplier", 1.0);
    }

    /**
     * スニーク射撃時に対象へ与える上方向リフト量を返す。
     * @return 上方向リフト量（デフォルト0.35）
     */
    public double getTargetUpwardBoost() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.35;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.target-upward-boost", 0.35);
    }

    /**
     * スニーク射撃で弾が命中した対象に適用する吹き飛ばしベクトルを計算する。
     *
     * @param projectileVelocity 投擲物の進行ベクトル
     * @param strength 基本吹き飛ばし強度
     * @param upwardBoost 地面摩擦を回避するための上方向リフト量
     * @param knockbackResistance 対象のノックバック耐性 (0.0〜1.0)
     * @return 適用する速度ベクトル
     */
    public static Vector calculateTargetKnockback(Vector projectileVelocity, double strength,
                                                  double upwardBoost, double knockbackResistance) {
        if (projectileVelocity == null || projectileVelocity.lengthSquared() <= 1e-6 || strength <= 0.01) {
            return new Vector(0, 0, 0);
        }
        double resistScale = Math.max(0.2, 1.0 - Math.max(0.0, Math.min(1.0, knockbackResistance)));
        double effectiveStrength = strength * resistScale;
        Vector kb = projectileVelocity.clone().normalize().multiply(effectiveStrength);
        kb.setY(Math.max(upwardBoost, Math.min(1.2, kb.getY() + upwardBoost * 0.5)));
        return kb;
    }
}
