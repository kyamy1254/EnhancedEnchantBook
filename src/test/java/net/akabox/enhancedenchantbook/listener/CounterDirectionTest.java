package net.akabox.enhancedenchantbook.listener;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CounterDirectionTest {
    @Test void returnsTowardShooterEvenWhenPlayerLooksTheOtherWay() {
        assertEquals(new Vector(0,0,-1),CounterDirection.aim(new Vector(3,4,5),new Vector(3,4,-5),
                new Vector(1,0,0),new Vector(0,0,1)));
    }
    @Test void aimsUpTowardElevatedShooterWithoutMutatingInputs() {
        var origin=new Vector(2,3,4);var shooter=new Vector(2,13,4);
        assertEquals(new Vector(0,1,0),CounterDirection.aim(origin,shooter,new Vector(),new Vector(1,0,0)));
        assertEquals(new Vector(2,3,4),origin);assertEquals(new Vector(2,13,4),shooter);
    }
    @Test void missingOrCoincidentShooterUsesReversedIncomingVelocity() {
        var incoming=new Vector(2,0,0);
        assertEquals(new Vector(-1,0,0),CounterDirection.aim(new Vector(),null,incoming,new Vector(0,0,1)));
        assertEquals(new Vector(-1,0,0),CounterDirection.aim(new Vector(),new Vector(),incoming,new Vector(0,0,1)));
        assertEquals(new Vector(2,0,0),incoming);
    }
    @Test void invalidOrStationaryIncomingUsesGazeWithFiniteFinalFallback() {
        assertEquals(new Vector(0,0,-1),CounterDirection.aim(new Vector(),null,new Vector(Double.NaN,0,0),new Vector(0,0,-3)));
        assertEquals(new Vector(0,0,1),CounterDirection.aim(new Vector(),null,new Vector(),new Vector()));
    }
}
