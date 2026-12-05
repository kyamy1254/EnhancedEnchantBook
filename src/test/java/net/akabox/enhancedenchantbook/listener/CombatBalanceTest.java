package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatBalanceTest {
    @Test void antigravityProtectsRealFallsWithoutGrantingPearlOrWallDamageImmunity() {
        var fall=net.akabox.enhancedenchantbook.enchantment.impl.armor.AntigravityEnchant.class;
        assertTrue(net.akabox.enhancedenchantbook.enchantment.impl.armor.AntigravityEnchant.prevents(org.bukkit.NamespacedKey.minecraft("fall")));
        assertTrue(net.akabox.enhancedenchantbook.enchantment.impl.armor.AntigravityEnchant.prevents(org.bukkit.NamespacedKey.minecraft("stalagmite")));
        for(String type:new String[]{"ender_pearl","fly_into_wall","drown"}) assertFalse(net.akabox.enhancedenchantbook.enchantment.impl.armor.AntigravityEnchant.prevents(org.bukkit.NamespacedKey.minecraft(type)));
    }
    @Test void powerHomingAndBurstApplyExactlyOnceToFinalBaseDamage() {
        assertEquals(7.6125,ProjectileDamage.adjusted(29,.75,.35,Double.POSITIVE_INFINITY),1e-9);
        assertEquals(6.525,ProjectileDamage.adjusted(29,.75,.30,Double.POSITIVE_INFINITY),1e-9);
        assertEquals(29,ProjectileDamage.adjusted(29,1,1,Double.POSITIVE_INFINITY));
    }
    @Test void counterCapCannotBecomeAHighSpeedCriticalOneShot() {
        for(int raw:new int[]{4,6,24,37,1000}) assertTrue(ProjectileDamage.adjusted(raw,1,1,6)<=6);
        assertEquals(2,ProjectileDamage.adjusted(2,1,1,6));
    }
    @Test void normalReflectUsesBlockedDamageAndHasAPvpCap() {
        assertEquals(0,ShieldDefense.reflect(0,.75,4));
        assertEquals(3,ShieldDefense.reflect(4,.75,4));
        assertEquals(4,ShieldDefense.reflect(100,.75,4));
        assertEquals(10,ShieldDefense.reflect(100,1.25,10));
    }
    @Test void parryStartsAfterNativeShieldDelayAndExpires() {
        assertFalse(ShieldDefense.window(4,5,8));assertTrue(ShieldDefense.window(5,5,8));
        assertTrue(ShieldDefense.window(12,5,8));assertFalse(ShieldDefense.window(13,5,8));
        assertFalse(ShieldDefense.window(200,5,8));
    }
    @Test void onlyMaceAndSpearUseTheSpecialParry() {
        assertTrue(ShieldDefense.special(Material.MACE));
        for(Material material:Material.values()) if(material.name().endsWith("_SPEAR")) assertTrue(ShieldDefense.special(material));
        assertFalse(ShieldDefense.special(Material.NETHERITE_AXE));assertFalse(ShieldDefense.special(Material.TRIDENT));
    }
}
