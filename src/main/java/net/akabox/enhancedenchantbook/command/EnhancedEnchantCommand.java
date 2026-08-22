package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.gui.EnchantmentMenuGUI;
import net.akabox.enhancedenchantbook.util.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * EnhancedEnchantBook メインコマンド (/eeb)
 */
public class EnhancedEnchantCommand implements CommandExecutor, TabCompleter {

    private final EnhancedEnchantBookPlugin plugin;

    public EnhancedEnchantCommand(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "help" -> {
                sendHelp(sender, label);
                return true;
            }
            case "reload" -> {
                if (!sender.hasPermission("enhancedenchantbook.admin")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                plugin.reload();
                MessageUtils.sendMessage(plugin, sender, "config-reloaded");
                return true;
            }
            case "menu", "gui" -> {
                if (!(sender instanceof Player player)) {
                    MessageUtils.sendMessage(plugin, sender, "only-player");
                    return true;
                }
                if (!player.hasPermission("enhancedenchantbook.gui")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                plugin.getMenuGUI().open(player, EnchantmentMenuGUI.Category.ALL, 1);
                return true;
            }
            case "extract" -> {
                if (!(sender instanceof Player player)) {
                    MessageUtils.sendMessage(plugin, sender, "only-player");
                    return true;
                }
                if (!player.hasPermission("enhancedenchantbook.extract")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                plugin.getExtractor().extract(player);
                return true;
            }
            case "list" -> {
                sender.sendMessage(ChatColor.AQUA + "=== [EnhancedEnchantBook エンチャント一覧] ===");
                String lang = plugin.getConfigManager().getLanguage();
                for (CustomEnchant e : plugin.getRegistry().getEnabledEnchants()) {
                    sender.sendMessage(e.getTier().getColor() + "▪ " + e.getName(lang) + " (" + e.getId() + ")" +
                            ChatColor.GRAY + " - Max: Lv." + e.getMaxLevel() + " [" + e.getTier().getDisplayName(lang) + "]");
                }
                return true;
            }
            case "book" -> {
                if (!(sender instanceof Player player)) {
                    MessageUtils.sendMessage(plugin, sender, "only-player");
                    return true;
                }
                if (!player.hasPermission("enhancedenchantbook.admin")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "使用法: /" + label + " book <enchant> [level]");
                    return true;
                }
                CustomEnchant enchant = plugin.getRegistry().getEnchant(args[1]);
                if (enchant == null) {
                    Map<String, String> p = new HashMap<>();
                    p.put("enchant", args[1]);
                    MessageUtils.sendMessage(plugin, sender, "invalid-enchantment", p);
                    return true;
                }
                int level = 1;
                if (args.length >= 3) {
                    try {
                        level = Integer.parseInt(args[2]);
                    } catch (NumberFormatException e) {
                        level = 1;
                    }
                }
                level = Math.max(1, Math.min(level, enchant.getMaxLevel()));
                ItemStack book = enchant.createBook(level);
                player.getInventory().addItem(book);

                Map<String, String> p = new HashMap<>();
                p.put("enchant", enchant.getName(plugin.getConfigManager().getLanguage()));
                p.put("level", String.valueOf(level));
                MessageUtils.sendMessage(plugin, player, "book-received", p);
                return true;
            }
            case "give" -> {
                if (!sender.hasPermission("enhancedenchantbook.admin")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "使用法: /" + label + " give <player> <enchant> [level]");
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    Map<String, String> p = new HashMap<>();
                    p.put("player", args[1]);
                    MessageUtils.sendMessage(plugin, sender, "player-not-found", p);
                    return true;
                }
                CustomEnchant enchant = plugin.getRegistry().getEnchant(args[2]);
                if (enchant == null) {
                    Map<String, String> p = new HashMap<>();
                    p.put("enchant", args[2]);
                    MessageUtils.sendMessage(plugin, sender, "invalid-enchantment", p);
                    return true;
                }
                int level = 1;
                if (args.length >= 4) {
                    try {
                        level = Integer.parseInt(args[3]);
                    } catch (NumberFormatException e) {
                        level = 1;
                    }
                }
                level = Math.max(1, Math.min(level, enchant.getMaxLevel()));
                ItemStack book = enchant.createBook(level);
                target.getInventory().addItem(book);

                Map<String, String> p = new HashMap<>();
                p.put("player", target.getName());
                p.put("enchant", enchant.getName(plugin.getConfigManager().getLanguage()));
                p.put("level", String.valueOf(level));
                MessageUtils.sendMessage(plugin, sender, "book-given", p);
                MessageUtils.sendMessage(plugin, target, "book-received", p);
                return true;
            }
            case "enchant" -> {
                if (!(sender instanceof Player player)) {
                    MessageUtils.sendMessage(plugin, sender, "only-player");
                    return true;
                }
                if (!player.hasPermission("enhancedenchantbook.admin")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "使用法: /" + label + " enchant <enchant> [level]");
                    return true;
                }
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand.getType().isAir()) {
                    sender.sendMessage(ChatColor.RED + "アイテムをメインハンドに持ってください。");
                    return true;
                }
                CustomEnchant enchant = plugin.getRegistry().getEnchant(args[1]);
                if (enchant == null) {
                    Map<String, String> p = new HashMap<>();
                    p.put("enchant", args[1]);
                    MessageUtils.sendMessage(plugin, sender, "invalid-enchantment", p);
                    return true;
                }

                // アイテム適合性チェック
                if (!enchant.canEnchantItem(hand)) {
                    String lang = plugin.getConfigManager().getLanguage();
                    sender.sendMessage(ChatColor.RED + "このアイテムには付与できません。 " + CustomEnchant.getTargetItemDescription(enchant.getId(), lang));
                    return true;
                }

                int level = 1;
                if (args.length >= 3) {
                    try {
                        level = Integer.parseInt(args[2]);
                    } catch (NumberFormatException e) {
                        level = 1;
                    }
                }
                level = Math.max(1, Math.min(level, enchant.getMaxLevel()));
                enchant.applyToItem(hand, level);
                plugin.getAnvilListener().getRenderer().updateLore(hand);

                Map<String, String> p = new HashMap<>();
                p.put("enchant", enchant.getName(plugin.getConfigManager().getLanguage()));
                p.put("level", String.valueOf(level));
                MessageUtils.sendMessage(plugin, player, "item-enchanted", p);
                return true;
            }
            default -> {
                MessageUtils.sendMessage(plugin, sender, "unknown-command");
                return true;
            }
        }
    }

    private void sendHelp(CommandSender sender, String label) {
        sender.sendMessage(ChatColor.AQUA + "=== [EnhancedEnchantBook コマンドヘルプ] ===");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " menu" + ChatColor.GRAY + " - エンチャントカタログGUIを開く");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " extract" + ChatColor.GRAY + " - 装備のエンチャントを本に抽出");
        sender.sendMessage(ChatColor.YELLOW + "/" + label + " list" + ChatColor.GRAY + " - 有効なカスタムエンチャント一覧を表示");
        if (sender.hasPermission("enhancedenchantbook.admin")) {
            sender.sendMessage(ChatColor.GOLD + "/" + label + " book <enchant> [level]" + ChatColor.GRAY + " - 指定のエンチャント本を取得");
            sender.sendMessage(ChatColor.GOLD + "/" + label + " give <player> <enchant> [level]" + ChatColor.GRAY + " - プレイヤーに本を付与");
            sender.sendMessage(ChatColor.GOLD + "/" + label + " enchant <enchant> [level]" + ChatColor.GRAY + " - メインハンドの装備に付与");
            sender.sendMessage(ChatColor.GOLD + "/" + label + " reload" + ChatColor.GRAY + " - 設定ファイルを再読み込み");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("menu", "extract", "list", "help"));
            if (sender.hasPermission("enhancedenchantbook.admin")) {
                subs.addAll(List.of("book", "give", "enchant", "reload"));
            }
            return filter(subs, args[0]);
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("book") || sub.equals("enchant")) {
                List<String> list = new ArrayList<>();
                for (CustomEnchant e : plugin.getRegistry().getEnabledEnchants()) {
                    list.add(e.getId());
                }
                return filter(list, args[1]);
            }
            if (sub.equals("give")) {
                List<String> players = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    players.add(p.getName());
                }
                return filter(players, args[1]);
            }
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            List<String> list = new ArrayList<>();
            for (CustomEnchant e : plugin.getRegistry().getEnabledEnchants()) {
                list.add(e.getId());
            }
            return filter(list, args[2]);
        }

        if (args.length == 3 && (args[0].equalsIgnoreCase("book") || args[0].equalsIgnoreCase("enchant"))) {
            CustomEnchant e = plugin.getRegistry().getEnchant(args[1]);
            if (e != null) {
                List<String> levels = new ArrayList<>();
                for (int i = 1; i <= e.getMaxLevel(); i++) levels.add(String.valueOf(i));
                return levels;
            }
        }

        return Collections.emptyList();
    }

    private List<String> filter(List<String> list, String input) {
        String lower = input.toLowerCase();
        List<String> result = new ArrayList<>();
        for (String s : list) {
            if (s.toLowerCase().startsWith(lower)) {
                result.add(s);
            }
        }
        return result;
    }
}
