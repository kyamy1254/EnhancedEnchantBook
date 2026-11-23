package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 反動 (recoil): 弓・クロスボウ専用。
 * 射撃の反動で射手を発射方向と逆向きに吹き飛ばす（ロケットジャンプ・立体機動）。
 * Lv1: ×1.2 / Lv2: ×1.8 / Lv3: ×2.5（event.getForce()でスケール）
 * スニーク時は反動50%減衰。エリトラ中は最大0.5倍、水中は0.6倍上限。
 */
public class RecoilEnchant extends CustomEnchant {

    public RecoilEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "recoil", "反動", "Recoil",
                "射撃の反動で逆方向に吹き飛ばされる。スニークで反動50%減。エリトラ中に使うと立体機動が可能。",
                "Shooting blasts you backward. Crouching halves the recoil. Great for aerial elytra maneuvers.",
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
}
