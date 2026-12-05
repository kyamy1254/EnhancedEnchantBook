package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 魂の誓約 (soulbound): プレイヤー死亡時にアイテムをドロップさせずインベントリに保持
 */
public class SoulboundEnchant extends CustomEnchant {

    public SoulboundEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "soulbound", "魂の誓約", "Soulbound",
                "プレイヤーが死亡した際、このアイテムは地面にドロップせずリスポーン後も手元に維持されます。",
                "Prevents the item from dropping upon player death, keeping it securely in your inventory.",
                1, EnchantmentTier.LEGENDARY);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return isEquipment(material);
    }

    /** Pure material predicate, also used before Bukkit registries are available during bootstrap. */
    public static boolean isEquipment(Material material) {
        if (material == null || material.name().startsWith("LEGACY_")) return false;
        String name = material.name();
        if (name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_AXE")
                || name.endsWith("_HOE") || name.endsWith("_SWORD") || name.endsWith("_SPEAR")
                || name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS") || name.endsWith("_ARMOR")) return true;
        return switch (material) {
            case BOW, CROSSBOW, TRIDENT, MACE, SHIELD, ELYTRA,
                    FISHING_ROD, SHEARS, FLINT_AND_STEEL, BRUSH,
                    CARROT_ON_A_STICK, WARPED_FUNGUS_ON_A_STICK -> true;
            default -> false;
        };
    }
}
