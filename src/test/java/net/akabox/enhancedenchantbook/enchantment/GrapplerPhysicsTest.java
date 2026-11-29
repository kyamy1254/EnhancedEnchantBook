package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.ranged.GrapplerEnchant;
import net.akabox.enhancedenchantbook.listener.GrapplerController;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * グラップラー (grappler) の射程倍率・引き寄せ物理計算の単体テスト
 */
class GrapplerPhysicsTest {

    @Test
    @DisplayName("デフォルト射程がLv1=30m / Lv2=60m / Lv3=90mであること")
    void defaultRangeScalesByLevel() {
        GrapplerEnchant grappler = new GrapplerEnchant(null);
        assertEquals(30.0, grappler.getMaxRange(1), 1e-6);
        assertEquals(60.0, grappler.getMaxRange(2), 1e-6);
        assertEquals(90.0, grappler.getMaxRange(3), 1e-6);
        assertEquals(30.0, grappler.getMaxRange(0), 1e-6);
        assertEquals(90.0, grappler.getMaxRange(5), 1e-6);
    }

    @Test
    @DisplayName("最小距離未満（<2.0）および最大射程超過でnullを返すこと")
    void returnsNullWhenOutOfValidDistance() {
        Vector origin = new Vector(0, 64, 0);
        assertNull(GrapplerEnchant.calculateImpulse(origin, new Vector(1.5, 64, 0), new Vector(), true, 30.0, 3.0, 0.2, 5.0));
        assertNull(GrapplerEnchant.calculateImpulse(origin, new Vector(35.0, 64, 0), new Vector(), true, 30.0, 3.0, 0.2, 5.0));
        assertNull(GrapplerEnchant.calculateImpulse(null, origin, new Vector(), true, 30.0, 3.0, 0.2, 5.0));
        assertNull(GrapplerEnchant.calculateImpulse(origin, null, new Vector(), true, 30.0, 3.0, 0.2, 5.0));
    }

    @Test
    @DisplayName("地上水平発射で最小Y初速（>=1.05）と有限値が返ること")
    void groundHorizontalShotHasMinimumLiftAndFiniteComponents() {
        Vector playerPos = new Vector(0, 64, 0);
        Vector anchorPos = new Vector(20, 64, 0);
        Vector impulse = GrapplerEnchant.calculateImpulse(playerPos, anchorPos, new Vector(), true, 30.0, 3.0, 0.2, 5.0);

        assertNotNull(impulse);
        assertTrue(Double.isFinite(impulse.getX()) && Double.isFinite(impulse.getY()) && Double.isFinite(impulse.getZ()));
        assertTrue(impulse.getY() >= 1.05, "地上水平引き寄せのY速度が1.05以上であること: " + impulse.getY());
        assertTrue(impulse.getX() > 0.0, "前方への推力があること");
    }

    @Test
    @DisplayName("高所・壁への引き寄せでは高い上昇Y速度と水平0.85減衰が効くこと")
    void upwardShotAppliesClimbBoostAndHorizontalDamping() {
        Vector playerPos = new Vector(0, 64, 0);
        Vector anchorPos = new Vector(10, 74, 0);
        Vector impulse = GrapplerEnchant.calculateImpulse(playerPos, anchorPos, new Vector(), true, 30.0, 3.0, 0.2, 5.0);

        assertNotNull(impulse);
        // targetHeight = max(4.0 * horizontalRatio, 10 + 1.2 + 2 * dir.y) -> sqrt(...) * 0.52 > 1.7
        assertTrue(impulse.getY() > 1.7, "壁乗り上げ上昇速度が得られること: " + impulse.getY());
        assertTrue(impulse.getX() > 0.0 && impulse.getX() < 1.2, "地上ブースト後の0.85減衰が効いていること: " + impulse.getX());
    }

    @Test
    @DisplayName("空中チェイン時は現在水平速度の15%が慣性ブレンドされること")
    void airborneShotBlendsExistingHorizontalVelocity() {
        Vector playerPos = new Vector(0, 80, 0);
        Vector anchorPos = new Vector(20, 80, 0);
        Vector zeroCurrent = GrapplerEnchant.calculateImpulse(playerPos, anchorPos, new Vector(0, 0, 0), false, 30.0, 2.0, 0.1, 5.0);
        Vector sideCurrent = GrapplerEnchant.calculateImpulse(playerPos, anchorPos, new Vector(0, 0, 2.0), false, 30.0, 2.0, 0.1, 5.0);

        assertNotNull(zeroCurrent);
        assertNotNull(sideCurrent);
        assertEquals(0.0, zeroCurrent.getZ(), 1e-6);
        assertEquals(0.3, sideCurrent.getZ(), 1e-6);
    }

    @Test
    @DisplayName("近距離引き寄せでは距離比例の自動ブレーキが水平速度を制限すること")
    void shortRangeShotCapsHorizontalSpeedWithAutoBrake() {
        Vector playerPos = new Vector(0, 80, 0);
        Vector anchorPos = new Vector(5, 80, 0);
        Vector impulse = GrapplerEnchant.calculateImpulse(playerPos, anchorPos, new Vector(), false, 30.0, 3.0, 0.2, 5.0);

        assertNotNull(impulse);
        double hSpeed = Math.hypot(impulse.getX(), impulse.getZ());
        // 距離5m -> maxHSpeed = min(5.0, 5.0 * 0.35) = 1.75
        assertTrue(hSpeed <= 1.75 + 1e-6, "自動ブレーキ上限以内であること: " + hSpeed);
    }

    @Test
    @DisplayName("真下方向への引き寄せでは水平ジャンプ高さが抑えられること")
    void downwardShotReducesJumpHeight() {
        Vector playerPos = new Vector(0, 100, 0);
        Vector anchorPos = new Vector(2, 80, 0);
        Vector impulse = GrapplerEnchant.calculateImpulse(playerPos, anchorPos, new Vector(), false, 30.0, 3.0, 0.2, 5.0);

        assertNotNull(impulse);
        // horizontalRatio = 1 - |dir.Y| ≈ 0.005, flatJumpHeight * 0.2 -> 非常に小さい正のY
        assertTrue(impulse.getY() >= 0.0 && impulse.getY() < 0.2, "真下撃ち時のY飛び上がり抑制: " + impulse.getY());
    }

    @Test
    @DisplayName("射程インジケーターがクールダウン・射程外・未装填・装填済みで正しい色を返すこと")
    void indicatorColorReflectsCooldownRangeAndAmmoState() {
        assertEquals(NamedTextColor.GRAY, GrapplerController.resolveIndicatorColor(true, true, true));
        assertEquals(NamedTextColor.GRAY, GrapplerController.resolveIndicatorColor(true, false, false));
        assertEquals(NamedTextColor.RED, GrapplerController.resolveIndicatorColor(false, false, true));
        assertEquals(NamedTextColor.RED, GrapplerController.resolveIndicatorColor(false, false, false));
        assertEquals(NamedTextColor.YELLOW, GrapplerController.resolveIndicatorColor(false, true, false));
        assertEquals(NamedTextColor.GREEN, GrapplerController.resolveIndicatorColor(false, true, true));
    }

    @Test
    @DisplayName("低耐久破損保護(tool-protection)がデフォルトで有効であること")
    void defaultToolProtectionIsEnabled() {
        GrapplerEnchant grappler = new GrapplerEnchant(null);
        assertTrue(grappler.isToolProtectionEnabled());
    }
}
