package net.akabox.enhancedenchantbook.enchantment;
import net.akabox.enhancedenchantbook.enchanting.TableChances;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TableChancesTest {
    @Test void repeatedPreviewsCannotRerollRarityAndZeroReallyDisablesIt() {
        double roll=TableChances.roll(12345,2,101);
        for(int i=0;i<100;i++) assertEquals(roll,TableChances.roll(12345,2,101));
        assertFalse(TableChances.allowed(12345,2,101,0));assertTrue(TableChances.allowed(12345,2,101,1));
    }
    @Test void independentCustomAndOverlevelRollsStayCloseToConfiguredRate() {
        int custom=0,overlevel=0,both=0;
        for(int seed=0;seed<100000;seed++) {
            boolean a=TableChances.allowed(seed,2,101,.05),b=TableChances.allowed(seed,2,202,.05);
            if(a)custom++;if(b)overlevel++;if(a&&b)both++;
        }
        assertTrue(custom>4500 && custom<5500,"custom rate "+custom);
        assertTrue(overlevel>4500 && overlevel<5500,"overlevel rate "+overlevel);
        assertTrue(both>100 && both<500,"independent gates "+both);
    }
}
