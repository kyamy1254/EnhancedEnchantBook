package net.akabox.enhancedenchantbook.listener;

import org.bukkit.util.Vector;

/** A shooter has precedence over reverse incoming velocity and the player's gaze. */
public final class CounterDirection {
    private CounterDirection() {}
    public static Vector aim(Vector origin, Vector shooter, Vector incoming, Vector gaze) {
        if (shooter != null) {
            Vector toward = shooter.clone().subtract(origin);
            if (usable(toward)) return toward.normalize();
        }
        if (incoming != null && usable(incoming)) return incoming.clone().multiply(-1).normalize();
        return usable(gaze) ? gaze.clone().normalize() : new Vector(0,0,1);
    }
    private static boolean usable(Vector value) {
        return value != null && Double.isFinite(value.lengthSquared()) && value.lengthSquared() > 1e-8;
    }
}
