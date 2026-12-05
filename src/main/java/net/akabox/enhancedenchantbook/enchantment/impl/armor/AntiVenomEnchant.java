package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * 毒耐性 (anti_venom): チェストプレート装備時、デバフ持続時間を大幅短縮＆魔法ダメージを大幅軽減
 */
public class AntiVenomEnchant extends CustomEnchant {

    public AntiVenomEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "anti_venom", "毒耐性", "Anti Venom",
                "チェストプレート装備時、毒やウィザーなどの持続時間を60%短縮し魔法ダメージを50%軽減します(回復効果が少し低下する副作用あり)。",
                "Shortens harmful debuff durations by 60% and reduces magic damage by 50% while worn on chestplate.",
                1, EnchantmentTier.RARE);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        if (material == null) return false;
        return material.name().endsWith("_CHESTPLATE");
    }
}
