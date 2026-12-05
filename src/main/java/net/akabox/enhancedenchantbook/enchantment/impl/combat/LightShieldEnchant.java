package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 軽量盾 (light_shield): 盾を構えている間の移動速度低下を軽減し、Lv3で通常時と同じ移動速度にする
 */
public class LightShieldEnchant extends CustomEnchant {

    public LightShieldEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "light_shield", "軽量盾", "Light Shield",
                "盾を構えている間の移動速度低下を軽減します。Lv1:約47%、Lv2:約73%、Lv3で通常時と同じ移動速度で動けます。",
                "Reduces movement slowdown while raising a shield, reaching normal walking speed at Lv3.",
                3, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.SHIELD;
    }

    /** 盾構え中に MOVEMENT_SPEED 互換係数（use_effects 変換元）として使用する設定値を返す。 */
    public double getSpeedMultiplier(int level) {
        int clamped = Math.max(1, Math.min(3, level));
        double fallback = switch (clamped) {
            case 1 -> 1.33;
            case 2 -> 2.67;
            default -> 4.0;
        };
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return fallback;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments." + id + ".speed-multiplier-lv" + clamped, fallback);
    }

    /** 設定倍率（旧属性加算値: 1.33/2.67/4.0）を minecraft:use_effects の speed_multiplier (0.2〜1.0) へ変換する。 */
    public static float toUseSpeedMultiplier(double speedBonus) {
        if (!Double.isFinite(speedBonus) || speedBonus <= 0.0) {
            return 0.2f;
        }
        double effective = 0.2 * (1.0 + speedBonus);
        return (float) Math.max(0.2, Math.min(1.0, effective));
    }

    /** 指定レベルの盾構え中移動速度係数（0.2〜1.0、Lv3で1.0）を返す。 */
    public float getUseSpeedMultiplier(int level) {
        return toUseSpeedMultiplier(getSpeedMultiplier(level));
    }
}
