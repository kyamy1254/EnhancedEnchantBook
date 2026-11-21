package net.akabox.enhancedenchantbook.enchantment;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AimingEnchantTest {
    @Test void homingIsBowOnlyWhilePreviewSupportsBothWeapons() { var homing=new HomingShotEnchant(null);var preview=new TrajectoryViewEnchant(null);assertTrue(homing.canEnchantMaterial(Material.BOW));assertFalse(homing.canEnchantMaterial(Material.CROSSBOW));assertTrue(preview.canEnchantMaterial(Material.CROSSBOW));assertFalse(preview.canEnchantMaterial(Material.TRIDENT)); }
    @Test void predictionCannotPromiseAGuidedOrHarpoonTrajectory() { var registry=new EnchantmentRegistry(null);registry.registerAll();for(String id:new String[]{"homing_shot","harpoon_shot"}) { assertTrue(registry.getEnchant("trajectory_view").conflictsWith(registry.getEnchant(id)));assertTrue(registry.getEnchant(id).conflictsWith(registry.getEnchant("trajectory_view"))); }assertFalse(registry.getEnchant("homing_shot").conflictsWith(registry.getEnchant("burst"))); }
}
