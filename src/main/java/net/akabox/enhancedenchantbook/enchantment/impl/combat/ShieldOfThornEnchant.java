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
                "盾でガード姿勢をとっている際、正面からの近接攻撃ダメージを攻撃者に反射(Lv1: 1.0倍, Lv2: 1.5倍, Lv3: 2.0倍)します。",
                "Reflects blocked melee damage back at the attacker while blocking with a shield.",
                3, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        return item.getType() == Material.SHIELD;
    }

    public double getDamageMultiplier(int level) {
        double base = plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.shield_of_thorn.base-damage-multiplier", 0.5);
        double perLevel = plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.shield_of_thorn.damage-multiplier-per-level", 0.5);
        return base + (level * perLevel);
    }
}
