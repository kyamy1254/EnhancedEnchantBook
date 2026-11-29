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
        return vanilla != null && "minecraft".equals(vanilla.getKey().getNamespace())
                && vanillaConflicts.contains(vanilla.getKey().getKey());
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

    public static String getTargetItemDescription(String id, String lang) {
        boolean isJa = "ja".equalsIgnoreCase(lang);
        return switch (id) {
            case "wide_mining" -> isJa ? "適用対象: ツルハシ, シャベル" : "Applicable: Pickaxe, Shovel";
            case "smelting_touch" -> isJa ? "適用対象: ツルハシ" : "Applicable: Pickaxe";
            case "telepathy", "experience_boost" -> isJa ? "適用対象: 全ツール, 武器, 弓" : "Applicable: Tools, Weapons, Bows";
            case "lumberjack" -> isJa ? "適用対象: 斧" : "Applicable: Axe";
            case "wide_harvesting", "auto_plant", "wide_mowing", "wide_plowing" -> isJa ? "適用対象: クワ" : "Applicable: Hoe";
            case "bloodsucking" -> isJa ? "適用対象: 剣, 斧" : "Applicable: Sword, Axe";
            case "shield_of_thorn" -> isJa ? "適用対象: 盾" : "Applicable: Shield";
            case "deflection" -> isJa ? "適用対象: チェストプレート, 盾" : "Applicable: Chestplate, Shield";
            case "anti_venom" -> isJa ? "適用対象: チェストプレート" : "Applicable: Chestplate";
            case "agility", "antigravity" -> isJa ? "適用対象: ブーツ" : "Applicable: Boots";
            case "leaping" -> isJa ? "適用対象: ブーツ" : "Applicable: Boots";
            case "night_vision" -> isJa ? "適用対象: ヘルメット" : "Applicable: Helmet";
            case "auto_shot", "grappler" -> isJa ? "適用対象: クロスボウ" : "Applicable: Crossbow";
            case "homing_shot" -> isJa ? "適用対象: 弓" : "Applicable: Bow";
            case "trajectory_view", "burst", "bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot" -> isJa ? "適用対象: 弓, クロスボウ" : "Applicable: Bow, Crossbow";
            case "executioner" -> isJa ? "適用対象: 剣, 斧" : "Applicable: Sword, Axe";
            case "supercharge" -> isJa ? "適用対象: 弓" : "Applicable: Bow";
            case "recoil" -> isJa ? "適用対象: 弓, クロスボウ" : "Applicable: Bow, Crossbow";
            case "levitation_arrow" -> isJa ? "適用対象: 弓, クロスボウ" : "Applicable: Bow, Crossbow";
            case "soulbound" -> isJa ? "適用対象: 道具・武器・防具（盾・エリトラ含む）" : "Applicable: Tools, Weapons and Armor (including Shields and Elytra)";
            default -> isJa ? "適用対象: 装備アイテム" : "Applicable: Equipment";
        };
    }
}
