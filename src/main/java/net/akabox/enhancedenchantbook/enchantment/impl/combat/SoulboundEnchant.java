package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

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
        return material != null && !material.isAir();
    }
}
