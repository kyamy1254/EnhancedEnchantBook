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

/**
 * エンチャント台拡張リスナー
 * - 本棚上限: 最大30個
 * - 必要XPレベル: 最大60レベル
 * - 予測オファーと付与エンチャントの完全一致保証
 * - 不適合アイテムへの誤付与の完全防止
 */
public class EnchantingTableListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;
    private record OfferSession(ItemStack item, org.bukkit.Location table,
                                org.bukkit.inventory.view.EnchantmentView view, int seed, EnchantmentOffer[] offers,TableOdds odds,
                                org.bukkit.configuration.file.FileConfiguration enchantments,
                                org.bukkit.configuration.file.FileConfiguration limits) {}
    private final Map<UUID, OfferSession> activeOffers = new ConcurrentHashMap<>();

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
        int seed = event.getView().getEnchantmentSeed();
        TableOdds odds=TableOdds.from(plugin.getConfigManager().getConfig());
        int[] costs = offerCosts(seed, bookshelves, maxCost);

        EnchantmentOffer[] offers = event.getOffers();
        EnchantmentOffer[] savedOffers = new EnchantmentOffer[3];

        if (offers != null) {
            for (int i = 0; i < offers.length && i < 3; i++) {
                if (offers[i] != null && costs != null && i < costs.length) {
                    offers[i].setCost(costs[i]);

                    Enchantment ench = offers[i].getEnchantment();
                    if (ench != null) {
                        CustomEnchant custom=plugin.getRegistry().getEnchant(ench.getKey());
                        int level=levelFor(ench,offers[i].getEnchantmentLevel(),costs[i],seed,i,odds);
                        if(custom!=null && (!custom.isEnabled() || item.getType()!=Material.BOOK && !custom.canEnchantItem(item)
                                || !customAllowed(seed,i,custom,level,odds))) {
                            ench=getFallbackEnchant(item);offers[i].setEnchantment(ench);
                            level=levelFor(ench,Math.min(ench.getMaxLevel(),Math.max(1,costs[i]/15)),costs[i],seed,i,odds);
                        }
                        offers[i].setEnchantmentLevel(level);
                    }

                    // プレイヤーに見せているオファーを完全に記憶
                    savedOffers[i] = new EnchantmentOffer(offers[i].getEnchantment(), offers[i].getEnchantmentLevel(), offers[i].getCost());
                }
            }
        }

        activeOffers.put(event.getEnchanter().getUniqueId(),
                new OfferSession(item.clone(), table.getLocation(), event.getView(), seed, savedOffers,odds,plugin.getConfigManager().getEnchantmentsConfig(),plugin.getConfigManager().getVanillaLimitsConfig()));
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

        OfferSession session = activeOffers.remove(event.getEnchanter().getUniqueId());
        TableOdds odds=TableOdds.from(plugin.getConfigManager().getConfig());
        EnchantmentOffer promised = session != null && session.odds().equals(odds)
                && session.enchantments()==plugin.getConfigManager().getEnchantmentsConfig()
                && session.limits()==plugin.getConfigManager().getVanillaLimitsConfig() && session.item().isSimilar(item)
                && session.view() == event.getView() && session.seed() == session.view().getEnchantmentSeed()
                && session.table().equals(event.getEnchantBlock().getLocation()) && button >= 0 && button < 3
                ? session.offers()[button] : null;
        if (promised == null || promised.getCost() != cost) {
            event.setCancelled(true); // The preview changed; never charge XP for a different result.
            return;
        }
        CustomEnchant previewCustom = plugin.getRegistry().getEnchant(promised.getEnchantment().getKey());
        if (previewCustom != null && (!previewCustom.isEnabled()
                || item.getType() != Material.BOOK && !previewCustom.canEnchantItem(item)
                || !customAllowed(session.seed(),button,previewCustom,promised.getEnchantmentLevel(),odds))) {
            event.setCancelled(true);
            return;
        }
        enchantsToAdd.replaceAll((enchant, level) -> levelFor(enchant, level, cost,session.seed(),button,odds));
        enchantsToAdd.entrySet().removeIf(entry -> {
            CustomEnchant custom = plugin.getRegistry().getEnchant(entry.getKey().getKey());
            return custom != null && (!custom.isEnabled() || item.getType() != Material.BOOK && !custom.canEnchantItem(item)
                    || !customAllowed(session.seed(),button,custom,entry.getValue(),odds));
        });
        // Apply the preview last. The same formula is used for all other randomly chosen enchantments.
        Enchantment visible = promised.getEnchantment();
        enchantsToAdd.entrySet().removeIf(entry -> !entry.getKey().equals(visible)
                && conflicts(visible, entry.getKey()));
        enchantsToAdd.put(visible, promised.getEnchantmentLevel());
        // Retain the preview and then only pairwise-compatible random additions.
        var accepted = new java.util.LinkedHashMap<Enchantment, Integer>();
        accepted.put(visible, promised.getEnchantmentLevel());
        for (var entry : enchantsToAdd.entrySet()) {
            if (accepted.keySet().stream().noneMatch(existing -> !existing.equals(entry.getKey())
                    && conflicts(existing, entry.getKey())))
                accepted.put(entry.getKey(), entry.getValue());
        }
        enchantsToAdd.clear();
        enchantsToAdd.putAll(accepted);
    }
    private boolean conflicts(Enchantment a, Enchantment b) {
        if (a.conflictsWith(b) || b.conflictsWith(a)) return true;
        CustomEnchant ca = plugin.getRegistry().getEnchant(a.getKey());
        CustomEnchant cb = plugin.getRegistry().getEnchant(b.getKey());
        return (ca != null && ca.conflictsWithVanilla(b)) || (cb != null && cb.conflictsWithVanilla(a));
    }
    private boolean customAllowed(int seed,int button,CustomEnchant custom,int level,TableOdds odds) {
        return odds.customAllowed(seed,button,custom.getKey().toString(),custom.getTier(),level);
    }
    private int levelFor(Enchantment enchant, int current, int cost,int seed,int button,TableOdds odds) {
        CustomEnchant custom = plugin.getRegistry().getEnchant(enchant.getKey());
        int limit = custom != null ? custom.getMaxLevel() : enchant.getMaxLevel();
        if (custom == null && plugin.getConfigManager().getVanillaLimitsConfig().getBoolean("enabled", true))
            limit = plugin.getConfigManager().getVanillaLimitsConfig().getInt("limits." + enchant.getKey().getKey(), limit);
        if (custom == null && plugin.getConfigManager().getConfig().getBoolean("enchanting_table.allow-overlevel", true)
                && cost >= 30 && limit > enchant.getMaxLevel()) {
            int maxCost=plugin.getConfigManager().getConfig().getInt("enchanting_table.max-level-cost",60);
            int extra=plugin.getConfigManager().getConfig().getInt("enchanting_table.max-extra-levels",1);
            int candidate=scaleLevel(current,enchant.getMaxLevel(),net.akabox.enhancedenchantbook.loot.RewardBooks.naturalCeiling(enchant.getMaxLevel(),limit,extra),cost,maxCost);
            if(candidate>enchant.getMaxLevel() && odds.overlevelAllowed(seed,button,enchant.getKey().getKey(),candidate-enchant.getMaxLevel())) current=candidate;
        }
        if(custom!=null) current=TableChances.customLevel(seed,button,enchant.getKey().hashCode(),Math.min(current,limit));
        return Math.max(1, Math.min(limit, current));
    }
    public static int scaleLevel(int current, int vanillaMax, int limit, int cost, int maxCost) {
        if (cost < 30 || limit <= vanillaMax) return Math.min(current, limit);
        double ratio = maxCost <= 30 ? 0 : Math.min(1, Math.max(0, (double) (cost - 30) / (maxCost - 30)));
        return Math.min(limit, Math.max(current, vanillaMax + (int) Math.round(ratio * (limit - vanillaMax))));
    }

    /** Reopening/reinserting must not reroll prices independently of the native offers. */
    public static int[] offerCosts(int seed, int bookshelves, int maxCost) {
        int shelves = Math.max(0, Math.min(128, bookshelves));
        int cap = Math.max(3, Math.min(255, maxCost));
        Random random = new Random(seed);
        int[] costs = new int[3];
        for (int slot = 0; slot < costs.length; slot++) {
            int base = random.nextInt(8) + 1 + shelves / 2 + random.nextInt(shelves + 1);
            int raw = switch (slot) {
                case 0 -> Math.max(1, base / 3);
                case 1 -> base * 2 / 3 + 1;
                default -> Math.max(base, shelves * 2);
            };
            costs[slot] = Math.min(cap - 2 + slot, Math.max(slot == 0 ? 1 : costs[slot - 1] + 1, raw));
        }
        return costs;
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
        if (item.getType() == Material.CROSSBOW) return Enchantment.QUICK_CHARGE;
        if (item.getType() == Material.BOW) return Enchantment.POWER;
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
