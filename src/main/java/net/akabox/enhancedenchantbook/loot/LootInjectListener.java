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

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onVillagerTrade(org.bukkit.event.entity.VillagerAcquireTradeEvent event) {
        if (!plugin.getConfigManager().getLootConfig().getBoolean("villagers.enabled", true)) return;
        if (!(((org.bukkit.event.entity.EntityEvent) event).getEntity() instanceof org.bukkit.entity.Villager villager)
                || villager.getProfession() != org.bukkit.entity.Villager.Profession.LIBRARIAN || villager.getVillagerLevel() != 5) return;
        // A master normally acquires one offer; do not replace an already acquired custom book.
        if (villager.getRecipes().stream().anyMatch(r -> isEnhancedBook(r.getResult()))) return;
        double chance = plugin.getConfigManager().getLootConfig().getDouble("villagers.librarian-master-chance", .05);
        if (ThreadLocalRandom.current().nextDouble() >= chance) return;
        var reward = RewardBooks.create(plugin);if(reward==null) return;
        var config=plugin.getConfigManager().getLootConfig();String tier=reward.tier().name();
        var original = event.getRecipe();
        var recipe = new org.bukkit.inventory.MerchantRecipe(reward.book(), 0,
                config.getInt("villagers.tier-max-uses."+tier,1), original.hasExperienceReward(), original.getVillagerExperience(), 0);
        recipe.setIgnoreDiscounts(config.getBoolean("villagers.ignore-discounts",true));
        recipe.addIngredient(new ItemStack(org.bukkit.Material.EMERALD, RewardBooks.price(config.getInt("villagers.tier-base-price."+tier,48),config.getInt("villagers.price-per-level",6),reward.level())));
        recipe.addIngredient(new ItemStack(org.bukkit.Material.BOOK));
        event.setRecipe(recipe);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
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

        double chance = plugin.getConfigManager().getLootConfig().getDouble("chests.chance", 0.05);
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }

        int maxBooks = plugin.getConfigManager().getLootConfig().getInt("chests.max-books-per-chest", 1);
        if (maxBooks <= 0) return;
        int count = ThreadLocalRandom.current().nextInt(1, maxBooks + 1);

        for (int i = 0; i < count; i++) {
            var reward=RewardBooks.create(plugin);if(reward!=null) event.getLoot().add(reward.book());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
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

        ItemStack original=caughtItem.getItemStack();
        if(!RewardBooks.treasure(original.getType(),!original.getEnchantments().isEmpty())) return;
        double treasureChance = plugin.getConfigManager().getLootConfig().getDouble("fishing.treasure-chance", 0.03);
        if (ThreadLocalRandom.current().nextDouble() < treasureChance) {
            var reward=RewardBooks.create(plugin);if(reward!=null) caughtItem.setItemStack(reward.book());
        }
    }

    private boolean isEnhancedBook(ItemStack item) {
        if(!plugin.getRegistry().getEnchantsOnItem(item).isEmpty()) return true;
        return item!=null && item.getItemMeta() instanceof org.bukkit.inventory.meta.EnchantmentStorageMeta meta
                && meta.getStoredEnchants().entrySet().stream().anyMatch(e->e.getValue()>e.getKey().getMaxLevel());
    }
}
