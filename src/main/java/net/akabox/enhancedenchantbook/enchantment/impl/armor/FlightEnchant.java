package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 飛行 (flight): ミシックのブーツ専用エンチャント。装備中にクリエイティブ飛行が可能になる
 */
public class FlightEnchant extends CustomEnchant {

    public FlightEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "flight", "飛行", "Flight",
                "ブーツ装備中にクリエイティブ飛行が可能になります（飛行中は緩やかに耐久と満腹度を消費・低耐久時は安全保護）。",
                "Grants creative-style flight while worn on boots (gently consumes durability and hunger while flying, with low-durability protection).",
                1, EnchantmentTier.MYTHIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material != null && material.name().endsWith("_BOOTS");
    }

    /** 飛行速度（標準 0.075f、バニラ通常クリエ飛行は 0.05f〜0.1f相当）を返す。 */
    public float getFlySpeed() {
        return (float) getDouble("fly-speed", 0.075);
    }

    /** 飛行中の耐久・空腹消費間隔（tick、標準100=5秒）を返す。 */
    public int getDurabilityIntervalTicks() {
        return Math.max(2, getInt("durability-interval-ticks", 100));
    }

    /** 消費間隔あたりのブーツ耐久消費量を返す。 */
    public int getDurabilityCost() {
        return getInt("durability-cost", 1);
    }

    /** 消費間隔あたりの空腹消耗度（exhaustion）を返す。 */
    public float getExhaustionPerInterval() {
        return (float) getDouble("exhaustion-per-interval", 0.15);
    }

    /** 破損直前に安全着地保護付きで飛行解除する保護が有効か返す。 */
    public boolean isToolProtectionEnabled() {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return true;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments." + id + ".tool-protection", true);
    }

    private double getDouble(String key, double def) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return def;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments." + id + "." + key, def);
    }

    private int getInt(String key, int def) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return def;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments." + id + "." + key, def);
    }
}
