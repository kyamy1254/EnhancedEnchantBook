package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * ボムショット (bomb_shot): 着弾時に強力な爆発を引き起こす矢を射出
 */
public class BombShotEnchant extends CustomEnchant {

    public BombShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "bomb_shot", "ボムショット", "Bomb Shot",
                "放った矢が着弾した瞬間に強力な爆発を引き起こし周囲の敵に大打撃を与えます。",
                "Creates an explosive detonation upon arrow impact dealing high splash damage.",
                1, EnchantmentTier.EPIC);
        addConflict("burst");
        addConflict("harpoon_shot");
        addConflict("poison_shot");
        addConflict("frozen_shot");
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        Material mat = item.getType();
        return mat == Material.BOW || mat == Material.CROSSBOW;
    }
}
