package net.akabox.enhancedenchantbook.command;

import java.util.*;
import java.util.function.Predicate;

/** Execution, help and completion share this permission and argument schema. */
public final class CommandPolicy {
    private CommandPolicy() {}
    public enum Scope { USER, ADMIN }
    public record Entry(String name, Scope scope, String permission, boolean playerOnly,
                        String usage, int minArguments, int maxArguments) {
        public boolean available(Predicate<String> permissions, boolean player) {
            return permissions.test(permission) && (!playerOnly || player);
        }
        public boolean accepts(int arguments) {
            return arguments >= minArguments && arguments <= maxArguments;
        }
    }
    public record Route(Scope scope, List<String> arguments) {}
    public static final List<String> CATEGORIES = List.of("all", "mining", "forestry", "farming", "combat", "ranged", "armor", "books");
    public static final List<String> LIST_CATEGORIES = List.of("all", "mining", "farming", "combat", "ranged", "armor");
    public static final List<String> CONFIG_ACTIONS = List.of("diff", "edit", "get", "help", "info", "list", "reset", "save");
    public static final List<String> CONFIG_MODES = List.of("temp", "save");
    public static final List<String> CONFIG_SCOPES = List.of("all", "config", "enchantments", "loot", "vanilla_limits");
    private static final List<Entry> ENTRIES = List.of(
            new Entry("menu",Scope.USER,"enhancedenchantbook.gui",true,"menu",0,0),
            new Entry("list",Scope.USER,"enhancedenchantbook.use",false,"list [category|page]",0,1),
            new Entry("extract",Scope.USER,"enhancedenchantbook.extract",true,"extract",0,0),
            new Entry("book",Scope.ADMIN,"enhancedenchantbook.admin",true,"book <enchant> [level]",1,2),
            new Entry("give",Scope.ADMIN,"enhancedenchantbook.admin",false,"give <player> <enchant> [level]",2,3),
            new Entry("enchant",Scope.ADMIN,"enhancedenchantbook.admin",true,"enchant <enchant> [level]",1,2),
            new Entry("testkit",Scope.ADMIN,"enhancedenchantbook.admin",true,"testkit [category]",0,1),
            new Entry("datapack",Scope.ADMIN,"enhancedenchantbook.admin",false,"datapack <status|reload>",1,1),
            new Entry("config",Scope.ADMIN,"enhancedenchantbook.admin",false,"config <edit|get|info|list|reset|diff|save> ...",0,4),
            new Entry("reload",Scope.ADMIN,"enhancedenchantbook.admin",false,"reload",0,0));
    public static String normalize(String value) { return value.toLowerCase(Locale.ROOT); }
    public static Entry entry(String name) {
        String canonical = normalize(name);
        if (canonical.equals("gui")) canonical="menu";
        for (Entry entry:ENTRIES) if (entry.name().equals(canonical)) return entry;
        return null;
    }
    public static Route route(String[] raw) {
        List<String> arguments = new ArrayList<>(Arrays.asList(raw));
        Scope scope = null;
        if (!arguments.isEmpty()) {
            String first=normalize(arguments.getFirst());
            if (first.equals("admin")) {
                scope=Scope.ADMIN;
                arguments.removeFirst();
            }
        }
        return new Route(scope,List.copyOf(arguments));
    }
    public static List<Entry> available(Scope scope, Predicate<String> permissions, boolean player) {
        return ENTRIES.stream().filter(entry -> (scope==null || entry.scope()==scope)
                && entry.available(permissions,player)).toList();
    }
    public static boolean canUse(Predicate<String> permissions, boolean player) {
        return !available(null,permissions,player).isEmpty();
    }
}
