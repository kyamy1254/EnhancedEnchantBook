package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 自動装填 (auto_shot): 手に持った未装填クロスボウへ弾薬を自動で装填
 */
public class AutoShotEnchant extends CustomEnchant {

    public AutoShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "auto_shot", "自動装填", "Auto Shot",
                "手に持っている未装填のクロスボウへ自動装填します。標準待ち時間はLv1:0.4秒、Lv2:0.3秒、Lv3:0.2秒です。",
                "Loads a held crossbow automatically: default delays are 0.4s / 0.3s / 0.2s.",
                3, EnchantmentTier.UNCOMMON);
    }

    public static long loadingDelay(long referenceMillis, int level) {
        return Math.max(50L, referenceMillis * (5L - Math.max(1, Math.min(3, level))) / 4L);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.CROSSBOW;
    }
}
