package net.akabox.enhancedenchantbook.anvil;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import org.bukkit.ChatColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * カスタムエンチャントの表示をバニラ標準コンポーネントに委ね、
 * 不要・重複したカスタムLoreをクリーンアップするクラス
 */
public class LoreEnchantRenderer {

    private final EnhancedEnchantBookPlugin plugin;

    public LoreEnchantRenderer(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * アイテムから重複・独自Loreを完全に消去し、バニラのネイティブ表示に一任する
     */
    public void updateLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        List<String> lore = meta.getLore();
        if (lore == null || lore.isEmpty()) return;

        cleanCustomLore(lore);

        meta.setLore(lore.isEmpty() ? null : lore);
        item.setItemMeta(meta);
    }

    public void cleanCustomLore(List<String> lore) {
        if (lore == null || lore.isEmpty()) return;

        Set<String> customNames = new HashSet<>();
        Set<String> customDescriptions = new HashSet<>();
        if (plugin.getRegistry() != null) {
            for (CustomEnchant ce : plugin.getRegistry().getAllEnchants()) {
                customNames.add(ChatColor.stripColor(ce.getName("ja")).toLowerCase());
                customNames.add(ChatColor.stripColor(ce.getName("en")).toLowerCase());
                customDescriptions.add(ChatColor.stripColor(ce.getDescription("ja")));
                customDescriptions.add(ChatColor.stripColor(ce.getDescription("en")));
            }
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
                    stripped.startsWith("[レジェンダリー]") || stripped.startsWith("[アーティファクト]") ||
                    stripped.startsWith("[COMMON]") || stripped.startsWith("[UNCOMMON]") ||
                    stripped.startsWith("[RARE]") || stripped.startsWith("[EPIC]") ||
                    stripped.startsWith("[LEGENDARY]")) {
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
}
