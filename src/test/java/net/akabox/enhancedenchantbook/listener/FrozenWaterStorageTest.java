package net.akabox.enhancedenchantbook.listener;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static net.akabox.enhancedenchantbook.listener.FrozenWaterStorage.*;

class FrozenWaterStorageTest {
    @Test void roundTripsSourceAndAllFlowingWaterLevelsWithWallClockDeadline() {
        for (int level=0;level<=15;level++) {
            var records=List.of(new SavedIce(-1,-64,-17,level,1800000000500L));
            assertEquals(records,decode(encode(records),-1,-2,-64,320));
        }
    }
    @Test void nullAndEmptyJournalHaveNoReservations() {
        assertEquals(List.of(),decode(null,0,0,-64,320));
        assertEquals(List.of(),decode(encode(List.of()),0,0,-64,320));
    }
    @Test void rejectsWrongChunkHeightInvalidWaterAndDeadline() {
        for (SavedIce ice : List.of(new SavedIce(16,80,0,0,1),new SavedIce(0,320,0,0,1),
                new SavedIce(0,-65,0,0,1),new SavedIce(0,80,0,16,1),new SavedIce(0,80,0,-1,1),new SavedIce(0,80,0,0,0)))
            assertThrows(IllegalArgumentException.class,()->decode(encode(List.of(ice)),0,0,-64,320));
    }
    @Test void rejectsUnknownVersionMalformedAndDuplicateReservations() {
        for (String journal : List.of("2\n","1\n0,80,0,0\n","1\n0,80,0,0,nope\n","1\n0,80,0,0,1\n0,80,0,1,2\n"))
            assertThrows(IllegalArgumentException.class,()->decode(journal,0,0,-64,320));
    }
    @Test void expiredDeadlineIsRetainedForRecoveryAndInputIsBounded() {
        var saved=new SavedIce(0,80,0,7,1);
        assertEquals(List.of(saved),decode(encode(List.of(saved)),0,0,-64,320));
        assertThrows(IllegalArgumentException.class,()->decode("1\n"+" ".repeat(400001),0,0,-64,320));
    }
}
