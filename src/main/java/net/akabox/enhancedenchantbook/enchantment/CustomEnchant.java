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

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * カスタムエンチャントの基底クラス
 */
public abstract class CustomEnchant {

    public static final String NAMESPACE = "enhancedenchantbook";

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
    protected final Set<String> vanillaConflicts = new HashSet<>();

    public CustomEnchant(EnhancedEnchantBookPlugin plugin, String id, String nameJa, String nameEn,
                         String descriptionJa, String descriptionEn, int maxLevel, EnchantmentTier tier) {
        this.plugin = plugin;
        this.id = id;
        this.key = new NamespacedKey(NAMESPACE, id);
        this.nameJa = nameJa;
        this.nameEn = nameEn;
        this.descriptionJa = descriptionJa;
        this.descriptionEn = descriptionEn;
        this.maxLevel = maxLevel;
        this.tier = tier;
        this.conflicts.addAll(RangedConflicts.forEnchant(id));
        this.vanillaConflicts.addAll(RangedConflicts.vanillaForEnchant(id));
    }

    public String getId() {
        return id;
    }

    public NamespacedKey getKey() {
        return key;
    }

    public String getName(String lang) {
        if ("ja".equalsIgnoreCase(lang) && plugin != null && plugin.getConfigManager() != null)
            return plugin.getConfigManager().getEnchantmentsConfig().getString("enchantments." + id + ".name", nameJa);
        return "ja".equalsIgnoreCase(lang) ? nameJa : nameEn;
    }

    public String getDescription(String lang) {
        return "ja".equalsIgnoreCase(lang) ? descriptionJa : descriptionEn;
    }

    public int getMaxLevel() {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return maxLevel;
        }
        return Math.max(1, Math.min(255, plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments." + id + ".max-level", maxLevel)));
    }

    public EnchantmentTier getTier() {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return tier;
        }
        String tierStr = plugin.getConfigManager().getEnchantmentsConfig().getString("enchantments." + id + ".tier", tier.name());
        try {
            return EnchantmentTier.valueOf(tierStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            return tier;
        }
    }

    public boolean isEnabled() {
        if (plugin == null || plugin.getConfigManager() == null || plugin.getConfigManager().getEnchantmentsConfig() == null) {
            return true;
        }
        return plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments." + id + ".enabled", true);
    }

    public Set<String> getConflicts() {
        return Collections.unmodifiableSet(conflicts);
    }

    /** 競合するバニラエンチャントID（minecraft名前空間キー）の一覧を返す。 */
    public Set<String> getVanillaConflicts() {
        return Collections.unmodifiableSet(vanillaConflicts);
    }

    /** 指定されたバニラエンチャントと競合するか判定する。 */
    public boolean conflictsWithVanilla(Enchantment vanilla) {
        return vanilla != null && conflictsWithVanillaKey(vanilla.getKey());
    }

    /** 指定されたバニラエンチャントキーと競合するか判定する。 */
    public boolean conflictsWithVanillaKey(NamespacedKey vanillaKey) {
        return vanillaKey != null && "minecraft".equals(vanillaKey.getNamespace())
                && vanillaConflicts.contains(vanillaKey.getKey());
    }

    public void addConflict(String enchantId) {
        this.conflicts.add(enchantId.toLowerCase());
    }

    public boolean conflictsWith(CustomEnchant other) {
        return !id.equals(other.id) && (getConflicts().contains(other.id) || other.getConflicts().contains(id));
    }

    /**
     * 指定アイテムにこのエンチャントが付与可能か判定
     */
    public boolean canEnchantItem(ItemStack item) {
        if (item == null) return false;
        return canEnchantMaterial(item.getType());
    }

    /**
     * 指定マテリアルにこのエンチャントが付与可能か判定
     */
    public abstract boolean canEnchantMaterial(Material material);

    /** Native components are authoritative, including anvil and grindstone changes. */
    public int getLevel(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        ItemMeta meta = item.getItemMeta();
        Enchantment nativeEnchant = Enchantment.getByKey(key);
        int nativeLevel = nativeEnchant == null ? 0 : meta instanceof EnchantmentStorageMeta stored
                ? stored.getStoredEnchantLevel(nativeEnchant) : meta.getEnchantLevel(nativeEnchant);
        return Math.max(0, Math.min(255, nativeLevel));
    }

    /** Write native item/book components and discard the redundant cached level. */
    private void setLevel(ItemMeta meta, int level) {
        meta.getPersistentDataContainer().remove(key);
        Enchantment nativeEnchant = Enchantment.getByKey(key);
        if (nativeEnchant == null) return;
        if (meta instanceof EnchantmentStorageMeta stored) {
            if (level > 0) stored.addStoredEnchant(nativeEnchant, level, true);
            else stored.removeStoredEnchant(nativeEnchant);
        } else {
            if (level > 0) meta.addEnchant(nativeEnchant, level, true);
            else meta.removeEnchant(nativeEnchant);
        }
    }

    public void applyToItem(ItemStack item, int level) {
        if (item == null || level <= 0) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        setLevel(meta, Math.min(255, level));
        item.setItemMeta(meta);
    }

    public void removeFromItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        setLevel(meta, 0);
        item.setItemMeta(meta);
    }

    /** Native stored-enchantment book; no custom lore. */
    public ItemStack createBook(int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = book.getItemMeta();
        if (meta != null) {
            setLevel(meta, Math.max(1, Math.min(level, getMaxLevel())));
            book.setItemMeta(meta);
        }
        return book;
    }

    /** エンチャントの論理カテゴリを返す。 */
    public EnchantmentCategory getCategory() {
        return EnchantmentMetadata.categoryOf(id);
    }

    /** データパックの supported_items タグを返す。 */
    public String getSupportedItemTag() {
        return EnchantmentMetadata.supportedItemTag(id);
    }

    public static String getTargetItemDescription(String id, String lang) {
        return EnchantmentMetadata.targetDescription(id, lang);
    }
}
