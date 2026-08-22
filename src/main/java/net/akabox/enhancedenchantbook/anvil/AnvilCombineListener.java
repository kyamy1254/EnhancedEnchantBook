package net.akabox.enhancedenchantbook.anvil;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * 金床でのカスタムエンチャントおよび限界突破バニラエンチャント合成リスナー
 */
public class AnvilCombineListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;
    private final LoreEnchantRenderer renderer;

    public AnvilCombineListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        this.renderer = new LoreEnchantRenderer(plugin);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!plugin.getConfigManager().getConfig().getBoolean("anvil.enabled", true)) {
            return;
        }

        AnvilInventory inventory = event.getInventory();
        ItemStack first = inventory.getFirstItem();
        ItemStack second = inventory.getSecondItem();

        if (first == null || first.getType().isAir() || second == null || second.getType().isAir()) {
            return;
        }

        boolean firstIsBook = (first.getType() == Material.ENCHANTED_BOOK || first.getType() == Material.BOOK);
        boolean secondIsBook = (second.getType() == Material.ENCHANTED_BOOK);

        // 合成結果アイテムのベース作成
        ItemStack result = event.getResult();
        if (result == null || result.getType().isAir()) {
            result = first.clone();
        } else {
            result = result.clone();
        }

        boolean changed = false;
        int extraCost = 0;

        // 1. カスタムエンチャントの合成処理
        Map<CustomEnchant, Integer> firstCustoms = plugin.getRegistry().getEnchantsOnItem(first);
        Map<CustomEnchant, Integer> secondCustoms = plugin.getRegistry().getEnchantsOnItem(second);

        // 競合チェック
        Set<String> allTargetEnchants = new HashSet<>();
        for (CustomEnchant ce : firstCustoms.keySet()) allTargetEnchants.add(ce.getId());
        for (CustomEnchant ce : secondCustoms.keySet()) allTargetEnchants.add(ce.getId());

        for (CustomEnchant ce : firstCustoms.keySet()) {
            for (String conflictId : ce.getConflicts()) {
                if (allTargetEnchants.contains(conflictId)) {
                    event.setResult(null);
                    return; // 競合のため合成不可
                }
            }
        }

        for (Map.Entry<CustomEnchant, Integer> entry : secondCustoms.entrySet()) {
            CustomEnchant enchant = entry.getKey();
            int secondLevel = entry.getValue();

            // アイテム適合性チェック
            if (!firstIsBook && !enchant.canEnchantItem(first)) {
                continue;
            }

            int firstLevel = firstCustoms.getOrDefault(enchant, 0);
            int newLevel;

            if (firstLevel == secondLevel) {
                newLevel = Math.min(firstLevel + 1, enchant.getMaxLevel());
            } else {
                newLevel = Math.max(firstLevel, secondLevel);
            }

            if (newLevel > firstLevel || firstLevel == 0) {
                enchant.applyToItem(result, newLevel);
                extraCost += (newLevel * 2);
                changed = true;
            }
        }

        // 2. バニラエンチャントの限界突破合成処理
        if (plugin.getConfigManager().getVanillaLimitsConfig().getBoolean("enabled", true)) {
            Map<Enchantment, Integer> secondVanillaEnchants = getVanillaEnchantsFromItem(second);

            for (Map.Entry<Enchantment, Integer> entry : secondVanillaEnchants.entrySet()) {
                Enchantment enchant = entry.getKey();
                int secondLevel = entry.getValue();

                // アイテム適合性チェック
                if (!firstIsBook && !enchant.canEnchantItem(first)) {
                    continue;
                }

                String keyName = enchant.getKey().getKey().toLowerCase();
                int limitMax = plugin.getConfigManager().getVanillaLimitsConfig()
                        .getInt("limits." + keyName, enchant.getMaxLevel());

                int firstLevel = getVanillaEnchantLevel(first, enchant);
                int newLevel;

                if (firstLevel == secondLevel && firstLevel > 0) {
                    newLevel = Math.min(firstLevel + 1, limitMax);
                } else {
                    newLevel = Math.max(firstLevel, secondLevel);
                }

                if (newLevel > firstLevel || (firstLevel == 0 && newLevel > 0)) {
                    applyVanillaEnchantToResult(result, enchant, newLevel);
                    extraCost += Math.max(1, newLevel);
                    changed = true;
                }
            }
        }

        if (changed) {
            // Lore の更新
            renderer.updateLore(result);
            event.setResult(result);

            // コスト計算
            int baseCost = inventory.getRepairCost();
            int finalCost = Math.max(1, baseCost + extraCost);

            boolean bypassTooExpensive = plugin.getConfigManager().getConfig()
                    .getBoolean("anvil.bypass-too-expensive", true);
            int maxCost = plugin.getConfigManager().getConfig()
                    .getInt("anvil.max-anvil-cost", 50);

            if (bypassTooExpensive) {
                finalCost = Math.min(finalCost, maxCost);
            }

            inventory.setRepairCost(finalCost);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAnvilInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof AnvilInventory anvil)) {
            return;
        }

        if (event.getSlotType() != InventoryType.SlotType.RESULT) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        ItemStack result = event.getCurrentItem();
        if (result == null || result.getType().isAir()) {
            return;
        }

        int cost = anvil.getRepairCost();
        if (cost > 0 && player.getGameMode() != org.bukkit.GameMode.CREATIVE) {
            if (player.getLevel() < cost) {
                event.setCancelled(true);
                return;
            }
            player.setLevel(player.getLevel() - cost);
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
        }
    }

    private Map<Enchantment, Integer> getVanillaEnchantsFromItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return Collections.emptyMap();
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            return storageMeta.getStoredEnchants();
        }
        return meta.getEnchants();
    }

    private int getVanillaEnchantLevel(ItemStack item, Enchantment enchant) {
        if (item == null || !item.hasItemMeta()) return 0;
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            return storageMeta.getStoredEnchantLevel(enchant);
        }
        return meta.getEnchantLevel(enchant);
    }

    private void applyVanillaEnchantToResult(ItemStack item, Enchantment enchant, int level) {
        if (item == null || level <= 0) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            storageMeta.addStoredEnchant(enchant, level, true);
        } else {
            meta.addEnchant(enchant, level, true);
        }
        item.setItemMeta(meta);
    }

    public LoreEnchantRenderer getRenderer() {
        return renderer;
    }
}
