package net.akabox.enhancedenchantbook.enchantment.impl.mining;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.inventory.ItemStack;

/**
 * 叡智 (experience_boost): 鉱石採掘時やモブ討伐時にドロップする経験値量を増加
 */
public class ExperienceBoostEnchant extends CustomEnchant {

    public ExperienceBoostEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "experience_boost", "叡智", "Experience Boost",
                "鉱石採掘時およびモブ討伐時に獲得できる経験値量をレベルに応じて増加させます。",
                "Increases the amount of experience dropped from mining ores and defeating mobs.",
                3, EnchantmentTier.UNCOMMON);
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        String name = item.getType().name();
        return name.endsWith("_PICKAXE") || name.endsWith("_SWORD") || name.endsWith("_AXE") ||
                name.endsWith("_SHOVEL") || name.endsWith("_HOE") || item.getType().name().equals("BOW") ||
                item.getType().name().equals("CROSSBOW");
    }

    public double getMultiplier(int level) {
        double perLevel = plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.experience_boost.multiplier-per-level", 0.5);
        return 1.0 + (level * perLevel);
    }
}
