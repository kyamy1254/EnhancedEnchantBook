package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * バースト (burst): 弓・クロスボウ射撃時に連続バースト連射
 */
public class BurstEnchant extends CustomEnchant {

    public BurstEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "burst", "バースト", "Burst",
                "射撃時に高速な追加の矢を連続バースト連射(Lv1: +1発, Lv2: +2発, Lv3: +3発)します。",
                "Fires a burst barrage of consecutive arrows upon shooting (Lv1: +1, Lv2: +2, Lv3: +3).",
                3, EnchantmentTier.EPIC);
        addConflict("bomb_shot");
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        Material mat = item.getType();
        return mat == Material.BOW || mat == Material.CROSSBOW;
    }
}
