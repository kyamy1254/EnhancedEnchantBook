package net.akabox.enhancedenchantbook.enchantment.impl.armor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;

/**
 * アクロバット (acrobatics): ブーツ専用。
 * 落下高さに応じた確率で落下ダメージを無効化し、レベルに応じて確率倍率が上昇する。
 * 反重力 (antigravity) とは相互に排他。
 */
public class AcrobaticsEnchant extends CustomEnchant {

    public AcrobaticsEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "acrobatics", "アクロバット", "Acrobatics",
                "落下時に高さに応じた確率で受け身を取り、落下ダメージを無効化します（高所ほど難化し、Lv1〜3で確率倍率が上昇）。反重力とは排他。",
                "Chance to roll and negate fall damage based on fall height (higher levels multiply the chance; conflicts with Antigravity).",
                3, EnchantmentTier.RARE);
        addConflict("antigravity");
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material != null && material.name().endsWith("_BOOTS");
    }

    /** 基準高さ（3ブロック超）直後における基本無効化確率（デフォルト 0.45）。 */
    public double getBaseChance() {
        return getDouble("base-chance", 0.45);
    }

    /** 落下距離1ブロック増加ごとの基本確率減少幅（デフォルト 0.012）。 */
    public double getDecayPerBlock() {
        return getDouble("decay-per-block", 0.012);
    }

    /** 高所落下時でも保障される最低基本確率（デフォルト 0.05）。 */
    public double getMinBaseChance() {
        return getDouble("min-base-chance", 0.05);
    }

    /** レベル倍率適用後の最大無効化確率上限（デフォルト 0.90）。 */
    public double getMaxChance() {
        return getDouble("max-chance", 0.90);
    }

    /** 指定レベルにおける確率倍率を返す（Lv1: 1.0 / Lv2: 1.35 / Lv3: 1.7）。 */
    public double getLevelMultiplier(int level) {
        int clamped = Math.max(1, Math.min(3, level));
        double fallback = switch (clamped) {
            case 1 -> 1.0;
            case 2 -> 1.35;
            default -> 1.7;
        };
        return getDouble("level-multiplier-lv" + clamped, fallback);
    }

    /**
     * 指定された落下距離・レベル・設定パラメータから落下ダメージ無効化確率 (0.0〜1.0) を算出する。
     */
    public static double calculateNegateChance(double fallDistance, int level,
                                               double baseChance, double decayPerBlock,
                                               double minBaseChance, double maxChance,
                                               double levelMultiplier) {
        if (level <= 0 || !Double.isFinite(fallDistance) || fallDistance <= 3.0) {
            return 0.0;
        }
        if (!Double.isFinite(baseChance) || !Double.isFinite(decayPerBlock)
                || !Double.isFinite(minBaseChance) || !Double.isFinite(maxChance)
                || !Double.isFinite(levelMultiplier)) {
            return 0.0;
        }
        double effectiveHeight = Math.max(0.0, fallDistance - 3.0);
        double clampedDecay = Math.max(0.0, decayPerBlock);
        double clampedMinBase = Math.max(0.0, Math.min(1.0, minBaseChance));
        double rawBase = Math.max(clampedMinBase, baseChance - effectiveHeight * clampedDecay);
        double cap = Math.max(0.0, Math.min(1.0, maxChance));
        double scaled = rawBase * Math.max(0.0, levelMultiplier);
        return Math.max(0.0, Math.min(cap, scaled));
    }

    /** 受け身成功時のアクションバー通知（目立たない灰色・斜体）を生成する。 */
    public static Component dodgeNotice(String lang) {
        String text = "en".equalsIgnoreCase(lang)
                ? "Negated fall damage with a roll"
                : "受け身でダメージを防いだ";
        return Component.text(text, NamedTextColor.GRAY, TextDecoration.ITALIC);
    }

    private double getDouble(String key, double defaultValue) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return defaultValue;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments." + id + "." + key, defaultValue);
    }
}
