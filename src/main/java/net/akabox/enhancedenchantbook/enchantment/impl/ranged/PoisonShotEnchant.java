package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * ポイズンショット (poison_shot): 命中した対象に毒効果を付与する矢を射出
 */
public class PoisonShotEnchant extends CustomEnchant {

    public PoisonShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "poison_shot", "ポイズンショット", "Poison Shot",
                "放った矢に毒の効能を付与し、命中した対象を一定時間毒状態(Lv1: 毒I, Lv2: 毒II)にします。",
                "Infuses arrows with venom, inflicting poison upon hit targets.",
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
