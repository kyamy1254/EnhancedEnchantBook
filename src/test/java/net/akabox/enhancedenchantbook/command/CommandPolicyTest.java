package net.akabox.enhancedenchantbook.command;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.function.Predicate;
import static org.junit.jupiter.api.Assertions.*;

class CommandPolicyTest {
    private static Predicate<String> permissions(String... values) { return Set.of(values)::contains; }
    @Test void generalPermissionsDoNotExposeAdminLeaves() {
        var user=permissions("enhancedenchantbook.use","enhancedenchantbook.gui","enhancedenchantbook.extract");
        assertEquals(Set.of("menu","list","extract"),new HashSet<>(CommandPolicy.available(null,user,true).stream().map(CommandPolicy.Entry::name).toList()));
        assertTrue(CommandPolicy.available(CommandPolicy.Scope.ADMIN,user,true).isEmpty());
    }
    @Test void individualGrantsAndDenialsControlAllUserHelpEntries() {
        var guiOnly=permissions("enhancedenchantbook.gui");
        assertTrue(CommandPolicy.canUse(guiOnly,true));
        assertFalse(CommandPolicy.canUse(guiOnly,false));
        assertEquals(List.of("menu"),CommandPolicy.available(null,guiOnly,true).stream().map(CommandPolicy.Entry::name).toList());
        assertEquals(List.of("extract"),CommandPolicy.available(null,permissions("enhancedenchantbook.extract"),true).stream().map(CommandPolicy.Entry::name).toList());
    }
    @Test void adminOnlyAccountsDoNotDependOnUsePermission() {
        var admin=permissions("enhancedenchantbook.admin");
        assertTrue(CommandPolicy.canUse(admin,true));
        assertTrue(CommandPolicy.available(CommandPolicy.Scope.USER,admin,true).isEmpty());
        assertEquals(7,CommandPolicy.available(CommandPolicy.Scope.ADMIN,admin,true).size());
    }
    @Test void consoleHelpOnlyContainsCommandsItCanExecute() {
        var admin=permissions("enhancedenchantbook.admin");
        assertEquals(Set.of("give","datapack","config","reload"),new HashSet<>(CommandPolicy.available(null,admin,false).stream().map(CommandPolicy.Entry::name).toList()));
    }
    @Test void groupedAndLegacySpellingsResolveToTheSameLeaf() {
        assertEquals(CommandPolicy.Scope.ADMIN,CommandPolicy.route(new String[]{"AdMiN","give","Alex"}).scope());
        assertEquals(List.of("give","Alex"),CommandPolicy.route(new String[]{"AdMiN","give","Alex"}).arguments());
        assertNull(CommandPolicy.route(new String[]{"give","Alex"}).scope());
        assertEquals(CommandPolicy.entry("menu"),CommandPolicy.entry("GUI"));
        assertEquals(List.of("menu"),CommandPolicy.route(new String[]{"menu"}).arguments());
    }
    @Test void extraOrMissingArgumentsCannotSilentlyChangeTheOperation() {
        var give=CommandPolicy.entry("give");
        assertFalse(give.accepts(1)); assertTrue(give.accepts(2)); assertTrue(give.accepts(3)); assertFalse(give.accepts(4));
        assertFalse(CommandPolicy.entry("extract").accepts(1));
        assertFalse(CommandPolicy.canUse(permissions(),true));
    }
    @Test void normalizationIsStableUnderTurkishLocale() {
        Locale previous=Locale.getDefault();
        try { Locale.setDefault(Locale.forLanguageTag("tr-TR")); assertEquals(CommandPolicy.Scope.ADMIN,CommandPolicy.route(new String[]{"ADMIN"}).scope()); }
        finally { Locale.setDefault(previous); }
    }
}
