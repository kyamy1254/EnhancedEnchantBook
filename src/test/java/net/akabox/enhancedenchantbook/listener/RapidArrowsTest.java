package net.akabox.enhancedenchantbook.listener;

import org.bukkit.entity.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static net.akabox.enhancedenchantbook.listener.OfflineFixtures.*;

class RapidArrowsTest {
    private int ticks=17;private double last=8;
    private LivingEntity victim() {
        return proxy(LivingEntity.class,(m,a)->switch(m) {
            case "getNoDamageTicks"->ticks;case "getLastDamage"->last;case "isValid"->true;
            case "setNoDamageTicks"->{ticks=(int)a[0];yield null;}
            case "setLastDamage"->{last=(double)a[0];yield null;}
            default->null;
        });
    }
    @Test void nativeDamageSuccessAndCancellationRestoreBeforeTheNextAttack() throws Throwable {
        for(boolean canceled:new boolean[]{false,true}) {
            RapidArrows.invokeHit(victim(),true,()->{
                assertEquals(0,ticks);assertEquals(0,last);
                if(!canceled) { ticks=20;last=12; }
            });
            assertEquals(17,ticks);assertEquals(8,last);
        }
    }
    @Test void nativeExceptionsAndNestedHitsCannotLeakTheScope() throws Throwable {
        LivingEntity target=victim();
        RapidArrows.invokeHit(target,true,()->{
            assertThrows(IllegalStateException.class,()->RapidArrows.invokeHit(target,true,()->{throw new IllegalStateException();}));
            assertEquals(0,ticks);assertEquals(0,last);
        });assertEquals(17,ticks);assertEquals(8,last);
        assertThrows(IllegalArgumentException.class,()->RapidArrows.invokeHit(target,true,()->{throw new IllegalArgumentException();}));
        assertEquals(17,ticks);assertEquals(8,last);
    }
    @Test void ordinaryArrowsNeverChangeVictimHurtState() throws Throwable {
        RapidArrows.invokeHit(victim(),false,()->{assertEquals(17,ticks);assertEquals(8,last);});
    }
    public static class FakeEntity {
        final LivingEntity entity;
        FakeEntity(LivingEntity entity) { this.entity=entity; }
        public Entity getBukkitEntity() { return entity; }
    }
    public static class FakeHit {
        final FakeEntity victim;
        FakeHit(FakeEntity victim) { this.victim=victim; }
        public FakeEntity getEntity() { return victim; }
    }
    public static class FakeArrow {
        public Arrow arrow;public int calls;public FakeHit hit;
        public FakeArrow(Object type,Object level) {}
        public Entity getBukkitEntity() { return arrow; }
        protected void onHitEntity(FakeHit hit) { calls++;this.hit=hit; }
    }
    @Test void generatedOverrideCallsTheRealSuperclassHitExactlyOnceWithoutRecursion() throws Exception {
        Class<?> wrapped=RapidArrows.defineScoped(FakeArrow.class,Object.class,Object.class,FakeHit.class);
        FakeArrow arrow=(FakeArrow)wrapped.getConstructor(Object.class,Object.class).newInstance(null,null);
        arrow.arrow=proxy(Arrow.class,(m,a)->m.equals("getMetadata")?List.of():null);
        var hit=new FakeHit(new FakeEntity(victim()));
        var method=wrapped.getDeclaredMethod("onHitEntity",FakeHit.class);method.setAccessible(true);method.invoke(arrow,hit);
        assertEquals(1,arrow.calls);assertSame(hit,arrow.hit);assertEquals(17,ticks);
    }
}
