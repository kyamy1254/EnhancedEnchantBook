package net.akabox.enhancedenchantbook.enchantment.impl.mining;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 鉱脈採掘 (vein_mining): 隣接して連なる同種鉱石をまとめて採掘するツルハシ専用エンチャント
 */
public class VeinMiningEnchant extends CustomEnchant {

    public VeinMiningEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "vein_mining", "鉱脈採掘", "Vein Mining",
                "隣接して連なる同種鉱石（通常・深層岩を含む）をまとめて採掘します。Lv1: 16個 / Lv2: 32個 / Lv3: 64個。採掘範囲とは併用不可。",
                "Mines connected ore veins of the same mineral (including deepslate variants). Lv1: 16 / Lv2: 32 / Lv3: 64 blocks. Exclusive with Wide Mining.",
                3, EnchantmentTier.RARE);
        addConflict("wide_mining");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material != null && material.name().endsWith("_PICKAXE");
    }

    /** 指定レベルにおける1回の最大連鎖破壊ブロック数を返す。 */
    public int getMaxBlocks(int level) {
        int clamped = Math.max(1, Math.min(3, level));
        int fallback = switch (clamped) {
            case 1 -> 16;
            case 2 -> 32;
            default -> 64;
        };
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return fallback;
        }
        return Math.max(1, plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments." + id + ".max-blocks-lv" + clamped, fallback));
    }

    /**
     * ブロック種別を鉱脈グループIDへ正規化する。鉱石でない場合は null を返す。
     * 通常鉱石と深層岩鉱石は同一グループとして扱う。
     */
    public static String oreGroup(Material material, boolean includeAncientDebris) {
        if (material == null) {
            return null;
        }
        return switch (material) {
            case COAL_ORE, DEEPSLATE_COAL_ORE -> "coal";
            case IRON_ORE, DEEPSLATE_IRON_ORE -> "iron";
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> "copper";
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> "gold";
            case REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE -> "redstone";
            case EMERALD_ORE, DEEPSLATE_EMERALD_ORE -> "emerald";
            case LAPIS_ORE, DEEPSLATE_LAPIS_ORE -> "lapis";
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> "diamond";
            case NETHER_GOLD_ORE -> "nether_gold";
            case NETHER_QUARTZ_ORE -> "nether_quartz";
            case ANCIENT_DEBRIS -> includeAncientDebris ? "ancient_debris" : null;
            default -> null;
        };
    }

    /** 指定ブロックが鉱脈採掘の対象鉱石かどうかを返す。 */
    public static boolean isOre(Material material, boolean includeAncientDebris) {
        return oreGroup(material, includeAncientDebris) != null;
    }
}
