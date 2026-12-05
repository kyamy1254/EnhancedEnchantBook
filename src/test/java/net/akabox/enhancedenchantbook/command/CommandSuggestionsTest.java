package net.akabox.enhancedenchantbook.command;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.function.*;
import static org.junit.jupiter.api.Assertions.*;

class CommandSuggestionsTest {
    private static final Predicate<String> USER=Set.of("enhancedenchantbook.use","enhancedenchantbook.gui","enhancedenchantbook.extract")::contains;
    private static final Predicate<String> ADMIN=permission->true;
    private static final Supplier<Map<String,Integer>> ENCHANTS=()->Map.of("agility",2,"auto_shot",3,"experience_boost",12);
    private static final CommandSuggestions.ConfigSuggestionsProvider CONFIG=new CommandSuggestions.ConfigSuggestionsProvider() {
        @Override public List<String> keys() {
            return List.of("config.anvil.max-anvil-cost","config.language","enchantments.grappler.max-range","loot.chests.chance");
        }
        @Override public List<String> valuesFor(String key) {
            return switch(key) {
                case "config.language" -> List.of("ja","en");
                case "config.anvil.max-anvil-cost" -> List.of("50");
                default -> List.of();
            };
        }
    };
    private List<String> complete(Predicate<String> permissions,boolean player,String... args) {
        return CommandSuggestions.suggest(args,permissions,player,ENCHANTS,()->List.of("Alice","Bob"),CONFIG);
    }
    @Test void rootOffersUserLeavesAndTheAuthorizedAdminGroup() {
        assertEquals(List.of("extract","help","list","menu"),complete(USER,true,""));
        assertEquals(List.of("admin","extract","help","list","menu"),complete(ADMIN,true,""));
        assertEquals(List.of("admin"),complete(ADMIN,true,"AD"));
    }
    @Test void rootUserHelpRespectsIndividualPermissionDenials() {
        assertEquals(List.of("extract","help","list","menu"),complete(USER,true,""));
        assertEquals(List.of("help","menu"),complete("enhancedenchantbook.gui"::equals,true,""));
        assertEquals(List.of("help","list"),complete(USER,false,""));
    }
    @Test void unauthorizedManualAdminArgumentsNeverReadProtectedProviders() {
        Supplier<Map<String,Integer>> deniedEnchants=()->{throw new AssertionError("unauthorized enchant lookup");};
        Supplier<List<String>> deniedPlayers=()->{throw new AssertionError("unauthorized player lookup");};
        for(String[] args:List.of(new String[]{"admin","give",""},new String[]{"give",""},new String[]{"book","a"},new String[]{"book","agility",""},new String[]{"admin","datapack",""}))
            assertTrue(CommandSuggestions.suggest(args,USER,true,deniedEnchants,deniedPlayers).isEmpty());
    }
    @Test void adminGroupDoesNotAcceptUserCommands() {
        assertTrue(complete(ADMIN,true,"user","give","").isEmpty());
        assertTrue(complete(ADMIN,true,"admin","extract","").isEmpty());
    }
    @Test void completionSupportsPlayerEnchantAndGiveLevelArguments() {
        assertEquals(List.of("Alice"),complete(ADMIN,true,"admin","give","a"));
        assertEquals(List.of("agility","auto_shot","experience_boost"),complete(ADMIN,true,"admin","give","Alice",""));
        assertEquals(List.of("1","2","3"),complete(ADMIN,true,"admin","give","Alice","auto_shot",""));
        assertEquals(List.of("1","2","3"),complete(ADMIN,true,"give","Alice","auto_shot",""));
    }
    @Test void levelCompletionFiltersPartialInputAndRejectsUnknownEnchantments() {
        assertEquals(List.of("1","10","11","12"),complete(ADMIN,true,"admin","book","experience_boost","1"));
        assertTrue(complete(ADMIN,true,"admin","book","disabled","").isEmpty());
        assertTrue(complete(ADMIN,true,"admin","give","Alice","agility","9").isEmpty());
    }
    @Test void namespacedAndCaseInsensitiveEnchantArgumentsWork() {
        assertEquals(List.of("enhancedenchantbook:agility","enhancedenchantbook:auto_shot"),complete(ADMIN,true,"admin","book","enhancedenchantbook:a"));
        assertEquals(List.of("1","2"),complete(ADMIN,true,"admin","book","ENHANCEDENCHANTBOOK:AGILITY",""));
        assertTrue(complete(ADMIN,true,"book","minecraft:agility","").isEmpty());
    }
    @Test void categoriesAndDatapackActionsAreLimitedToTheirActualArgumentSlots() {
        assertEquals(List.of("forestry"),complete(ADMIN,true,"admin","testkit","for"));
        assertEquals(List.of("reload","status"),complete(ADMIN,true,"admin","datapack",""));
        assertTrue(complete(ADMIN,true,"admin","reload","").isEmpty());
        assertTrue(complete(ADMIN,true,"admin","datapack","status","").isEmpty());
    }
    @Test void consoleAndDeniedRootsHaveNoPlayerOnlyOrSensitiveSuggestions() {
        assertEquals(List.of("config","datapack","give","help","reload"),complete(ADMIN,false,"admin",""));
        assertTrue(complete(ADMIN,false,"admin","book","").isEmpty());
        assertTrue(complete(permission->false,true,"").isEmpty());
    }
    @Test void configCompletionChecksPermissionAndCompletesActionsKeysValuesAndModes() {
        CommandSuggestions.ConfigSuggestionsProvider deniedConfig=new CommandSuggestions.ConfigSuggestionsProvider() {
            @Override public List<String> keys() { throw new AssertionError("unauthorized config lookup"); }
            @Override public List<String> valuesFor(String key) { throw new AssertionError("unauthorized config value lookup"); }
        };
        assertTrue(CommandSuggestions.suggest(new String[]{"admin","config","edit",""},USER,true,ENCHANTS,List::of,deniedConfig).isEmpty());
        assertEquals(List.of("diff","edit","get","help","info","list","reset","save"),complete(ADMIN,false,"admin","config",""));
        assertEquals(List.of("config.anvil.max-anvil-cost","config.language"),complete(ADMIN,false,"admin","config","edit","config."));
        assertEquals(List.of("enchantments.grappler.max-range"),complete(ADMIN,false,"admin","config","get","grappler"));
        assertEquals(List.of("en","ja"),complete(ADMIN,false,"admin","config","edit","config.language",""));
        assertEquals(List.of("save","temp"),complete(ADMIN,false,"admin","config","edit","config.language","en",""));
        assertEquals(List.of("save","temp"),complete(ADMIN,false,"admin","config","reset","config.language",""));
        assertEquals(List.of("all","config","enchantments","loot","vanilla_limits"),complete(ADMIN,false,"admin","config","save",""));
        assertEquals(List.of("1","2","3","all","config","enchantments","enchantments.grappler","loot","vanilla_limits"),complete(ADMIN,false,"admin","config","list",""));
    }
}
