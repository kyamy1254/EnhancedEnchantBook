package net.akabox.enhancedenchantbook.enchantment.impl.combat;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * 反射 (reflection): 盾装備時、正面からの飛び道具をガードした際に100%確定で射手へ撃ち返す
 */
public class ReflectionEnchant extends CustomEnchant {

    public ReflectionEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "reflection", "反射", "Reflection",
                "盾で正面からの飛び道具をガードした際、100%確定で射手へ撃ち返します（耐久1消費・反撃ダメージ上限 Lv1:4 / Lv2:5 / Lv3:6HP）。",
                "Guarantees 100% projectile reflection back at the shooter while blocking frontal projectiles with a shield.",
                3, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.SHIELD;
    }

    /** 反射発動後のクールダウン（tick）を返す。 */
    public int getCooldownTicks() {
        return getInt("cooldown-ticks", 20);
    }

    /** 反撃矢の射出速度を返す。 */
    public double getCounterArrowSpeed() {
        return getDouble("counter-arrow-speed", 3.0);
    }

    /** 反撃矢の残存寿命（tick）を返す。 */
    public long getCounterArrowLifetimeTicks() {
        return getLong("counter-arrow-lifetime-ticks", 200L);
    }

    /** レベル別の反撃基礎ダメージ上限を返す。 */
    public double getCounterDamageCap(int level) {
        int clamped = Math.max(1, Math.min(3, level));
        return getDouble("counter-damage-cap-lv" + clamped, 3.0 + clamped);
    }

    /** 正面反射1回あたりの盾耐久消費量を返す。 */
    public int getDurabilityCost() {
        return getInt("durability-cost", 1);
    }

    /** 正面ガード判定の半角（度）を返す。 */
    public double getGuardHalfAngle() {
        return getDouble("guard-half-angle", 80.0);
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

    private long getLong(String key, long def) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return def;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getLong("enchantments." + id + "." + key, def);
    }
}
