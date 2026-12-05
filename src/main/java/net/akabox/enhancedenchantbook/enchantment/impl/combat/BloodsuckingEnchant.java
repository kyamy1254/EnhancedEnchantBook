package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 吸血 (bloodsucking): 敵を倒した際に相手の最大HPの一定割合を吸収して自身のHPを回復
 */
public class BloodsuckingEnchant extends CustomEnchant {

    public BloodsuckingEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "bloodsucking", "吸血", "Bloodsucking",
                "敵エンティティを撃破した際、相手の最大HPの一定割合(Lv1: 5%, Lv2: 10%, Lv3: 15%)を自身のHPとして回復します。標準の1撃破あたりの回復上限は2/3/4HPです。",
                "Restores health equal to a percentage of the defeated enemy's max HP upon killing them.",
                3, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_SWORD") || name.endsWith("_AXE");
    }

    public double getHealRatio(int level) {
        double perLevel = plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.bloodsucking.heal-ratio-per-level", 0.05);
        return level * perLevel;
    }
}
