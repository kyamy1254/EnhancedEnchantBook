package net.akabox.enhancedenchantbook.listener;
import org.junit.jupiter.api.Test;
import org.bukkit.util.Vector;
import static org.junit.jupiter.api.Assertions.*;
class AimingMathTest {
    @Test void bowChargeUsesVanillaCurveAndSaturates() { assertEquals(0,AimingMath.bowCharge(0));assertEquals(1,AimingMath.bowCharge(20));assertEquals(1,AimingMath.bowCharge(100));assertEquals(5d/12,AimingMath.bowCharge(10),1e-9); }
    @Test void threeLockStagesHaveDistinctBoundaries() { assertEquals(1,AimingMath.lockStage(0,10));assertEquals(1,AimingMath.lockStage(9,10));assertEquals(2,AimingMath.lockStage(10,10));assertEquals(3,AimingMath.lockStage(20,10));assertEquals(3,AimingMath.lockStage(100,10)); }
    @Test void guidanceTurnsByBoundedAngleWithoutAddingSpeed() { var value=AimingMath.turn(new Vector(3,0,0),new Vector(0,0,10),6);assertEquals(3,value.length(),1e-9);assertEquals(Math.toRadians(6),value.angle(new Vector(1,0,0)),1e-6); }
    @Test void oppositeAndZeroDirectionsRemainFinite() { assertEquals(new Vector(),AimingMath.turn(new Vector(),new Vector(1,0,0),6));var value=AimingMath.turn(new Vector(3,0,0),new Vector(-1,0,0),6);assertEquals(3,value.length(),1e-9);assertTrue(Double.isFinite(value.getY())); }
    @Test void closeAimDoesNotOvershoot() { Vector target=new Vector(1,.01,0);assertEquals(0,AimingMath.turn(new Vector(3,0,0),target,6).angle(target),1e-6); }
    @Test void airAndWaterPredictionRetainGravity() { var air=AimingMath.nextVelocity(new Vector(3,0,0),false);var water=AimingMath.nextVelocity(new Vector(3,0,0),true);assertEquals(2.97,air.getX(),1e-9);assertEquals(1.8,water.getX(),1e-9);assertEquals(-.05,water.getY());assertTrue(AimingMath.nextVelocity(water,true).getY()<-.05); }
    @Test void privateGlowPreservesEveryOtherFlagAndTheRealGlowOnClear() { for(int flags=0;flags<256;flags++) { assertEquals(flags|64,AimingMath.glowFlags((byte)flags,true)&255);assertEquals(flags,AimingMath.glowFlags((byte)flags,false)&255); } }
}
