package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * ハープーンショット (harpoon_shot): 矢と同じ重力を受ける、水中抵抗を補正した小型の銛を射出
 */
public class HarpoonShotEnchant extends CustomEnchant {

    public HarpoonShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "harpoon_shot", "ハープーンショット", "Harpoon Shot",
                "矢の代わりに小型のトライデントを発射します。矢と同じ重力を受け、水中抵抗を補正します。弓のチャージで速度が変わり、元の矢相当のダメージを与えます。",
                "Fires a small real trident with arrow gravity, compensated water drag, bow draw speed and arrow-equivalent damage.",
                1, EnchantmentTier.RARE);
        addConflict("bomb_shot");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.BOW || material == Material.CROSSBOW;
    }
}
