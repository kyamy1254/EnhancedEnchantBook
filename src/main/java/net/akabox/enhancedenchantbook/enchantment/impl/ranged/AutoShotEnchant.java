package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 自動装填 (auto_shot): クロスボウ発射直後にインベントリの矢やロケット花火を自動で装填
 */
public class AutoShotEnchant extends CustomEnchant {

    public AutoShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "auto_shot", "自動装填", "Auto Shot",
                "クロスボウ発射後、インベントリから矢やロケット花火を自動的に即座装填します。",
                "Automatically reloads crossbows with ammunition immediately after shooting.",
                1, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        return item.getType() == Material.CROSSBOW;
    }
}
