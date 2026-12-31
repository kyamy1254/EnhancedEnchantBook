package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.util.Vector;

/**
 * グラップラー (grappler): クロスボウから無重力アンカー矢を発射し、着弾ブロックへ高速移動する
 */
public class GrapplerEnchant extends CustomEnchant {

    public GrapplerEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "grappler", "グラップラー", "Grappler",
                "装填した矢を消費して無重力アンカー矢を即座に発射し、ブロック着弾で引き寄せます。Lv1:30m / Lv2:60m / Lv3:90m。着地時の落下ダメージを1回無効化。",
                "Consumes a loaded arrow to fire a weightless anchor arrow that pulls you to the impacted block (Lv1:30m / Lv2:60m / Lv3:90m) with one-time fall protection.",
                3, EnchantmentTier.EPIC);
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.CROSSBOW;
    }

    /** 指定レベルにおける有効射程（ブロック数）を返す。 */
    public double getMaxRange(int level) {
        int clamped = Math.max(1, Math.min(3, level));
        double base = getDouble("max-range", 30.0);
        double defaultMult = switch (clamped) {
            case 1 -> 1.0;
            case 2 -> 2.0;
            default -> 3.0;
        };
        return base * getDouble("range-multiplier-lv" + clamped, defaultMult);
    }

    /** アンカー矢の弾速を返す。 */
    public double getArrowSpeed() {
        return getDouble("arrow-speed", 10.0);
    }

    /** フック成功時のクールダウン（tick）を返す。 */
    public long getCooldownTicks() {
        return getLong("cooldown-ticks", 5L);
    }

    /** 射程外・失敗時のクールダウン（tick）を返す。 */
    public long getFailureCooldownTicks() {
        return getLong("failure-cooldown-ticks", 10L);
    }

    /** 着地時の落下ダメージ保護有効時間（秒）を返す。 */
    public int getFallDamageProtectionSeconds() {
        return getInt("fall-damage-protection-seconds", 15);
    }

    /** フック成功1回あたりの耐久値消費量を返す。 */
    public int getDurabilityCost() {
        return getInt("durability-cost", 4);
    }

    /** 耐久低下時にクロスボウの破損を防ぐ保護が有効か返す。 */
    public boolean isToolProtectionEnabled() {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return true;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments." + id + ".tool-protection", true);
    }

    /** 引き寄せ初速の基本速度を返す。 */
    public double getPullBaseSpeed() {
        return getDouble("pull-base-speed", 3.0);
    }

    /** 距離に応じた速度加算係数を返す。 */
    public double getPullDistanceFactor() {
        return getDouble("pull-distance-factor", 0.2);
    }

    /** 引き寄せ速度の上限ベース値を返す。 */
    public double getPullMaxDistanceSpeed() {
        return getDouble("pull-max-distance-speed", 5.0);
    }

    /** エリトラ滑空中の引き寄せ合成速度上限を返す。 */
    public double getGlidingMaxSpeed() {
        return getDouble("gliding-max-speed", 1.8);
    }

    /** 生物エンティティ命中時に与える軽微な矢ダメージを返す（デフォルト2.0）。 */
    public double getEntityDamage() {
        return getDouble("entity-damage", 2.0);
    }

    /** エンティティ・アイテム引き寄せ時の基本速度を返す（デフォルト1.8）。 */
    public double getEntityPullSpeed() {
        return getDouble("entity-pull-speed", 1.8);
    }

    /** 飛行中のアンカー矢がドロップアイテムを捕捉する半径（ブロック）を返す（デフォルト0.8）。 */
    public double getItemHitRadius() {
        return getDouble("item-hit-radius", 0.8);
    }

    /**
     * 命中したエンティティ・アイテムを射手（{@code shooterPos}）の手元へ引き寄せる速度ベクトルを計算する。
     * 距離 0.5 未満・有効射程超過・非有限値の場合は null を返す。
     */
    public static Vector calculateEntityPullImpulse(Vector shooterPos, Vector targetPos,
                                                double pullSpeed, double effectiveRange) {
        if (shooterPos == null || targetPos == null || !Double.isFinite(pullSpeed) || pullSpeed <= 0.0) {
            return null;
        }
        Vector diff = shooterPos.clone().subtract(targetPos);
        double distance = diff.length();
        if (!Double.isFinite(distance) || distance < 0.5 || distance > effectiveRange) {
            return null;
        }
        Vector dir = diff.normalize();
        double speed = Math.min(Math.max(0.6, pullSpeed) + distance * 0.08, 3.2);
        Vector pull = dir.clone().multiply(speed);
        double maxHoriz = Math.min(2.6, Math.max(0.45, distance * 0.25));
        double hSpeed = Math.hypot(pull.getX(), pull.getZ());
        if (hSpeed > maxHoriz && hSpeed > 1e-9) {
            double scale = maxHoriz / hSpeed;
            pull.setX(pull.getX() * scale);
            pull.setZ(pull.getZ() * scale);
        }
        pull.setY(Math.max(0.32, Math.min(1.15, dir.getY() * speed + 0.35)));
        if (!Double.isFinite(pull.getX()) || !Double.isFinite(pull.getY()) || !Double.isFinite(pull.getZ())) {
            return null;
        }
        return pull;
    }

    /**
     * 線分 AB と点 P の最短距離の二乗を返す（アンカー矢とドロップアイテムのスイープ当たり判定用）。
     */
    public static double segmentDistanceSquared(Vector a, Vector b, Vector p) {
        if (a == null || b == null || p == null) {
            return Double.POSITIVE_INFINITY;
        }
        Vector ab = b.clone().subtract(a);
        double lenSq = ab.lengthSquared();
        if (lenSq <= 1e-12) {
            return p.distanceSquared(a);
        }
        double t = p.clone().subtract(a).dot(ab) / lenSq;
        t = Math.max(0.0, Math.min(1.0, t));
        Vector closest = a.clone().add(ab.multiply(t));
        return p.distanceSquared(closest);
    }

    /**
     * プレイヤー位置・着弾アンカー位置・現在速度から引き寄せベクトルを算出する。
     * 射程外（2.0未満またはeffectiveRange超過）や非有限値の場合は null を返す。
     */
    public static Vector calculateImpulse(Vector playerPos, Vector anchorPos, Vector currentVel,
                                          boolean onGround, double effectiveRange,
                                          double baseSpeed, double distanceFactor, double maxDistanceSpeed) {
        return calculateImpulse(playerPos, anchorPos, currentVel, onGround, false, effectiveRange,
                baseSpeed, distanceFactor, maxDistanceSpeed, 1.8);
    }

    /**
     * プレイヤー位置・着弾アンカー位置・現在速度・エリトラ滑空状態から引き寄せベクトルを算出する。
     * -30度以下（-45度を含む）の下向き射撃では上向きリフトを抑止し地面方向へ直接引き寄せる。
     * エリトラ滑空時は {@code glidingMaxSpeed} 以下へ3D合成速度を制限する。
     */
    public static Vector calculateImpulse(Vector playerPos, Vector anchorPos, Vector currentVel,
                                          boolean onGround, boolean gliding, double effectiveRange,
                                          double baseSpeed, double distanceFactor,
                                          double maxDistanceSpeed, double glidingMaxSpeed) {
        if (playerPos == null || anchorPos == null) {
            return null;
        }
        Vector direction = anchorPos.clone().subtract(playerPos);
        double distance = direction.length();
        if (!Double.isFinite(distance) || distance < 2.0 || distance > effectiveRange) {
            return null;
        }

        Vector dir = direction.normalize();
        double speed = Math.min(baseSpeed + distance * distanceFactor, maxDistanceSpeed * 1.5);
        Vector applied = dir.clone().multiply(speed);
        double yDiff = anchorPos.getY() - playerPos.getY();

        if (dir.getY() <= -0.5) {
            // 下向き射撃(-30度以下/-45度等): 上向きジャンプ補正・地上リフトを適用せず地面・アンカーへ直接引き寄せる
            double maxDownSpeed = Math.min(maxDistanceSpeed, Math.max(1.5, distance * 0.35));
            if (applied.getY() < -maxDownSpeed) {
                applied.setY(-maxDownSpeed);
            }
        } else {
            double horizontalRatio = (dir.getY() <= 0.5) ? 1.0 : (1.0 - Math.abs(dir.getY()));
            double flatJumpHeight = 4.0 * horizontalRatio;
            double targetHeight = (yDiff > 0)
                    ? Math.max(flatJumpHeight, yDiff + 1.2 + 2.0 * Math.max(0.0, dir.getY()))
                    : flatJumpHeight;
            if (targetHeight > 0.0) {
                applied.setY(Math.sqrt(targetHeight) * 0.52);
            }

            if (onGround) {
                // 地上発射時の摩擦に負けないよう最低垂直速度と水平ブーストを確保する
                if (Math.abs(dir.getY()) <= 0.35) {
                    applied.setY(Math.max(applied.getY(), 1.05));
                } else {
                    applied.setY(Math.max(applied.getY(), 0.42));
                }
                Vector groundBoost = dir.clone().multiply(1.2);
                applied.setX(groundBoost.getX());
                applied.setZ(groundBoost.getZ());
            }

            if (yDiff > 0) {
                // 高所への引き寄せ時は壁に引っかかりにくい山なり軌道を作る
                applied.setX(applied.getX() * 0.85);
                applied.setZ(applied.getZ() * 0.85);
            }
        }

        if (!onGround && currentVel != null) {
            // 空中チェイン時は既存慣性を15%ブレンドして滑らかな挙動にする
            applied.setX(applied.getX() * 0.85 + currentVel.getX() * 0.15);
            applied.setZ(applied.getZ() * 0.85 + currentVel.getZ() * 0.15);
        }

        // 近距離・中距離での過剰な水平加速を抑える自動ブレーキ
        double hSpeed = Math.hypot(applied.getX(), applied.getZ());
        double maxHSpeed = Math.min(5.0, distance * 0.35);
        if (hSpeed > maxHSpeed && hSpeed > 1e-9) {
            double scale = maxHSpeed / hSpeed;
            applied.setX(applied.getX() * scale);
            applied.setZ(applied.getZ() * scale);
        }

        // エリトラ滑空中の極端な加速を防止する3D合成速度上限
        if (gliding && glidingMaxSpeed > 0.0) {
            double totalSpeed = applied.length();
            if (totalSpeed > glidingMaxSpeed && totalSpeed > 1e-9) {
                applied.multiply(glidingMaxSpeed / totalSpeed);
            }
        }

        if (!Double.isFinite(applied.getX()) || !Double.isFinite(applied.getY()) || !Double.isFinite(applied.getZ())) {
            return null;
        }
        return applied;
    }

    private double getDouble(String key, double defaultValue) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return defaultValue;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments." + id + "." + key, defaultValue);
    }

    private int getInt(String key, int defaultValue) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return defaultValue;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments." + id + "." + key, defaultValue);
    }

    private long getLong(String key, long defaultValue) {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return defaultValue;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getLong("enchantments." + id + "." + key, defaultValue);
    }
}
