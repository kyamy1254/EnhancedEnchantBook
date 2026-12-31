package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.ranged.GrapplerEnchant;
import net.akabox.enhancedenchantbook.listener.GrapplerController;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.EntityType;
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
    @DisplayName("斜め下(-45度)および真下への引き寄せでは上向きにならず地面方向へ引き寄せられること")
    void downwardShotPullsDownwardTowardGround() {
        Vector playerPos = new Vector(0, 100, 0);
        // -45度方向 (水平10m, 下10m)
        Vector anchor45 = new Vector(10, 90, 0);
        Vector impulse45Air = GrapplerEnchant.calculateImpulse(playerPos, anchor45, new Vector(), false, 30.0, 3.0, 0.2, 5.0);
        Vector impulse45Ground = GrapplerEnchant.calculateImpulse(playerPos, anchor45, new Vector(), true, 30.0, 3.0, 0.2, 5.0);
        assertNotNull(impulse45Air);
        assertNotNull(impulse45Ground);
        assertTrue(impulse45Air.getY() < 0.0, "-45度空中引き寄せでYが負になること: " + impulse45Air.getY());
        assertTrue(impulse45Ground.getY() < 0.0, "-45度地上引き寄せでも上向きリフトがかからないこと: " + impulse45Ground.getY());
        assertTrue(impulse45Air.getX() > 0.0, "-45度で水平方向(+X)へも進むこと");

        // 真下近く
        Vector anchorDown = new Vector(2, 80, 0);
        Vector impulseDown = GrapplerEnchant.calculateImpulse(playerPos, anchorDown, new Vector(), false, 30.0, 3.0, 0.2, 5.0);
        assertNotNull(impulseDown);
        assertTrue(impulseDown.getY() < 0.0, "真下撃ちでYが負になること: " + impulseDown.getY());
    }

    @Test
    @DisplayName("エリトラ滑空中の引き寄せでは合成速度がglidingMaxSpeed以下に制限されること")
    void glidingPullIsCappedAtGlidingMaxSpeed() {
        Vector playerPos = new Vector(0, 100, 0);
        Vector anchorPos = new Vector(60, 105, 0);
        double glidingCap = 1.8;
        Vector impulse = GrapplerEnchant.calculateImpulse(
                playerPos, anchorPos, new Vector(2.0, 0.0, 0.0), false, true, 90.0, 3.0, 0.2, 5.0, glidingCap);

        assertNotNull(impulse);
        assertTrue(impulse.length() <= glidingCap + 1e-6,
                "エリトラ滑空時の合成速度が上限以下であること: " + impulse.length());
    }

    @Test
    @DisplayName("落下保護が着地後・安全媒体進入・期限切れで自動解除されること")
    void fallProtectionAutoClearsAfterLandingOrSafeMedium() {
        long t0 = 10_000L;
        // 空中発射: 着地するまでは保護維持、着地後2サイクルで解除
        var airProt = new GrapplerController.FallProtection(t0 + 15_000L, t0, true);
        assertFalse(airProt.shouldClear(false, false, t0 + 100L));
        assertFalse(airProt.shouldClear(true, false, t0 + 200L)); // 着地1回目
        assertTrue(airProt.shouldClear(true, false, t0 + 300L));  // 着地2回目で解除

        // 地上発射: 浮き上がらないまま猶予350ms経過で解除
        var groundProt = new GrapplerController.FallProtection(t0 + 15_000L, t0, false);
        assertFalse(groundProt.shouldClear(true, false, t0 + 100L));
        assertTrue(groundProt.shouldClear(true, false, t0 + 400L));

        // 水中・登攀・飛行へ入ったら即時解除
        var waterProt = new GrapplerController.FallProtection(t0 + 15_000L, t0, true);
        assertTrue(waterProt.shouldClear(false, true, t0 + 50L));

        // 期限超過で解除
        var expiredProt = new GrapplerController.FallProtection(t0 + 1_000L, t0, true);
        assertTrue(expiredProt.shouldClear(false, false, t0 + 1_500L));
    }

    @Test
    @DisplayName("耐久不足警告のアクションバー文言が明るい赤文字の「耐久値が足りません！」であること")
    void durabilityWarningComponentUsesBrightRedActionBarText() {
        var ja = GrapplerController.durabilityWarningComponent("ja");
        assertEquals(NamedTextColor.RED, ja.color());
        assertEquals("耐久値が足りません！", net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(ja));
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

    @Test
    @DisplayName("エンティティ・アイテム引き寄せベクトルが射手向きと適度な上向きリフトを持ち範囲外ではnullを返すこと")
    void entityPullImpulsePullsTowardShooterWithLiftAndRangeChecks() {
        Vector shooter = new Vector(10, 65, 0);
        Vector mob = new Vector(25, 64, 0);
        Vector pull = GrapplerEnchant.calculateEntityPullImpulse(shooter, mob, 1.8, 90.0);
        assertNotNull(pull);
        assertTrue(pull.getX() < 0.0, "射手方向(-X)へ引き寄せられること: " + pull.getX());
        assertTrue(pull.getY() >= 0.32, "地面摩擦を越える上向きリフトが付くこと: " + pull.getY());

        assertNull(GrapplerEnchant.calculateEntityPullImpulse(shooter, shooter.clone().add(new Vector(0.2, 0, 0)), 1.8, 30.0));
        assertNull(GrapplerEnchant.calculateEntityPullImpulse(shooter, new Vector(100, 64, 0), 1.8, 30.0));
        assertNull(GrapplerEnchant.calculateEntityPullImpulse(null, mob, 1.8, 30.0));
    }

    @Test
    @DisplayName("アンカー線分とドロップアイテムの最短距離スイープおよび引き寄せ可能エンティティ判定が正しいこと")
    void segmentDistanceAndPullableEntityTypeChecks() {
        Vector a = new Vector(0, 64, 0);
        Vector b = new Vector(10, 64, 0);
        assertEquals(0.0, GrapplerEnchant.segmentDistanceSquared(a, b, new Vector(5, 64, 0)), 1e-9);
        assertEquals(0.25, GrapplerEnchant.segmentDistanceSquared(a, b, new Vector(5, 64.5, 0)), 1e-6);
        assertEquals(4.0, GrapplerEnchant.segmentDistanceSquared(a, b, new Vector(-2, 64, 0)), 1e-6);

        assertTrue(GrapplerController.isPullableEntityType(EntityType.ZOMBIE));
        assertTrue(GrapplerController.isPullableEntityType(EntityType.PLAYER));
        assertTrue(GrapplerController.isPullableEntityType(EntityType.ITEM));
        assertFalse(GrapplerController.isPullableEntityType(EntityType.ENDER_DRAGON));
        assertFalse(GrapplerController.isPullableEntityType(EntityType.WITHER));
        assertFalse(GrapplerController.isPullableEntityType(EntityType.ARMOR_STAND));
        assertFalse(GrapplerController.isPullableEntityType(null));
    }
}
