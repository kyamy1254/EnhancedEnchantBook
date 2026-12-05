package net.akabox.enhancedenchantbook.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * スーパーチャージのフルチャージ完了通知（ゲージ非表示仕様）の単体テスト
 */
class SuperchargeGaugeTest {

    @Test
    @DisplayName("フルチャージ未満または無効レベル時はアクションバーを出さない (null)")
    void returnsNullBeforeFullCharge() {
        assertNull(SuperchargeGauge.completionNotice(3, 0));
        assertNull(SuperchargeGauge.completionNotice(3, 1));
        assertNull(SuperchargeGauge.completionNotice(3, 2));
        assertNull(SuperchargeGauge.completionNotice(2, 1));
        assertNull(SuperchargeGauge.completionNotice(0, 0));
    }

    @Test
    @DisplayName("Lv1・Lv2の最大チャージ到達時に緑色で「チャージ完了！」を返す")
    void returnsGreenCompletionNoticeForLv1AndLv2() {
        for (int lv : new int[]{1, 2}) {
            Component notice = SuperchargeGauge.completionNotice(lv, lv);
            assertNotNull(notice);
            assertEquals("チャージ完了！", PlainTextComponentSerializer.plainText().serialize(notice));
            assertEquals(NamedTextColor.GREEN, notice.color());
        }
    }

    @Test
    @DisplayName("Lv3の最大チャージ到達時に金色で「チャージ完了！」を返す")
    void returnsGoldCompletionNoticeForLv3() {
        Component notice = SuperchargeGauge.completionNotice(3, 3);
        assertNotNull(notice);
        assertEquals("チャージ完了！", PlainTextComponentSerializer.plainText().serialize(notice));
        assertEquals(NamedTextColor.GOLD, notice.color());
    }

    @Test
    @DisplayName("チャージパーティクル判定は射手本人を常に除外し32ブロック以内の他プレイヤーのみ許可すること")
    void chargeParticleExcludesShooterAndRespectsViewDistance() {
        UUID shooter = UUID.randomUUID();
        UUID nearby = UUID.randomUUID();
        double limit = SuperchargeChargeController.CHARGE_PARTICLE_VIEW_DISTANCE_SQ;

        assertFalse(SuperchargeChargeController.shouldReceiveChargeParticle(shooter, shooter, 0.0, limit));
        assertTrue(SuperchargeChargeController.shouldReceiveChargeParticle(shooter, nearby, 100.0, limit));
        assertTrue(SuperchargeChargeController.shouldReceiveChargeParticle(shooter, nearby, limit, limit));
        assertFalse(SuperchargeChargeController.shouldReceiveChargeParticle(shooter, nearby, limit + 1.0, limit));
        assertFalse(SuperchargeChargeController.shouldReceiveChargeParticle(shooter, nearby, Double.NaN, limit));
        assertFalse(SuperchargeChargeController.shouldReceiveChargeParticle(shooter, null, 1.0, limit));
    }
}
