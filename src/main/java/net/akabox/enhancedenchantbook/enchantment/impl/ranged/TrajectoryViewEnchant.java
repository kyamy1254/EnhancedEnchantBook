package net.akabox.enhancedenchantbook.enchantment.impl.ranged;
import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.*;
import org.bukkit.Material;
public final class TrajectoryViewEnchant extends CustomEnchant {
    public TrajectoryViewEnchant(EnhancedEnchantBookPlugin plugin) { super(plugin,"trajectory_view","弾道予測","Trajectory Prediction","手前を省いた予測線と着弾マークを自分だけに表示する","Privately previews the trajectory and highlights the predicted block impact.",1,EnchantmentTier.RARE); }
    @Override public boolean canEnchantMaterial(Material material) { return material == Material.BOW || material == Material.CROSSBOW; }
}
