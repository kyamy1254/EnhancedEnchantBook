package net.akabox.enhancedenchantbook.enchantment.impl.forestry;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 一括伐採 (lumberjack): 斧で原木を破壊した際に木全体を一括伐採
 */
public class LumberjackEnchant extends CustomEnchant {

    public static final Set<Material> LOG_MATERIALS;
    public static final Set<Material> STRIPPED_LOG_MATERIALS;
    public static final Set<Material> LEAF_MATERIALS;
    public static final Map<Material, Material> STRIP_TO_LOG = new HashMap<>();

    static {
        EnumSet<Material> logs = EnumSet.of(
                Material.OAK_LOG, Material.SPRUCE_LOG, Material.BIRCH_LOG,
                Material.JUNGLE_LOG, Material.ACACIA_LOG, Material.DARK_OAK_LOG,
                Material.MANGROVE_LOG, Material.CHERRY_LOG, Material.PALE_OAK_LOG,
                Material.CRIMSON_STEM, Material.WARPED_STEM
        );
        EnumSet<Material> strippedLogs = EnumSet.of(
                Material.STRIPPED_OAK_LOG, Material.STRIPPED_SPRUCE_LOG, Material.STRIPPED_BIRCH_LOG,
                Material.STRIPPED_JUNGLE_LOG, Material.STRIPPED_ACACIA_LOG, Material.STRIPPED_DARK_OAK_LOG,
                Material.STRIPPED_MANGROVE_LOG, Material.STRIPPED_CHERRY_LOG, Material.STRIPPED_PALE_OAK_LOG,
                Material.STRIPPED_CRIMSON_STEM, Material.STRIPPED_WARPED_STEM
        );
        EnumSet<Material> leaves = EnumSet.of(
                Material.OAK_LEAVES, Material.SPRUCE_LEAVES, Material.BIRCH_LEAVES,
                Material.JUNGLE_LEAVES, Material.ACACIA_LEAVES, Material.DARK_OAK_LEAVES,
                Material.MANGROVE_LEAVES, Material.CHERRY_LEAVES, Material.PALE_OAK_LEAVES,
                Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES,
                Material.NETHER_WART_BLOCK, Material.WARPED_WART_BLOCK
        );

        STRIP_TO_LOG.put(Material.STRIPPED_OAK_LOG, Material.OAK_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_SPRUCE_LOG, Material.SPRUCE_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_BIRCH_LOG, Material.BIRCH_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_JUNGLE_LOG, Material.JUNGLE_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_ACACIA_LOG, Material.ACACIA_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_DARK_OAK_LOG, Material.DARK_OAK_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_MANGROVE_LOG, Material.MANGROVE_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_CHERRY_LOG, Material.CHERRY_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_PALE_OAK_LOG, Material.PALE_OAK_LOG);
        STRIP_TO_LOG.put(Material.STRIPPED_CRIMSON_STEM, Material.CRIMSON_STEM);
        STRIP_TO_LOG.put(Material.STRIPPED_WARPED_STEM, Material.WARPED_STEM);

        // Minecraft 26.3+ ポプラ原木・樹皮剥ぎ原木・葉（旧バージョンとの共通JAR互換のため動的解決）
        Material poplarLog = optionalMaterial("POPLAR_LOG");
        Material strippedPoplarLog = optionalMaterial("STRIPPED_POPLAR_LOG");
        if (poplarLog != null) {
            logs.add(poplarLog);
        }
        if (strippedPoplarLog != null) {
            strippedLogs.add(strippedPoplarLog);
            if (poplarLog != null) {
                STRIP_TO_LOG.put(strippedPoplarLog, poplarLog);
            }
        }
        for (String leafName : new String[]{"RED_POPLAR_LEAVES", "ORANGE_POPLAR_LEAVES", "YELLOW_POPLAR_LEAVES"}) {
            Material leaf = optionalMaterial(leafName);
            if (leaf != null) {
                leaves.add(leaf);
            }
        }

        LOG_MATERIALS = Collections.unmodifiableSet(logs);
        STRIPPED_LOG_MATERIALS = Collections.unmodifiableSet(strippedLogs);
        LEAF_MATERIALS = Collections.unmodifiableSet(leaves);
    }

    private static Material optionalMaterial(String name) {
        try {
            return Material.valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public LumberjackEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "lumberjack", "一括伐採", "Lumberjack",
                "斧で自然木の原木を壊すと、同種の接続原木を一括伐採します。移動・持ち替えで停止し、葉は自然に落ちます。",
                "Fells connected trunks of natural trees; movement or tool changes stop felling. Leaves decay naturally.",
                1, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_AXE");
    }

    public boolean isLog(Material mat) {
        return LOG_MATERIALS.contains(mat) || STRIPPED_LOG_MATERIALS.contains(mat)
                || mat==Material.MANGROVE_ROOTS || mat==Material.MUDDY_MANGROVE_ROOTS;
    }

    public Material getBaseLog(Material mat) {
        if(mat==Material.MANGROVE_ROOTS || mat==Material.MUDDY_MANGROVE_ROOTS) return Material.MANGROVE_LOG;
        if (LOG_MATERIALS.contains(mat)) return mat;
        if (STRIPPED_LOG_MATERIALS.contains(mat)) return STRIP_TO_LOG.getOrDefault(mat, mat);
        return null;
    }
}
