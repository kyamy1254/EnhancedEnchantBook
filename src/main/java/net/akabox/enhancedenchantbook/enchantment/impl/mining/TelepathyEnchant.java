package net.akabox.enhancedenchantbook.enchantment.impl.mining;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.inventory.ItemStack;

/**
 * 精神感応 (telepathy): 採掘物や討伐ドロップを直接インベントリに回収
 */
public class TelepathyEnchant extends CustomEnchant {

    public TelepathyEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "telepathy", "精神感応", "Telepathy",
                "破壊したブロックのドロップアイテムや討伐ドロップを直接インベントリに回収します。",
                "Directly deposits mined block drops and mob drops into your inventory.",
                1, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        String name = item.getType().name();
        return name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_AXE") ||
                name.endsWith("_HOE") || name.endsWith("_SWORD") || item.getType().name().equals("BOW") ||
                item.getType().name().equals("CROSSBOW");
    }
}
