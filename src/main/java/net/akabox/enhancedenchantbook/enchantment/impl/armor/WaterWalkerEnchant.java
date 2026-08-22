package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.inventory.ItemStack;

/**
 * 水面歩行 (water_walker): ブーツ装備時に水面を軽快に歩行・疾走可能
 */
public class WaterWalkerEnchant extends CustomEnchant {

    public WaterWalkerEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "water_walker", "水面歩行", "Water Walker",
                "ブーツ装備時、水を凍らせることなく水面の上を軽快に歩行およびダッシュ可能にします。",
                "Allows walking and sprinting across water surfaces smoothly without freezing them.",
                1, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        return item.getType().name().endsWith("_BOOTS");
    }
}
