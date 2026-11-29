package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.enchantment.impl.ranged.SuperchargeEnchant;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 盾による偏向の正面判定およびスーパーチャージ Lv3 の盾無効化判定テスト
 */
class DeflectionShieldTest {

    @Test
    @DisplayName("盾ガード偏向の正面判定（半角80度以内）が前後・境界で正しく動作すること")
    void frontalProjectileCheckMatchesGuardCone() {
        Vector defender = new Vector(0, 64, 0);
        // yaw = 0 は +Z 方向を向いている
        assertTrue(EnchantEventListener.isFrontalProjectile(0f, defender, new Vector(0, 65, 10)), "真正面 (+Z)");
        assertTrue(EnchantEventListener.isFrontalProjectile(0f, defender, new Vector(5, 65, 2)), "斜め前 (~68度)");
        assertFalse(EnchantEventListener.isFrontalProjectile(0f, defender, new Vector(10, 65, 0)), "真横 (90度)");
        assertFalse(EnchantEventListener.isFrontalProjectile(0f, defender, new Vector(0, 65, -10)), "真後ろ (-Z)");
        assertTrue(EnchantEventListener.isFrontalProjectile(0f, defender, new Vector(0, 65, 0)), "ゼロ距離時は許可");
    }

    @Test
    @DisplayName("スーパーチャージの盾ガード無効化はLv3以上でのみ有効になること")
    void superchargeShieldBypassRequiresLevel3() {
        SuperchargeEnchant sc = new SuperchargeEnchant(null);
        assertFalse(sc.canBypassShield(1));
        assertFalse(sc.canBypassShield(2));
        assertTrue(sc.canBypassShield(3));
    }
}
