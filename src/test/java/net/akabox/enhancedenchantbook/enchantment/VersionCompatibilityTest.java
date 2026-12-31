package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.farming.WideMowingEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.LumberjackEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.SmeltingTouchEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.WideMiningEnchant;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Minecraft 26.1.2〜26.4.1 間のバージョン差異（26.3 ポプラ木材・赤い低木・硫黄洞窟石材等）に対する動的互換性テスト
 */
class VersionCompatibilityTest {

    private static Material optionalMaterial(String name) {
        try {
            return Material.valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Test
    @DisplayName("一括伐採・自動精錬: Pale Oak および 26.3+ ポプラ木材が動的対応すること")
    void lumberjackAndSmeltingSupportModernWoodTypes() {
        LumberjackEnchant lumberjack = new LumberjackEnchant(null);
        SmeltingTouchEnchant smelting = new SmeltingTouchEnchant(null);

        assertTrue(LumberjackEnchant.LEAF_MATERIALS.contains(Material.PALE_OAK_LEAVES));
        assertEquals(Material.CHARCOAL, smelting.getSmeltedResult(Material.PALE_OAK_LOG));

        Material poplarLog = optionalMaterial("POPLAR_LOG");
        Material strippedPoplarLog = optionalMaterial("STRIPPED_POPLAR_LOG");
        if (poplarLog != null && strippedPoplarLog != null) {
            assertTrue(lumberjack.isLog(poplarLog));
            assertTrue(lumberjack.isLog(strippedPoplarLog));
            assertEquals(poplarLog, lumberjack.getBaseLog(poplarLog));
            assertEquals(poplarLog, lumberjack.getBaseLog(strippedPoplarLog));
            assertEquals(Material.CHARCOAL, smelting.getSmeltedResult(poplarLog));
            for (String leafName : new String[]{"RED_POPLAR_LEAVES", "ORANGE_POPLAR_LEAVES", "YELLOW_POPLAR_LEAVES"}) {
                Material leaf = optionalMaterial(leafName);
                assertNotNull(leaf, leafName + " should exist alongside POPLAR_LOG");
                assertTrue(LumberjackEnchant.LEAF_MATERIALS.contains(leaf), leafName);
            }
        }
    }

    @Test
    @DisplayName("草刈特効・採掘範囲: 26.3+ 赤い低木および硫黄洞窟石材が動的対応すること")
    void mowingAndWideMiningSupport263Blocks() {
        WideMowingEnchant mowing = new WideMowingEnchant(null);
        WideMiningEnchant wideMining = new WideMiningEnchant(null);

        Material redShrub = optionalMaterial("RED_SHRUB");
        if (redShrub != null) {
            assertTrue(mowing.isMowable(redShrub));
        }
        for (String rockName : new String[]{"CINNABAR", "SULFUR", "POTENT_SULFUR"}) {
            Material rock = optionalMaterial(rockName);
            if (rock != null) {
                assertTrue(wideMining.isPickaxeTarget(rock), rockName);
            }
        }
    }
}
