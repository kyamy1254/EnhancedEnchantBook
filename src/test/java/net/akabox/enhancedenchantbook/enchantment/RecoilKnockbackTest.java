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
}
