package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.Material;
import org.bukkit.util.Vector;

/**
 * 反動 (recoil): 弓・クロスボウ専用。
 * 通常射撃時は反動で射手を発射方向と逆向きに吹き飛ばす（ロケットジャンプ・立体機動）。
 * Lv1: ×1.2 / Lv2: ×1.8 / Lv3: ×2.5（event.getForce()でスケール）
 * スニーク時は射手はノックバックせず、代わりに命中した敵を大きく吹き飛ばす。
 * エリトラ中は最大0.5倍、水中は0.6倍上限。
 */
public class RecoilEnchant extends CustomEnchant {

    public RecoilEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin, "recoil", "反動", "Recoil",
                "射撃の反動で逆方向に吹き飛ばされる。スニークしながら撃つと自分はノックバックせず、命中した相手を大きく吹き飛ばす。エリトラ中に使うと立体機動が可能。",
                "Shooting blasts you backward. Crouching prevents self-recoil and blasts the hit target away instead. Great for aerial elytra maneuvers.",
                3, EnchantmentTier.EPIC);
        // 排他なし（他のエンチャントと組み合わせ可能）
    }

    @Override
    public boolean canEnchantMaterial(Material material) {
        return material == Material.BOW || material == Material.CROSSBOW;
    }

    /**
     * このレベルの反動力倍率（event.getForce()=1.0時の基準値）を返す。
     * @param level エンチャントレベル
     * @return 反動力（Lv1=1.2, Lv2=1.8, Lv3=2.5）
     */
    public double getForceMultiplier(int level) {
        int bounded = Math.max(1, Math.min(3, level));
        if (plugin == null || plugin.getConfigManager() == null) {
            return switch (bounded) { case 1 -> 1.2; case 2 -> 1.8; default -> 2.5; };
        }
        double defaultVal = switch (bounded) { case 1 -> 1.2; case 2 -> 1.8; default -> 2.5; };
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.force-multiplier-lv" + bounded, defaultVal);
    }

    /**
     * スニーク時の反動軽減率（0.0=なし、1.0=完全キャンセル）を返す。
     * @return スニーク時軽減率（デフォルト0.5=50%減）
     */
    public double getSneakMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.5;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.sneak-multiplier", 0.5);
    }

    /**
     * エリトラ滑空中の最大反動倍率を返す。
     * @return エリトラ中の最大倍率（デフォルト0.5）
     */
    public double getGlidingMaxMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.5;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.gliding-max-multiplier", 0.5);
    }

    /**
     * 水中時の最大反動倍率を返す。
     * @return 水中の最大倍率（デフォルト0.6）
     */
    public double getSwimmingMaxMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.6;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.swimming-max-multiplier", 0.6);
    }

    /** 非滑空の空中射撃時の最大反動倍率を返す（デフォルト0.35）。 */
    public double getAirborneMaxMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.35;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.airborne-max-multiplier", 0.35);
    }

    /** 着地までに空中で反動推進を発動できる最大回数を返す（デフォルト1）。 */
    public int getAirborneMaxShots() {
        if (plugin == null || plugin.getConfigManager() == null) return 1;
        return Math.max(0, plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments.recoil.airborne-max-shots", 1));
    }

    /** 空中・滑空・水中での反動適用後の合成速度上限を返す（デフォルト1.5）。 */
    public double getAirborneMaxSpeed() {
        if (plugin == null || plugin.getConfigManager() == null) return 1.5;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.airborne-max-speed", 1.5);
    }

    /** 空中・滑空での反動適用後の上向き(Y)速度上限を返す（デフォルト0.65）。 */
    public double getAirborneMaxUpwardSpeed() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.65;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.airborne-max-upward-speed", 0.65);
    }

    /** 空中・滑空での自機反動推進の再発動クールダウン(tick)を返す（デフォルト15）。 */
    public int getSelfRecoilCooldownTicks() {
        if (plugin == null || plugin.getConfigManager() == null) return 15;
        return Math.max(0, plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments.recoil.self-recoil-cooldown-ticks", 15));
    }

    /** 小ジャンプ／段差降り直後の通常反動猶予時間(tick)を返す（0で無効・デフォルト12）。 */
    public int getJumpGraceTicks() {
        if (plugin == null || plugin.getConfigManager() == null) return 12;
        return Math.max(0, plugin.getConfigManager().getEnchantmentsConfig()
                .getInt("enchantments.recoil.jump-grace-ticks", 12));
    }

    /** 小ジャンプ猶予を認める地表からの最大高さ・落下距離上限（ブロック・デフォルト2.0）。 */
    public double getJumpGraceMaxHeight() {
        if (plugin == null || plugin.getConfigManager() == null) return 2.0;
        return Math.max(0.0, plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.jump-grace-max-height", 2.0));
    }

    /**
     * 非接地状態の射撃が「通常の小ジャンプ／ロケットジャンプ猶予」に該当するかを純粋判定する。
     * 着地後に未発動・滑空/飛行履歴なし・クールダウン経過・落下距離上限以内であり、
     * かつ「離地後 jumpGraceTicks 以内」または「地表からの高さが jumpGraceMaxHeight 以内」の場合に true を返す。
     */
    public static boolean isEligibleForJumpGrace(
            boolean grounded,
            boolean gliding,
            boolean flying,
            boolean inWater,
            boolean usedSelfRecoilSinceGround,
            boolean glidedOrFlewSinceGround,
            int airborneShots,
            int ticksSinceLastSelfRecoil,
            int selfRecoilCooldownTicks,
            int airborneTicks,
            double heightAboveGround,
            double fallDistance,
            int jumpGraceTicks,
            double jumpGraceMaxHeight
    ) {
        if (grounded || gliding || flying || inWater) {
            return false;
        }
        if (usedSelfRecoilSinceGround || glidedOrFlewSinceGround) {
            return false;
        }
        if (airborneShots > 0) {
            return false;
        }
        if (ticksSinceLastSelfRecoil < Math.max(0, selfRecoilCooldownTicks)) {
            return false;
        }
        if (jumpGraceTicks <= 0 && jumpGraceMaxHeight <= 0.0) {
            return false;
        }
        double safeMaxHeight = Math.max(0.0, jumpGraceMaxHeight);
        if (!Double.isFinite(fallDistance) || fallDistance < 0.0 || fallDistance > safeMaxHeight) {
            return false;
        }
        boolean withinTicks = jumpGraceTicks > 0 && airborneTicks >= 0 && airborneTicks <= jumpGraceTicks;
        boolean withinHeight = safeMaxHeight > 0.0
                && Double.isFinite(heightAboveGround)
                && heightAboveGround >= 0.0
                && heightAboveGround <= safeMaxHeight;
        return withinTicks || withinHeight;
    }

    /** 自機反動計算結果（適用後速度・更新後空中回数・発動有無）。 */
    public record SelfRecoilResult(Vector velocity, int nextAirborneShots, boolean applied) {}

    /**
     * 射手の状態（地上／エリトラ滑空／水中／非滑空空中）および連続回数・クールダウン・速度上限を考慮して
     * 自機反動ベクトルを純粋計算する。
     */
    public static SelfRecoilResult calculateSelfRecoil(
            Vector currentVelocity,
            Vector projectileVelocity,
            double baseMultiplier,
            boolean grounded,
            boolean gliding,
            boolean inWater,
            int airborneShots,
            int ticksSinceLastSelfRecoil,
            double glidingMaxMultiplier,
            double swimmingMaxMultiplier,
            double airborneMaxMultiplier,
            int airborneMaxShots,
            double airborneMaxSpeed,
            double airborneMaxUpwardSpeed,
            int selfRecoilCooldownTicks
    ) {
        Vector safeCurrent = currentVelocity != null ? currentVelocity.clone() : new Vector(0, 0, 0);
        if (!Double.isFinite(safeCurrent.getX()) || !Double.isFinite(safeCurrent.getY()) || !Double.isFinite(safeCurrent.getZ())) {
            safeCurrent = new Vector(0, 0, 0);
        }
        int safeShots = Math.max(0, airborneShots);
        if (projectileVelocity == null || projectileVelocity.lengthSquared() <= 1e-6 || !Double.isFinite(baseMultiplier) || baseMultiplier <= 0.01) {
            return new SelfRecoilResult(safeCurrent, safeShots, false);
        }

        Vector recoilDir = projectileVelocity.clone().normalize().multiply(-1);

        // 1. 地上（非滑空・非水中）: 回数リセットし通常倍率で反動適用（過大速度安全上限 2.5）
        if (grounded && !gliding && !inWater) {
            Vector next = safeCurrent.clone().add(recoilDir.multiply(baseMultiplier));
            double groundCap = Math.max(2.5, safeCurrent.length());
            if (next.length() > groundCap && next.lengthSquared() > 1e-9) {
                next.normalize().multiply(groundCap);
            }
            return new SelfRecoilResult(next, 0, true);
        }

        // 2. エリトラ滑空: クールダウン・滑空上限・Y/3D速度上限を適用し、滑空解除回避を防ぐため空中回数も消費済みにする
        if (gliding) {
            if (ticksSinceLastSelfRecoil < selfRecoilCooldownTicks) {
                return new SelfRecoilResult(safeCurrent, safeShots, false);
            }
            double mult = Math.min(baseMultiplier, glidingMaxMultiplier);
            if (!Double.isFinite(mult) || mult <= 0.01) {
                return new SelfRecoilResult(safeCurrent, safeShots, false);
            }
            Vector next = applyClampedAirRecoil(safeCurrent, recoilDir, mult, airborneMaxSpeed, airborneMaxUpwardSpeed);
            int nextShots = Math.max(safeShots, Math.max(0, airborneMaxShots));
            return new SelfRecoilResult(next, nextShots, true);
        }

        // 3. 水中（非滑空）: 空中回数リセット・水中上限・3D速度上限適用
        if (inWater) {
            double mult = Math.min(baseMultiplier, swimmingMaxMultiplier);
            if (!Double.isFinite(mult) || mult <= 0.01) {
                return new SelfRecoilResult(safeCurrent, 0, false);
            }
            Vector next = safeCurrent.clone().add(recoilDir.multiply(mult));
            double waterCap = Math.max(safeCurrent.length(), airborneMaxSpeed);
            if (next.length() > waterCap && next.lengthSquared() > 1e-9) {
                next.normalize().multiply(waterCap);
            }
            return new SelfRecoilResult(next, 0, true);
        }

        // 4. 非滑空の空中: 回数上限・クールダウン・空中ナーフ倍率・Y/3D速度上限を適用
        if (safeShots >= Math.max(0, airborneMaxShots) || ticksSinceLastSelfRecoil < selfRecoilCooldownTicks) {
            return new SelfRecoilResult(safeCurrent, safeShots, false);
        }
        double mult = Math.min(baseMultiplier, airborneMaxMultiplier);
        if (!Double.isFinite(mult) || mult <= 0.01) {
            return new SelfRecoilResult(safeCurrent, safeShots, false);
        }
        Vector next = applyClampedAirRecoil(safeCurrent, recoilDir, mult, airborneMaxSpeed, airborneMaxUpwardSpeed);
        return new SelfRecoilResult(next, safeShots + 1, true);
    }

    private static Vector applyClampedAirRecoil(Vector currentVelocity, Vector recoilDir, double multiplier,
                                                double maxSpeed, double maxUpwardSpeed) {
        Vector next = currentVelocity.clone().add(recoilDir.clone().multiply(multiplier));
        if (Double.isFinite(maxUpwardSpeed) && next.getY() > maxUpwardSpeed && next.getY() > currentVelocity.getY()) {
            next.setY(Math.max(currentVelocity.getY(), maxUpwardSpeed));
        }
        double cap = Math.max(currentVelocity.length(), Double.isFinite(maxSpeed) ? Math.max(0.01, maxSpeed) : 1.5);
        if (next.length() > cap && next.lengthSquared() > 1e-9) {
            next.normalize().multiply(cap);
        }
        return next;
    }

    /**
     * スニーク射撃時に対象へ与える吹き飛ばし倍率を返す。
     * @return 対象吹き飛ばし倍率（デフォルト1.0）
     */
    public double getTargetKnockbackMultiplier() {
        if (plugin == null || plugin.getConfigManager() == null) return 1.0;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.target-knockback-multiplier", 1.0);
    }

    /**
     * スニーク射撃時に対象へ与える上方向リフト量を返す。
     * @return 上方向リフト量（デフォルト0.35）
     */
    public double getTargetUpwardBoost() {
        if (plugin == null || plugin.getConfigManager() == null) return 0.35;
        return plugin.getConfigManager().getEnchantmentsConfig()
                .getDouble("enchantments.recoil.target-upward-boost", 0.35);
    }

    /**
     * スニーク射撃で弾が命中した対象に適用する吹き飛ばしベクトルを計算する。
     *
     * @param projectileVelocity 投擲物の進行ベクトル
     * @param strength 基本吹き飛ばし強度
     * @param upwardBoost 地面摩擦を回避するための上方向リフト量
     * @param knockbackResistance 対象のノックバック耐性 (0.0〜1.0)
     * @return 適用する速度ベクトル
     */
    public static Vector calculateTargetKnockback(Vector projectileVelocity, double strength,
                                                  double upwardBoost, double knockbackResistance) {
        if (projectileVelocity == null || projectileVelocity.lengthSquared() <= 1e-6 || strength <= 0.01) {
            return new Vector(0, 0, 0);
        }
        double resistScale = Math.max(0.2, 1.0 - Math.max(0.0, Math.min(1.0, knockbackResistance)));
        double effectiveStrength = strength * resistScale;
        Vector kb = projectileVelocity.clone().normalize().multiply(effectiveStrength);
        kb.setY(Math.max(upwardBoost, Math.min(1.2, kb.getY() + upwardBoost * 0.5)));
        return kb;
    }
}
