package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.config.ConfigEditor;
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

/** Role-scoped routing with a single execution/help/completion policy. */
public class EnhancedEnchantCommand implements CommandExecutor, TabCompleter, io.papermc.paper.command.brigadier.BasicCommand {
    private final EnhancedEnchantBookPlugin plugin;
    public EnhancedEnchantCommand(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin; }
    @Override public void execute(io.papermc.paper.command.brigadier.CommandSourceStack source,String[] args) {
        onCommand(source.getSender(),null,"eeb",args);
    }
    @Override public Collection<String> suggest(io.papermc.paper.command.brigadier.CommandSourceStack source,String[] args) {
        return onTabComplete(source.getSender(),null,"eeb",args);
    }
    // The root is usable when at least one leaf is granted, including admin-only accounts.
    @Override public String permission() { return null; }
    @Override public boolean canUse(CommandSender sender) {
        return CommandPolicy.canUse(sender::hasPermission,sender instanceof Player);
    }
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] raw) {
        if (!canUse(sender)) { MessageUtils.sendMessage(plugin,sender,"no-permission"); return true; }
        CommandPolicy.Route route=CommandPolicy.route(raw);
        if (route.scope()==CommandPolicy.Scope.ADMIN && !sender.hasPermission("enhancedenchantbook.admin")) {
            MessageUtils.sendMessage(plugin,sender,"no-permission"); return true;
        }
        String[] args=route.arguments().toArray(String[]::new);
        if (args.length==0 || args.length==1 && args[0].equalsIgnoreCase("help")) {
            sendHelp(sender,label,route.scope()); return true;
        }
        CommandPolicy.Entry entry=CommandPolicy.entry(args[0]);
        if (entry==null || route.scope()!=null && entry.scope()!=route.scope()) {
            MessageUtils.sendMessage(plugin,sender,"unknown-command"); return true;
        }
        // Authorization is shared by all grouped and legacy spellings and precedes argument lookup.
        if (!sender.hasPermission(entry.permission())) { MessageUtils.sendMessage(plugin,sender,"no-permission"); return true; }
        if (entry.playerOnly() && !(sender instanceof Player)) { MessageUtils.sendMessage(plugin,sender,"only-player"); return true; }
        String scopedLabel=label+(route.scope()==null ? "" : " "+route.scope().name().toLowerCase(Locale.ROOT));
        if (!entry.accepts(args.length-1)) { usage(sender,scopedLabel,entry); return true; }
        if (entry.scope()==CommandPolicy.Scope.USER) executeUser(sender,scopedLabel,entry,args);
        else executeAdmin(sender,scopedLabel,entry,args);
        return true;
    }
    private void executeUser(CommandSender sender,String scopedLabel,CommandPolicy.Entry entry,String[] args) {
        switch(entry.name()) {
            case "menu" -> plugin.getMenuGUI().open((Player)sender,EnchantmentMenuGUI.Category.ALL,1);
            case "extract" -> plugin.getExtractor().extract((Player)sender);
            case "list" -> {
                String language=plugin.getConfigManager().getLanguage();
                String filterArg=args.length>=2 ? args[1] : null;
                List<String> lines=buildEnchantListLines(plugin.getRegistry().getEnabledEnchants(),filterArg,language);
                if(lines==null) { usage(sender,scopedLabel,entry); return; }
                if(lines.isEmpty()) lines.add(plugin.getConfigManager().getMessage("command-list-empty"));
                MessageUtils.sendPanel(plugin,sender,"command-list-title",lines);
            }
        }
    }

    static List<String> buildEnchantListLines(Collection<CustomEnchant> enabled,String filterArg,String language) {
        List<CustomEnchant> all=new ArrayList<>(enabled);
        boolean isJa="ja".equalsIgnoreCase(language);
        if(filterArg!=null) {
            String normalized=CommandPolicy.normalize(filterArg);
            if(normalized.equals("all")) {
                List<String> lines=new ArrayList<>();
                for(CustomEnchant enchant:all) lines.addAll(formatEnchantListEntry(enchant,language));
                return lines;
            }
            EnchantmentMenuGUI.Category category=switch(normalized) {
                case "mining" -> EnchantmentMenuGUI.Category.MINING;
                case "farming" -> EnchantmentMenuGUI.Category.FARMING;
                case "combat" -> EnchantmentMenuGUI.Category.COMBAT;
                case "ranged" -> EnchantmentMenuGUI.Category.RANGED;
                case "armor" -> EnchantmentMenuGUI.Category.ARMOR;
                default -> null;
            };
            if(category!=null) {
                List<CustomEnchant> matched=all.stream()
                        .filter(e->EnchantmentMenuGUI.matchesCategory(e.getId(),category))
                        .toList();
                if(matched.isEmpty()) return new ArrayList<>();
                List<String> lines=new ArrayList<>();
                for(CustomEnchant enchant:matched) lines.addAll(formatEnchantListEntry(enchant,language));
                lines.add(isJa
                        ? "&7カテゴリ: &e"+normalized+" &8("+matched.size()+"種) &8| &f/eeb list <ページ|カテゴリ>"
                        : "&7Category: &e"+normalized+" &8("+matched.size()+") &8| &f/eeb list <page|category>");
                return lines;
            }
            int parsedPage;
            try { parsedPage=Integer.parseInt(filterArg); }
            catch(NumberFormatException ex) { return null; }
            if(parsedPage<=0) return null;
            return paginateEnchantList(all,parsedPage,language);
        }
        return paginateEnchantList(all,1,language);
    }

    private static List<String> paginateEnchantList(List<CustomEnchant> all,int requestedPage,String language) {
        if(all.isEmpty()) return new ArrayList<>();
        final int pageSize=8;
        int maxPages=Math.max(1,(all.size()+pageSize-1)/pageSize);
        int page=Math.max(1,Math.min(maxPages,requestedPage));
        int from=(page-1)*pageSize;
        int to=Math.min(all.size(),from+pageSize);
        List<String> lines=new ArrayList<>();
        for(int i=from;i<to;i++) lines.addAll(formatEnchantListEntry(all.get(i),language));
        boolean isJa="ja".equalsIgnoreCase(language);
        lines.add(isJa
                ? "&7ページ &e"+page+"&7/&e"+maxPages+" &8| &f/eeb list <ページ|カテゴリ> &8(all, mining, farming, combat, ranged, armor)"
                : "&7Page &e"+page+"&7/&e"+maxPages+" &8| &f/eeb list <page|category> &8(all, mining, farming, combat, ranged, armor)");
        return lines;
    }

    static List<String> formatEnchantListEntry(CustomEnchant enchant,String language) {
        String rawTarget=CustomEnchant.getTargetItemDescription(enchant.getId(),language);
        String target=rawTarget.replaceFirst("^(?:適用対象|Applicable):\\s*","");
        String header=enchant.getTier().getColor()+"▪ "+enchant.getName(language)
                +" &7("+enchant.getId()+") &fLv.1–"+enchant.getMaxLevel()
                +" &8["+target+"]";
        String detail="&7  └ "+enchant.getDescription(language);
        return List.of(header,detail);
    }

    /** 既存のカスタムエンチャントおよびバニラエンチャントと競合するか判定する。 */
    static boolean hasConflict(CustomEnchant candidate, Collection<CustomEnchant> existingCustom,
                               Collection<org.bukkit.enchantments.Enchantment> existingVanilla) {
        return hasConflictKeys(candidate, existingCustom,
                existingVanilla.stream().map(org.bukkit.Keyed::getKey).toList());
    }

    /** 既存のカスタムエンチャントおよびバニラエンチャントキーと競合するか判定する。 */
    static boolean hasConflictKeys(CustomEnchant candidate, Collection<CustomEnchant> existingCustom,
                                   Collection<org.bukkit.NamespacedKey> existingVanillaKeys) {
        if (existingCustom.stream().anyMatch(candidate::conflictsWith)) {
            return true;
        }
        return existingVanillaKeys.stream().anyMatch(candidate::conflictsWithVanillaKey);
    }
    private void executeAdmin(CommandSender sender,String label,CommandPolicy.Entry entry,String[] args) {
        switch(entry.name()) {
            case "reload" -> {
                try { plugin.reload(); }
                catch(IllegalArgumentException ex) {
                    MessageUtils.sendMessage(plugin,sender,"command-reload-failed",Map.of("reason",String.valueOf(ex.getMessage()))); return;
                }
                MessageUtils.sendMessage(plugin,sender,"config-reloaded");
                MessageUtils.sendMessage(plugin,sender,"command-restart-required");
            }
            case "book", "give", "enchant" -> {
                boolean give=entry.name().equals("give"), apply=entry.name().equals("enchant");
                Player recipient=give ? Bukkit.getPlayerExact(args[1]) : (Player)sender;
                if(recipient==null) { MessageUtils.sendMessage(plugin,sender,"player-not-found",Map.of("player",args[1])); return; }
                int enchantIndex=give ? 2 : 1;
                CustomEnchant enchant=plugin.getRegistry().getEnchant(args[enchantIndex]);
                if(enchant==null || !enchant.isEnabled()) {
                    MessageUtils.sendMessage(plugin,sender,"invalid-enchantment",Map.of("enchant",args[enchantIndex])); return;
                }
                Integer level=level(sender,args,enchantIndex+1,enchant);
                if(level==null) return;
                Map<String,String> values=Map.of("player",recipient.getName(),"enchant",enchant.getName(plugin.getConfigManager().getLanguage()),"level",level.toString());
                if(apply) {
                    ItemStack hand=recipient.getInventory().getItemInMainHand();
                    if(hand.getType().isAir()) { MessageUtils.sendMessage(plugin,sender,"command-hold-item"); return; }
                    if(!enchant.canEnchantItem(hand)) {
                        MessageUtils.sendMessage(plugin,sender,"command-incompatible-item",Map.of("target",CustomEnchant.getTargetItemDescription(enchant.getId(),plugin.getConfigManager().getLanguage()))); return;
                    }
                    if(hasConflict(enchant,plugin.getRegistry().getEnchantsOnItem(hand).keySet(),hand.getEnchantments().keySet())) {
                        MessageUtils.sendMessage(plugin,sender,"command-conflicting-enchantment"); return;
                    }
                    enchant.applyToItem(hand,level);
                    MessageUtils.sendMessage(plugin,sender,"item-enchanted",values);
                } else {
                    giveOrDrop(recipient,enchant.createBook(level));
                    if(give) MessageUtils.sendMessage(plugin,sender,"book-given",values);
                    if(!give || recipient!=sender) MessageUtils.sendMessage(plugin,recipient,"book-received",values);
                }
            }
            case "testkit" -> {
                String category=args.length==2 ? CommandPolicy.normalize(args[1]) : "all";
                if(!CommandPolicy.CATEGORIES.contains(category)) { usage(sender,label,entry); return; }
                giveTestKit((Player)sender,category);
            }
            case "datapack" -> {
                switch(CommandPolicy.normalize(args[1])) {
                    case "status" -> handleDatapackStatus(sender);
                    case "reload" -> {
                        MessageUtils.sendMessage(plugin,sender,"command-datapack-exporting");
                        plugin.getDatapackExporter().exportDatapack();
                        MessageUtils.sendMessage(plugin,sender,"command-datapack-exported");
                    }
                    default -> usage(sender,label,entry);
                }
            }
            case "config" -> handleConfig(sender, label, entry, args);
        }
    }

    private void handleConfig(CommandSender sender, String label, CommandPolicy.Entry entry, String[] args) {
        ConfigEditor editor = plugin.getConfigManager().getConfigEditor();
        String lang = plugin.getConfigManager().getLanguage();
        boolean isJa = "ja".equalsIgnoreCase(lang);
        if (editor == null) {
            MessageUtils.sendMessage(plugin, sender, "command-config-edit-failed",
                    Map.of("key", "-", "reason", isJa ? "設定エディタが初期化されていません。" : "Config editor is not initialized."));
            return;
        }
        if (args.length == 1 || CommandPolicy.normalize(args[1]).equals("help")) {
            sendConfigHelp(sender, label, isJa);
            return;
        }
        String action = CommandPolicy.normalize(args[1]);
        switch (action) {
            case "get", "info" -> {
                if (args.length != 3) {
                    MessageUtils.sendMessage(plugin, sender, "command-usage",
                            Map.of("usage", "/" + label + " config " + action + " <key>"));
                    return;
                }
                ConfigEditor.SettingInfo info = editor.inspect(args[2], lang).orElse(null);
                if (info == null) {
                    MessageUtils.sendMessage(plugin, sender, "command-config-unknown-key", Map.of("key", args[2]));
                    return;
                }
                sendConfigInfoPanel(sender, info, isJa);
            }
            case "edit" -> {
                if (args.length != 4 && args.length != 5) {
                    MessageUtils.sendMessage(plugin, sender, "command-usage",
                            Map.of("usage", "/" + label + " config edit <key> <value> [temp|save]"));
                    return;
                }
                ConfigEditor.PersistenceMode mode = ConfigEditor.PersistenceMode.TEMP;
                if (args.length == 5) {
                    mode = parsePersistenceMode(args[4]);
                    if (mode == null) {
                        MessageUtils.sendMessage(plugin, sender, "command-config-invalid-mode", Map.of("mode", args[4]));
                        return;
                    }
                }
                try {
                    ConfigEditor.EditResult result = editor.edit(args[2], args[3], mode, lang);
                    ConfigEditor.SettingInfo info = result.info();
                    if ("config.language".equals(info.key())) {
                        plugin.getConfigManager().applyLanguage(String.valueOf(info.currentValue()));
                    }
                    if (mode == ConfigEditor.PersistenceMode.SAVE) {
                        MessageUtils.sendMessage(plugin, sender, "command-config-edited-saved", Map.of(
                                "key", info.key(),
                                "old", ConfigEditor.formatValue(result.previousValue()),
                                "new", ConfigEditor.formatValue(info.currentValue()),
                                "file", info.fileName()
                        ));
                    } else {
                        MessageUtils.sendMessage(plugin, sender, "command-config-edited-temp", Map.of(
                                "key", info.key(),
                                "old", ConfigEditor.formatValue(result.previousValue()),
                                "new", ConfigEditor.formatValue(info.currentValue())
                        ));
                        MessageUtils.sendMessage(plugin, sender, "command-config-temp-hint");
                    }
                    if (info.restartRequired()) {
                        MessageUtils.sendMessage(plugin, sender, "command-restart-required");
                    }
                } catch (Exception ex) {
                    MessageUtils.sendMessage(plugin, sender, "command-config-edit-failed", Map.of(
                            "key", args[2],
                            "reason", String.valueOf(ex.getMessage())
                    ));
                }
            }
            case "reset" -> {
                if (args.length != 3 && args.length != 4) {
                    MessageUtils.sendMessage(plugin, sender, "command-usage",
                            Map.of("usage", "/" + label + " config reset <key> [temp|save]"));
                    return;
                }
                ConfigEditor.PersistenceMode mode = ConfigEditor.PersistenceMode.TEMP;
                if (args.length == 4) {
                    mode = parsePersistenceMode(args[3]);
                    if (mode == null) {
                        MessageUtils.sendMessage(plugin, sender, "command-config-invalid-mode", Map.of("mode", args[3]));
                        return;
                    }
                }
                try {
                    ConfigEditor.EditResult result = editor.reset(args[2], mode, lang);
                    ConfigEditor.SettingInfo info = result.info();
                    if ("config.language".equals(info.key())) {
                        plugin.getConfigManager().applyLanguage(String.valueOf(info.currentValue()));
                    }
                    if (mode == ConfigEditor.PersistenceMode.SAVE) {
                        MessageUtils.sendMessage(plugin, sender, "command-config-reset-saved", Map.of(
                                "key", info.key(),
                                "value", ConfigEditor.formatValue(info.currentValue()),
                                "file", info.fileName()
                        ));
                    } else {
                        MessageUtils.sendMessage(plugin, sender, "command-config-reset-temp", Map.of(
                                "key", info.key(),
                                "value", ConfigEditor.formatValue(info.currentValue())
                        ));
                        if (info.temporary()) {
                            MessageUtils.sendMessage(plugin, sender, "command-config-temp-hint");
                        }
                    }
                    if (info.restartRequired()) {
                        MessageUtils.sendMessage(plugin, sender, "command-restart-required");
                    }
                } catch (Exception ex) {
                    MessageUtils.sendMessage(plugin, sender, "command-config-edit-failed", Map.of(
                            "key", args[2],
                            "reason", String.valueOf(ex.getMessage())
                    ));
                }
            }
            case "list" -> handleConfigList(sender, label, editor, args, lang, isJa);
            case "diff" -> {
                if (args.length != 2) {
                    MessageUtils.sendMessage(plugin, sender, "command-usage",
                            Map.of("usage", "/" + label + " config diff"));
                    return;
                }
                List<ConfigEditor.SettingInfo> changed = editor.diff(lang);
                if (changed.isEmpty()) {
                    MessageUtils.sendMessage(plugin, sender, "command-config-diff-empty");
                    return;
                }
                List<String> lines = new ArrayList<>();
                for (ConfigEditor.SettingInfo info : changed) {
                    String badge = buildStatusBadge(info, isJa);
                    lines.add("&e" + info.key() + " &f= &b" + ConfigEditor.formatValue(info.currentValue()) + " " + badge);
                    lines.add(isJa
                            ? "&7  └ 既定値: &f" + ConfigEditor.formatValue(info.defaultValue())
                            + (info.temporary() ? " &7/ 保存値: &f" + ConfigEditor.formatValue(info.persistedValue()) : "")
                            : "&7  └ Default: &f" + ConfigEditor.formatValue(info.defaultValue())
                            + (info.temporary() ? " &7/ Saved: &f" + ConfigEditor.formatValue(info.persistedValue()) : ""));
                }
                MessageUtils.sendPanel(plugin, sender, "command-config-diff-title", lines);
            }
            case "save" -> {
                if (args.length != 2 && args.length != 3) {
                    MessageUtils.sendMessage(plugin, sender, "command-usage",
                            Map.of("usage", "/" + label + " config save [all|config|enchantments|vanilla_limits|loot]"));
                    return;
                }
                String scope = args.length == 3 ? CommandPolicy.normalize(args[2]) : "all";
                if (!CommandPolicy.CONFIG_SCOPES.contains(scope)) {
                    MessageUtils.sendMessage(plugin, sender, "command-usage",
                            Map.of("usage", "/" + label + " config save [all|config|enchantments|vanilla_limits|loot]"));
                    return;
                }
                try {
                    ConfigEditor.SaveResult saved = editor.saveTemporary(scope);
                    if (saved.savedKeyCount() == 0) {
                        MessageUtils.sendMessage(plugin, sender, "command-config-nothing-to-save");
                        return;
                    }
                    MessageUtils.sendMessage(plugin, sender, "command-config-saved", Map.of(
                            "count", Integer.toString(saved.savedKeyCount()),
                            "files", String.join(", ", saved.savedFiles())
                    ));
                } catch (Exception ex) {
                    MessageUtils.sendMessage(plugin, sender, "command-config-edit-failed", Map.of(
                            "key", scope,
                            "reason", String.valueOf(ex.getMessage())
                    ));
                }
            }
            default -> usage(sender, label, entry);
        }
    }

    private void handleConfigList(CommandSender sender, String label, ConfigEditor editor,
                                  String[] args, String lang, boolean isJa) {
        if (args.length > 4) {
            MessageUtils.sendMessage(plugin, sender, "command-usage",
                    Map.of("usage", "/" + label + " config list [filter|page] [page]"));
            return;
        }
        String filter = null;
        int requestedPage = 1;
        if (args.length == 3) {
            Integer maybePage = parsePositiveInt(args[2]);
            if (maybePage != null) {
                requestedPage = maybePage;
            } else {
                filter = args[2];
            }
        } else if (args.length == 4) {
            filter = args[2];
            Integer maybePage = parsePositiveInt(args[3]);
            if (maybePage == null) {
                MessageUtils.sendMessage(plugin, sender, "command-usage",
                        Map.of("usage", "/" + label + " config list [filter] [page]"));
                return;
            }
            requestedPage = maybePage;
        }
        List<ConfigEditor.SettingInfo> items = editor.list(filter, lang);
        if (items.isEmpty()) {
            MessageUtils.sendMessage(plugin, sender, "command-config-list-empty",
                    Map.of("filter", filter == null ? "all" : filter));
            return;
        }
        final int pageSize = 8;
        int maxPages = Math.max(1, (items.size() + pageSize - 1) / pageSize);
        int page = Math.max(1, Math.min(maxPages, requestedPage));
        int from = (page - 1) * pageSize;
        int to = Math.min(items.size(), from + pageSize);
        List<String> lines = new ArrayList<>();
        for (int i = from; i < to; i++) {
            ConfigEditor.SettingInfo info = items.get(i);
            String badge = buildStatusBadge(info, isJa);
            String defaultNote = info.modifiedFromDefault()
                    ? (isJa ? " &8(既定: " + ConfigEditor.formatValue(info.defaultValue()) + ")"
                    : " &8(default: " + ConfigEditor.formatValue(info.defaultValue()) + ")")
                    : "";
            lines.add("&e" + info.key() + " &f= &b" + ConfigEditor.formatValue(info.currentValue())
                    + (badge.isEmpty() ? "" : " " + badge) + defaultNote);
            lines.add("&7  └ " + info.description());
        }
        String filterHint = (filter == null || filter.isBlank()) ? "" : filter + " ";
        lines.add(isJa
                ? "&7ページ &e" + page + "&7/&e" + maxPages + " &8(全" + items.size() + "件) | &f/" + label + " config list " + filterHint + "<ページ>"
                : "&7Page &e" + page + "&7/&e" + maxPages + " &8(" + items.size() + " items) | &f/" + label + " config list " + filterHint + "<page>");
        MessageUtils.sendPanel(plugin, sender, "command-config-list-title", lines);
    }

    private void sendConfigInfoPanel(CommandSender sender, ConfigEditor.SettingInfo info, boolean isJa) {
        String badge = buildStatusBadge(info, isJa);
        List<String> lines = new ArrayList<>();
        lines.add((isJa ? "&e▶ &7項目: &f" : "&e▶ &7Key: &f") + info.key());
        lines.add((isJa ? "&e▶ &7ファイル: &f" : "&e▶ &7File: &f") + info.fileName());
        lines.add((isJa ? "&e▶ &7現在値: &b" : "&e▶ &7Current: &b") + ConfigEditor.formatValue(info.currentValue())
                + (badge.isEmpty() ? "" : " " + badge));
        if (info.temporary()) {
            lines.add((isJa ? "&e▶ &7保存値: &f" : "&e▶ &7Saved: &f") + ConfigEditor.formatValue(info.persistedValue()));
        }
        lines.add((isJa ? "&e▶ &7既定値: &f" : "&e▶ &7Default: &f") + ConfigEditor.formatValue(info.defaultValue()));
        lines.add((isJa ? "&e▶ &7型: &f" : "&e▶ &7Type: &f") + info.typeName());
        lines.add((isJa ? "&e▶ &7説明: &f" : "&e▶ &7Description: &f") + info.description());
        lines.add((isJa ? "&e▶ &7反映: " : "&e▶ &7Applies: ") + (info.restartRequired()
                ? (isJa ? "&eサーバー再起動後 (データパック定義)" : "&eAfter server restart (datapack)")
                : (isJa ? "&a即時反映" : "&aImmediate")));
        MessageUtils.sendPanel(plugin, sender, "command-config-info-title", lines);
    }

    private void sendConfigHelp(CommandSender sender, String label, boolean isJa) {
        String base = "/" + label + " config";
        List<String> lines = isJa
                ? List.of(
                "&e" + base + " get|info <項目> &7: 現在値・既定値・型・説明を表示",
                "&e" + base + " list [対象|ページ] [ページ] &7: 設定一覧・検索表示",
                "&e" + base + " edit <項目> <値> [temp|save] &7: 値を変更（省略時は temp=一時適用）",
                "&e" + base + " reset <項目> [temp|save] &7: 既定値へ戻す（省略時は temp）",
                "&e" + base + " diff &7: 既定値との差異・未保存の一時変更を一覧表示",
                "&e" + base + " save [all|ファイル名] &7: 一時変更をファイルへ保存",
                "&7対象例: &fconfig.anvil.max-anvil-cost / enchantments.grappler.max-range / vanilla_limits.limits.sharpness / loot.chests.chance")
                : List.of(
                "&e" + base + " get|info <key> &7: Show current value, default, type, and description",
                "&e" + base + " list [filter|page] [page] &7: List or filter settings",
                "&e" + base + " edit <key> <value> [temp|save] &7: Edit value (defaults to temp)",
                "&e" + base + " reset <key> [temp|save] &7: Reset to default (defaults to temp)",
                "&e" + base + " diff &7: Show modified and unsaved temporary changes",
                "&e" + base + " save [all|scope] &7: Persist temporary changes to disk",
                "&7Examples: &fconfig.anvil.max-anvil-cost / enchantments.grappler.max-range / vanilla_limits.limits.sharpness / loot.chests.chance");
        MessageUtils.sendPanel(plugin, sender, "command-config-help-title", lines);
    }

    private static String buildStatusBadge(ConfigEditor.SettingInfo info, boolean isJa) {
        List<String> tags = new ArrayList<>();
        if (info.temporary()) {
            tags.add(isJa ? "&d[一時]" : "&d[TEMP]");
        }
        if (info.modifiedFromDefault()) {
            tags.add(isJa ? "&6[変更]" : "&6[MOD]");
        }
        return String.join(" ", tags);
    }

    private static ConfigEditor.PersistenceMode parsePersistenceMode(String raw) {
        String normalized = CommandPolicy.normalize(raw);
        return switch (normalized) {
            case "temp", "temporary" -> ConfigEditor.PersistenceMode.TEMP;
            case "save", "persist", "file" -> ConfigEditor.PersistenceMode.SAVE;
            default -> null;
        };
    }

    private static Integer parsePositiveInt(String raw) {
        try {
            int value = Integer.parseInt(raw);
            return value > 0 ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
    private Integer level(CommandSender sender,String[] args,int index,CustomEnchant enchant) {
        if(args.length<=index) return 1;
        try {
            int value=Integer.parseInt(args[index]);
            if(value>=1 && value<=enchant.getMaxLevel()) return value;
        } catch(NumberFormatException ignored) {}
        MessageUtils.sendMessage(plugin,sender,"invalid-level",Map.of("level",args[index],"max",Integer.toString(enchant.getMaxLevel())));
        return null;
    }
    private void usage(CommandSender sender,String label,CommandPolicy.Entry entry) {
        MessageUtils.sendMessage(plugin,sender,"command-usage",Map.of("usage","/"+label+" "+entry.usage()));
    }
    private void handleDatapackStatus(CommandSender sender) {
        List<String> lines=new ArrayList<>();
        File directory=plugin.getDatapackExporter().getDatapackDir();
        String packName=plugin.getDatapackExporter().getDatapackPackName();
        lines.add(MessageUtils.format(plugin,"command-pack-id",Map.of("value",packName)));
        lines.add(MessageUtils.format(plugin,"command-pack-path",Map.of("value",directory==null ? "—" : directory.getPath())));
        lines.add(MessageUtils.format(plugin,"command-pack-files",Map.of("value",state(directory!=null && directory.exists()))));
        try {
            var pack=plugin.getServer().getDatapackManager().getPack(packName);
            lines.add(MessageUtils.format(plugin,"command-pack-registered",Map.of("value",state(pack!=null))));
            if(pack!=null) {
                lines.add(MessageUtils.format(plugin,"command-pack-enabled",Map.of("value",state(pack.isEnabled()))));
                lines.add(MessageUtils.format(plugin,"command-pack-compatibility",Map.of("value",pack.getCompatibility().toString())));
            }
        } catch(Exception ex) { lines.add(MessageUtils.format(plugin,"command-pack-api-error",Map.of("reason",String.valueOf(ex.getMessage())))); }
        MessageUtils.sendPanel(plugin,sender,"command-pack-title",lines);
    }
    private String state(boolean yes) { return plugin.getConfigManager().getMessage(yes ? "command-state-yes" : "command-state-no"); }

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

            ItemStack veinPick = new ItemStack(Material.NETHERITE_PICKAXE);
            applyEnchantSafely(veinPick, "vein_mining", 3);
            applyEnchantSafely(veinPick, "smelting_touch", 1);
            applyEnchantSafely(veinPick, "telepathy", 1);
            applyEnchantSafely(veinPick, "experience_boost", 3);
            items.add(veinPick);

            ItemStack shovel = new ItemStack(Material.DIAMOND_SHOVEL);
            applyEnchantSafely(shovel, "wide_mining", 1);
            applyEnchantSafely(shovel, "telepathy", 1);
            items.add(shovel);
        }

        if (giveAll || category.equals("forestry")) {
            ItemStack axe = new ItemStack(Material.DIAMOND_AXE);
            applyEnchantSafely(axe, "lumberjack", 1);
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
            applyEnchantSafely(sword, "executioner", 2);
            applyEnchantSafely(sword, "telepathy", 1);
            applyEnchantSafely(sword, "experience_boost", 3);
            items.add(sword);

            ItemStack shield = new ItemStack(Material.SHIELD);
            applyEnchantSafely(shield, "shield_of_thorn", 3);
            applyEnchantSafely(shield, "reflection", 3);
            applyEnchantSafely(shield, "light_shield", 3);
            items.add(shield);

            ItemStack chest = new ItemStack(Material.NETHERITE_CHESTPLATE);
            applyEnchantSafely(chest, "deflection", 3);
            applyEnchantSafely(chest, "anti_venom", 1);
            applyEnchantSafely(chest, "soulbound", 1);
            applyEnchantSafely(chest, "health_boost", 5);
            items.add(chest);
        }

        if (giveAll || category.equals("ranged")) {
            for (var spec : TestKitLayout.ranged()) {
                ItemStack weapon=new ItemStack(spec.material());
                TestKitLayout.resolveCustomLevels(spec,plugin.getRegistry()::getEnchant)
                        .forEach((id,level)->plugin.getRegistry().getEnchant(id).applyToItem(weapon,level));
                spec.vanilla().forEach((id,level)->weapon.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.getByKey(org.bukkit.NamespacedKey.minecraft(id)),level));
                var meta=weapon.getItemMeta();
                meta.setDisplayName(ChatColor.AQUA + "[EEB検証] " + spec.name() + (spec.material()==Material.BOW ? " / 弓":" / クロスボウ"));
                weapon.setItemMeta(meta); items.add(weapon);
            }
            items.add(new ItemStack(Material.ARROW, 64));
            ItemStack rockets = new ItemStack(Material.FIREWORK_ROCKET,32);
            var rocketMeta=(org.bukkit.inventory.meta.FireworkMeta)rockets.getItemMeta();
            rocketMeta.setPower(1);
            rocketMeta.addEffect(org.bukkit.FireworkEffect.builder().with(org.bukkit.FireworkEffect.Type.BALL_LARGE)
                    .withColor(org.bukkit.Color.RED,org.bukkit.Color.ORANGE).trail(true).build());
            rockets.setItemMeta(rocketMeta); items.add(rockets);
            items.add(new ItemStack(Material.SPECTRAL_ARROW,16));
            ItemStack tipped=new ItemStack(Material.TIPPED_ARROW,16);
            var tippedMeta=(org.bukkit.inventory.meta.PotionMeta)tipped.getItemMeta();
            tippedMeta.setBasePotionType(org.bukkit.potion.PotionType.HEALING);
            tipped.setItemMeta(tippedMeta); items.add(tipped);
        }

        if (giveAll || category.equals("armor")) {
            ItemStack helm = new ItemStack(Material.NETHERITE_HELMET);
            applyEnchantSafely(helm, "night_vision", 1);
            items.add(helm);

            ItemStack chest = new ItemStack(Material.NETHERITE_CHESTPLATE);
            applyEnchantSafely(chest, "deflection", 3);
            applyEnchantSafely(chest, "anti_venom", 1);
            applyEnchantSafely(chest, "health_boost", 5);
            items.add(chest);

            ItemStack legs = new ItemStack(Material.NETHERITE_LEGGINGS);
            items.add(legs);

            ItemStack boots = new ItemStack(Material.NETHERITE_BOOTS);
            applyEnchantSafely(boots, "agility", 2);
            applyEnchantSafely(boots, "leaping", 2);
            applyEnchantSafely(boots, "antigravity", 1);
            applyEnchantSafely(boots, "flight", 1);
            items.add(boots);

            ItemStack acroBoots = new ItemStack(Material.NETHERITE_BOOTS);
            applyEnchantSafely(acroBoots, "agility", 2);
            applyEnchantSafely(acroBoots, "acrobatics", 3);
            items.add(acroBoots);
        }

        if (giveAll || category.equals("books")) {
            for (CustomEnchant enchant : plugin.getRegistry().getEnabledEnchants()) {
                items.add(enchant.createBook(enchant.getMaxLevel()));
            }
        }

        for (ItemStack it : items) {
            giveOrDrop(player, it);
        }

        MessageUtils.sendMessage(plugin, player, "command-testkit-given", Map.of("category",category,"count",Integer.toString(items.size())));
        if (giveAll || category.equals("ranged")) {
            MessageUtils.sendMessage(plugin, player, "command-testkit-warning");
        }
    }

    private void giveOrDrop(Player player, ItemStack item) {
        for (ItemStack leftover : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private void applyEnchantSafely(ItemStack item, String id, int level) {
        CustomEnchant e = plugin.getRegistry().getEnchant(id);
        if (e != null && e.isEnabled() && e.canEnchantItem(item)
                && plugin.getRegistry().getEnchantsOnItem(item).keySet().stream().noneMatch(e::conflictsWith)) {
            e.applyToItem(item, Math.min(level, e.getMaxLevel()));
        }
    }

    private void sendHelp(CommandSender sender,String label,CommandPolicy.Scope scope) {
        boolean shown=false;
        for(CommandPolicy.Scope group:CommandPolicy.Scope.values()) {
            if(scope!=null && scope!=group) continue;
            List<String> lines=new ArrayList<>();
            for(CommandPolicy.Entry entry:CommandPolicy.available(group,sender::hasPermission,sender instanceof Player)) {
                String usage="/"+label+(group==CommandPolicy.Scope.ADMIN ? " admin" : "")+" "+entry.usage();
                lines.add("&e"+usage+" &7: "+plugin.getConfigManager().getMessage("command-help-"+entry.name()));
            }
            if(!lines.isEmpty()) {
                MessageUtils.sendPanel(plugin,sender,group==CommandPolicy.Scope.USER ? "command-help-title-user" : "command-help-title-admin",lines);
                shown=true;
            }
        }
        if(!shown) MessageUtils.sendMessage(plugin,sender,"no-permission");
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args) {
        return CommandSuggestions.suggest(args,sender::hasPermission,sender instanceof Player,()-> {
            Map<String,Integer> enchants=new LinkedHashMap<>();
            CommandPolicy.Route route=CommandPolicy.route(args);
            boolean apply=!route.arguments().isEmpty() && route.arguments().getFirst().equalsIgnoreCase("enchant");
            for(CustomEnchant enchant:plugin.getRegistry().getEnabledEnchants()) {
                if(apply && sender instanceof Player player) {
                    ItemStack held=player.getInventory().getItemInMainHand();
                    if(!enchant.canEnchantItem(held) || plugin.getRegistry().getEnchantsOnItem(held).keySet().stream().anyMatch(enchant::conflictsWith)) continue;
                }
                enchants.put(enchant.getId(),enchant.getMaxLevel());
            }
            return enchants;
        },()->Bukkit.getOnlinePlayers().stream().filter(player->!(sender instanceof Player viewer) || viewer.canSee(player)).map(Player::getName).toList(),
                new CommandSuggestions.ConfigSuggestionsProvider() {
                    @Override public List<String> keys() {
                        ConfigEditor editor = plugin.getConfigManager().getConfigEditor();
                        return editor != null ? editor.allKeys() : List.of();
                    }
                    @Override public List<String> valuesFor(String key) {
                        ConfigEditor editor = plugin.getConfigManager().getConfigEditor();
                        return editor != null ? editor.suggestValues(key) : List.of();
                    }
                });
    }
}
