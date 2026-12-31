package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.armor.*;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.*;
import net.akabox.enhancedenchantbook.enchantment.impl.farming.*;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.*;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.*;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 全26種カスタムエンチャントのメタデータ整合性・仕様適合テスト
 */
public class CustomEnchantRegistryTest {

    private List<CustomEnchant> createAllEnchantments() {
        return List.of(
                // 採掘・採取
                new WideMiningEnchant(null),
                new VeinMiningEnchant(null),
                new SmeltingTouchEnchant(null),
                new TelepathyEnchant(null),
                new ExperienceBoostEnchant(null),
                // 林業
                new LumberjackEnchant(null),
                // 農業
                new WideHarvestingEnchant(null),
                new AutoPlantEnchant(null),
                new WideMowingEnchant(null),
                new WidePlowingEnchant(null),
                // 近接・防御
                new BloodsuckingEnchant(null),
                new ShieldOfThornEnchant(null),
                new DeflectionEnchant(null),
                new ReflectionEnchant(null),
                new LightShieldEnchant(null),
                new SoulboundEnchant(null),
                // 遠隔射撃
                new AutoShotEnchant(null),
                new BurstEnchant(null),
                new BombShotEnchant(null),
                new PoisonShotEnchant(null),
                new FrozenShotEnchant(null),
                new HarpoonShotEnchant(null),
                new TrajectoryViewEnchant(null),
                new HomingShotEnchant(null),
                // 防具・移動
                new AgilityEnchant(null),
                new LeapingEnchant(null),
                new AntigravityEnchant(null),
                new AntiVenomEnchant(null),
                new NightVisionEnchant(null),
                new FlightEnchant(null),
                new HealthBoostEnchant(null),
                new ExecutionerEnchant(null),
                new SuperchargeEnchant(null),
                new RecoilEnchant(null),
                new LevitationArrowEnchant(null),
                new GrapplerEnchant(null),
                new OverloadEnchant(null),
                new AcrobaticsEnchant(null)
        );
    }

    @Test
    @DisplayName("エンチャント総数: 全38種類のカスタムエンチャントが存在すること")
    public void testEnchantmentCount() {
        List<CustomEnchant> all = createAllEnchantments();
        assertEquals(38, all.size(), "カスタムエンチャントの総数は全38種類であること");
    }

    @Test
    @DisplayName("IDの一意性: 全エンチャントのIDが重複せずスネークケースであること")
    public void testIdUniqueness() {
        Set<String> ids = new HashSet<>();
        for (CustomEnchant e : createAllEnchantments()) {
            assertNotNull(e.getId(), "エンチャントIDがnullであってはならない");
            assertFalse(e.getId().isBlank(), "エンチャントIDが空であってはならない");
            assertTrue(e.getId().matches("^[a-z0-9_]+$"), "IDは英小文字とアンダースコアのみ: " + e.getId());
            assertTrue(ids.add(e.getId()), "エンチャントIDが重複しています: " + e.getId());
        }
    }

    @Test
    @DisplayName("ローカライゼーション: 日英名称および説明文が定義されていること")
    public void testLocalization() {
        for (CustomEnchant e : createAllEnchantments()) {
            assertNotNull(e.getName("ja"), e.getId() + " の和名がnull");
            assertNotNull(e.getName("en"), e.getId() + " の英名がnull");
            assertFalse(e.getName("ja").isBlank(), e.getId() + " の和名が空");
            assertFalse(e.getName("en").isBlank(), e.getId() + " の英名が空");
            assertNotNull(e.getDescription("ja"), e.getId() + " の日本語説明がnull");
            assertNotNull(e.getDescription("en"), e.getId() + " の英語説明がnull");
        }
    }

    @Test
    @DisplayName("レベルとTier: 最大レベルが1以上かつTierが設定されていること")
    public void testMaxLevelAndTier() {
        for (CustomEnchant e : createAllEnchantments()) {
            assertTrue(e.getMaxLevel() >= 1, e.getId() + " の最大レベルは1以上であること (現在: " + e.getMaxLevel() + ")");
            assertNotNull(e.getTier(), e.getId() + " のTierがnull");
        }
    }

    @Test
    @DisplayName("NamespacedKey: enhancedenchantbook 名前空間で正しく初期化されること")
    public void testNamespacedKey() {
        for (CustomEnchant e : createAllEnchantments()) {
            assertNotNull(e.getKey(), e.getId() + " のNamespacedKeyがnull");
            assertEquals("enhancedenchantbook", e.getKey().getNamespace());
            assertEquals(e.getId(), e.getKey().getKey());
        }
    }

    @Test
    @DisplayName("メタデータ網羅性: EnchantmentRegistryの全31種とEnchantmentMetadataが完全一致すること")
    public void testMetadataCoversRegistryCompletely() {
        var registry = new EnchantmentRegistry(null);
        registry.registerAll();
        Set<String> registryIds = new HashSet<>();
        for (CustomEnchant enchant : registry.getAllEnchants()) {
            registryIds.add(enchant.getId());
            assertNotNull(EnchantmentMetadata.get(enchant.getId()), "メタデータ未登録: " + enchant.getId());
            assertNotNull(enchant.getCategory(), "カテゴリ未定義: " + enchant.getId());
            assertFalse(enchant.getSupportedItemTag().isBlank(), "データパックタグが空: " + enchant.getId());
        }
        assertEquals(registryIds, EnchantmentMetadata.allIds(), "レジストリとメタデータのID集合が一致すること");
    }
}
