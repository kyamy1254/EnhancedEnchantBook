package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.ranged.RecoilEnchant;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 反動 (recoil) のスニーク射撃時・相手吹き飛ばしベクトル計算の単体テスト
 */
class RecoilKnockbackTest {

    @Test
    @DisplayName("水平射撃時に射撃方向と上方向リフトを持つベクトルが計算される")
    void horizontalShotAddsUpwardLift() {
        Vector kb = RecoilEnchant.calculateTargetKnockback(new Vector(3.0, 0.0, 0.0), 2.0, 0.35, 0.0);
        assertEquals(2.0, kb.getX(), 1e-6);
        assertEquals(0.0, kb.getZ(), 1e-6);
        assertTrue(kb.getY() >= 0.35, "上方向リフトが確保されていること");
    }

    @Test
    @DisplayName("下向き射撃時でも地面に押し付けられず最低リフト値が確保される")
    void downwardShotClampsMinimumLift() {
        Vector kb = RecoilEnchant.calculateTargetKnockback(new Vector(1.0, -2.0, 0.0), 2.5, 0.35, 0.0);
        assertEquals(0.35, kb.getY(), 1e-6);
        assertTrue(kb.getX() > 0.0);
    }

    @Test
    @DisplayName("上向き射撃時はY成分が上限1.2にクランプされる")
    void upwardShotClampsMaximumLift() {
        Vector kb = RecoilEnchant.calculateTargetKnockback(new Vector(0.0, 3.0, 0.0), 2.5, 0.35, 0.0);
        assertEquals(1.2, kb.getY(), 1e-6);
    }

    @Test
    @DisplayName("ノックバック耐性に応じて減衰しつつ最低0.2倍が維持される")
    void knockbackResistanceScalesWithFloor() {
        Vector normal = RecoilEnchant.calculateTargetKnockback(new Vector(1.0, 0.0, 0.0), 2.0, 0.35, 0.0);
        Vector halfResist = RecoilEnchant.calculateTargetKnockback(new Vector(1.0, 0.0, 0.0), 2.0, 0.35, 0.4);
        Vector fullResist = RecoilEnchant.calculateTargetKnockback(new Vector(1.0, 0.0, 0.0), 2.0, 0.35, 1.0);

        assertEquals(2.0, normal.getX(), 1e-6);
        assertEquals(1.2, halfResist.getX(), 1e-6);
        assertEquals(0.4, fullResist.getX(), 1e-6);
    }

    @Test
    @DisplayName("ゼロベクトルや無効強度ではNaNを出さずゼロベクトルを返す")
    void zeroVelocityAndZeroStrengthReturnZero() {
        Vector zeroVel = RecoilEnchant.calculateTargetKnockback(new Vector(0, 0, 0), 2.0, 0.35, 0.0);
        Vector nullVel = RecoilEnchant.calculateTargetKnockback(null, 2.0, 0.35, 0.0);
        Vector zeroStr = RecoilEnchant.calculateTargetKnockback(new Vector(1, 0, 0), 0.0, 0.35, 0.0);

        for (Vector v : new Vector[]{zeroVel, nullVel, zeroStr}) {
            assertTrue(Double.isFinite(v.getX()) && Double.isFinite(v.getY()) && Double.isFinite(v.getZ()));
            assertEquals(0.0, v.lengthSquared(), 1e-9);
        }
    }

    @Test
    @DisplayName("地上射撃では通常倍率が適用され、そのまま空へ飛び出した際の2発目用に回数が1へ進む")
    void groundedShotAppliesFullRecoilAndMarksFirstLaunch() {
        RecoilEnchant.SelfRecoilResult res = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(0, -1, 0), 1.8,
                true, false, false, 0, 2,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(res.applied());
        assertEquals(1, res.nextAirborneShots());
        assertEquals(1.8, res.velocity().getY(), 1e-6);
    }

    @Test
    @DisplayName("非滑空の空中は1回目100%で発動し、2回目・3回目と回数を重ねるごとに減衰が強まり4回目以降は遮断される")
    void airborneShotsDecayProgressivelyFromSecondShotAndStopAtMax() {
        // 1回目 (shots=0): 小ジャンプ等でも通常反動100%が適用される
        RecoilEnchant.SelfRecoilResult first = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0.0, 0), new Vector(0, -1, 0), 2.5,
                false, false, false, 0, 100,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(first.applied());
        assertEquals(1, first.nextAirborneShots());
        assertEquals(2.5, first.velocity().getY(), 1e-6);

        // 2回目クールダウン未満は不発
        RecoilEnchant.SelfRecoilResult secondTooSoon = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(-1, 0, 0), 2.5,
                false, false, false, 1, 5,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertFalse(secondTooSoon.applied());
        assertEquals(1, secondTooSoon.nextAirborneShots());

        // 2回目 (shots=1): 水平射撃で 2.5*0.4=1.0 -> 上限0.85 に減衰
        RecoilEnchant.SelfRecoilResult second = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(-1, 0, 0), 2.5,
                false, false, false, 1, 20,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(second.applied());
        assertEquals(2, second.nextAirborneShots());
        assertEquals(0.85, second.velocity().getX(), 1e-6);

        // 3回目 (shots=2): 2.5*0.16=0.40 -> 上限 0.85*0.4=0.34 にさらに減衰
        RecoilEnchant.SelfRecoilResult third = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(-1, 0, 0), 2.5,
                false, false, false, 2, 20,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(third.applied());
        assertEquals(3, third.nextAirborneShots());
        assertEquals(0.34, third.velocity().getX(), 1e-6);
        assertTrue(third.velocity().getX() < second.velocity().getX(), "回数を重ねるごとに減衰が強まること");

        // 3回目の真下撃ち: Y上限も 0.65*0.4=0.26 にさらに制限される
        RecoilEnchant.SelfRecoilResult thirdUpward = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(0, -1, 0), 2.5,
                false, false, false, 2, 20,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(thirdUpward.applied());
        assertEquals(0.26, thirdUpward.velocity().getY(), 1e-6);

        // 4回目 (shots=3 >= maxShots=3): 着地前は完全遮断
        RecoilEnchant.SelfRecoilResult fourth = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(0, -1, 0), 2.5,
                false, false, false, 3, 100,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertFalse(fourth.applied());
        assertEquals(3, fourth.nextAirborneShots());
    }

    @Test
    @DisplayName("エリトラ滑空時はクールダウン・速度上限・上向き上限が働き、滑空解除しても空中上限を回避できない")
    void glidingRespectsCooldownVelocityCapAndConsumesAirborneBudget() {
        // クールダウン未満は不発
        RecoilEnchant.SelfRecoilResult blockedCd = RecoilEnchant.calculateSelfRecoil(
                new Vector(0.8, 0.0, 0.0), new Vector(-1, 0, 0), 2.5,
                false, true, false, 0, 5,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertFalse(blockedCd.applied());

        // クールダウン経過後は適用されるが 3D速度1.5・Y速度0.65に制限され、airborneShots >= 3 となる
        RecoilEnchant.SelfRecoilResult glideShot = RecoilEnchant.calculateSelfRecoil(
                new Vector(1.3, 0.4, 0.0), new Vector(-1, -1, 0), 2.5,
                false, true, false, 0, 20,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(glideShot.applied());
        assertTrue(glideShot.nextAirborneShots() >= 3);
        assertTrue(glideShot.velocity().length() <= 1.5 + 1e-6);
        assertTrue(glideShot.velocity().getY() <= 0.65 + 1e-6);

        // 滑空を解除してそのまま非滑空空中で撃とうとしても回数上限で遮断される
        RecoilEnchant.SelfRecoilResult afterUnglide = RecoilEnchant.calculateSelfRecoil(
                glideShot.velocity(), new Vector(0, -1, 0), 2.5,
                false, false, false, glideShot.nextAirborneShots(), 40,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertFalse(afterUnglide.applied());
    }

    @Test
    @DisplayName("水中射撃時は水中上限と速度上限が適用され空中回数はリセットされる")
    void waterShotAppliesSwimmingMultiplierAndResetsAirborneCount() {
        RecoilEnchant.SelfRecoilResult water = RecoilEnchant.calculateSelfRecoil(
                new Vector(0, 0, 0), new Vector(-1, 0, 0), 2.5,
                false, false, true, 2, 100,
                0.5, 0.6, 0.85, 0.4, 3, 1.5, 0.65, 15
        );
        assertTrue(water.applied());
        assertEquals(0, water.nextAirborneShots());
        assertEquals(0.6, water.velocity().getX(), 1e-6);
    }
}
