package net.akabox.enhancedenchantbook.listener;

import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HarpoonProjectilesTest {
    @Test void tridentDirectDamageMatchesArrowBaseTimesOriginalDrawSpeed() {
        assertEquals(6,HarpoonProjectiles.arrowDamage(2,3));
        assertEquals(2,HarpoonProjectiles.arrowDamage(2,.7));
        assertEquals(17,HarpoonProjectiles.arrowDamage(5.5,3)); // A plugin-modified base, before critical bonus.
        assertEquals(0,HarpoonProjectiles.arrowDamage(2,0));
        assertEquals(0,HarpoonProjectiles.arrowDamage(-1,3));
    }
    @Test void vanillaPowerIsAppliedBeforeDrawSpeedAndCeiling() {
        assertEquals(6,HarpoonProjectiles.arrowDamage(2,3,0));
        assertEquals(9,HarpoonProjectiles.arrowDamage(2,3,1));
        assertEquals(15,HarpoonProjectiles.arrowDamage(2,3,5));
        assertEquals(8,HarpoonProjectiles.arrowDamage(2,1.5,5));
        assertEquals(4,HarpoonProjectiles.arrowDamage(2,.7,5));
        assertEquals(6,HarpoonProjectiles.arrowDamage(2,3,-1));
    }
    @Test void bowDrawControlsSpeedButCrossbowSpeedStaysFixed() {
        assertEquals(3, HarpoonProjectiles.launchSpeed(3,3,true));
        assertEquals(1.5, HarpoonProjectiles.launchSpeed(3,1.5,true));
        assertEquals(.3, HarpoonProjectiles.launchSpeed(3,.3,true),1e-8);
        assertEquals(0, HarpoonProjectiles.launchSpeed(3,0,true));
        assertEquals(6, HarpoonProjectiles.launchSpeed(6,3,true));
        assertEquals(3, HarpoonProjectiles.launchSpeed(3,3.15,false));
    }
    @Test void dragCompensationKeepsAccumulatedGravityAndWaterSpeed() {
        Vector velocity = new Vector(3,.7,-2);
        for(int tick=1;tick<=50;tick++) {
            velocity.multiply((double).99f);
            velocity.setY(velocity.getY()-.05);
            velocity = HarpoonProjectiles.compensateDrag(velocity);
            assertEquals(3,velocity.getX(),1e-8);
            assertEquals(-2,velocity.getZ(),1e-8);
            assertEquals(.7-.05*tick,velocity.getY(),1e-8);
        }
    }
    @Test void scaledModelRotatesAlongEveryAxisWithoutChangingProjectilePhysics() {
        for(Vector direction:new Vector[]{new Vector(1,0,0),new Vector(-1,0,0),new Vector(0,1,0),new Vector(0,-1,0),new Vector(0,0,1),new Vector(0,0,-1)}) {
            var transform=HarpoonProjectiles.transformation(direction);
            var actual=transform.getLeftRotation().transform(new Vector3f(0,1,0));
            assertEquals(direction.getX(),actual.x,1e-5); assertEquals(direction.getY(),actual.y,1e-5); assertEquals(direction.getZ(),actual.z,1e-5);
            assertEquals(.45,transform.getScale().x,1e-5);
        }
    }
}
