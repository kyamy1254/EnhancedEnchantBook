package net.akabox.enhancedenchantbook.listener;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ScopedApplicationsTest {
    @Test void onlyMatchingApplicationIsSkippedDuringItsOwnCallback() {
        var guard=new ScopedApplications<String>();
        guard.run("player-a:poison:100",()->{
            assertTrue(guard.contains("player-a:poison:100"));
            assertFalse(guard.contains("player-b:poison:100"));
            assertFalse(guard.contains("player-a:wither:100"));
            assertFalse(guard.contains("player-a:poison:200"));
        });
        assertFalse(guard.contains("player-a:poison:100"));
    }
    @Test void nestedMatchingScopesKeepOuterGuardAndExceptionCleansUp() {
        var guard=new ScopedApplications<String>();
        assertThrows(IllegalStateException.class,()->guard.run("same",()->{
            guard.run("same",()->assertTrue(guard.contains("same")));
            assertTrue(guard.contains("same"));throw new IllegalStateException();
        }));
        assertFalse(guard.contains("same"));
    }
}
