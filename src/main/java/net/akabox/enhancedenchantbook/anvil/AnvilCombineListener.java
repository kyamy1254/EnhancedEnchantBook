package net.akabox.enhancedenchantbook.anvil;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;

import java.util.*;

/**
 * 金床でのカスタムエンチャントおよび限界突破バニラエンチャント合成リスナー
 */
public class AnvilCombineListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;
    private record Pending(AnvilView view, ItemStack first, ItemStack second, ItemStack result,
                           String rename, int cost, boolean fallback) {}
    private final Map<UUID, Pending> pending = new HashMap<>();

    public AnvilCombineListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getView() instanceof AnvilView view
                && plugin.getConfigManager().getConfig().getBoolean("anvil.enabled", true)
                && plugin.getConfigManager().getConfig().getBoolean("anvil.bypass-too-expensive", true)) {
            // Let native code finish repairs, names and prior-work metadata before applying our cap.
            view.setMaximumRepairCost(Integer.MAX_VALUE);
        }
    }

    @EventHandler public void onClose(InventoryCloseEvent event) { pending.remove(event.getPlayer().getUniqueId()); }
    @EventHandler public void onQuit(PlayerQuitEvent event) { pending.remove(event.getPlayer().getUniqueId()); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        pending.remove(event.getView().getPlayer().getUniqueId());
        if (!plugin.getConfigManager().getConfig().getBoolean("anvil.enabled", true)) {
            return;
        }

        AnvilInventory inventory = event.getInventory();
        ItemStack first = inventory.getFirstItem();
        ItemStack second = inventory.getSecondItem();

        if (first == null || first.getType().isAir()) {
            return;
        }
        // Material repairs and rename-only operations must retain their native item count and result.
        if (second == null || second.getType().isAir()
                || second.getType() != Material.ENCHANTED_BOOK && first.getType() != second.getType()) {
            finish(event, event.getResult(), 0, false);
            return;
        }

        if(first.getType()==Material.BOOK && !net.akabox.enhancedenchantbook.listener.ToolCosts.acceptsBookStack(first.getAmount())) {
            event.setResult(null);return;
        }

        boolean firstIsBook = (first.getType() == Material.ENCHANTED_BOOK || first.getType() == Material.BOOK);
        boolean secondIsBook = (second.getType() == Material.ENCHANTED_BOOK);
        if (!secondIsBook && first.getType() != second.getType()) return;

        // 合成結果アイテムのベース作成
        ItemStack result = event.getResult();
        boolean fallback = result == null || result.getType().isAir();
        if (fallback) {
            // A plain book is the sole supported extension to a native-invalid recipe.
            // Never resurrect rejected repairs or incompatible weapon combinations.
            if (first.getType() != Material.BOOK) return;
            result = first.clone();
        } else {
            result = result.clone();
        }

        boolean changed = false;
        long extraCost = 0;

        // 1. カスタムエンチャントの合成処理
        Map<CustomEnchant, Integer> firstCustoms = plugin.getRegistry().getEnchantsOnItem(first);
        Map<CustomEnchant, Integer> secondCustoms = plugin.getRegistry().getEnchantsOnItem(second);
        if (first.getType() == Material.BOOK && (!secondCustoms.isEmpty() || !getVanillaEnchantsFromItem(second).isEmpty())) {
            result.setType(Material.ENCHANTED_BOOK);
            result.setAmount(1);
        }

        // 競合チェック
        Set<String> allTargetEnchants = new HashSet<>();
        for (CustomEnchant ce : firstCustoms.keySet()) allTargetEnchants.add(ce.getId());
        for (CustomEnchant ce : secondCustoms.keySet()) allTargetEnchants.add(ce.getId());

        Set<CustomEnchant> allCustoms = new HashSet<>(firstCustoms.keySet());
        allCustoms.addAll(secondCustoms.keySet());
        for (CustomEnchant ce : allCustoms) {
            for (String conflictId : ce.getConflicts()) {
                if (allTargetEnchants.contains(conflictId)) {
                    event.setResult(null);
                    return; // 競合のため合成不可
                }
            }
        }

        for (Map.Entry<CustomEnchant, Integer> entry : secondCustoms.entrySet()) {
            CustomEnchant enchant = entry.getKey();
            if (!enchant.isEnabled()) continue;
            int secondLevel = entry.getValue();

            // アイテム適合性チェック
            if (!firstIsBook && !enchant.canEnchantItem(first)) {
                continue;
            }
            if (getVanillaEnchantsFromItem(result).keySet().stream().anyMatch(enchant::conflictsWithVanilla)) {
                continue;
            }

            int firstLevel = firstCustoms.getOrDefault(enchant, 0);
            int newLevel = AnvilCosts.mergeLevel(firstLevel, secondLevel, enchant.getMaxLevel());

            int nativeLevel = enchant.getLevel(result);
            if (newLevel > firstLevel || firstLevel == 0 || newLevel > nativeLevel) {
                enchant.applyToItem(result, newLevel);
                extraCost += 2L * AnvilCosts.missingLevels(newLevel, nativeLevel);
                changed = true;
            }
        }

        // 2. バニラエンチャントの限界突破合成処理
        if (plugin.getConfigManager().getVanillaLimitsConfig().getBoolean("enabled", true)) {
            Map<Enchantment, Integer> secondVanillaEnchants = getVanillaEnchantsFromItem(second);

            for (Map.Entry<Enchantment, Integer> entry : secondVanillaEnchants.entrySet()) {
                Enchantment enchant = entry.getKey();
                // Datapack enchantments are also Bukkit enchantments; never merge them twice.
                if (!enchant.getKey().getNamespace().equals("minecraft")) continue;
                int secondLevel = entry.getValue();

                // アイテム適合性チェック
                if (!firstIsBook && !enchant.canEnchantItem(first)) {
                    continue;
                }
                if (getVanillaEnchantsFromItem(result).keySet().stream()
                        .anyMatch(existing -> !existing.equals(enchant)
                                && (existing.conflictsWith(enchant) || enchant.conflictsWith(existing)))) {
                    continue;
                }
                if (plugin.getRegistry().getEnchantsOnItem(result).keySet().stream()
                        .anyMatch(ce -> ce.conflictsWithVanilla(enchant))) {
                    continue;
                }

                String keyName = enchant.getKey().getKey().toLowerCase();
                int limitMax = Math.max(enchant.getMaxLevel(), plugin.getConfigManager().getVanillaLimitsConfig()
                        .getInt("limits." + keyName, enchant.getMaxLevel()));

                int firstLevel = getVanillaEnchantLevel(first, enchant);
                int newLevel = AnvilCosts.mergeLevel(firstLevel, secondLevel, limitMax);

                int nativeLevel = getVanillaEnchantLevel(result, enchant);
                if (newLevel > firstLevel || firstLevel == 0 && newLevel > 0 || newLevel > nativeLevel) {
                    applyVanillaEnchantToResult(result, enchant, newLevel);
                    extraCost += AnvilCosts.missingLevels(newLevel, nativeLevel);
                    changed = true;
                }
            }
        }

        if (fallback && !changed) return;
        if (fallback) {
            ItemMeta meta = result.getItemMeta();
            if (meta instanceof Repairable repairable) {
                repairable.setRepairCost(AnvilCosts.nextPriorWork(priorWork(first), priorWork(second)));
            }
            String rename = event.getView().getRenameText();
            if (renamed(first, rename)) meta.displayName(rename.isBlank() ? null : net.kyori.adventure.text.Component.text(rename));
            result.setItemMeta(meta);
        }
        if (changed || fallback) {
            event.setResult(result);
        }
        finish(event, result, extraCost, fallback);
    }

    private static int priorWork(ItemStack item) {
        return item != null && item.getItemMeta() instanceof Repairable repairable ? repairable.getRepairCost() : 0;
    }

    @SuppressWarnings("deprecation") // Match the native anvil's server-side hover name, including renamed items.
    private static boolean renamed(ItemStack first, String requested) {
        return first != null && AnvilCosts.renamed(requested, first.getI18NDisplayName(), first.getItemMeta().hasDisplayName());
    }

    private void finish(PrepareAnvilEvent event, ItemStack result, long supplement, boolean fallback) {
        if (result == null || result.getType().isAir()) return;
        AnvilView view = event.getView();
        var config = plugin.getConfigManager().getConfig();
        boolean bypass = config.getBoolean("anvil.bypass-too-expensive", true);
        int baseCost = view.getRepairCost();
        if (fallback) {
            baseCost = (int) Math.min(Integer.MAX_VALUE - 1L,
                    (long) priorWork(view.getTopInventory().getFirstItem()) + priorWork(view.getTopInventory().getSecondItem()));
            String rename = view.getRenameText();
            if (renamed(view.getTopInventory().getFirstItem(), rename) && baseCost < Integer.MAX_VALUE - 1) baseCost++;
        } else if (baseCost <= 0) return;
        int cost = AnvilCosts.total(baseCost, supplement, config.getDouble("anvil.cost-multiplier", 1.0),
                bypass, config.getInt("anvil.max-anvil-cost", 50));
        view.setMaximumRepairCost(bypass ? Integer.MAX_VALUE : 40);
        view.setRepairCost(cost);
        if (AnvilCosts.tooExpensive(cost, bypass, view.getPlayer().getGameMode() == org.bukkit.GameMode.CREATIVE)) {
            event.setResult(null);
            return;
        }
        if (fallback) view.setRepairItemCountCost(1);
        if (!(view.getPlayer() instanceof Player player)) return;
        Pending update = new Pending(view, copy(view.getTopInventory().getFirstItem()), copy(view.getTopInventory().getSecondItem()),
                result.clone(), view.getRenameText(), cost, fallback);
        pending.put(player.getUniqueId(), update);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!pending.remove(player.getUniqueId(), update) || !player.isOnline()
                    || player.getOpenInventory() != view
                    || !Objects.equals(update.first(), view.getTopInventory().getFirstItem())
                    || !Objects.equals(update.second(), view.getTopInventory().getSecondItem())
                    || !Objects.equals(update.rename(), view.getRenameText())
                    || !Objects.equals(update.result(), view.getTopInventory().getResult())) return;
            // Some native-invalid paths reset cost to -1 after PrepareAnvilEvent returns.
            // A later plugin's different positive cost takes precedence.
            if (view.getRepairCost() != update.cost() && !(update.fallback() && view.getRepairCost() == -1)) return;
            view.setRepairCost(update.cost());
            player.updateInventory();
        });
    }

    private static ItemStack copy(ItemStack item) { return item == null ? null : item.clone(); }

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
}
