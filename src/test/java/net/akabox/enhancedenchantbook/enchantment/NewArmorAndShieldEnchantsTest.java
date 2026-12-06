package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.armor.AcrobaticsEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.AntigravityEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.FlightEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.HealthBoostEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.DeflectionEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.LightShieldEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.ReflectionEnchant;
import net.akabox.enhancedenchantbook.listener.EnchantEventListener;
import net.akabox.enhancedenchantbook.listener.FlightController;
import net.akabox.enhancedenchantbook.listener.LightShieldController;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 新規エンチャント（反射・軽量盾・飛行・体力増強）および偏向移行ロジックの単体テスト
 */
class NewArmorAndShieldEnchantsTest {

    @Test
    @DisplayName("反射 (reflection) がLv1〜3でダメージ上限4/5/6HP・半角80度・EPICとして定義されていること")
    void reflectionConfigDefaultsMatchSpecification() {
        ReflectionEnchant reflection = new ReflectionEnchant(null);
        assertEquals("reflection", reflection.getId());
        assertEquals(3, reflection.getMaxLevel());
        assertEquals(EnchantmentTier.EPIC, reflection.getTier());
        assertEquals(4.0, reflection.getCounterDamageCap(1), 1e-6);
        assertEquals(5.0, reflection.getCounterDamageCap(2), 1e-6);
        assertEquals(6.0, reflection.getCounterDamageCap(3), 1e-6);
        assertEquals(80.0, reflection.getGuardHalfAngle(), 1e-6);
        assertEquals(1, reflection.getDurabilityCost());
    }

    @Test
    @DisplayName("軽量盾 (light_shield) がLv3でバニラ盾構え減速(0.2倍)を完全に相殺して通常速度(1.0倍)に戻すこと")
    void lightShieldRestoresNormalMovementSpeedAtLevel3() {
        LightShieldEnchant lightShield = new LightShieldEnchant(null);
        assertEquals("light_shield", lightShield.getId());
        assertEquals(3, lightShield.getMaxLevel());
        assertEquals(EnchantmentTier.RARE, lightShield.getTier());

        double lv1 = 0.2 * (1.0 + lightShield.getSpeedMultiplier(1));
        double lv2 = 0.2 * (1.0 + lightShield.getSpeedMultiplier(2));
        double lv3 = 0.2 * (1.0 + lightShield.getSpeedMultiplier(3));
        assertTrue(lv1 > 0.45 && lv1 < 0.50, "Lv1は約47%: " + lv1);
        assertTrue(lv2 > 0.70 && lv2 < 0.76, "Lv2は約73%: " + lv2);
        assertEquals(1.0, lv3, 1e-6, "Lv3は通常移動速度と同じ1.0倍");
    }

    @Test
    @DisplayName("体力増強 (health_boost) がLv1〜5ごとに+4HP(+2ハート)ずつ増加すること")
    void healthBoostGrantsTwoHeartsPerLevel() {
        HealthBoostEnchant healthBoost = new HealthBoostEnchant(null);
        assertEquals("health_boost", healthBoost.getId());
        assertEquals(5, healthBoost.getMaxLevel());
        assertEquals(EnchantmentTier.EPIC, healthBoost.getTier());
        assertEquals(4.0, healthBoost.getHealthBonus(1), 1e-6);
        assertEquals(8.0, healthBoost.getHealthBonus(2), 1e-6);
        assertEquals(12.0, healthBoost.getHealthBonus(3), 1e-6);
        assertEquals(16.0, healthBoost.getHealthBonus(4), 1e-6);
        assertEquals(20.0, healthBoost.getHealthBonus(5), 1e-6);
        assertEquals(4.0, healthBoost.getHealthBonus(0), 1e-6);
        assertEquals(20.0, healthBoost.getHealthBonus(10), 1e-6);
    }

    @Test
    @DisplayName("飛行 (flight) のMYTHIC・Lv1仕様およびFlightControllerの維持/消費判定が正しいこと")
    void flightDefaultsAndControllerPredicatesWorkAsExpected() {
        FlightEnchant flight = new FlightEnchant(null);
        assertEquals("flight", flight.getId());
        assertEquals(1, flight.getMaxLevel());
        assertEquals(EnchantmentTier.MYTHIC, flight.getTier());
        assertEquals(0.075f, flight.getFlySpeed(), 1e-6f);
        assertEquals(100, flight.getDurabilityIntervalTicks());
        assertEquals(1, flight.getDurabilityCost());
        assertTrue(flight.isToolProtectionEnabled());

        assertTrue(FlightController.canSustainFlight(GameMode.SURVIVAL, true, false));
        assertTrue(FlightController.canSustainFlight(GameMode.ADVENTURE, true, false));
        assertFalse(FlightController.canSustainFlight(GameMode.SURVIVAL, false, false));
        assertFalse(FlightController.canSustainFlight(GameMode.SURVIVAL, true, true));
        assertFalse(FlightController.canSustainFlight(GameMode.CREATIVE, true, false));
        assertFalse(FlightController.canSustainFlight(GameMode.SPECTATOR, true, false));

        assertFalse(FlightController.shouldConsumeInterval(98, 100));
        assertTrue(FlightController.shouldConsumeInterval(100, 100));
        assertTrue(FlightController.shouldConsumeInterval(102, 100));
    }

    @Test
    @DisplayName("盾の偏向→反射移行ヘルパーが既存反射レベル・最大レベル・null安全性を守ること")
    void shieldDeflectionMigrationResolvesTargetLevelAndHandlesNull() {
        DeflectionEnchant deflection = new DeflectionEnchant(null);
        ReflectionEnchant reflection = new ReflectionEnchant(null);
        assertFalse(EnchantEventListener.migrateShieldDeflection(null, deflection, reflection));
        assertEquals(0, EnchantEventListener.resolveMigratedReflectionLevel(0, 0, 3));
        assertEquals(2, EnchantEventListener.resolveMigratedReflectionLevel(2, 0, 3));
        assertEquals(3, EnchantEventListener.resolveMigratedReflectionLevel(2, 3, 3));
        assertEquals(3, EnchantEventListener.resolveMigratedReflectionLevel(5, 1, 3));
    }

    @Test
    @DisplayName("軽量盾のuse_effects変換がLv1/2/3の速度係数と上限1.0・安全下限0.2を守り同期判定が正しいこと")
    void lightShieldUseEffectsConversionAndSyncChecks() {
        LightShieldEnchant lightShield = new LightShieldEnchant(null);
        assertEquals(0.466f, lightShield.getUseSpeedMultiplier(1), 1e-3f);
        assertEquals(0.734f, lightShield.getUseSpeedMultiplier(2), 1e-3f);
        assertEquals(1.0f, lightShield.getUseSpeedMultiplier(3), 1e-6f);

        assertEquals(1.0f, LightShieldEnchant.toUseSpeedMultiplier(10.0), 1e-6f);
        assertEquals(0.2f, LightShieldEnchant.toUseSpeedMultiplier(0.0), 1e-6f);
        assertEquals(0.2f, LightShieldEnchant.toUseSpeedMultiplier(-1.0), 1e-6f);
        assertEquals(0.2f, LightShieldEnchant.toUseSpeedMultiplier(Double.NaN), 1e-6f);

        assertTrue(LightShieldController.isUseEffectsSynced(1.0f, false, true, 1.0f));
        assertFalse(LightShieldController.isUseEffectsSynced(0.734f, false, true, 1.0f));
        assertFalse(LightShieldController.isUseEffectsSynced(1.0f, true, true, 1.0f));
        assertFalse(LightShieldController.isUseEffectsSynced(1.0f, false, false, 1.0f));
    }

    @Test
    @DisplayName("アクロバット (acrobatics) が高さ減衰・レベル倍率・反重力排他・灰色斜体の受け身通知を正しく実装すること")
    void acrobaticsHeightChanceScalingConflictsAndNoticeWork() {
        AcrobaticsEnchant acro = new AcrobaticsEnchant(null);
        AntigravityEnchant anti = new AntigravityEnchant(null);

        assertEquals("acrobatics", acro.getId());
        assertEquals(3, acro.getMaxLevel());
        assertEquals(EnchantmentTier.RARE, acro.getTier());
        assertTrue(acro.conflictsWith(anti));
        assertTrue(anti.conflictsWith(acro));

        double c5Lv1 = AcrobaticsEnchant.calculateNegateChance(5.0, 1, 0.45, 0.012, 0.05, 0.90, acro.getLevelMultiplier(1));
        double c5Lv3 = AcrobaticsEnchant.calculateNegateChance(5.0, 3, 0.45, 0.012, 0.05, 0.90, acro.getLevelMultiplier(3));
        double c20Lv1 = AcrobaticsEnchant.calculateNegateChance(20.0, 1, 0.45, 0.012, 0.05, 0.90, acro.getLevelMultiplier(1));
        double c50Lv3 = AcrobaticsEnchant.calculateNegateChance(50.0, 3, 0.45, 0.012, 0.05, 0.90, acro.getLevelMultiplier(3));

        assertEquals(0.0, AcrobaticsEnchant.calculateNegateChance(3.0, 3, 0.45, 0.012, 0.05, 0.90, 1.7), 1e-6);
        assertEquals(0.426, c5Lv1, 1e-6);
        assertEquals(0.7242, c5Lv3, 1e-6);
        assertTrue(c5Lv3 > c5Lv1, "レベルが高いほど確率倍率が上がること");
        assertTrue(c5Lv1 > c20Lv1 && c20Lv1 > 0.05, "高い場所ほど確率が下がること");
        assertEquals(0.05 * 1.7, c50Lv3, 1e-6, "超高所でも最低基本確率×レベル倍率が維持されること");
        assertEquals(0.90, AcrobaticsEnchant.calculateNegateChance(4.0, 3, 0.80, 0.01, 0.05, 0.90, 2.0), 1e-6);

        Component notice = AcrobaticsEnchant.dodgeNotice("ja");
        assertEquals(NamedTextColor.GRAY, notice.color());
        assertTrue(notice.hasDecoration(TextDecoration.ITALIC));
        assertEquals("受け身でダメージを防いだ", PlainTextComponentSerializer.plainText().serialize(notice));
    }
}
