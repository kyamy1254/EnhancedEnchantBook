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
        String prefix = plugin.getConfigManager().getMessage("prefix");
        String style = plugin.getConfigManager().getMessage(styleKey(key));
        return colorize((prefix != null ? prefix : "") + style + format(plugin,key,placeholders));
    }

    public static String format(EnhancedEnchantBookPlugin plugin,String key,Map<String,String> placeholders) {
        String message=plugin.getConfigManager().getMessage(key);
        if(message==null || message.isEmpty()) message="&c[Missing message: "+key+"]";
        if(placeholders!=null) for(var entry:placeholders.entrySet())
            message=message.replace("{"+entry.getKey()+"}",entry.getValue());
        return message;
    }
    private static String styleKey(String key) {
        if(java.util.Set.of("no-permission","only-player","unknown-command","player-not-found","invalid-enchantment","invalid-level",
                "extract-no-enchants","extract-not-enough-exp","extract-no-empty-book","command-reload-failed","command-hold-item",
                "command-incompatible-item","command-conflicting-enchantment",
                "command-config-unknown-key","command-config-invalid-mode","command-config-edit-failed").contains(key)) return "style-error";
        if(java.util.Set.of("config-reloaded","book-given","book-received","item-enchanted","extract-success","command-testkit-given",
                "command-config-edited-temp","command-config-edited-saved","command-config-reset-temp","command-config-reset-saved","command-config-saved").contains(key)) return "style-success";
        if(java.util.Set.of("command-usage","command-restart-required","command-testkit-warning","command-datapack-exported","lumberjack-protection").contains(key)) return "style-warning";
        return "style-info";
    }
    public static void sendPanel(EnhancedEnchantBookPlugin plugin,CommandSender sender,String titleKey,java.util.List<String> lines) {
        String border=colorize(plugin.getConfigManager().getMessage("panel-border"));
        sender.sendMessage(border);
        sender.sendMessage(colorize(format(plugin,"panel-title",Map.of("title",plugin.getConfigManager().getMessage(titleKey)))));
        sender.sendMessage("");
        for(String line:lines) sender.sendMessage(colorize("  "+line));
        sender.sendMessage(border);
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
