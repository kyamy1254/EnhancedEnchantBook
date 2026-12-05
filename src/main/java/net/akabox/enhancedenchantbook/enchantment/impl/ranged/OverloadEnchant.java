package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;

/**
 * オーバーロード (overload):
 * チャージ時間を大きく延長する代わりに、手持ちの矢（最大1スタック）を一括装填し超高速連射するクロスボウ専用エンチャント。
 */
public class OverloadEnchant extends CustomEnchant {

    public OverloadEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "overload", "オーバーロード", "Overload",
                "装填に長い時間（標準5秒）がかかりますが、手持ちの矢を最大64本まで一括装填し、高速ガトリング連射します。",
                "Greatly extends crossbow charge time (default 5s) to load up to 64 arrows at once and fire a rapid gatling barrage.",
                1, EnchantmentTier.MYTHIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.CROSSBOW;
    }

    /** 標準クロスボウ装填時間(1.25秒)へ加算する秒数を返す（再起動反映）。 */
    public double getExtraChargeSeconds() {
        return getDouble("extra-charge-seconds", 3.75);
    }

    /** 1回の装填で込められる最大矢数（初弾含む）を返す。 */
    public int getMaxArrows() {
        return Math.max(2, getInt("max-arrows", 64));
    }

    /** 1回の発射タイミングで同時に放つ矢の本数を返す。 */
    public int getShotsPerTick() {
        return Math.max(1, getInt("shots-per-tick", 2));
    }

    /** 連射の実行間隔（tick）を返す。 */
    public long getIntervalTicks() {
        return Math.max(1L, getLong("interval-ticks", 1L));
    }

    /** 連射時の拡散角（度）を返す。 */
    public double getSpread() {
        return getDouble("spread", 6.5);
    }

    /** 連射矢の初速を返す。 */
    public double getArrowSpeed() {
        return getDouble("arrow-speed", 3.15);
    }

    /** 連射矢の対Mobダメージ倍率を返す。 */
    public double getPveDamageMultiplier() {
        return getDouble("pve-damage-multiplier", 0.30);
    }

    /** 連射矢の対プレイヤーダメージ倍率を返す。 */
    public double getPvpDamageMultiplier() {
        return getDouble("pvp-damage-multiplier", 0.20);
    }

    /** 何発ごとにクロスボウ耐久を1消費するかを返す。 */
    public int getDurabilityEveryNArrows() {
        return Math.max(1, getInt("durability-every-n-arrows", 4));
    }

    /** 発射された連射矢の自動消滅寿命（tick）を返す。 */
    public long getArrowLifetimeTicks() {
        return Math.max(20L, getLong("arrow-lifetime-ticks", 80L));
    }

    private double getDouble(String key, double fallback) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return fallback;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments." + id + "." + key, fallback);
    }

    private int getInt(String key, int fallback) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return fallback;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments." + id + "." + key, fallback);
    }

    private long getLong(String key, long fallback) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return fallback;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getLong("enchantments." + id + "." + key, fallback);
    }
}
