package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Location;
import org.bukkit.entity.*;
import java.lang.reflect.*;
import java.util.Comparator;

/** Keep the parent as lock identity, but guide toward an actual multipart hitbox. */
public final class HomingTarget {
    private HomingTarget() {}
    private record Access(Method handle,Field name) {}
    private static final ClassValue<Access> PART_ACCESS=new ClassValue<>() {
        @Override protected Access computeValue(Class<?> type) {
            try {
                Method handle=type.getMethod("getHandle");
                return new Access(handle,handle.getReturnType().getField("name"));
            } catch(ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
        }
    };
    public static LivingEntity owner(Entity entity) {
        return entity instanceof ComplexEntityPart part ? part.getParent():entity instanceof LivingEntity living ? living:null;
    }
    public static Location location(LivingEntity target,String dragonPart) {
        if(!(target instanceof EnderDragon dragon)) return target.getEyeLocation();
        var parts=dragon.getParts();
        for(var part:parts) {
            try {
                Access access=PART_ACCESS.get(part.getClass());
                if(dragonPart.equalsIgnoreCase((String)access.name().get(access.handle().invoke(part))))
                    return part.getBoundingBox().getCenter().toLocation(target.getWorld());
            } catch(ReflectiveOperationException | RuntimeException ignored) {
                // API-only fallback below still aims at a real part, never the parent's eye.
            }
        }
        return parts.stream().max(Comparator.comparingDouble(part->part.getBoundingBox().getVolume()))
                .map(part->part.getBoundingBox().getCenter().toLocation(target.getWorld()))
                .orElseGet(()->target.getBoundingBox().getCenter().toLocation(target.getWorld()));
    }
}
