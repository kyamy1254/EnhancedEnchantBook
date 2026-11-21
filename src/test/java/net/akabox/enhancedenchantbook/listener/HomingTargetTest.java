package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.function.Function;
import static org.junit.jupiter.api.Assertions.*;

class HomingTargetTest {
    public static class NativePart { public final String name; NativePart(String name) { this.name=name; } }
    public interface NamedPart extends ComplexEntityPart { NativePart getHandle(); }
    @SuppressWarnings("unchecked") private static <T> T proxy(Class<T> type,Function<String,Object> call) {
        return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(p,m,a)->switch(m.getName()) {
            case "hashCode"->System.identityHashCode(p);
            case "equals"->p==a[0];
            default->call.apply(m.getName());
        });
    }
    private static NamedPart part(String name,BoundingBox box) {
        return proxy(NamedPart.class,m->switch(m) { case "getHandle"->new NativePart(name);case "getBoundingBox"->box;default->null; });
    }
    @Test void dragonHeadAndBodyUseCurrentPartCentersInsteadOfParentEye() {
        BoundingBox head=new BoundingBox(10,20,30,12,22,32),body=new BoundingBox(0,0,0,6,4,6);
        EnderDragon dragon=proxy(EnderDragon.class,m->m.equals("getParts")?Set.of(part("body",body),part("head",head)):null);
        assertEquals(new Location(null,11,21,31),HomingTarget.location(dragon,"HEAD"));
        assertEquals(new Location(null,3,2,3),HomingTarget.location(dragon,"BODY"));
        head.shift(4,0,0);
        assertEquals(new Location(null,15,21,31),HomingTarget.location(dragon,"HEAD"));
    }
    @Test void missingPartBindingFallsBackToALiveHitboxRatherThanParentEye() {
        var box=new BoundingBox(10,20,30,14,24,34);
        var part=proxy(ComplexEntityPart.class,m->m.equals("getBoundingBox")?box:null);
        EnderDragon dragon=proxy(EnderDragon.class,m->m.equals("getParts")?Set.of(part):null);
        assertEquals(new Location(null,12,22,32),HomingTarget.location(dragon,"HEAD"));
    }
    @Test void ordinaryTargetsKeepTheirEyePoint() {
        var eye=new Location(null,1,2,3);
        LivingEntity mob=proxy(LivingEntity.class,m->m.equals("getEyeLocation")?eye:null);
        assertEquals(eye,HomingTarget.location(mob,"HEAD"));
        assertSame(mob,HomingTarget.owner(mob));
    }
    @Test void multipartCandidatesResolveToOneLivingOwner() {
        EnderDragon dragon=proxy(EnderDragon.class,m->null);
        ComplexEntityPart part=proxy(ComplexEntityPart.class,m->m.equals("getParent")?dragon:null);
        assertSame(dragon,HomingTarget.owner(part));
        assertNull(HomingTarget.owner(proxy(Arrow.class,m->null)));
    }
}
