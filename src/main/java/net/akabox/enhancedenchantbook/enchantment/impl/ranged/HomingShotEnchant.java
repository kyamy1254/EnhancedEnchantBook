package net.akabox.enhancedenchantbook.enchantment.impl.ranged;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.*;
import org.bukkit.Material;

public final class HomingShotEnchant extends CustomEnchant {
    public HomingShotEnchant(EnhancedEnchantBookPlugin plugin) {
        super(plugin,"homing_shot","ホーミング弾","Homing Shot",
                "捕捉した相手を追尾。Lv1/2/3で旋回量が増加し、威力は通常の75%",
                "Locks onto a target while charging. Higher levels turn faster; arrow damage is 75%.",
                3,EnchantmentTier.EPIC);
    }
    public static double defaultTurnDegrees(int level) { return 3d*Math.max(1,Math.min(3,level)); }
    public double turnDegrees(int level) {
        int bounded=Math.max(1,Math.min(3,level));
        if(plugin==null || plugin.getConfigManager()==null) return defaultTurnDegrees(bounded);
        return plugin.getConfigManager().getEnchantmentsConfig().getDouble(
                "enchantments.homing_shot.turn-degrees-per-tick-lv"+bounded,defaultTurnDegrees(bounded));
    }
    @Override public boolean canEnchantMaterial(Material material) { return material==Material.BOW; }
}
