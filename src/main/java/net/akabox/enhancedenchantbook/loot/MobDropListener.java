package net.akabox.enhancedenchantbook.loot;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/**
 * モブ討伐時のカスタムエンチャント本ドロップリスナー
 */
public class MobDropListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;

    public MobDropListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onEntityDeath(EntityDeathEvent event) {
        if (!plugin.getConfigManager().getLootConfig().getBoolean("mob-drops.enabled", true)) {
            return;
        }

        Player killer = event.getEntity().getKiller();
        if (killer == null) return;

        double chance = 0.0;
        if (event.getEntity() instanceof Boss) {
            chance = plugin.getConfigManager().getLootConfig().getDouble("mob-drops.boss-drop-chance", 0.50);
        } else if (event.getEntity() instanceof Monster) {
            chance = plugin.getConfigManager().getLootConfig().getDouble("mob-drops.monster-drop-chance", 0.015);
        }

        if (chance <= 0.0) return;

        if (ThreadLocalRandom.current().nextDouble() <= chance) {
            CustomEnchant randomEnchant = plugin.getRegistry().getRandomWeightedEnchant();
            if (randomEnchant != null) {
                int level = ThreadLocalRandom.current().nextInt(1, randomEnchant.getMaxLevel() + 1);
                ItemStack book = randomEnchant.createBook(level);
                event.getDrops().add(book);
            }
        }
    }
}
