package net.akabox.enhancedenchantbook.enchantment.impl.mining;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * 自動精錬 (smelting_touch): 採掘したブロックを瞬時に精錬後のアイテムに変換してドロップ
 */
public class SmeltingTouchEnchant extends CustomEnchant {

    private static final Map<Material, Material> SMELT_MAP = new HashMap<>();

    static {
        // 鉱石・素材
        SMELT_MAP.put(Material.RAW_IRON, Material.IRON_INGOT);
        SMELT_MAP.put(Material.IRON_ORE, Material.IRON_INGOT);
        SMELT_MAP.put(Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT);
        SMELT_MAP.put(Material.RAW_GOLD, Material.GOLD_INGOT);
        SMELT_MAP.put(Material.GOLD_ORE, Material.GOLD_INGOT);
        SMELT_MAP.put(Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT);
        SMELT_MAP.put(Material.RAW_COPPER, Material.COPPER_INGOT);
        SMELT_MAP.put(Material.COPPER_ORE, Material.COPPER_INGOT);
        SMELT_MAP.put(Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT);
        SMELT_MAP.put(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP);
        SMELT_MAP.put(Material.COBBLESTONE, Material.STONE);
        SMELT_MAP.put(Material.COBBLED_DEEPSLATE, Material.DEEPSLATE);
        SMELT_MAP.put(Material.STONE, Material.SMOOTH_STONE);
        SMELT_MAP.put(Material.SAND, Material.GLASS);
        SMELT_MAP.put(Material.RED_SAND, Material.GLASS);
        SMELT_MAP.put(Material.CLAY_BALL, Material.BRICK);
        SMELT_MAP.put(Material.NETHERRACK, Material.NETHER_BRICK);
        SMELT_MAP.put(Material.WET_SPONGE, Material.SPONGE);
        SMELT_MAP.put(Material.CACTUS, Material.GREEN_DYE);

        // 原木 -> 木炭
        SMELT_MAP.put(Material.OAK_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.SPRUCE_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.BIRCH_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.JUNGLE_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.ACACIA_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.DARK_OAK_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.MANGROVE_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.CHERRY_LOG, Material.CHARCOAL);
        SMELT_MAP.put(Material.PALE_OAK_LOG, Material.CHARCOAL);
        // Minecraft 26.3+ ポプラ原木（共通JAR互換のため動的解決）
        try {
            SMELT_MAP.put(Material.valueOf("POPLAR_LOG"), Material.CHARCOAL);
        } catch (IllegalArgumentException ignored) {
            // 26.1.2 / 26.2 では未存在のためスキップ
        }
    }

    public SmeltingTouchEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "smelting_touch", "自動精錬", "Smelting Touch",
                "採掘した鉱石やブロックを瞬時に精錬済みアイテムに変換してドロップします。",
                "Automatically smelts mined ores and blocks into their cooked/smelted form.",
                1, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_PICKAXE");
    }

    public Material getSmeltedResult(Material raw) {
        return SMELT_MAP.get(raw);
    }
}
