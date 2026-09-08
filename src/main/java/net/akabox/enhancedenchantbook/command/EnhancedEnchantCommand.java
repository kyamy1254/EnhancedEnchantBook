package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.gui.EnchantmentMenuGUI;
import net.akabox.enhancedenchantbook.util.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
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

                Map<String, String> p = new HashMap<>();
                p.put("enchant", enchant.getName(plugin.getConfigManager().getLanguage()));
                p.put("level", String.valueOf(level));
                MessageUtils.sendMessage(plugin, player, "item-enchanted", p);
                return true;
            }
            case "testkit" -> {
                if (!(sender instanceof Player player)) {
                    MessageUtils.sendMessage(plugin, sender, "only-player");
                    return true;
                }
                if (!player.hasPermission("enhancedenchantbook.admin")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                String cat = args.length >= 2 ? args[1].toLowerCase() : "all";
                giveTestKit(player, cat);
                return true;
            }
            case "datapack" -> {
                if (!sender.hasPermission("enhancedenchantbook.admin")) {
                    MessageUtils.sendMessage(plugin, sender, "no-permission");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "使用法: /" + label + " datapack [status|reload]");
                    return true;
                }
                String action = args[1].toLowerCase();
                if (action.equals("status")) {
                    handleDatapackStatus(sender);
                } else if (action.equals("reload")) {
                    handleDatapackReload(sender);
                } else {
                    sender.sendMessage(ChatColor.RED + "使用法: /" + label + " datapack [status|reload]");
                }
                return true;
            }
            default -> {
                MessageUtils.sendMessage(plugin, sender, "unknown-command");
                return true;
            }
        }
    }

    private void handleDatapackStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "=== [EnhancedEnchantBook データパックステータス] ===");
        File dir = plugin.getDatapackExporter().getDatapackDir();
        String packName = plugin.getDatapackExporter().getDatapackPackName();
        sender.sendMessage(ChatColor.GRAY + "パックID: " + ChatColor.YELLOW + packName);
        sender.sendMessage(ChatColor.GRAY + "配置パス: " + ChatColor.WHITE + (dir != null ? dir.getPath() : "未解決"));
        sender.sendMessage(ChatColor.GRAY + "ディスクファイル: " + ((dir != null && dir.exists()) ? ChatColor.GREEN + "存在確認OK" : ChatColor.RED + "未作成"));
        try {
            var manager = plugin.getServer().getDatapackManager();
            var pack = manager.getPack(packName);
            if (pack != null) {
                sender.sendMessage(ChatColor.GRAY + "サーバー登録: " + ChatColor.GREEN + "登録済み (PackRepository認識済み)");
                sender.sendMessage(ChatColor.GRAY + "有効化状態: " + (pack.isEnabled() ? ChatColor.GREEN + "有効 (Enabled)" : ChatColor.RED + "無効 (Disabled)"));
                sender.sendMessage(ChatColor.GRAY + "互換性: " + ChatColor.YELLOW + pack.getCompatibility());
            } else {
                sender.sendMessage(ChatColor.GRAY + "サーバー登録: " + ChatColor.RED + "PackRepositoryに未登録 (/eeb datapack reload を実行してください)");
            }
        } catch (Throwable t) {
            sender.sendMessage(ChatColor.GRAY + "DatapackManager: " + ChatColor.YELLOW + "API実行不可 (" + t.getMessage() + ")");
        }
    }

    private void handleDatapackReload(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "[Datapack] データパックを再出力中...");
        plugin.getDatapackExporter().exportDatapack();
        plugin.getDatapackExporter().syncAndEnableDatapack();
        sender.sendMessage(ChatColor.YELLOW + "[Datapack] サーバーデータパックを再同期 (reloadData) しています...");
        try {
            plugin.getServer().reloadData();
            sender.sendMessage(ChatColor.GREEN + "[Datapack] データパックの同期および再読み込みが正常に完了しました！");
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "[Datapack] reloadData中にエラーが発生しました: " + e.getMessage());
        }
    }

    private void giveTestKit(Player player, String category) {
        List<ItemStack> items = new ArrayList<>();
        boolean giveAll = category.equals("all");

        if (giveAll || category.equals("mining")) {
            ItemStack pick = new ItemStack(Material.DIAMOND_PICKAXE);
            applyEnchantSafely(pick, "wide_mining", 1);
            applyEnchantSafely(pick, "smelting_touch", 1);
            applyEnchantSafely(pick, "telepathy", 1);
            applyEnchantSafely(pick, "experience_boost", 3);
            items.add(pick);

            ItemStack shovel = new ItemStack(Material.DIAMOND_SHOVEL);
            applyEnchantSafely(shovel, "wide_mining", 1);
            applyEnchantSafely(shovel, "smelting_touch", 1);
            applyEnchantSafely(shovel, "telepathy", 1);
            items.add(shovel);
        }

        if (giveAll || category.equals("forestry")) {
            ItemStack axe = new ItemStack(Material.DIAMOND_AXE);
            applyEnchantSafely(axe, "lumberjack", 1);
            applyEnchantSafely(axe, "smelting_touch", 1);
            applyEnchantSafely(axe, "telepathy", 1);
            items.add(axe);
            items.add(new ItemStack(Material.OAK_SAPLING, 16));
            items.add(new ItemStack(Material.BONE_MEAL, 64));
        }

        if (giveAll || category.equals("farming")) {
            ItemStack hoe = new ItemStack(Material.DIAMOND_HOE);
            applyEnchantSafely(hoe, "wide_harvesting", 1);
            applyEnchantSafely(hoe, "auto_plant", 1);
            applyEnchantSafely(hoe, "wide_mowing", 1);
            applyEnchantSafely(hoe, "wide_plowing", 1);
            items.add(hoe);
            items.add(new ItemStack(Material.WHEAT_SEEDS, 64));
            items.add(new ItemStack(Material.CARROT, 64));
            items.add(new ItemStack(Material.POTATO, 64));
        }

        if (giveAll || category.equals("combat")) {
            ItemStack sword = new ItemStack(Material.NETHERITE_SWORD);
            applyEnchantSafely(sword, "bloodsucking", 3);
            applyEnchantSafely(sword, "telepathy", 1);
            applyEnchantSafely(sword, "experience_boost", 3);
            items.add(sword);

            ItemStack shield = new ItemStack(Material.SHIELD);
            applyEnchantSafely(shield, "shield_of_thorn", 3);
            items.add(shield);

            ItemStack chest = new ItemStack(Material.NETHERITE_CHESTPLATE);
            applyEnchantSafely(chest, "deflection", 3);
            applyEnchantSafely(chest, "anti_venom", 1);
            applyEnchantSafely(chest, "soulbound", 1);
            items.add(chest);
        }

        if (giveAll || category.equals("ranged")) {
            ItemStack crossbow = new ItemStack(Material.CROSSBOW);
            applyEnchantSafely(crossbow, "auto_shot", 2);
            applyEnchantSafely(crossbow, "burst", 3);
            applyEnchantSafely(crossbow, "bomb_shot", 1);
            applyEnchantSafely(crossbow, "poison_shot", 2);
            applyEnchantSafely(crossbow, "frozen_shot", 2);
            applyEnchantSafely(crossbow, "harpoon_shot", 1);
            items.add(crossbow);

            ItemStack bow = new ItemStack(Material.BOW);
            applyEnchantSafely(bow, "burst", 3);
            applyEnchantSafely(bow, "bomb_shot", 1);
            applyEnchantSafely(bow, "poison_shot", 2);
            applyEnchantSafely(bow, "frozen_shot", 2);
            applyEnchantSafely(bow, "harpoon_shot", 1);
            items.add(bow);

            items.add(new ItemStack(Material.ARROW, 64));
            items.add(new ItemStack(Material.FIREWORK_ROCKET, 64));
        }

        if (giveAll || category.equals("armor")) {
            ItemStack helm = new ItemStack(Material.NETHERITE_HELMET);
            applyEnchantSafely(helm, "night_vision", 1);
            items.add(helm);

            ItemStack chest = new ItemStack(Material.NETHERITE_CHESTPLATE);
            applyEnchantSafely(chest, "deflection", 3);
            applyEnchantSafely(chest, "anti_venom", 1);
            items.add(chest);

            ItemStack legs = new ItemStack(Material.NETHERITE_LEGGINGS);
            applyEnchantSafely(legs, "leaping", 2);
            items.add(legs);

            ItemStack boots = new ItemStack(Material.NETHERITE_BOOTS);
            applyEnchantSafely(boots, "agility", 2);
            applyEnchantSafely(boots, "leaping", 2);
            applyEnchantSafely(boots, "antigravity", 1);
            items.add(boots);
        }

        if (giveAll || category.equals("books")) {
            for (CustomEnchant enchant : plugin.getRegistry().getAllEnchants()) {
                items.add(enchant.createBook(enchant.getMaxLevel()));
            }
        }

        for (ItemStack it : items) {
            player.getInventory().addItem(it);
        }

        player.sendMessage(ChatColor.GREEN + "[EEB] テストキット [" + ChatColor.YELLOW + category + ChatColor.GREEN + "] (" + items.size() + "個) を付与しました。");
    }

    private void applyEnchantSafely(ItemStack item, String id, int level) {
        CustomEnchant e = plugin.getRegistry().getEnchant(id);
        if (e != null && e.isEnabled()) {
            e.applyToItem(item, Math.min(level, e.getMaxLevel()));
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
            sender.sendMessage(ChatColor.GOLD + "/" + label + " testkit [category]" + ChatColor.GRAY + " - 検証用テストキット装備・本を取得");
            sender.sendMessage(ChatColor.GOLD + "/" + label + " datapack [status|reload]" + ChatColor.GRAY + " - データパックの状態確認・再読込");
            sender.sendMessage(ChatColor.GOLD + "/" + label + " reload" + ChatColor.GRAY + " - 設定ファイルを再読み込み");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("menu", "extract", "list", "help"));
            if (sender.hasPermission("enhancedenchantbook.admin")) {
                subs.addAll(List.of("book", "give", "enchant", "testkit", "datapack", "reload"));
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
            if (sub.equals("testkit")) {
                return filter(List.of("all", "mining", "farming", "forestry", "combat", "ranged", "armor", "books"), args[1]);
            }
            if (sub.equals("datapack")) {
                return filter(List.of("status", "reload"), args[1]);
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
