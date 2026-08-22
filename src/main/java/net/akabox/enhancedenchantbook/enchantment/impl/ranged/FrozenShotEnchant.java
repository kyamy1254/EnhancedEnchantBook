package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * フローズンショット (frozen_shot): 命中した対象に鈍化および凍結エフェクトを付与
 */
public class FrozenShotEnchant extends CustomEnchant {

    public FrozenShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "frozen_shot", "フローズンショット", "Frozen Shot",
                "放った矢に冷気の魔力を纏わせ、命中した対象に移動速度低下(Lv1: 移動低下I, Lv2: 移動低下II)と凍結効果を与えます。",
                "Infuses arrows with frost, slowing and freezing struck enemies.",
                2, EnchantmentTier.UNCOMMON);
        addConflict("bomb_shot");
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        Material mat = item.getType();
        return mat == Material.BOW || mat == Material.CROSSBOW;
    }
}
