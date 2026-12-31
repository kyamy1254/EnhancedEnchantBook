package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.*;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.*;
import net.akabox.enhancedenchantbook.enchantment.impl.farming.*;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.*;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.*;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import net.akabox.enhancedenchantbook.gui.EnchantmentMenuGUI;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * `/eeb list` のエンチャント一覧表示フォーマット（名前・ID・レベル・適用対象・効果説明）のテスト
 */
class EnchantListFormatTest {

    private static List<CustomEnchant> allEnchants() {
        return List.of(
                new WideMiningEnchant(null),
                new VeinMiningEnchant(null),
                new SmeltingTouchEnchant(null),
                new TelepathyEnchant(null),
                new ExperienceBoostEnchant(null),
                new LumberjackEnchant(null),
                new WideHarvestingEnchant(null),
                new AutoPlantEnchant(null),
                new WideMowingEnchant(null),
                new WidePlowingEnchant(null),
                new BloodsuckingEnchant(null),
                new ShieldOfThornEnchant(null),
                new DeflectionEnchant(null),
                new ReflectionEnchant(null),
                new LightShieldEnchant(null),
                new SoulboundEnchant(null),
                new ExecutionerEnchant(null),
                new AutoShotEnchant(null),
                new BurstEnchant(null),
                new BombShotEnchant(null),
                new PoisonShotEnchant(null),
                new FrozenShotEnchant(null),
                new HarpoonShotEnchant(null),
                new TrajectoryViewEnchant(null),
                new HomingShotEnchant(null),
                new SuperchargeEnchant(null),
                new RecoilEnchant(null),
                new LevitationArrowEnchant(null),
                new GrapplerEnchant(null),
                new OverloadEnchant(null),
                new AgilityEnchant(null),
                new LeapingEnchant(null),
                new AntigravityEnchant(null),
                new AntiVenomEnchant(null),
                new NightVisionEnchant(null),
                new FlightEnchant(null),
                new HealthBoostEnchant(null),
                new AcrobaticsEnchant(null)
        );
    }

    @Test
    @DisplayName("全38種のエンチャントが日英両方で適用対象と効果説明を含む2行に整形されること")
    void formatsAllEnchantmentsWithTargetAndDescription() {
        List<CustomEnchant> enchants = allEnchants();
        assertEquals(38, enchants.size());

        for (CustomEnchant enchant : enchants) {
            for (String lang : List.of("ja", "en")) {
                List<String> lines = EnhancedEnchantCommand.formatEnchantListEntry(enchant, lang);
                assertEquals(2, lines.size(), enchant.getId() + " (" + lang + ")");

                String header = lines.get(0);
                String detail = lines.get(1);

                assertTrue(header.contains(enchant.getName(lang)), "名前が含まれること: " + header);
                assertTrue(header.contains("(" + enchant.getId() + ")"), "IDが含まれること: " + header);
                assertTrue(header.contains("Lv.1–" + enchant.getMaxLevel()), "レベル範囲が含まれること: " + header);
                assertFalse(header.contains("適用対象:"), "プレフィックスが除去されていること: " + header);
                assertFalse(header.contains("Applicable:"), "プレフィックスが除去されていること: " + header);
                assertTrue(header.contains("[") && header.contains("]"), "適用対象枠が含まれること: " + header);

                String desc = enchant.getDescription(lang);
                assertFalse(desc.isBlank(), enchant.getId() + " の説明が空でないこと");
                assertTrue(detail.contains(desc), "効果説明が含まれること: " + detail);
            }
        }
    }

    @Test
    @DisplayName("GUIカテゴリフィルターが全30種のエンチャントを漏れなく分類すること")
    void guiCategoriesCoverAllEnchantments() {
        List<EnchantmentMenuGUI.Category> specificCategories = List.of(
                EnchantmentMenuGUI.Category.MINING,
                EnchantmentMenuGUI.Category.FARMING,
                EnchantmentMenuGUI.Category.COMBAT,
                EnchantmentMenuGUI.Category.RANGED,
                EnchantmentMenuGUI.Category.ARMOR
        );

        for (CustomEnchant enchant : allEnchants()) {
            assertTrue(EnchantmentMenuGUI.matchesCategory(enchant.getId(), EnchantmentMenuGUI.Category.ALL));
            long matchCount = specificCategories.stream()
                    .filter(cat -> EnchantmentMenuGUI.matchesCategory(enchant.getId(), cat))
                    .count();
            assertEquals(1, matchCount, enchant.getId() + " はいずれか1つの個別カテゴリに属すること");
        }
        assertTrue(EnchantmentMenuGUI.matchesCategory("executioner", EnchantmentMenuGUI.Category.COMBAT));
        assertTrue(EnchantmentMenuGUI.matchesCategory("supercharge", EnchantmentMenuGUI.Category.RANGED));
        assertTrue(EnchantmentMenuGUI.matchesCategory("recoil", EnchantmentMenuGUI.Category.RANGED));
        assertTrue(EnchantmentMenuGUI.matchesCategory("levitation_arrow", EnchantmentMenuGUI.Category.RANGED));
        assertTrue(EnchantmentMenuGUI.matchesCategory("grappler", EnchantmentMenuGUI.Category.RANGED));
        assertTrue(EnchantmentMenuGUI.matchesCategory("overload", EnchantmentMenuGUI.Category.RANGED));
        assertTrue(EnchantmentMenuGUI.matchesCategory("vein_mining", EnchantmentMenuGUI.Category.MINING));
        assertTrue(EnchantmentMenuGUI.matchesCategory("reflection", EnchantmentMenuGUI.Category.COMBAT));
        assertTrue(EnchantmentMenuGUI.matchesCategory("light_shield", EnchantmentMenuGUI.Category.COMBAT));
        assertTrue(EnchantmentMenuGUI.matchesCategory("flight", EnchantmentMenuGUI.Category.ARMOR));
        assertTrue(EnchantmentMenuGUI.matchesCategory("health_boost", EnchantmentMenuGUI.Category.ARMOR));
        assertTrue(EnchantmentMenuGUI.matchesCategory("acrobatics", EnchantmentMenuGUI.Category.ARMOR));
    }

    @Test
    @DisplayName("/eeb list のページ分割・カテゴリ絞り込み・不正引数処理とTAB補完が動作すること")
    void listSupportsPaginationCategoriesAndValidation() {
        List<CustomEnchant> all = allEnchants();

        // デフォルト（1ページ目: 8種×2行 + フッター = 17行）
        List<String> page1 = EnhancedEnchantCommand.buildEnchantListLines(all, null, "ja");
        assertNotNull(page1);
        assertEquals(17, page1.size());
        assertTrue(page1.getLast().contains("1") && page1.getLast().contains("5"));

        // 5ページ目（38 - 32 = 6種×2行 + フッター = 13行）＆範囲外ページのクランプ
        List<String> page5 = EnhancedEnchantCommand.buildEnchantListLines(all, "5", "ja");
        List<String> page99 = EnhancedEnchantCommand.buildEnchantListLines(all, "99", "ja");
        assertEquals(13, page5.size());
        assertEquals(page5, page99);

        // "all" 指定時は全38種×2行 = 76行
        List<String> full = EnhancedEnchantCommand.buildEnchantListLines(all, "all", "en");
        assertNotNull(full);
        assertEquals(76, full.size());

        // カテゴリ絞り込み ("combat": 7種×2行 + フッター = 15行, "ranged": 13種×2行 + フッター = 27行, "armor": 8種×2行 + フッター = 17行)
        List<String> combat = EnhancedEnchantCommand.buildEnchantListLines(all, "combat", "ja");
        assertEquals(15, combat.size());
        assertTrue(combat.stream().anyMatch(l -> l.contains("(executioner)")));
        assertTrue(combat.stream().anyMatch(l -> l.contains("(reflection)")));
        assertTrue(combat.stream().anyMatch(l -> l.contains("(light_shield)")));

        List<String> ranged = EnhancedEnchantCommand.buildEnchantListLines(all, "ranged", "en");
        assertEquals(27, ranged.size());
        assertTrue(ranged.stream().anyMatch(l -> l.contains("(supercharge)")));
        assertTrue(ranged.stream().anyMatch(l -> l.contains("(grappler)")));
        assertTrue(ranged.stream().anyMatch(l -> l.contains("(overload)")));

        List<String> armor = EnhancedEnchantCommand.buildEnchantListLines(all, "armor", "ja");
        assertEquals(17, armor.size());
        assertTrue(armor.stream().anyMatch(l -> l.contains("(flight)")));
        assertTrue(armor.stream().anyMatch(l -> l.contains("(health_boost)")));
        assertTrue(armor.stream().anyMatch(l -> l.contains("(acrobatics)")));

        // 不正引数時は null（usage 表示用）
        assertNull(EnhancedEnchantCommand.buildEnchantListLines(all, "unknown", "ja"));
        assertNull(EnhancedEnchantCommand.buildEnchantListLines(all, "0", "ja"));

        // TAB補完で list の引数候補が返ること
        List<String> suggestions = CommandSuggestions.suggest(
                new String[]{"list", ""},
                perm -> Set.of("enhancedenchantbook.use").contains(perm),
                true,
                java.util.Map::of,
                List::of
        );
        assertTrue(suggestions.containsAll(List.of("all", "mining", "farming", "combat", "ranged", "armor", "1", "2", "3", "4", "5")));
    }

    @Test
    @DisplayName("/eeb admin enchant の競合判定がカスタム競合・バニラ競合（自動装填 vs 高速装填）を正しく検出すること")
    void adminEnchantConflictCheckCoversCustomAndVanillaConflicts() {
        AutoShotEnchant autoShot = new AutoShotEnchant(null);
        GrapplerEnchant grappler = new GrapplerEnchant(null);
        BurstEnchant burst = new BurstEnchant(null);
        NamespacedKey quickCharge = NamespacedKey.minecraft("quick_charge");
        NamespacedKey unbreaking = NamespacedKey.minecraft("unbreaking");

        // 自動装填 vs 高速装填は競合、耐久力とは非競合
        assertTrue(EnhancedEnchantCommand.hasConflictKeys(autoShot, List.of(), List.of(quickCharge)));
        assertFalse(EnhancedEnchantCommand.hasConflictKeys(autoShot, List.of(), List.of(unbreaking)));

        // グラップラー vs 高速装填・自動装填は共存可、バーストとは競合
        assertFalse(EnhancedEnchantCommand.hasConflictKeys(grappler, List.of(autoShot), List.of(quickCharge)));
        assertTrue(EnhancedEnchantCommand.hasConflictKeys(grappler, List.of(burst), List.of()));
    }
}
