package net.akabox.enhancedenchantbook.enchantment;
import net.akabox.enhancedenchantbook.enchanting.EnchantingTableListener;
import net.akabox.enhancedenchantbook.listener.EnchantEventListener;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EnchantingLevelTest {
    @Test void removingReinsertingSwitchingItemsAndReopeningCannotRerollCost() {
        int[] original = EnchantingTableListener.offerCosts(123456, 23, 60);
        for (int i = 0; i < 100; i++) {
            EnchantingTableListener.offerCosts(-987654 + i, 5, 30);
            assertArrayEquals(original, EnchantingTableListener.offerCosts(123456, 23, 60));
        }
    }
    @Test void costChangesOnlyWithSeedShelvesOrConfiguredCapAndStaysOrdered() {
        var prices = new java.util.HashSet<Integer>();
        for (int seed = -100; seed < 100; seed++) {
            for (int cap : new int[]{3, 30, 60, 255}) {
                for (int shelves : new int[]{0, 15, 30, 128}) {
                    int[] costs = EnchantingTableListener.offerCosts(seed, shelves, cap);
                    assertTrue(1 <= costs[0] && costs[0] < costs[1] && costs[1] < costs[2] && costs[2] <= cap);
                    if (cap == 60 && shelves == 15) prices.add(costs[0]);
                }
            }
        }
        assertTrue(prices.size() > 1, "enchanting another item still refreshes the seed-driven offers");
    }
    @Test void interpolationUsesConfiguredMaximumAndStaysBounded() {
        assertEquals(5, EnchantingTableListener.scaleLevel(5, 5, 10, 30, 60));
        assertEquals(8, EnchantingTableListener.scaleLevel(5, 5, 10, 45, 60));
        assertEquals(10, EnchantingTableListener.scaleLevel(5, 5, 10, 60, 60));
        assertEquals(10, EnchantingTableListener.scaleLevel(5, 5, 10, 90, 90));
        assertEquals(5, EnchantingTableListener.scaleLevel(5, 5, 10, 30, 30));
        assertEquals(10, EnchantingTableListener.scaleLevel(5, 5, 10, 255, 60));
    }
    @Test void onlySupportedCropsHaveAConsumableSeed() {
        assertEquals(Material.WHEAT_SEEDS, EnchantEventListener.seedFor(Material.WHEAT));
        assertEquals(Material.NETHER_WART, EnchantEventListener.seedFor(Material.NETHER_WART));
        assertEquals(Material.CARROT, EnchantEventListener.seedFor(Material.CARROTS));
        assertNull(EnchantEventListener.seedFor(Material.STONE));
    }
}
