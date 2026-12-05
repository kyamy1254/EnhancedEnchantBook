package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.enchantment.impl.ranged.HomingShotEnchant;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AimingVisibilityTest {
    @Test void configuredImpactRadiusPreservesTheSurfacePlane() {
        for(Vector point:AimingMath.impactRing(new Vector(1,0,0),1.5)) {
            assertEquals(1.5,point.length(),1e-9);
            assertEquals(0,point.getX(),1e-9);
        }
    }
    @Test void retentionIsWiderOnlyAfterCaptureCompletes() {
        var direction=new Vector(0,0,1);
        var edge=new Vector(10,0,20);
        assertFalse(AimingMath.withinCone(direction,edge,AimingMath.lockCone(false,12,27)));
        assertTrue(AimingMath.withinCone(direction,edge,AimingMath.lockCone(true,12,27)));
        assertFalse(AimingMath.withinCone(direction,new Vector(11,0,20),27));
        assertEquals(new Vector(10,0,20),edge);
    }
    @Test void acquisitionConeIsTwelveDegreesAndRejectsZeroOrBehind() {
        var direction=new Vector(0,0,1);
        assertTrue(AimingMath.withinCone(direction,new Vector(Math.tan(Math.toRadians(11))*20,0,20),12));
        assertFalse(AimingMath.withinCone(direction,new Vector(Math.tan(Math.toRadians(13))*20,0,20),12));
        assertFalse(AimingMath.withinCone(direction,new Vector(),12));
        assertFalse(AimingMath.withinCone(direction,new Vector(0,0,-20),27));
    }
    @Test void progressIsBoundedAndCompletesOnTheThirdSound() {
        assertEquals(0,AimingMath.lockProgress(-1,10));
        assertEquals(.5,AimingMath.lockProgress(10,10));
        assertEquals(1,AimingMath.lockProgress(20,10));
        assertEquals(1,AimingMath.lockProgress(Integer.MAX_VALUE,100));
    }
    @Test void nearClipOmitsTheFirstFourBlocksInAnyDirection() {
        assertFalse(AimingMath.outsideNearClip(new Vector(0,0,3.99),4));
        assertFalse(AimingMath.outsideNearClip(new Vector(0,-3.99,0),4));
        assertTrue(AimingMath.outsideNearClip(new Vector(0,0,4),4));
        assertTrue(AimingMath.outsideNearClip(new Vector(3,3,0),4));
    }
    @Test void impactRingLiesOnEitherGroundOrWallWithFiniteOffsets() {
        for(Vector normal:new Vector[]{new Vector(0,1,0),new Vector(1,0,0),new Vector(0,0,-1),new Vector()}) {
            var original=normal.clone();var ring=AimingMath.impactRing(normal);
            assertEquals(12,ring.length);
            for(Vector point:ring) {
                assertEquals(.28,point.length(),1e-9);
                assertEquals(0,point.dot(normal),1e-9);
                assertTrue(Double.isFinite(point.getY()));
            }
            assertEquals(original,normal);
        }
    }
    @Test void levelsGiveDifferentCorrectionWithoutChangingDamage() {
        var enchant=new HomingShotEnchant(null);
        assertEquals(3,enchant.getMaxLevel());
        for(int level=1;level<=3;level++) {
            double degrees=enchant.turnDegrees(level);
            assertEquals(3*level,degrees);
            Vector turned=AimingMath.turn(new Vector(3,0,0),new Vector(0,0,20),degrees);
            assertEquals(Math.toRadians(degrees),turned.angle(new Vector(1,0,0)),1e-6);
            assertEquals(3,turned.length(),1e-9);
        }
        assertEquals(3,enchant.turnDegrees(0));assertEquals(9,enchant.turnDegrees(255));
    }
}
