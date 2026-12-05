package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.enchantment.EnchantmentRegistry;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.AutoShotEnchant;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TestKitLevelsTest {
    @Test void comparisonCrossbowsKeepAllThreeLevelsEvenWhenNormalAcquisitionIsCappedAtOne() {
        var enchant=new AutoShotEnchant(null) { @Override public int getMaxLevel() { return 1; } };
        var levels=TestKitLayout.ranged().stream().filter(w->w.name().startsWith("自動装填 Lv"))
                .map(w->TestKitLayout.resolveCustomLevels(w,id->enchant).get("auto_shot")).toList();
        assertEquals(List.of(1,2,3),levels);
        assertEquals(1,enchant.getMaxLevel(),"testkit must not change the operator's normal acquisition cap");
    }
    @Test void fixedLevelsStillRespectDisabledEnchantmentsAndItemApplicability() {
        var disabled=new AutoShotEnchant(null) { @Override public boolean isEnabled() { return false; } };
        var crossbow=new TestKitLayout.Weapon(Material.CROSSBOW,"test",Map.of("auto_shot",3),Map.of());
        assertTrue(TestKitLayout.resolveCustomLevels(crossbow,id->disabled).isEmpty());
        var bow=new TestKitLayout.Weapon(Material.BOW,"test",Map.of("auto_shot",3),Map.of());
        assertTrue(TestKitLayout.resolveCustomLevels(bow,id->new AutoShotEnchant(null)).isEmpty());
        assertTrue(TestKitLayout.resolveCustomLevels(crossbow,id->null).isEmpty());
    }
    @Test void fixedLevelsDoNotAllowExclusivePairsIntoAWeapon() {
        var registry=new EnchantmentRegistry(null);registry.registerAll();
        var invalid=new TestKitLayout.Weapon(Material.BOW,"test",Map.of("bomb_shot",1,"homing_shot",3),Map.of());
        assertEquals(1,TestKitLayout.resolveCustomLevels(invalid,registry::getEnchant).size());
        for(var weapon:TestKitLayout.ranged())
            assertEquals(weapon.custom(),TestKitLayout.resolveCustomLevels(weapon,registry::getEnchant));
    }
}
