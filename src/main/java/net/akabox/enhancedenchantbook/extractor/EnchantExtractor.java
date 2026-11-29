package net.akabox.enhancedenchantbook.extractor;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.util.MessageUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 装備品からエンチャントを本に抽出・分離するシステム
 */
public class EnchantExtractor {

    private final EnhancedEnchantBookPlugin plugin;

    public EnchantExtractor(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    /** 抽出するエンチャント数に応じた必要本数を返す。 */
    public static int requiredBooks(int enchantCount) {
        return Math.max(1, enchantCount);
    }

    /** 抽出後に空のエンチャント本が残らないよう通常の本へ変換すべきか判定する。 */
    public static boolean shouldConvertSourceToPlainBook(Material sourceType) {
        return sourceType == Material.ENCHANTED_BOOK;
    }

    /**
     * メインハンドの装備からオフハンドの本へエンチャントを抽出
     */
    public boolean extract(Player player) {
        if (!plugin.getConfigManager().getConfig().getBoolean("extractor.enabled", true)) {
            return false;
        }

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        ItemStack offHand = player.getInventory().getItemInOffHand();

        if (mainHand.getType().isAir()) {
            MessageUtils.sendMessage(plugin, player, "extract-no-enchants");
            return false;
        }

        if (offHand.getType() != Material.BOOK) {
            MessageUtils.sendMessage(plugin, player, "extract-no-empty-book");
            return false;
        }

        Map<CustomEnchant, Integer> customEnchants = plugin.getRegistry().getEnchantsOnItem(mainHand);
        ItemMeta sourceMeta = mainHand.getItemMeta();
        Map<Enchantment, Integer> vanillaEnchants = new HashMap<>(sourceMeta instanceof EnchantmentStorageMeta stored
                ? stored.getStoredEnchants() : mainHand.getEnchantments());
        vanillaEnchants.keySet().removeIf(enchant -> plugin.getRegistry().getEnchant(enchant.getKey()) != null);

        int enchantCount = customEnchants.size() + vanillaEnchants.size();
        if (enchantCount == 0) {
            MessageUtils.sendMessage(plugin, player, "extract-no-enchants");
            return false;
        }

        int neededBooks = requiredBooks(enchantCount);
        boolean creative = player.getGameMode() == org.bukkit.GameMode.CREATIVE;
        if (!creative && offHand.getAmount() < neededBooks) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("count", String.valueOf(neededBooks));
            MessageUtils.sendMessage(plugin, player, "extract-not-enough-books", placeholders);
            return false;
        }

        // コスト計算
        int costPerLevel = plugin.getConfigManager().getConfig().getInt("extractor.cost-per-enchant-level", 2);
        int totalLevels = 0;
        for (int lvl : customEnchants.values()) totalLevels += lvl;
        for (int lvl : vanillaEnchants.values()) totalLevels += lvl;

        int requiredCost = Math.max(1, totalLevels * costPerLevel);

        if (!creative && player.getLevel() < requiredCost) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("cost", String.valueOf(requiredCost));
            MessageUtils.sendMessage(plugin, player, "extract-not-enough-exp", placeholders);
            return false;
        }

        // オフハンドの空白本を必要冊数分消費（クリエイティブ以外）
        if (!creative) {
            int remaining = offHand.getAmount() - neededBooks;
            if (remaining > 0) {
                offHand.setAmount(remaining);
            } else {
                player.getInventory().setItemInOffHand(null);
            }
        }

        // エンチャント本の生成
        List<ItemStack> generatedBooks = new ArrayList<>();

        for (Map.Entry<CustomEnchant, Integer> entry : customEnchants.entrySet()) {
            ItemStack book = entry.getKey().createBook(entry.getValue());
            generatedBooks.add(book);
            entry.getKey().removeFromItem(mainHand);
        }

        for (Map.Entry<Enchantment, Integer> entry : vanillaEnchants.entrySet()) {
            ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
            ItemMeta meta = book.getItemMeta();
            if (meta instanceof EnchantmentStorageMeta storageMeta) {
                storageMeta.addStoredEnchant(entry.getKey(), entry.getValue(), true);
                book.setItemMeta(storageMeta);
            }
            generatedBooks.add(book);
            if (mainHand.getItemMeta() instanceof EnchantmentStorageMeta stored) {
                stored.removeStoredEnchant(entry.getKey());
                mainHand.setItemMeta(stored);
            } else {
                mainHand.removeEnchantment(entry.getKey());
            }
        }

        if (!plugin.getConfigManager().getConfig().getBoolean("extractor.preserve-item", true)) {
            player.getInventory().setItemInMainHand(null);
        } else if (shouldConvertSourceToPlainBook(mainHand.getType())) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.BOOK, Math.max(1, mainHand.getAmount())));
        }

        // 経験値消費
        if (!creative) {
            player.setLevel(player.getLevel() - requiredCost);
        }

        // 本の付与
        for (ItemStack book : generatedBooks) {
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(book);
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }

        if (plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)) player.playSound(player.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 1.0f, 1.2f);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("count", String.valueOf(generatedBooks.size()));
        placeholders.put("cost", String.valueOf(requiredCost));
        MessageUtils.sendMessage(plugin, player, "extract-success", placeholders);

        return true;
    }
}
