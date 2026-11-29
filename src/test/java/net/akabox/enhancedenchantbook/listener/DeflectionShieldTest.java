package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.enchantment.impl.ranged.SuperchargeEnchant;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    @Test
    @DisplayName("スーパーチャージLv3の盾無効化時、矢は速度0化され跳ね返らず即消滅すること")
    void superchargeShieldBypassRemovesArrowWithoutBounce() {
        List<String> actions = new ArrayList<>();
        Set<String> metadata = new HashSet<>(Set.of("eeb_supercharge_bypass_shield", "eeb_supercharge_flight"));

        Player victim = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isBlocking" -> true;
                    case "clearActiveItem" -> {
                        actions.add("clearActiveItem");
                        yield null;
                    }
                    case "setCooldown" -> {
                        actions.add("setCooldown:" + args[0] + ":" + args[1]);
                        yield null;
                    }
                    default -> null;
                }
        );

        Projectile projectile = (Projectile) Proxy.newProxyInstance(
                Projectile.class.getClassLoader(),
                new Class<?>[]{Projectile.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hasMetadata" -> metadata.contains(args[0]);
                    case "removeMetadata" -> {
                        metadata.remove(args[0]);
                        actions.add("removeMetadata:" + args[0]);
                        yield null;
                    }
                    case "setVelocity" -> {
                        Vector v = (Vector) args[0];
                        actions.add("setVelocity:" + v.lengthSquared());
                        yield null;
                    }
                    case "remove" -> {
                        actions.add("remove");
                        yield null;
                    }
                    default -> null;
                }
        );

        Plugin owner = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> null
        );

        boolean disabled = EnchantEventListener.handleSuperchargeShieldHit(victim, projectile, owner);
        assertTrue(disabled);
        assertTrue(metadata.isEmpty(), "飛翔・貫通メタデータがすべて解除されること");
        assertTrue(actions.contains("clearActiveItem"));
        assertTrue(actions.contains("setCooldown:SHIELD:30"));
        assertTrue(actions.contains("setVelocity:0.0"));
        assertTrue(actions.contains("remove"));
    }

    @Test
    @DisplayName("盾貫通なし（Lv1/Lv2）のスーパーチャージ矢が盾に防がれた場合も無重力メタデータは解除されること")
    void superchargeWithoutBypassStopsGravityFlightOnShieldBlock() {
        List<String> actions = new ArrayList<>();
        Set<String> metadata = new HashSet<>(Set.of("eeb_supercharge_flight"));

        Player victim = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "isBlocking".equals(method.getName()) ? true : null
        );

        Projectile projectile = (Projectile) Proxy.newProxyInstance(
                Projectile.class.getClassLoader(),
                new Class<?>[]{Projectile.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hasMetadata" -> metadata.contains(args[0]);
                    case "removeMetadata" -> {
                        metadata.remove(args[0]);
                        actions.add("removeMetadata:" + args[0]);
                        yield null;
                    }
                    case "remove" -> {
                        actions.add("remove");
                        yield null;
                    }
                    default -> null;
                }
        );

        Plugin owner = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> null
        );

        boolean disabled = EnchantEventListener.handleSuperchargeShieldHit(victim, projectile, owner);
        assertFalse(disabled);
        assertFalse(metadata.contains("eeb_supercharge_flight"), "盾ガード時は無重力メタデータが解除されること");
        assertFalse(actions.contains("remove"));
    }
}
