package net.akabox.enhancedenchantbook.anvil;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnvilCostsTest {
    @Test void disablingBypassRejectsAThirtyNineToFortyOverlevelSupplement() {
        assertFalse(AnvilCosts.tooExpensive(39, false, false));
        assertTrue(AnvilCosts.tooExpensive(40, false, false));
        assertFalse(AnvilCosts.tooExpensive(50, true, false));
        assertFalse(AnvilCosts.tooExpensive(40, false, true));
    }
    @Test void plainBookFallbackChargesOnlyActualNameChangesIncludingClearingAName() {
        assertFalse(AnvilCosts.renamed(null, "Book", false));
        assertFalse(AnvilCosts.renamed("Book", "Book", false));
        assertFalse(AnvilCosts.renamed("", "Book", false));
        assertFalse(AnvilCosts.renamed("Old name", "Old name", true));
        assertTrue(AnvilCosts.renamed("New name", "Old name", true));
        assertTrue(AnvilCosts.renamed("", "Old name", true));
    }
    @Test void nativeCustomAndVanillaFeesAreNotBilledTwice() {
        assertEquals(6, AnvilCosts.total(6, 2L * AnvilCosts.missingLevels(3, 3), 1, true, 50));
        assertEquals(5, AnvilCosts.total(5, AnvilCosts.missingLevels(5, 5), 1, true, 50));
    }
    @Test void onlyLevelsMissingFromNativeResultAddAnOverlevelSupplement() {
        assertEquals(6, AnvilCosts.total(5, AnvilCosts.missingLevels(6, 5), 1, true, 50));
        assertEquals(8, AnvilCosts.total(5, AnvilCosts.missingLevels(6, 5), 2.5, true, 50));
        assertEquals(0, AnvilCosts.missingLevels(6, 10));
    }
    @Test void nativeRepairsRenameAndPriorWorkDoNotGainAnEnchantmentFee() {
        assertEquals(1, AnvilCosts.total(1, 0, 20, true, 50));
        assertEquals(32, AnvilCosts.total(32, 0, 20, true, 50));
    }
    @Test void repeatPreparesWithTheSameNativeInputsStayTheSame() {
        for (int i = 0; i < 100; i++) assertEquals(11, AnvilCosts.total(10, 1, 1, true, 50));
    }
    @Test void bypassCapAndNativeTooExpensiveRemainSeparatePolicies() {
        assertEquals(50, AnvilCosts.total(80, 4, 1, true, 50));
        assertEquals(84, AnvilCosts.total(80, 4, 1, false, 50));
        assertEquals(Integer.MAX_VALUE - 1, AnvilCosts.total(Integer.MAX_VALUE, Long.MAX_VALUE, 1e6, false, 50));
        assertEquals(1, AnvilCosts.total(0, 1, 0, true, 50));
    }
    @Test void mergingRespectsTheConfiguredLimitWithoutDowngradingExistingOverlevelGear() {
        assertEquals(6, AnvilCosts.mergeLevel(5, 5, 10));
        assertEquals(10, AnvilCosts.mergeLevel(10, 10, 10));
        assertEquals(10, AnvilCosts.mergeLevel(10, 5, 8));
        assertEquals(8, AnvilCosts.mergeLevel(0, 10, 8));
        assertEquals(3, AnvilCosts.mergeLevel(2, 2, 3));
    }
    @Test void plainBookFallbackKeepsPriorWorkAndDoesNotWrapToNegative() {
        assertEquals(1, AnvilCosts.nextPriorWork(0, 0));
        assertEquals(15, AnvilCosts.nextPriorWork(3, 7));
        assertEquals(Integer.MAX_VALUE, AnvilCosts.nextPriorWork(Integer.MAX_VALUE, 1));
    }
}
