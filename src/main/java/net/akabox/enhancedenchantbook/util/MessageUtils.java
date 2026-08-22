package net.akabox.enhancedenchantbook.util;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Map;

/**
 * カラーコード変換およびメッセージ送信ユーティリティ
 */
public final class MessageUtils {

    private MessageUtils() {
    }

    /**
     * カラーコード '&' を変換
     */
    public static String colorize(String message) {
        if (message == null) return "";
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * プレフィックス付きでフォーマット済みメッセージを取得
     */
    public static String getFormattedMessage(EnhancedEnchantBookPlugin plugin, String key, Map<String, String> placeholders) {
        String msg = plugin.getConfigManager().getMessage(key);
        if (msg == null || msg.isEmpty()) {
            msg = "&c[Missing message: " + key + "]";
        }
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                msg = msg.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        String prefix = plugin.getConfigManager().getMessage("prefix");
        return colorize((prefix != null ? prefix : "") + msg);
    }

    /**
     * 送信者にメッセージを送信
     */
    public static void sendMessage(EnhancedEnchantBookPlugin plugin, CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(getFormattedMessage(plugin, key, placeholders));
    }

    /**
     * プレースホルダーなしで送信
     */
    public static void sendMessage(EnhancedEnchantBookPlugin plugin, CommandSender sender, String key) {
        sendMessage(plugin, sender, key, null);
    }
}
