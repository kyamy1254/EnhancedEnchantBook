package net.akabox.enhancedenchantbook.extractor;

import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * エンチャント抽出 (EnchantExtractor) の必要冊数および元エンチャント本変換ロジックのテスト
 */
class EnchantExtractorTest {

    @Test
    @DisplayName("抽出するエンチャント数に応じた必要空白本数が算出されること")
    void requiredBooksMatchesEnchantCountWithMinimumOne() {
        assertEquals(1, EnchantExtractor.requiredBooks(0));
        assertEquals(1, EnchantExtractor.requiredBooks(1));
        assertEquals(3, EnchantExtractor.requiredBooks(3));
        assertEquals(6, EnchantExtractor.requiredBooks(6));
    }

    @Test
    @DisplayName("元アイテムがエンチャント本の場合のみ抽出後に通常の本へ変換対象と判定されること")
    void convertsOnlyEnchantedBookSourceToPlainBook() {
        assertTrue(EnchantExtractor.shouldConvertSourceToPlainBook(Material.ENCHANTED_BOOK));
        assertFalse(EnchantExtractor.shouldConvertSourceToPlainBook(Material.BOOK));
        assertFalse(EnchantExtractor.shouldConvertSourceToPlainBook(Material.DIAMOND_PICKAXE));
        assertFalse(EnchantExtractor.shouldConvertSourceToPlainBook(Material.CROSSBOW));
        assertFalse(EnchantExtractor.shouldConvertSourceToPlainBook(null));
    }
}
