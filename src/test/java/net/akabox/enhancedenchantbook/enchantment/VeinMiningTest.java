package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchantment.impl.mining.VeinMiningEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.WideMiningEnchant;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VeinMiningTest {

    @Test
    void groupsNormalAndDeepslateOresAndRespectsAncientDebrisToggle() {
        assertEquals("iron", VeinMiningEnchant.oreGroup(Material.IRON_ORE, true));
        assertEquals("iron", VeinMiningEnchant.oreGroup(Material.DEEPSLATE_IRON_ORE, true));
        assertEquals("diamond", VeinMiningEnchant.oreGroup(Material.DIAMOND_ORE, false));
        assertEquals("diamond", VeinMiningEnchant.oreGroup(Material.DEEPSLATE_DIAMOND_ORE, false));
        assertEquals("redstone", VeinMiningEnchant.oreGroup(Material.REDSTONE_ORE, true));
        assertEquals("redstone", VeinMiningEnchant.oreGroup(Material.DEEPSLATE_REDSTONE_ORE, true));

        assertNotEquals(
                VeinMiningEnchant.oreGroup(Material.GOLD_ORE, true),
                VeinMiningEnchant.oreGroup(Material.IRON_ORE, true)
        );
        assertEquals("ancient_debris", VeinMiningEnchant.oreGroup(Material.ANCIENT_DEBRIS, true));
        assertNull(VeinMiningEnchant.oreGroup(Material.ANCIENT_DEBRIS, false));
        assertNull(VeinMiningEnchant.oreGroup(Material.STONE, true));
        assertNull(VeinMiningEnchant.oreGroup(Material.RAW_IRON_BLOCK, true));
    }

    @Test
    void pickaxeOnlyLevelCapsAndExclusiveWithWideMining() {
        VeinMiningEnchant vein = new VeinMiningEnchant(null);
        WideMiningEnchant wide = new WideMiningEnchant(null);

        assertTrue(vein.canEnchantMaterial(Material.DIAMOND_PICKAXE));
        assertTrue(vein.canEnchantMaterial(Material.NETHERITE_PICKAXE));
        assertFalse(vein.canEnchantMaterial(Material.DIAMOND_SHOVEL));
        assertFalse(vein.canEnchantMaterial(Material.DIAMOND_AXE));

        assertEquals(3, vein.getMaxLevel());
        assertEquals(16, vein.getMaxBlocks(1));
        assertEquals(32, vein.getMaxBlocks(2));
        assertEquals(64, vein.getMaxBlocks(3));

        assertTrue(vein.conflictsWith(wide));
        assertTrue(wide.conflictsWith(vein));
    }
}
