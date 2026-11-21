package net.akabox.enhancedenchantbook.listener;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientTargetTeamTest {
    public enum LegacyColor { RED }
    public enum ModernColor { RED }
    public static class LegacyTeam {
        LegacyColor color;
        public void setColor(LegacyColor value) { color=value; }
    }
    public static class ModernTeam {
        java.util.Optional<ModernColor> color=java.util.Optional.empty();
        public void setColor(java.util.Optional<ModernColor> value) { color=value; }
    }
    @Test void legacyServerReceivesItsPlainColorEnum() throws Exception {
        var team=new LegacyTeam();
        var binding=ClientTargetTeam.colorBinding(LegacyTeam.class,LegacyColor.class,null);
        binding.setter().invoke(team,binding.value());
        assertEquals(LegacyColor.RED,team.color);
    }
    @Test void newerServerReceivesItsOptionalTeamColor() throws Exception {
        var team=new ModernTeam();
        var binding=ClientTargetTeam.colorBinding(ModernTeam.class,LegacyColor.class,ModernColor.class);
        binding.setter().invoke(team,binding.value());
        assertEquals(java.util.Optional.of(ModernColor.RED),team.color);
    }
    @Test void privateTeamPreservesViewerRelativeNameVisibility() {
        assertEquals("ALWAYS",ClientTargetTeam.visibilityForViewer("HIDE_FOR_OTHER_TEAMS",true));
        assertEquals("NEVER",ClientTargetTeam.visibilityForViewer("HIDE_FOR_OTHER_TEAMS",false));
        assertEquals("NEVER",ClientTargetTeam.visibilityForViewer("HIDE_FOR_OWN_TEAM",true));
        assertEquals("ALWAYS",ClientTargetTeam.visibilityForViewer("HIDE_FOR_OWN_TEAM",false));
        for(boolean same:new boolean[]{true,false}) {
            assertEquals("ALWAYS",ClientTargetTeam.visibilityForViewer("ALWAYS",same));
            assertEquals("NEVER",ClientTargetTeam.visibilityForViewer("NEVER",same));
        }
    }
    @Test void privateTeamPreservesViewerRelativeCollisionRules() {
        assertEquals("NEVER",ClientTargetTeam.collisionForViewer("PUSH_OTHER_TEAMS",true));
        assertEquals("ALWAYS",ClientTargetTeam.collisionForViewer("PUSH_OTHER_TEAMS",false));
        assertEquals("ALWAYS",ClientTargetTeam.collisionForViewer("PUSH_OWN_TEAM",true));
        assertEquals("NEVER",ClientTargetTeam.collisionForViewer("PUSH_OWN_TEAM",false));
        for(boolean same:new boolean[]{true,false}) {
            assertEquals("ALWAYS",ClientTargetTeam.collisionForViewer("ALWAYS",same));
            assertEquals("NEVER",ClientTargetTeam.collisionForViewer("NEVER",same));
        }
    }
}
