package net.akabox.enhancedenchantbook.loot;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ダンジョンチェスト生成および釣りへのカスタムエンチャント本注入リスナー
 */
public class LootInjectListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;

    public LootInjectListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onLootGenerate(LootGenerateEvent event) {
        if (!plugin.getConfigManager().getLootConfig().getBoolean("chests.enabled", true)) {
            return;
        }

        if (event.getLootTable() == null) return;
        String key = event.getLootTable().getKey().toString();

        List<String> configuredTables = plugin.getConfigManager().getLootConfig().getStringList("chests.tables");
        if (!configuredTables.contains(key)) {
            return;
        }

        double chance = plugin.getConfigManager().getLootConfig().getDouble("chests.chance", 0.25);
        if (ThreadLocalRandom.current().nextDouble() > chance) {
            return;
        }

        int maxBooks = plugin.getConfigManager().getLootConfig().getInt("chests.max-books-per-chest", 2);
        int count = ThreadLocalRandom.current().nextInt(1, maxBooks + 1);

        for (int i = 0; i < count; i++) {
            CustomEnchant randomEnchant = plugin.getRegistry().getRandomWeightedEnchant();
            if (randomEnchant != null) {
                int level = ThreadLocalRandom.current().nextInt(1, randomEnchant.getMaxLevel() + 1);
                ItemStack book = randomEnchant.createBook(level);
                event.getLoot().add(book);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerFish(PlayerFishEvent event) {
        if (!plugin.getConfigManager().getLootConfig().getBoolean("fishing.enabled", true)) {
            return;
        }

        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }

        if (!(event.getCaught() instanceof Item caughtItem)) {
            return;
        }

        double treasureChance = plugin.getConfigManager().getLootConfig().getDouble("fishing.treasure-chance", 0.15);
        if (ThreadLocalRandom.current().nextDouble() <= treasureChance) {
            CustomEnchant randomEnchant = plugin.getRegistry().getRandomWeightedEnchant();
            if (randomEnchant != null) {
                int level = ThreadLocalRandom.current().nextInt(1, randomEnchant.getMaxLevel() + 1);
                ItemStack book = randomEnchant.createBook(level);
                caughtItem.setItemStack(book);
            }
        }
    }
}
