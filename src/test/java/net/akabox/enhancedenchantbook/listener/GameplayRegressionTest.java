package net.akabox.enhancedenchantbook.listener;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GameplayRegressionTest {
    @Test void ordinaryBookInputMustBeExactlyOne() { assertFalse(ToolCosts.acceptsBookStack(0));assertTrue(ToolCosts.acceptsBookStack(1));assertFalse(ToolCosts.acceptsBookStack(2));assertFalse(ToolCosts.acceptsBookStack(64)); }
    @Test void zeroHardnessHarvestStillPaysTheConfiguredNominalCost() { int nativePaid=9*ToolCosts.nominal(0,1);assertEquals(0,nativePaid);assertEquals(9,ToolCosts.supplement(9,nativePaid)); }
    @Test void nativeNominalCostIsNotRechargedForUnbreakingOrCancelledDamage() { assertEquals(1,ToolCosts.nominal(.2,1));assertEquals(0,ToolCosts.nominal(1,0));assertEquals(0,ToolCosts.supplement(9,9));assertEquals(3,ToolCosts.supplement(12,9)); }
    @Test void fireworksWithoutStarsOrBeyondRangeCannotDamage() { assertEquals(0,RapidFireworks.damage(0,0));assertEquals(0,RapidFireworks.damage(1,5));assertEquals(0,RapidFireworks.damage(3,6));assertEquals(7,RapidFireworks.damage(1,0));assertEquals(7/Math.sqrt(2),RapidFireworks.damage(1,2.5),1e-9); }
    @Test void damageAttemptRestoresHurtStateImmediatelyAfterSuccessOrCancellation() { int[] ticks={17};double[] last={6};HurtWindow.run(()->ticks[0],()->last[0],v->ticks[0]=v,v->last[0]=v,()->true,()->{ assertEquals(0,ticks[0]);ticks[0]=20;last[0]=9; });assertEquals(17,ticks[0]);assertEquals(6,last[0]); }
    @Test void damageExceptionsAndNestedAttemptsCannotLeakHurtState() { int[] ticks={15};double[] last={5};assertThrows(IllegalStateException.class,()->HurtWindow.run(()->ticks[0],()->last[0],v->ticks[0]=v,v->last[0]=v,()->true,()->{throw new IllegalStateException();}));assertEquals(15,ticks[0]);assertEquals(5,last[0]); }
}
