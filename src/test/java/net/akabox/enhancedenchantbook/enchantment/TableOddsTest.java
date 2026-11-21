package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.enchanting.TableOdds;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TableOddsTest {
    @Test void strongerTiersAndHigherLevelsAlwaysHaveLowerDefaultPermissionRates() {
        var odds=TableOdds.from(new YamlConfiguration());double last=1;
        for(var tier:EnchantmentTier.values()) {
            double chance=odds.custom(tier,1);assertTrue(chance<last);last=chance;
            assertEquals(chance/2,odds.custom(tier,2),1e-12);assertEquals(chance/4,odds.custom(tier,3),1e-12);
        }
        assertEquals(.0075,odds.custom(EnchantmentTier.EPIC,1),1e-12);
        assertEquals(.001875,odds.custom(EnchantmentTier.EPIC,3),1e-12);
        assertEquals(.0025,odds.custom(EnchantmentTier.LEGENDARY,1),1e-12);
    }
    @Test void overlevelPowerAndOtherStrongVanillaCandidatesGetIndividualGates() {
        var odds=TableOdds.from(new YamlConfiguration());
        assertEquals(.0175,odds.overlevel("power",1),1e-12);assertEquals(.00875,odds.overlevel("power",2),1e-12);
        assertEquals(.025,odds.overlevel("sharpness",1),1e-12);assertEquals(.01,odds.overlevel("density",1),1e-12);
        assertEquals(.05,odds.overlevel("fortune",1),1e-12);
    }
    @Test void repeatedCandidateDecisionsAreStableAndDifferentEnchantmentsDoNotShareOneLuckySeed() {
        var odds=TableOdds.from(new YamlConfiguration());int differences=0;
        for(int seed=0;seed<10000;seed++) {
            boolean a=odds.customAllowed(seed,2,"enhancedenchantbook:burst",EnchantmentTier.EPIC,3);
            assertEquals(a,odds.customAllowed(seed,2,"enhancedenchantbook:burst",EnchantmentTier.EPIC,3));
            if(a!=odds.customAllowed(seed,2,"enhancedenchantbook:homing_shot",EnchantmentTier.EPIC,3)) differences++;
        }
        assertTrue(differences>10,"each enchantment needs its own deterministic roll");
    }
    @Test void sampledRatesFollowStrengthAndLevelAndHigherLevelApprovalIsASubset() {
        var odds=TableOdds.from(new YamlConfiguration());int one=0,three=0;
        for(int seed=0;seed<500000;seed++) {
            boolean a=odds.customAllowed(seed,2,"enhancedenchantbook:burst",EnchantmentTier.EPIC,1);
            boolean b=odds.customAllowed(seed,2,"enhancedenchantbook:burst",EnchantmentTier.EPIC,3);
            if(a)one++;if(b)three++;assertFalse(b&&!a);
        }
        assertTrue(one>3300 && one<4200,"LvI "+one);assertTrue(three>750 && three<1150,"LvIII "+three);
    }
    @Test void zeroDisablesSpecificCandidatesAndOverridesCanRestoreNativePermissions() {
        var config=new YamlConfiguration();config.set("enchanting_table.custom-chance",1d);
        config.set("enchanting_table.custom-tier-chance-multipliers.EPIC",1d);config.set("enchanting_table.level-chance-multiplier",1d);
        config.set("enchanting_table.overlevel-chance-multipliers.fortune",0d);
        var odds=TableOdds.from(config);
        for(int seed=0;seed<100;seed++) {
            assertTrue(odds.customAllowed(seed,2,"enhancedenchantbook:burst",EnchantmentTier.EPIC,3));
            assertFalse(odds.overlevelAllowed(seed,2,"fortune",1));
        }
        config.set("enchanting_table.custom-tier-chance-multipliers.EPIC",0d);odds=TableOdds.from(config);
        assertFalse(odds.customAllowed(1,2,"enhancedenchantbook:burst",EnchantmentTier.EPIC,1));
    }
    @Test void previewPolicyIsAnImmutableSnapshotAndChangesAreDetected() {
        var config=new YamlConfiguration();var before=TableOdds.from(config);assertEquals(before,TableOdds.from(config));
        config.set("enchanting_table.level-chance-multiplier",.25);var after=TableOdds.from(config);
        assertNotEquals(before,after);assertEquals(.001875,before.custom(EnchantmentTier.EPIC,3),1e-12);
        assertThrows(UnsupportedOperationException.class,()->before.tiers().put(EnchantmentTier.EPIC,1d));
    }
}
