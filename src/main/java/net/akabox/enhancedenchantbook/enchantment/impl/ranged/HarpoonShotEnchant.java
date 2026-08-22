package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * ハープーンショット (harpoon_shot): 重力の影響を受けない超高速直進の銛矢を射出
 */
public class HarpoonShotEnchant extends CustomEnchant {

    public HarpoonShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "harpoon_shot", "ハープーンショット", "Harpoon Shot",
                "重力の影響を完全に受けず、直線的に超高速で標的を射貫く銛矢を射出します。",
                "Fires zero-gravity, ultra-fast linear ballistic arrows like a harpoon.",
                1, EnchantmentTier.RARE);
        addConflict("bomb_shot");
    }

    @Override
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        Material mat = item.getType();
        return mat == Material.BOW || mat == Material.CROSSBOW;
    }
}
