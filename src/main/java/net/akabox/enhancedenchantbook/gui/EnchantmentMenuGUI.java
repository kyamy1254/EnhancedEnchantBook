package net.akabox.enhancedenchantbook.gui;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.util.ItemBuilder;
import net.akabox.enhancedenchantbook.util.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * エンチャントカタログGUIブラウザ
 */
public class EnchantmentMenuGUI implements Listener {

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID, Object> navigation = new HashMap<>();

    public EnchantmentMenuGUI(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    public enum Category {
        ALL("gui-category-all", Material.NETHER_STAR),
        MINING("gui-category-mining", Material.DIAMOND_PICKAXE),
        FARMING("gui-category-farming", Material.DIAMOND_HOE),
        COMBAT("gui-category-combat", Material.DIAMOND_SWORD),
        RANGED("gui-category-ranged", Material.BOW),
        ARMOR("gui-category-armor", Material.DIAMOND_BOOTS);

        private final String nameKey;
        private final Material icon;

        Category(String nameKey, Material icon) {
            this.nameKey = nameKey;
            this.icon = icon;
        }

        public String getNameKey() {
            return nameKey;
        }

        public Material getIcon() {
            return icon;
        }
    }

    public static class GUIHolder implements InventoryHolder {
        private final Category category;
        private final int page;

        public GUIHolder(Category category, int page) {
            this.category = category;
            this.page = page;
        }

        public Category getCategory() {
            return category;
        }

        public int getPage() {
            return page;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public void open(Player player, Category category, int page) {
        String title = MessageUtils.colorize(plugin.getConfigManager().getMessage("gui-title"));
        Inventory inv = Bukkit.createInventory(new GUIHolder(category, page), 54, title);

        // 1. トップバー: カテゴリ切り替えボタン (0..5)
        Category[] categories = Category.values();
        for (int i = 0; i < categories.length; i++) {
            Category cat = categories[i];
            boolean selected = (cat == category);
            String catName = MessageUtils.colorize(plugin.getConfigManager().getMessage(cat.getNameKey()));

            ItemBuilder btn = new ItemBuilder(cat.getIcon())
                    .name((selected ? "&b&l▶ " : "&7") + catName)
                    .lore(selected ? "&a[選択中]" : "&eクリックして切り替え");

            inv.setItem(i, btn.build());
        }

        // 境界線ガラス (9..17)
        ItemStack border = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
        for (int i = 9; i < 18; i++) {
            inv.setItem(i, border);
        }

        // 2. エンチャント一覧アイテム配置 (18..44 -> 27スロット)
        List<CustomEnchant> filtered = getFilteredEnchants(category);
        int itemsPerPage = 27;
        int maxPages = Math.max(1, (int) Math.ceil((double) filtered.size() / itemsPerPage));
        int validPage = Math.max(1, Math.min(page, maxPages));

        int startIndex = (validPage - 1) * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, filtered.size());

        int slot = 18;
        for (int i = startIndex; i < endIndex; i++) {
            CustomEnchant enchant = filtered.get(i);
            ItemStack book = enchant.createBook(enchant.getMaxLevel());

            ItemBuilder displayItem = new ItemBuilder(book);
            displayItem.addLore(" ");
            displayItem.addLore(MessageUtils.colorize(plugin.getConfigManager().getMessage(player.hasPermission("enhancedenchantbook.admin") ? "gui-click-to-get" : "gui-view-only")));

            inv.setItem(slot++, displayItem.build());
        }

        // 3. ボトムバー: ページネーション (45..53)
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, border);
        }

        if (validPage > 1) {
            Map<String, String> p = new HashMap<>();
            p.put("page", String.valueOf(validPage - 1));
            p.put("max", String.valueOf(maxPages));
            inv.setItem(45, new ItemBuilder(Material.ARROW)
                    .name(MessageUtils.colorize(plugin.getConfigManager().getMessage("gui-prev-page"))
                            .replace("{page}", String.valueOf(validPage - 1))
                            .replace("{max}", String.valueOf(maxPages)))
                    .build());
        }

        if (validPage < maxPages) {
            inv.setItem(53, new ItemBuilder(Material.ARROW)
                    .name(MessageUtils.colorize(plugin.getConfigManager().getMessage("gui-next-page"))
                            .replace("{page}", String.valueOf(validPage + 1))
                            .replace("{max}", String.valueOf(maxPages)))
                    .build());
        }

        player.openInventory(inv);
        if (plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)) player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.0f);
    }

    private List<CustomEnchant> getFilteredEnchants(Category category) {
        List<CustomEnchant> all = new ArrayList<>(plugin.getRegistry().getEnabledEnchants());
        if (category == Category.ALL) {
            return all;
        }

        List<CustomEnchant> result = new ArrayList<>();
        for (CustomEnchant e : all) {
            String id = e.getId();
            switch (category) {
                case MINING -> {
                    if (id.equals("wide_mining") || id.equals("smelting_touch") || id.equals("telepathy") ||
                            id.equals("experience_boost") || id.equals("lumberjack")) {
                        result.add(e);
                    }
                }
                case FARMING -> {
                    if (id.equals("wide_harvesting") || id.equals("auto_plant") || id.equals("wide_mowing") ||
                            id.equals("wide_plowing")) {
                        result.add(e);
                    }
                }
                case COMBAT -> {
                    if (id.equals("bloodsucking") || id.equals("shield_of_thorn") || id.equals("deflection") ||
                            id.equals("soulbound")) {
                        result.add(e);
                    }
                }
                case RANGED -> {
                    if (id.equals("auto_shot") || id.equals("burst") || id.equals("bomb_shot") ||
                            id.equals("poison_shot") || id.equals("frozen_shot") || id.equals("harpoon_shot") || id.equals("trajectory_view") || id.equals("homing_shot")) {
                        result.add(e);
                    }
                }
                case ARMOR -> {
                    if (id.equals("agility") || id.equals("leaping") || id.equals("antigravity") ||
                            id.equals("anti_venom") || id.equals("night_vision")) {
                        result.add(e);
                    }
                }
            }
        }
        return result;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GUIHolder holder)) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= 54) return;

        // カテゴリ切り替え (0..5)
        Category[] categories = Category.values();
        if (rawSlot < categories.length) {
            queueOpen(player, event.getView().getTopInventory(), categories[rawSlot], 1);
            return;
        }

        // ページネーション (45: 前, 53: 次)
        if (rawSlot == 45 && holder.getPage() > 1) {
            queueOpen(player, event.getView().getTopInventory(), holder.getCategory(), holder.getPage() - 1);
            return;
        }

        if (rawSlot == 53) {
            List<CustomEnchant> list = getFilteredEnchants(holder.getCategory());
            int maxPages = Math.max(1, (int) Math.ceil((double) list.size() / 27));
            if (holder.getPage() < maxPages) {
                queueOpen(player, event.getView().getTopInventory(), holder.getCategory(), holder.getPage() + 1);
                return;
            }
        }

        // エンチャントアイテムクリック (18..44)
        if (rawSlot >= 18 && rawSlot <= 44) {
            if (!player.hasPermission("enhancedenchantbook.admin")) {
                MessageUtils.sendMessage(plugin, player, "no-permission");
                return;
            }
            ItemStack clicked = event.getCurrentItem();
            if (clicked != null && clicked.getType() == Material.ENCHANTED_BOOK) {
                Map<CustomEnchant, Integer> map = plugin.getRegistry().getEnchantsOnItem(clicked);
                if (!map.isEmpty()) {
                    Map.Entry<CustomEnchant, Integer> entry = map.entrySet().iterator().next();
                    CustomEnchant enchant = entry.getKey();
                    int level = entry.getValue();

                    ItemStack book = enchant.createBook(level);
                    for (ItemStack leftover : player.getInventory().addItem(book).values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                    }
                    if (plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)) player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.2f);

                    Map<String, String> p = new HashMap<>();
                    p.put("enchant", enchant.getName(plugin.getConfigManager().getLanguage()));
                    p.put("level", String.valueOf(level));
                    MessageUtils.sendMessage(plugin, player, "book-received", p);
                }
            }
        }
    }

    private void queueOpen(Player player, Inventory original, Category category, int page) {
        Object token = new Object();
        navigation.put(player.getUniqueId(),token);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!navigation.remove(player.getUniqueId(),token)) return;
            if (player.isOnline() && player.getOpenInventory().getTopInventory() == original)
                open(player,category,page);
        });
    }

    @EventHandler
    public void onClose(org.bukkit.event.inventory.InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof GUIHolder)
            navigation.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        navigation.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof GUIHolder
                && event.getRawSlots().stream().anyMatch(slot -> slot < event.getView().getTopInventory().getSize())) {
            event.setCancelled(true);
        }
    }
}
