package net.akabox.enhancedenchantbook.anvil;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.util.RomanNumerals;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * カスタムエンチャントおよび限界突破バニラエンチャントの Lore レンダラー
 */
public class LoreEnchantRenderer {

    private final EnhancedEnchantBookPlugin plugin;
    private static final Map<String, String> VANILLA_NAME_JA = new HashMap<>();

    static {
        VANILLA_NAME_JA.put("sharpness", "鋭さ");
        VANILLA_NAME_JA.put("smite", "アンデッド特効");
        VANILLA_NAME_JA.put("bane_of_arthropods", "虫特効");
        VANILLA_NAME_JA.put("knockback", "ノックバック");
        VANILLA_NAME_JA.put("fire_aspect", "火属性");
        VANILLA_NAME_JA.put("looting", "ドロップ増加");
        VANILLA_NAME_JA.put("sweeping_edge", "範囲ダメージ増加");
        VANILLA_NAME_JA.put("efficiency", "効率強化");
        VANILLA_NAME_JA.put("silk_touch", "シルクタッチ");
        VANILLA_NAME_JA.put("unbreaking", "耐久力");
        VANILLA_NAME_JA.put("fortune", "幸運");
        VANILLA_NAME_JA.put("power", "射撃ダメージ増加");
        VANILLA_NAME_JA.put("punch", "衝撃");
        VANILLA_NAME_JA.put("flame", "火炎");
        VANILLA_NAME_JA.put("infinity", "無限");
        VANILLA_NAME_JA.put("luck_of_the_sea", "宝釣り");
        VANILLA_NAME_JA.put("lure", "入れ食い");
        VANILLA_NAME_JA.put("loyalty", "忠誠");
        VANILLA_NAME_JA.put("impaling", "水性特効");
        VANILLA_NAME_JA.put("riptide", "激流");
        VANILLA_NAME_JA.put("channeling", "召雷");
        VANILLA_NAME_JA.put("multishot", "拡散");
        VANILLA_NAME_JA.put("quick_charge", "高速装填");
        VANILLA_NAME_JA.put("piercing", "貫通");
        VANILLA_NAME_JA.put("mending", "修繕");
        VANILLA_NAME_JA.put("protection", "ダメージ軽減");
        VANILLA_NAME_JA.put("fire_protection", "火炎耐性");
        VANILLA_NAME_JA.put("feather_falling", "落下耐性");
        VANILLA_NAME_JA.put("blast_protection", "爆発耐性");
        VANILLA_NAME_JA.put("projectile_protection", "飛び道具耐性");
        VANILLA_NAME_JA.put("respiration", "水中呼吸");
        VANILLA_NAME_JA.put("aqua_affinity", "水中採掘");
        VANILLA_NAME_JA.put("thorns", "棘の鎧");
        VANILLA_NAME_JA.put("depth_strider", "水中移動");
        VANILLA_NAME_JA.put("soul_speed", "ソウルスピード");
        VANILLA_NAME_JA.put("swift_sneak", "スニーク速度上昇");
        VANILLA_NAME_JA.put("density", "密度");
        VANILLA_NAME_JA.put("breach", "突破");
        VANILLA_NAME_JA.put("wind_burst", "ウィンドバースト");
    }

    public LoreEnchantRenderer(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * アイテムのエンチャントLoreを最新の状態に更新
     */
    public void updateLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        List<String> lore = meta.getLore();
        if (lore == null) {
            lore = new ArrayList<>();
        }

        // 1. 既存のカスタムエンチャント関連のLore行を徹底的にクリーニング
        cleanCustomLore(lore);

        String lang = plugin.getConfigManager().getLanguage();
        List<String> enchantLines = new ArrayList<>();

        // 2. 限界突破バニラエンチャントのみLoreに描画 (鋭さ VI など)
        String displayColor = ChatColor.translateAlternateColorCodes('&',
                plugin.getConfigManager().getVanillaLimitsConfig().getString("display-color", "&9"));

        for (Map.Entry<Enchantment, Integer> entry : meta.getEnchants().entrySet()) {
            Enchantment ench = entry.getKey();
            int level = entry.getValue();
            int maxVanilla = ench.getMaxLevel();

            if (level > maxVanilla) {
                String keyName = ench.getKey().getKey().toLowerCase();
                String name = "ja".equalsIgnoreCase(lang) ?
                        VANILLA_NAME_JA.getOrDefault(keyName, formatEnchantKey(keyName)) :
                        formatEnchantKey(keyName);
                String roman = RomanNumerals.toRoman(level);
                enchantLines.add(displayColor + name + " " + roman + "§x§e§e§b");
            }
        }

        // 3. エンチャント本（ENCHANTED_BOOK）の場合のみ説明・対象・TierをLoreに追加
        if (item.getType() == Material.ENCHANTED_BOOK) {
            Map<CustomEnchant, Integer> customEnchants = plugin.getRegistry().getEnchantsOnItem(item);
            for (Map.Entry<CustomEnchant, Integer> entry : customEnchants.entrySet()) {
                CustomEnchant custom = entry.getKey();
                ChatColor tierColor = custom.getTier().getColor();

                enchantLines.add(ChatColor.DARK_GRAY + CustomEnchant.getTargetItemDescription(custom.getId(), lang) + "§x§e§e§b");
                enchantLines.add("§x§e§e§b");
                enchantLines.add(ChatColor.GRAY + custom.getDescription(lang) + "§x§e§e§b");
                enchantLines.add("§x§e§e§b");
                enchantLines.add(ChatColor.DARK_GRAY + "[" + tierColor + custom.getTier().getDisplayName(lang) + ChatColor.DARK_GRAY + "]" + "§x§e§e§b");
            }
        }

        if (!enchantLines.isEmpty()) {
            lore.addAll(0, enchantLines);
        }

        meta.setLore(lore.isEmpty() ? null : lore);
        item.setItemMeta(meta);
    }

    private void cleanCustomLore(List<String> lore) {
        if (lore == null || lore.isEmpty()) return;

        Set<String> customNames = new HashSet<>();
        Set<String> customDescriptions = new HashSet<>();
        for (CustomEnchant ce : plugin.getRegistry().getAllEnchants()) {
            customNames.add(ChatColor.stripColor(ce.getName("ja")).toLowerCase());
            customNames.add(ChatColor.stripColor(ce.getName("en")).toLowerCase());
            customDescriptions.add(ChatColor.stripColor(ce.getDescription("ja")));
            customDescriptions.add(ChatColor.stripColor(ce.getDescription("en")));
        }

        lore.removeIf(line -> {
            if (line == null) return true;
            if (line.contains("§x§e§e§b") || line.startsWith("§7[EEB]") || line.startsWith("§9[EEB]")) {
                return true;
            }
            String stripped = ChatColor.stripColor(line).trim();
            if (stripped.isEmpty()) {
                return false;
            }

            if (stripped.startsWith("適用対象:") || stripped.startsWith("Applicable:") ||
                    stripped.startsWith("[コモン]") || stripped.startsWith("[アンコモン]") ||
                    stripped.startsWith("[レア]") || stripped.startsWith("[エピック]") ||
                    stripped.startsWith("[レジェンダリー]") || stripped.startsWith("[アーティファクト]")) {
                return true;
            }

            if (customDescriptions.contains(stripped)) {
                return true;
            }

            for (String cName : customNames) {
                if (stripped.toLowerCase().startsWith(cName)) {
                    return true;
                }
            }

            return false;
        });

        // 連続する空行を整理
        for (int i = lore.size() - 1; i >= 0; i--) {
            if (lore.get(i).trim().isEmpty()) {
                if (i == 0 || i == lore.size() - 1 || lore.get(i - 1).trim().isEmpty()) {
                    lore.remove(i);
                }
            }
        }
    }

    public static String getVanillaEnchantName(String key, String lang) {
        String lower = key.toLowerCase();
        if ("ja".equalsIgnoreCase(lang) && VANILLA_NAME_JA.containsKey(lower)) {
            return VANILLA_NAME_JA.get(lower);
        }
        return formatEnchantKey(lower);
    }

    private static String formatEnchantKey(String key) {
        String[] parts = key.split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(" ");
        }
        return sb.toString().trim();
    }
}
