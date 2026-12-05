package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.command.TestKitLayout;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RangedConflictsTest {
    private EnchantmentRegistry registry() { var registry=new EnchantmentRegistry(null); registry.registerAll(); return registry; }
    @Test void allEffectPairsAreExclusiveInBothDirections() {
        var registry=registry(); var effects=List.of("bomb_shot","poison_shot","frozen_shot","harpoon_shot","homing_shot");
        for(String a:effects) for(String b:effects) if(!a.equals(b))
            assertTrue(registry.getEnchant(a).conflictsWith(registry.getEnchant(b)),a+" / "+b);
        assertTrue(registry.getEnchant("burst").conflictsWith(registry.getEnchant("bomb_shot")));
        for(String a:effects) assertFalse(registry.getEnchant("auto_shot").conflictsWith(registry.getEnchant(a)));
        for(String a:List.of("poison_shot","frozen_shot","harpoon_shot","homing_shot")) assertFalse(registry.getEnchant("burst").conflictsWith(registry.getEnchant(a)));
    }
    @Test void testWeaponsAreApplicableNonConflictingAndCoverEveryRangedEffect() {
        var registry=registry(); var weapons=TestKitLayout.ranged(); assertEquals(30,weapons.size());
        for(var weapon:weapons) for(var entry:weapon.custom().entrySet()) {
            var enchant=registry.getEnchant(entry.getKey()); assertTrue(enchant.canEnchantMaterial(weapon.material()));
            assertTrue(entry.getValue()<=enchant.getMaxLevel());
            for(String other:weapon.custom().keySet()) if(!other.equals(entry.getKey()))
                assertFalse(enchant.conflictsWith(registry.getEnchant(other)),weapon.name());
        }
        for(String id:List.of("auto_shot","burst","bomb_shot","poison_shot","frozen_shot","harpoon_shot","homing_shot","supercharge","recoil","levitation_arrow","grappler","overload"))
            assertTrue(weapons.stream().anyMatch(w->w.custom().containsKey(id)));
        assertEquals(2,weapons.stream().filter(w->w.custom().isEmpty()).count());
    }

    @Test void overloadConflictRulesMatchSpecification() {
        var registry = registry();
        var overload = registry.getEnchant("overload");
        assertNotNull(overload);
        assertEquals(1, overload.getMaxLevel());
        assertEquals(EnchantmentTier.MYTHIC, overload.getTier());
        assertTrue(overload.canEnchantMaterial(org.bukkit.Material.CROSSBOW));
        assertFalse(overload.canEnchantMaterial(org.bukkit.Material.BOW));

        for (String conflictId : List.of("auto_shot", "burst", "grappler", "bomb_shot", "poison_shot",
                "frozen_shot", "harpoon_shot", "recoil", "levitation_arrow")) {
            var other = registry.getEnchant(conflictId);
            assertNotNull(other, conflictId);
            assertTrue(overload.conflictsWith(other), "overload conflicts with " + conflictId);
            assertTrue(other.conflictsWith(overload), conflictId + " conflicts with overload");
        }
        assertFalse(overload.conflictsWith(registry.getEnchant("trajectory_view")));
        assertTrue(overload.getVanillaConflicts().contains("quick_charge"));
        assertTrue(overload.getVanillaConflicts().contains("multishot"));
        assertFalse(overload.getVanillaConflicts().contains("piercing"));
    }

    @Test void grapplerAndAutoShotConflictRulesMatchSpecification() {
        var registry = registry();
        var grappler = registry.getEnchant("grappler");
        var autoShot = registry.getEnchant("auto_shot");
        assertNotNull(grappler);
        assertNotNull(autoShot);

        for (String conflictId : List.of("burst", "bomb_shot", "poison_shot", "frozen_shot",
                "harpoon_shot", "trajectory_view", "recoil", "levitation_arrow")) {
            var other = registry.getEnchant(conflictId);
            assertNotNull(other, conflictId);
            assertTrue(grappler.conflictsWith(other), "grappler conflicts with " + conflictId);
            assertTrue(other.conflictsWith(grappler), conflictId + " conflicts with grappler");
        }

        assertFalse(grappler.conflictsWith(autoShot));
        assertFalse(autoShot.conflictsWith(grappler));
        assertFalse(grappler.getVanillaConflicts().contains("quick_charge"));
        assertTrue(autoShot.getVanillaConflicts().contains("quick_charge"));
    }
}
