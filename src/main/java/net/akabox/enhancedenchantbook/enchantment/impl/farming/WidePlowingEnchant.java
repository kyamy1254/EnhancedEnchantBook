package net.akabox.enhancedenchantbook.enchantment.impl.farming;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * 耕起範囲 (wide_plowing): クワで土や草ブロックを耕した際、3x3範囲を一括耕起
 */
public class WidePlowingEnchant extends CustomEnchant {

    public static final Set<Material> TILLABLE = Set.of(
            Material.GRASS_BLOCK, Material.DIRT, Material.DIRT_PATH, Material.COARSE_DIRT, Material.ROOTED_DIRT
    );

    public WidePlowingEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "wide_plowing", "耕起範囲", "Wide Plowing",
                "クワで地面を耕した際、周囲3x3範囲の土ブロックを一括で耕地に変換します。",
                "Tills a 3x3 area of dirt/grass blocks into farmland simultaneously when using a hoe.",
                1, EnchantmentTier.COMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_HOE");
    }

    public boolean isTillable(Material mat) {
        return TILLABLE.contains(mat);
    }
}
