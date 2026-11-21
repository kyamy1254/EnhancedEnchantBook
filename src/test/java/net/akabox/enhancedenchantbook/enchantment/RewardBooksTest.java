package net.akabox.enhancedenchantbook.enchantment;
import net.akabox.enhancedenchantbook.loot.RewardBooks;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RewardBooksTest {
    @Test void naturalRewardsLeaveTheFinalExtendedLevelToAnvils() {
        assertEquals(6,RewardBooks.naturalCeiling(5,10,1));
        assertEquals(9,RewardBooks.naturalCeiling(5,10,20));
        assertEquals(5,RewardBooks.naturalCeiling(5,6,1));
        assertEquals(3,RewardBooks.naturalCeiling(3,3,1));
        assertEquals(5,RewardBooks.naturalCeiling(5,10,0));
    }
    @Test void onlyNativeTreasureTypesCanBeReplacedByFishingRewards() {
        assertTrue(RewardBooks.treasure(Material.ENCHANTED_BOOK,false));assertTrue(RewardBooks.treasure(Material.NAME_TAG,false));
        assertTrue(RewardBooks.treasure(Material.BOW,true));assertFalse(RewardBooks.treasure(Material.FISHING_ROD,false));
        for(Material material:new Material[]{Material.COD,Material.SALMON,Material.PUFFERFISH,Material.LEATHER_BOOTS,Material.STICK}) assertFalse(RewardBooks.treasure(material,false));
    }
    @Test void levelDistributionFavorsOneAndNeverExceedsCap() {
        var random=new java.util.Random(12345);int[] counts=new int[4];
        for(int i=0;i<100000;i++) counts[RewardBooks.level(3,.25,random)]++;
        assertTrue(counts[1]>74000 && counts[1]<76000);assertTrue(counts[2]>18000 && counts[2]<19500);
        assertTrue(counts[3]>5800 && counts[3]<6800);
        assertEquals(1,RewardBooks.level(3,0,random));assertEquals(3,RewardBooks.level(3,1,random));
    }
    @Test void priceRisesByRarityAndLevelWithoutProducingInvalidStacks() {
        assertEquals(38,RewardBooks.price(32,6,1));assertEquals(46,RewardBooks.price(40,6,1));
        assertEquals(54,RewardBooks.price(48,6,1));assertEquals(62,RewardBooks.price(56,6,1));
        assertEquals(64,RewardBooks.price(64,6,3));assertEquals(64,RewardBooks.price(Integer.MAX_VALUE,100,255));
    }
}
