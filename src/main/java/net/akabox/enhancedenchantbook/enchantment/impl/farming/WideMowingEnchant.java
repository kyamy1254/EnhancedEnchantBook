package net.akabox.enhancedenchantbook.enchantment.impl.farming;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * 草刈特効 (wide_mowing): クワで雑草を刈った際、周囲7x7x3範囲の雑草やシダを一括除去
 */
public class WideMowingEnchant extends CustomEnchant {

    public static final Set<Material> MOWABLE = Set.of(
            Material.SHORT_GRASS, Material.TALL_GRASS,
            Material.FERN, Material.LARGE_FERN, Material.DEAD_BUSH
    );

    public WideMowingEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "wide_mowing", "草刈特効", "Wide Mowing",
                "クワで雑草やシダを刈った際、周囲の広範囲(7x7x3)の雑草を一括で刈り取ります。",
                "Mows a large area (7x7x3) of grass and ferns simultaneously when using a hoe.",
                1, EnchantmentTier.COMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_HOE");
    }

    public boolean isMowable(Material mat) {
        return MOWABLE.contains(mat);
    }
}
