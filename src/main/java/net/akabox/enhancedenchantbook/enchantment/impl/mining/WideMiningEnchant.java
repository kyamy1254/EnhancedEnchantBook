package net.akabox.enhancedenchantbook.enchantment.impl.mining;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * 採掘範囲 (wide_mining): ツルハシ・シャベルで 3x3 範囲を一括採掘
 */
public class WideMiningEnchant extends CustomEnchant {

    private static final Set<Material> PICKAXE_TARGETS;

    static {
        EnumSet<Material> targets = EnumSet.of(
                Material.STONE, Material.ANDESITE, Material.DIORITE, Material.GRANITE,
                Material.COBBLESTONE, Material.MOSSY_COBBLESTONE,
                Material.DEEPSLATE, Material.COBBLED_DEEPSLATE,
                Material.TUFF, Material.DRIPSTONE_BLOCK, Material.CALCITE, Material.BASALT,
                Material.BLACKSTONE, Material.NETHERRACK, Material.CRIMSON_NYLIUM, Material.WARPED_NYLIUM,
                Material.END_STONE,
                Material.TERRACOTTA, Material.WHITE_TERRACOTTA, Material.ORANGE_TERRACOTTA,
                Material.MAGENTA_TERRACOTTA, Material.LIGHT_BLUE_TERRACOTTA, Material.YELLOW_TERRACOTTA,
                Material.LIME_TERRACOTTA, Material.PINK_TERRACOTTA, Material.GRAY_TERRACOTTA,
                Material.LIGHT_GRAY_TERRACOTTA, Material.CYAN_TERRACOTTA, Material.PURPLE_TERRACOTTA,
                Material.BLUE_TERRACOTTA, Material.BROWN_TERRACOTTA, Material.GREEN_TERRACOTTA,
                Material.RED_TERRACOTTA, Material.BLACK_TERRACOTTA,
                Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE,
                Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE,
                Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE,
                Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE,
                Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE,
                Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE,
                Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
                Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE,
                Material.NETHER_QUARTZ_ORE, Material.NETHER_GOLD_ORE, Material.ANCIENT_DEBRIS,
                Material.AMETHYST_BLOCK, Material.OBSIDIAN, Material.CRYING_OBSIDIAN
        );
        // Minecraft 26.3+ 硫黄洞窟の自然生成ブロック（共通JAR互換のため動的解決）
        for (String name : new String[]{"CINNABAR", "SULFUR", "POTENT_SULFUR"}) {
            try {
                targets.add(Material.valueOf(name));
            } catch (IllegalArgumentException ignored) {
                // 26.1.2 / 26.2 では未存在のためスキップ
            }
        }
        PICKAXE_TARGETS = Collections.unmodifiableSet(targets);
    }

    private static final Set<Material> SHOVEL_TARGETS = Set.of(
            Material.DIRT, Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.MUD,
            Material.GRASS_BLOCK, Material.PODZOL, Material.MYCELIUM,
            Material.SAND, Material.RED_SAND, Material.GRAVEL, Material.SUSPICIOUS_GRAVEL,
            Material.SUSPICIOUS_SAND, Material.CLAY, Material.SOUL_SAND, Material.SOUL_SOIL,
            Material.SNOW, Material.SNOW_BLOCK, Material.MUDDY_MANGROVE_ROOTS
    );

    public WideMiningEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "wide_mining", "採掘範囲", "Wide Mining",
                "ツルハシまたはシャベルで採掘時に3x3範囲のブロックを一括破壊します。",
                "Mines a 3x3 area of blocks simultaneously when using a pickaxe or shovel.",
                1, EnchantmentTier.RARE);
        addConflict("vein_mining");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL");
    }

    public boolean isPickaxeTarget(Material mat) {
        return PICKAXE_TARGETS.contains(mat);
    }

    public boolean isShovelTarget(Material mat) {
        return SHOVEL_TARGETS.contains(mat);
    }
}
