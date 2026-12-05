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

    /** 盾構え中に MOVEMENT_SPEED へ MULTIPLY_SCALAR_1 として適用する加算倍率を返す。 */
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
}
