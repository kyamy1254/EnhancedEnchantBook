package net.akabox.enhancedenchantbook.command;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** No Bukkit access occurs until the requested route has passed authorization. */
public final class CommandSuggestions {
    private CommandSuggestions() {}
    public static List<String> suggest(String[] raw, Predicate<String> permissions, boolean player,
                                       Supplier<Map<String,Integer>> enchantments,
                                       Supplier<List<String>> visiblePlayers) {
        if (!CommandPolicy.canUse(permissions,player)) return List.of();
        String[] input = raw.length==0 ? new String[]{""} : raw;
        if (input.length==1) {
            List<String> groups=new ArrayList<>(List.of("help"));
            CommandPolicy.available(CommandPolicy.Scope.USER,permissions,player).forEach(entry->groups.add(entry.name()));
            if (!CommandPolicy.available(CommandPolicy.Scope.ADMIN,permissions,player).isEmpty()) groups.add("admin");
            return matching(groups,input[0]);
        }
        CommandPolicy.Route route=CommandPolicy.route(input);
        List<String> args=route.arguments();
        if (route.scope()!=null && CommandPolicy.available(route.scope(),permissions,player).isEmpty()) return List.of();
        if (route.scope()!=null && args.size()==1) {
            List<String> names=new ArrayList<>(List.of("help"));
            CommandPolicy.available(route.scope(),permissions,player).forEach(entry->names.add(entry.name()));
            return matching(names,args.getFirst());
        }
        if (args.size()<2) return List.of();
        CommandPolicy.Entry entry=CommandPolicy.entry(args.getFirst());
        if (entry==null || route.scope()!=null && entry.scope()!=route.scope()
                || !entry.available(permissions,player)) return List.of();
        String prefix=args.getLast();
        int index=args.size()-1;
        if (index==1 && entry.name().equals("give")) return matching(visiblePlayers.get(),prefix);
        if (index==1 && entry.name().equals("list")) {
            List<String> choices=new ArrayList<>(CommandPolicy.LIST_CATEGORIES);
            choices.addAll(List.of("1","2","3","4","5"));
            return matching(choices,prefix);
        }
        if (index==1 && entry.name().equals("testkit")) return matching(CommandPolicy.CATEGORIES,prefix);
        if (index==1 && entry.name().equals("datapack")) return matching(List.of("status","reload"),prefix);
        int enchantIndex=entry.name().equals("give") ? 2 : 1;
        if (!Set.of("book","give","enchant").contains(entry.name())) return List.of();
        if (index==enchantIndex) {
            Collection<String> ids=enchantments.get().keySet();
            if (prefix.contains(":")) ids=ids.stream().map(id->"enhancedenchantbook:"+id).toList();
            return matching(ids,prefix);
        }
        if (index==enchantIndex+1) {
            String id=CommandPolicy.normalize(args.get(enchantIndex));
            if (id.startsWith("enhancedenchantbook:")) id=id.substring("enhancedenchantbook:".length());
            Integer maximum=enchantments.get().get(id);
            if (maximum==null) return List.of();
            List<String> levels=new ArrayList<>();
            for(int level=1;level<=Math.min(255,maximum);level++) levels.add(Integer.toString(level));
            return matching(levels,prefix);
        }
        return List.of();
    }
    private static List<String> matching(Collection<String> choices,String prefix) {
        String normalized=CommandPolicy.normalize(prefix);
        return choices.stream().filter(value->CommandPolicy.normalize(value).startsWith(normalized))
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
}
