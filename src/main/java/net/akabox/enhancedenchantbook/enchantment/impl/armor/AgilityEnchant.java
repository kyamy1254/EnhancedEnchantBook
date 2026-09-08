package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 俊足 (agility): ブーツ装備時に移動速度が常時上昇
 */
public class AgilityEnchant extends CustomEnchant {

    public AgilityEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "agility", "俊足", "Agility",
                "ブーツ装備時、プレイヤーの基本移動速度を常時向上(Lv1: +20%, Lv2: +40%)させます。",
                "Increases player movement speed continuously while wearing enchanted boots.",
                2, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_BOOTS");
    }

    public double getSpeedBonus(int level) {
        return level == 1 ?
                plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.agility.speed-bonus-lv1", 0.04) :
                plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.agility.speed-bonus-lv2", 0.08);
    }
}
