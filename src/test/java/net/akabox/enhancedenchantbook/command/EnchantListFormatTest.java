package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.*;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.*;
import net.akabox.enhancedenchantbook.enchantment.impl.farming.*;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.*;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.*;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * `/eeb list` のエンチャント一覧表示フォーマット（名前・ID・レベル・適用対象・効果説明）のテスト
 */
class EnchantListFormatTest {

    private static List<CustomEnchant> allEnchants() {
        return List.of(
                new WideMiningEnchant(null),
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
                new AgilityEnchant(null),
                new LeapingEnchant(null),
                new AntigravityEnchant(null),
                new AntiVenomEnchant(null),
                new NightVisionEnchant(null)
        );
    }

    @Test
    @DisplayName("全30種のエンチャントが日英両方で適用対象と効果説明を含む2行に整形されること")
    void formatsAllEnchantmentsWithTargetAndDescription() {
        List<CustomEnchant> enchants = allEnchants();
        assertEquals(30, enchants.size());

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
}
