package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 棘の盾 (shield_of_thorn): 盾ガード時に正面からの近接攻撃者へカウンターダメージ
 */
public class ShieldOfThornEnchant extends CustomEnchant {

    public ShieldOfThornEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "shield_of_thorn", "棘の盾", "Shield of Thorn",
                "実際に防いだ近接ダメージの25/50/75%を反射します。メイス・槍は構え始めの受け流しで強く反撃します。",
                "Reflects blocked melee damage back at the attacker while blocking with a shield.",
                3, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.SHIELD;
    }

    public double getDamageMultiplier(int level) {
        double base = plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.shield_of_thorn.base-damage-multiplier", 0.0);
        double perLevel = plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.shield_of_thorn.damage-multiplier-per-level", 0.25);
        return base + (level * perLevel);
    }
}
