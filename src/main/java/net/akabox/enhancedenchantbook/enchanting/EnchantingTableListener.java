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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * エンチャント台拡張リスナー
 * - 本棚上限: 最大30個
 * - 必要XPレベル: 最大60レベル
 * - レベルX（上限解放エンチャント）およびカスタムエンチャントの出現に対応
 */
public class EnchantingTableListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;

    public EnchantingTableListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrepareItemEnchant(PrepareItemEnchantEvent event) {
        if (!plugin.getConfigManager().getConfig().getBoolean("enchanting_table.enabled", true)) {
            return;
        }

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
        if (offers != null) {
            for (int i = 0; i < offers.length; i++) {
                if (offers[i] != null && costs != null && i < costs.length) {
                    offers[i].setCost(costs[i]);

                    // 高レベルスロット（コスト30以上）で高レベルエンチャント（Lv VI〜X）を提示
                    if (costs[i] >= 30 && offers[i].getEnchantment() != null) {
                        Enchantment ench = offers[i].getEnchantment();
                        String key = ench.getKey().getKey().toLowerCase();
                        int maxLimit = plugin.getConfigManager().getVanillaLimitsConfig().getInt("limits." + key, ench.getMaxLevel());
                        if (maxLimit > ench.getMaxLevel()) {
                            int extra = (int) Math.round(((double) (costs[i] - 30) / 30.0) * (maxLimit - ench.getMaxLevel()));
                            int newLvl = Math.min(maxLimit, ench.getMaxLevel() + extra);
                            offers[i].setEnchantmentLevel(Math.max(offers[i].getEnchantmentLevel(), newLvl));
                        }
                    }
                }
            }
        }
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

        // 1. バニラ限界突破エンチャントの格上げ (コスト30〜60で最大Lv10/Xまで強化)
        if (cost >= 25 && plugin.getConfigManager().getConfig().getBoolean("enchanting_table.allow-overlevel", true)) {
            Map<Enchantment, Integer> upgraded = new HashMap<>();
            for (Map.Entry<Enchantment, Integer> entry : enchantsToAdd.entrySet()) {
                Enchantment ench = entry.getKey();
                int currentLvl = entry.getValue();
                String key = ench.getKey().getKey().toLowerCase();
                int maxLimit = plugin.getConfigManager().getVanillaLimitsConfig().getInt("limits." + key, ench.getMaxLevel());

                if (maxLimit > ench.getMaxLevel() && currentLvl >= ench.getMaxLevel()) {
                    // コスト比率に応じたレベルアップ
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

        // 2. 高レベルエンチャント時のカスタムエンチャント抽選付与 (コスト30以上で確率付与)
        if (cost >= 30) {
            double customChance = 0.25 + ((double) (cost - 30) / 30.0) * 0.40; // 25% 〜 65%
            if (ThreadLocalRandom.current().nextDouble() <= customChance) {
                List<CustomEnchant> applicable = new ArrayList<>();
                for (CustomEnchant ce : plugin.getRegistry().getAllEnchants()) {
                    if (ce.isEnabled() && (item.getType() == Material.BOOK || ce.canEnchantItem(item))) {
                        applicable.add(ce);
                    }
                }

                if (!applicable.isEmpty()) {
                    CustomEnchant selected = applicable.get(ThreadLocalRandom.current().nextInt(applicable.size()));
                    int lvl = 1;
                    if (selected.getMaxLevel() > 1 && cost >= 45) {
                        lvl = Math.min(selected.getMaxLevel(), 2);
                    }
                    if (selected.getMaxLevel() >= 3 && cost >= 55) {
                        lvl = selected.getMaxLevel();
                    }

                    // 本物のエンチャントコンポーネントまたはPDCへ付与
                    selected.applyToItem(item, lvl);
                }
            }
        }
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
