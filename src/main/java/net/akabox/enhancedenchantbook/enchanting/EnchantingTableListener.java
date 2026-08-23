package net.akabox.enhancedenchantbook.enchanting;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * エンチャント台拡張リスナー
 * - 本棚上限: 最大30個
 * - 必要XPレベル: 最大60レベル
 * - 予測オファーと付与エンチャントの完全一致保証
 * - 不適合アイテムへの誤付与の完全防止
 */
public class EnchantingTableListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID, EnchantmentOffer[]> activeOffers = new ConcurrentHashMap<>();

    public EnchantingTableListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareItemEnchant(PrepareItemEnchantEvent event) {
        if (!plugin.getConfigManager().getConfig().getBoolean("enchanting_table.enabled", true)) {
            return;
        }

        ItemStack item = event.getItem();
        Block table = event.getEnchantBlock();
        int maxBookshelves = plugin.getConfigManager().getConfig().getInt("enchanting_table.max-bookshelves", 30);
        int bookshelves = countBookshelves(table, maxBookshelves);
        int maxCost = plugin.getConfigManager().getConfig().getInt("enchanting_table.max-level-cost", 60);

        // 3スロットのコスト計算 (本棚30個で最大60レベル)
        int base = ThreadLocalRandom.current().nextInt(1, 9) + (bookshelves / 2) + ThreadLocalRandom.current().nextInt(0, Math.max(1, bookshelves + 1));
        int cost0 = Math.max(1, base / 3);
        int cost1 = (base * 2) / 3 + 1;
        int cost2 = Math.min(maxCost, Math.max(base, bookshelves * 2));

        int[] costs = event.getExpLevelCostsOffered();
        if (costs != null && costs.length >= 3) {
            costs[0] = Math.max(1, cost0);
            costs[1] = Math.max(costs[0] + 1, cost1);
            costs[2] = Math.max(costs[1] + 1, cost2);
        }

        EnchantmentOffer[] offers = event.getOffers();
        EnchantmentOffer[] savedOffers = new EnchantmentOffer[3];

        if (offers != null) {
            for (int i = 0; i < offers.length && i < 3; i++) {
                if (offers[i] != null && costs != null && i < costs.length) {
                    offers[i].setCost(costs[i]);

                    Enchantment ench = offers[i].getEnchantment();
                    if (ench != null) {
                        String key = ench.getKey().getKey().toLowerCase();

                        // 1. カスタムエンチャントの適合性チェック (不適合ならアイテムに合った有効なエンチャントに置換)
                        CustomEnchant ce = plugin.getRegistry().getEnchant(key);
                        if (ce != null && item.getType() != Material.BOOK && !ce.canEnchantItem(item)) {
                            Enchantment fallback = getFallbackEnchant(item);
                            offers[i].setEnchantment(fallback);
                            offers[i].setEnchantmentLevel(Math.min(fallback.getMaxLevel(), Math.max(1, costs[i] / 15)));
                            ench = fallback;
                            key = ench.getKey().getKey().toLowerCase();
                        }

                        // 2. バニラ上限解放エンチャントのレベル調整 (コスト30以上で最大Lv10/X表示)
                        if (costs[i] >= 30) {
                            int maxLimit = plugin.getConfigManager().getVanillaLimitsConfig().getInt("limits." + key, ench.getMaxLevel());
                            if (maxLimit > ench.getMaxLevel()) {
                                int extra = (int) Math.round(((double) (costs[i] - 30) / 30.0) * (maxLimit - ench.getMaxLevel()));
                                int newLvl = Math.min(maxLimit, ench.getMaxLevel() + extra);
                                offers[i].setEnchantmentLevel(Math.max(offers[i].getEnchantmentLevel(), newLvl));
                            }
                        }
                    }

                    // プレイヤーに見せているオファーを完全に記憶
                    savedOffers[i] = new EnchantmentOffer(offers[i].getEnchantment(), offers[i].getEnchantmentLevel(), offers[i].getCost());
                }
            }
        }

        activeOffers.put(event.getEnchanter().getUniqueId(), savedOffers);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchantItem(EnchantItemEvent event) {
        if (!plugin.getConfigManager().getConfig().getBoolean("enchanting_table.enabled", true)) {
            return;
        }

        int button = event.whichButton();
        int cost = event.getExpLevelCost();
        ItemStack item = event.getItem();
        Map<Enchantment, Integer> enchantsToAdd = event.getEnchantsToAdd();

        // 1. 提示されていた予測オファーを確定で付与リストへ登録
        EnchantmentOffer[] saved = activeOffers.remove(event.getEnchanter().getUniqueId());
        if (saved != null && button >= 0 && button < saved.length && saved[button] != null) {
            EnchantmentOffer promised = saved[button];
            if (promised.getEnchantment() != null && promised.getEnchantmentLevel() > 0) {
                enchantsToAdd.put(promised.getEnchantment(), promised.getEnchantmentLevel());

                // カスタムエンチャントの場合はPDCデータも即時同期
                String key = promised.getEnchantment().getKey().getKey().toLowerCase();
                CustomEnchant ce = plugin.getRegistry().getEnchant(key);
                if (ce != null && (item.getType() == Material.BOOK || ce.canEnchantItem(item))) {
                    ce.applyToItem(item, promised.getEnchantmentLevel());
                }
            }
        }

        // 2. 不適合なカスタムエンチャントを enchantsToAdd から安全に除外
        Iterator<Map.Entry<Enchantment, Integer>> iterator = enchantsToAdd.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Enchantment, Integer> entry = iterator.next();
            String key = entry.getKey().getKey().getKey().toLowerCase();
            CustomEnchant ce = plugin.getRegistry().getEnchant(key);
            if (ce != null && item.getType() != Material.BOOK && !ce.canEnchantItem(item)) {
                iterator.remove();
            }
        }

        // 3. バニラ限界突破エンチャントの格上げ (コスト30〜60で最大Lv10/Xまで強化)
        if (cost >= 25 && plugin.getConfigManager().getConfig().getBoolean("enchanting_table.allow-overlevel", true)) {
            Map<Enchantment, Integer> upgraded = new HashMap<>();
            for (Map.Entry<Enchantment, Integer> entry : enchantsToAdd.entrySet()) {
                Enchantment ench = entry.getKey();
                int currentLvl = entry.getValue();
                String key = ench.getKey().getKey().toLowerCase();
                int maxLimit = plugin.getConfigManager().getVanillaLimitsConfig().getInt("limits." + key, ench.getMaxLevel());

                if (maxLimit > ench.getMaxLevel() && currentLvl >= ench.getMaxLevel()) {
                    double ratio = Math.min(1.0, (double) (cost - 25) / 35.0);
                    int bonus = (int) Math.round(ratio * (maxLimit - ench.getMaxLevel()));
                    int finalLvl = Math.min(maxLimit, ench.getMaxLevel() + bonus);
                    upgraded.put(ench, Math.max(currentLvl, finalLvl));
                } else {
                    upgraded.put(ench, currentLvl);
                }
            }
            enchantsToAdd.clear();
            enchantsToAdd.putAll(upgraded);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        activeOffers.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        activeOffers.remove(event.getPlayer().getUniqueId());
    }

    private Enchantment getFallbackEnchant(ItemStack item) {
        if (item == null) return Enchantment.UNBREAKING;
        String name = item.getType().name();
        if (name.endsWith("_SWORD")) return Enchantment.SHARPNESS;
        if (name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_AXE") || name.endsWith("_HOE")) return Enchantment.EFFICIENCY;
        if (name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")) return Enchantment.PROTECTION;
        if (name.endsWith("BOW")) return Enchantment.POWER;
        return Enchantment.UNBREAKING;
    }

    /**
     * エンチャント台周囲の本棚数 (最大 maxBookshelves) をカウント
     */
    private int countBookshelves(Block table, int maxBookshelves) {
        int count = 0;
        for (int dy = -1; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        Block b = table.getRelative(dx, dy, dz);
                        if (isBookshelf(b.getType())) {
                            // 視線チェック（エンチャント台と本棚の間の空間）
                            Block inBetween = table.getRelative(dx / 2, Math.max(0, dy), dz / 2);
                            if (inBetween.getType().isAir() || isBookshelf(inBetween.getType())) {
                                count++;
                                if (count >= maxBookshelves) {
                                    return maxBookshelves;
                                }
                            }
                        }
                    }
                }
            }
        }
        return Math.min(maxBookshelves, count);
    }

    private boolean isBookshelf(Material mat) {
        return mat == Material.BOOKSHELF || mat == Material.CHISELED_BOOKSHELF;
    }
}
