package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.util.ItemBuilder;
import net.akabox.enhancedenchantbook.util.RomanNumerals;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * カスタムエンチャントの基底クラス
 */
public abstract class CustomEnchant {

    protected final EnhancedEnchantBookPlugin plugin;
    protected final String id;
    protected final NamespacedKey key;
    protected final String nameJa;
    protected final String nameEn;
    protected final String descriptionJa;
    protected final String descriptionEn;
    protected final int maxLevel;
    protected final EnchantmentTier tier;
    protected final Set<String> conflicts = new HashSet<>();

    public CustomEnchant(EnhancedEnchantBookPlugin plugin, String id, String nameJa, String nameEn,
                         String descriptionJa, String descriptionEn, int maxLevel, EnchantmentTier tier) {
        this.plugin = plugin;
        this.id = id;
        this.key = new NamespacedKey(plugin, id);
        this.nameJa = nameJa;
        this.nameEn = nameEn;
        this.descriptionJa = descriptionJa;
        this.descriptionEn = descriptionEn;
        this.maxLevel = maxLevel;
        this.tier = tier;
    }

    public String getId() {
        return id;
    }

    public NamespacedKey getKey() {
        return key;
    }

    public String getName(String lang) {
        return "ja".equalsIgnoreCase(lang) ? nameJa : nameEn;
    }

    public String getDescription(String lang) {
        return "ja".equalsIgnoreCase(lang) ? descriptionJa : descriptionEn;
    }

    public int getMaxLevel() {
        return plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments." + id + ".max-level", maxLevel);
    }

    public EnchantmentTier getTier() {
        String tierStr = plugin.getConfigManager().getEnchantmentsConfig().getString("enchantments." + id + ".tier", tier.name());
        try {
            return EnchantmentTier.valueOf(tierStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            return tier;
        }
    }

    public boolean isEnabled() {
        return plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments." + id + ".enabled", true);
    }

    public Set<String> getConflicts() {
        return Collections.unmodifiableSet(conflicts);
    }

    public void addConflict(String enchantId) {
        this.conflicts.add(enchantId.toLowerCase());
    }

    /**
     * 指定アイテムにこのエンチャントが付与可能か判定
     */
    public abstract boolean canEnchantItem(ItemStack item);

    /**
     * 該当アイテムのエンチャントレベルを取得 (PDCまたはバニラエンチャント)
     */
    public int getLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        ItemMeta meta = item.getItemMeta();

        // 1. PDC からの取得
        Integer pdcLevel = meta.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        if (pdcLevel != null && pdcLevel > 0) {
            return pdcLevel;
        }

        // 2. 旧RPPacksキー ("rppacks:id") からの取得互換
        NamespacedKey legacyKey = new NamespacedKey("rppacks", id);
        Integer legacyPdcLevel = meta.getPersistentDataContainer().get(legacyKey, PersistentDataType.INTEGER);
        if (legacyPdcLevel != null && legacyPdcLevel > 0) {
            return legacyPdcLevel;
        }

        // 3. バニラデータパック登録エンチャントからの取得 (1.21+ Datapack)
        Enchantment bukkitEnchant = Enchantment.getByKey(key);
        if (bukkitEnchant != null) {
            if (meta instanceof EnchantmentStorageMeta storageMeta) {
                if (storageMeta.hasStoredEnchant(bukkitEnchant)) {
                    return storageMeta.getStoredEnchantLevel(bukkitEnchant);
                }
            } else if (meta.hasEnchant(bukkitEnchant)) {
                return meta.getEnchantLevel(bukkitEnchant);
            }
        }

        // 旧RPPacksデータパックキーからの取得
        Enchantment legacyBukkitEnchant = Enchantment.getByKey(legacyKey);
        if (legacyBukkitEnchant != null) {
            if (meta instanceof EnchantmentStorageMeta storageMeta) {
                if (storageMeta.hasStoredEnchant(legacyBukkitEnchant)) {
                    return storageMeta.getStoredEnchantLevel(legacyBukkitEnchant);
                }
            } else if (meta.hasEnchant(legacyBukkitEnchant)) {
                return meta.getEnchantLevel(legacyBukkitEnchant);
            }
        }

        return 0;
    }

    /**
     * アイテムにこのエンチャントを付与
     */
    public void applyToItem(ItemStack item, int level) {
        if (item == null || level <= 0) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        // PDCへの登録
        meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, level);

        // バニラデータパックエンチャントが存在する場合はそちらも付与
        Enchantment bukkitEnchant = Enchantment.getByKey(key);
        if (bukkitEnchant != null) {
            if (meta instanceof EnchantmentStorageMeta storageMeta) {
                storageMeta.addStoredEnchant(bukkitEnchant, level, true);
            } else {
                meta.addEnchant(bukkitEnchant, level, true);
            }
        }

        item.setItemMeta(meta);
    }

    /**
     * アイテムからこのエンチャントを削除
     */
    public void removeFromItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();

        meta.getPersistentDataContainer().remove(key);
        meta.getPersistentDataContainer().remove(new NamespacedKey("rppacks", id));

        Enchantment bukkitEnchant = Enchantment.getByKey(key);
        if (bukkitEnchant != null) {
            if (meta instanceof EnchantmentStorageMeta storageMeta) {
                storageMeta.removeStoredEnchant(bukkitEnchant);
            } else {
                meta.removeEnchant(bukkitEnchant);
            }
        }

        item.setItemMeta(meta);
    }

    /**
     * 指定レベルのエンチャント本アイテムスタックを生成
     */
    public ItemStack createBook(int level) {
        int validLevel = Math.max(1, Math.min(level, getMaxLevel()));
        String lang = plugin.getConfigManager().getLanguage();
        String name = getName(lang);
        String roman = RomanNumerals.toRoman(validLevel);
        EnchantmentTier currentTier = getTier();

        ItemBuilder builder = new ItemBuilder(Material.ENCHANTED_BOOK)
                .name(currentTier.getColor() + "エンチャント本: " + name + " " + roman)
                .pdc(key, PersistentDataType.INTEGER, validLevel)
                .pdc(new NamespacedKey(plugin, "custom_book"), PersistentDataType.BYTE, (byte) 1);

        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "レア度: " + currentTier.getColor() + currentTier.getDisplayName(lang));
        lore.add(ChatColor.DARK_GRAY + "------------------------");
        lore.add(ChatColor.YELLOW + getDescription(lang));
        lore.add(ChatColor.DARK_GRAY + "------------------------");
        lore.add(ChatColor.GRAY + "金床で対応装備と合成可能です");

        builder.lore(lore);

        ItemStack book = builder.build();

        // 1.21 データパックのStoredEnchantも付与（可能であれば）
        Enchantment bukkitEnchant = Enchantment.getByKey(key);
        if (bukkitEnchant != null && book.getItemMeta() instanceof EnchantmentStorageMeta storageMeta) {
            storageMeta.addStoredEnchant(bukkitEnchant, validLevel, true);
            book.setItemMeta(storageMeta);
        }

        return book;
    }
}
