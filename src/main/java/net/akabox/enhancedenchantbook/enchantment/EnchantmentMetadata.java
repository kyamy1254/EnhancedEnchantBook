package net.akabox.enhancedenchantbook.enchantment;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 全カスタムエンチャントのカテゴリ・データパックタグ・適用対象説明を集約管理する単一ソース定義
 */
public final class EnchantmentMetadata {

    public record Entry(
            String id,
            EnchantmentCategory category,
            String supportedItemTag,
            String targetJa,
            String targetEn
    ) {}

    private static final String DEFAULT_TAG = "#minecraft:enchantable/durability";
    private static final String DEFAULT_TARGET_JA = "適用対象: 装備アイテム";
    private static final String DEFAULT_TARGET_EN = "Applicable: Equipment";

    private static final Map<String, Entry> ENTRIES;

    static {
        Map<String, Entry> map = new LinkedHashMap<>();

        // 採掘・採取・林業系 (MINING)
        register(map, "wide_mining", EnchantmentCategory.MINING, "#enhancedenchantbook:pickaxes_and_shovels",
                "適用対象: ツルハシ, シャベル", "Applicable: Pickaxe, Shovel");
        register(map, "vein_mining", EnchantmentCategory.MINING, "#minecraft:pickaxes",
                "適用対象: ツルハシ", "Applicable: Pickaxe");
        register(map, "smelting_touch", EnchantmentCategory.MINING, "#enhancedenchantbook:smelting_tools",
                "適用対象: ツルハシ", "Applicable: Pickaxe");
        register(map, "telepathy", EnchantmentCategory.MINING, "#enhancedenchantbook:tools_and_weapons",
                "適用対象: 全ツール, 武器, 弓", "Applicable: Tools, Weapons, Bows");
        register(map, "experience_boost", EnchantmentCategory.MINING, "#enhancedenchantbook:tools_and_weapons",
                "適用対象: 全ツール, 武器, 弓", "Applicable: Tools, Weapons, Bows");
        register(map, "lumberjack", EnchantmentCategory.MINING, "#minecraft:axes",
                "適用対象: 斧", "Applicable: Axe");

        // 農業・栽培系 (FARMING)
        register(map, "wide_harvesting", EnchantmentCategory.FARMING, "#minecraft:hoes",
                "適用対象: クワ", "Applicable: Hoe");
        register(map, "auto_plant", EnchantmentCategory.FARMING, "#minecraft:hoes",
                "適用対象: クワ", "Applicable: Hoe");
        register(map, "wide_mowing", EnchantmentCategory.FARMING, "#enhancedenchantbook:mowing_tools",
                "適用対象: クワ", "Applicable: Hoe");
        register(map, "wide_plowing", EnchantmentCategory.FARMING, "#minecraft:hoes",
                "適用対象: クワ", "Applicable: Hoe");

        // 近接戦闘・防御系 (COMBAT)
        register(map, "bloodsucking", EnchantmentCategory.COMBAT, "#enhancedenchantbook:swords_and_axes",
                "適用対象: 剣, 斧", "Applicable: Sword, Axe");
        register(map, "shield_of_thorn", EnchantmentCategory.COMBAT, "#enhancedenchantbook:shields",
                "適用対象: 盾", "Applicable: Shield");
        register(map, "deflection", EnchantmentCategory.COMBAT, "#minecraft:chest_armor",
                "適用対象: チェストプレート", "Applicable: Chestplate");
        register(map, "reflection", EnchantmentCategory.COMBAT, "#enhancedenchantbook:shields",
                "適用対象: 盾", "Applicable: Shield");
        register(map, "light_shield", EnchantmentCategory.COMBAT, "#enhancedenchantbook:shields",
                "適用対象: 盾", "Applicable: Shield");
        register(map, "soulbound", EnchantmentCategory.COMBAT, "#enhancedenchantbook:soulbound_equipment",
                "適用対象: 道具・武器・防具（盾・エリトラ含む）", "Applicable: Tools, Weapons and Armor (including Shields and Elytra)");
        register(map, "executioner", EnchantmentCategory.COMBAT, "#enhancedenchantbook:swords_and_axes",
                "適用対象: 剣, 斧", "Applicable: Sword, Axe");

        // 遠隔射撃系 (RANGED)
        register(map, "auto_shot", EnchantmentCategory.RANGED, "#minecraft:enchantable/crossbow",
                "適用対象: クロスボウ", "Applicable: Crossbow");
        register(map, "burst", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "bomb_shot", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "poison_shot", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "frozen_shot", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "harpoon_shot", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "trajectory_view", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "homing_shot", EnchantmentCategory.RANGED, "#minecraft:enchantable/bow",
                "適用対象: 弓", "Applicable: Bow");
        register(map, "supercharge", EnchantmentCategory.RANGED, "#minecraft:enchantable/bow",
                "適用対象: 弓", "Applicable: Bow");
        register(map, "recoil", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "levitation_arrow", EnchantmentCategory.RANGED, "#enhancedenchantbook:ranged_weapons",
                "適用対象: 弓, クロスボウ", "Applicable: Bow, Crossbow");
        register(map, "grappler", EnchantmentCategory.RANGED, "#minecraft:enchantable/crossbow",
                "適用対象: クロスボウ", "Applicable: Crossbow");
        register(map, "overload", EnchantmentCategory.RANGED, "#minecraft:enchantable/crossbow",
                "適用対象: クロスボウ", "Applicable: Crossbow");

        // 防具・機動力系 (ARMOR)
        register(map, "agility", EnchantmentCategory.ARMOR, "#minecraft:foot_armor",
                "適用対象: ブーツ", "Applicable: Boots");
        register(map, "leaping", EnchantmentCategory.ARMOR, "#enhancedenchantbook:leaping_armor",
                "適用対象: ブーツ", "Applicable: Boots");
        register(map, "antigravity", EnchantmentCategory.ARMOR, "#minecraft:foot_armor",
                "適用対象: ブーツ", "Applicable: Boots");
        register(map, "anti_venom", EnchantmentCategory.ARMOR, "#minecraft:chest_armor",
                "適用対象: チェストプレート", "Applicable: Chestplate");
        register(map, "night_vision", EnchantmentCategory.ARMOR, "#minecraft:head_armor",
                "適用対象: ヘルメット", "Applicable: Helmet");
        register(map, "flight", EnchantmentCategory.ARMOR, "#minecraft:foot_armor",
                "適用対象: ブーツ", "Applicable: Boots");
        register(map, "health_boost", EnchantmentCategory.ARMOR, "#minecraft:chest_armor",
                "適用対象: チェストプレート", "Applicable: Chestplate");
        register(map, "acrobatics", EnchantmentCategory.ARMOR, "#minecraft:foot_armor",
                "適用対象: ブーツ", "Applicable: Boots");

        ENTRIES = Collections.unmodifiableMap(map);
    }

    private EnchantmentMetadata() {}

    private static void register(Map<String, Entry> map, String id, EnchantmentCategory category,
                                 String supportedItemTag, String targetJa, String targetEn) {
        map.put(id, new Entry(id, category, supportedItemTag, targetJa, targetEn));
    }

    /** 指定IDのメタデータ定義を返す。未登録の場合は null。 */
    public static Entry get(String id) {
        return id == null ? null : ENTRIES.get(id);
    }

    /** メタデータに登録されている全エンチャントID集合を返す。 */
    public static Set<String> allIds() {
        return ENTRIES.keySet();
    }

    /** データパックの supported_items / primary_items タグを返す。 */
    public static String supportedItemTag(String id) {
        Entry entry = get(id);
        return entry != null ? entry.supportedItemTag() : DEFAULT_TAG;
    }

    /** 日英の適用対象説明文を返す。 */
    public static String targetDescription(String id, String lang) {
        boolean isJa = "ja".equalsIgnoreCase(lang);
        Entry entry = get(id);
        if (entry == null) {
            return isJa ? DEFAULT_TARGET_JA : DEFAULT_TARGET_EN;
        }
        return isJa ? entry.targetJa() : entry.targetEn();
    }

    /** 指定IDの論理カテゴリを返す。 */
    public static EnchantmentCategory categoryOf(String id) {
        Entry entry = get(id);
        return entry != null ? entry.category() : null;
    }
}
