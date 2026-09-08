package net.akabox.enhancedenchantbook.enchantment.impl.farming;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 種蒔き効率 (auto_plant): 作物収穫時に自動で種を再植え付け
 */
public class AutoPlantEnchant extends CustomEnchant {

    public AutoPlantEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "auto_plant", "種蒔き効率", "Auto Plant",
                "作物を収穫した際、自動的に種を消費して即座に再植え付けを行います。",
                "Automatically consumes a seed and replants the crop immediately when harvested.",
                1, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_HOE");
    }
}
