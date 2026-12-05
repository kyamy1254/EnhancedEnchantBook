package net.akabox.enhancedenchantbook.enchantment;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.AutoShotEnchant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AutoShotLevelsTest {
    @Test void levelsAddSlowerTiersAndKeepPreviousFastestDelay() {
        assertEquals(3,new AutoShotEnchant(null).getMaxLevel());
        assertEquals(1000,AutoShotEnchant.loadingDelay(1000,1));
        assertEquals(750,AutoShotEnchant.loadingDelay(1000,2));
        assertEquals(500,AutoShotEnchant.loadingDelay(1000,3));
    }
    @Test void configuredDelayRetainsMaximumSpeedAndClampsUnsafeLevels() {
        assertEquals(1000,AutoShotEnchant.loadingDelay(2000,3));
        assertEquals(500,AutoShotEnchant.loadingDelay(1000,255));
        assertEquals(1000,AutoShotEnchant.loadingDelay(1000,0));
        assertEquals(50,AutoShotEnchant.loadingDelay(50,3));
    }
}
