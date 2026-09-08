package net.akabox.enhancedenchantbook.enchantment.impl.farming;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * 収穫範囲 (wide_harvesting): クワで成熟作物を収穫した際に3x3範囲を一括収穫
 */
public class WideHarvestingEnchant extends CustomEnchant {

    public static final Set<Material> CROPS = Set.of(
            Material.WHEAT, Material.CARROTS, Material.POTATOES,
            Material.BEETROOTS, Material.NETHER_WART, Material.COCOA, Material.TORCHFLOWER_CROP,
            Material.PITCHER_CROP
    );

    public WideHarvestingEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "wide_harvesting", "収穫範囲", "Wide Harvesting",
                "クワで成熟した作物を収穫した際、周囲3x3範囲の成熟作物を一括で収穫します。",
                "Harvests a 3x3 area of mature crops simultaneously when using a hoe.",
                1, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_HOE");
    }

    public boolean isCrop(Material mat) {
        return CROPS.contains(mat);
    }
}
