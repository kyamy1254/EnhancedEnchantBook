package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Trident;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Real tridents perform collision and damage; a scaled model follows each projectile. */
public final class HarpoonProjectiles {
    private final EnhancedEnchantBookPlugin plugin;
    private final RapidArrows rapidArrows;
    private final Map<UUID, Flight> flights = new HashMap<>();
    private BukkitTask ticker;
    private static final class Flight {
        final Trident projectile;
        final ItemDisplay model;
        int lastPhysicsTick;
        final EntityShootBowEvent source;
        boolean hitEntity;
        boolean grounded;
        Flight(Trident projectile, ItemDisplay model, EntityShootBowEvent source) {
            this.projectile=projectile; this.model=model; this.source=source;
            this.lastPhysicsTick=projectile.getTicksLived();
        }
    }
    public HarpoonProjectiles(EnhancedEnchantBookPlugin plugin,RapidArrows rapidArrows) { this.plugin=plugin;this.rapidArrows=rapidArrows; }
    public Trident replace(AbstractArrow arrow, double speed, EntityShootBowEvent source) {
        ItemStack weapon = arrow.getWeapon() == null ? source.getBow() : arrow.getWeapon();
        Vector original = arrow.getVelocity().clone();
        if (original.lengthSquared() < 1e-8) original = arrow.getLocation().getDirection();
        boolean bow = source.getBow() != null && source.getBow().getType() == Material.BOW;
        Vector velocity = original.clone().normalize().multiply(launchSpeed(speed, arrow.getVelocity().length(), bow));
        int power = weapon == null ? 0 : weapon.getEnchantmentLevel(Enchantment.POWER);
        int damage = arrowDamage(arrow.getDamage(), arrow.getVelocity().length(), power);
        if (arrow.isCritical() && damage > 0) damage += ThreadLocalRandom.current().nextInt(damage / 2 + 2);
        final int impactDamage=damage;
        Trident projectile = arrow.getWorld().spawn(arrow.getLocation(), Trident.class, trident -> {
            trident.setShooter(arrow.getShooter());
            if (weapon != null) trident.setWeapon(weapon.clone());
            trident.setGravity(true);
            trident.setVelocity(velocity);
            trident.setDamage(impactDamage); // Trident damage is direct, unlike speed-scaled arrow damage.
            trident.setLoyaltyLevel(0);
            trident.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED); // An arrow must never produce a free trident.
            trident.setPersistent(false);
            trident.setVisibleByDefault(false);
            trident.setFireTicks(arrow.getFireTicks());
        });
        if(RapidArrows.wrapped(arrow)) projectile=(Trident)rapidArrows.wrap(projectile);
        var modelLocation=arrow.getLocation(); modelLocation.setYaw(0); modelLocation.setPitch(0);
        ItemDisplay model = arrow.getWorld().spawn(modelLocation, ItemDisplay.class, display -> {
            display.setItemStack(new ItemStack(Material.TRIDENT));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.THIRDPERSON_RIGHTHAND);
            display.setTransformation(transformation(velocity));
            display.setGravity(false);
            display.setInvulnerable(true);
            display.setPersistent(false);
            display.setTeleportDuration(1);
            display.setInterpolationDuration(1);
        });
        arrow.remove();
        flights.put(projectile.getUniqueId(), new Flight(projectile,model,source));
        if (ticker == null) ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        return projectile;
    }
    /** Bow draw scales the configured full-draw speed; crossbows keep their configured speed. */
    public static double launchSpeed(double fullSpeed, double nativeSpeed, boolean bow) {
        return fullSpeed * (bow ? Math.max(0, Math.min(1, nativeSpeed / 3.0)) : 1);
    }
    /** Both supported versions apply trident inertia 0.99f, then arrow gravity 0.05. */
    public static Vector compensateDrag(Vector afterPhysics) {
        Vector corrected = afterPhysics.clone();
        corrected.setY(corrected.getY() + .05);
        corrected.multiply(1.0 / (double) .99f);
        corrected.setY(corrected.getY() - .05);
        return corrected;
    }
    public static int arrowDamage(double base, double speed) {
        return arrowDamage(base,speed,0);
    }
    /** Vanilla Power requires an arrow entity; a real trident needs the same bonus before speed scaling. */
    public static int arrowDamage(double base, double speed, int powerLevel) {
        double powered = base + (powerLevel > 0 ? .5 * powerLevel + .5 : 0);
        return (int) Math.ceil(Math.max(0, Math.min(Integer.MAX_VALUE / 2d, powered * speed)));
    }
    public static Transformation transformation(Vector velocity) {
        Vector direction = velocity.lengthSquared() < 1e-8 ? new Vector(0,1,0) : velocity.clone().normalize();
        var rotation = new Quaternionf().rotationTo(new Vector3f(0,1,0),
                new Vector3f((float)direction.getX(),(float)direction.getY(),(float)direction.getZ()));
        return new Transformation(new Vector3f(), rotation, new Vector3f(.45f), new Quaternionf());
    }
    public void hit(AbstractArrow arrow, boolean hitBlock) {
        Flight flight = flights.get(arrow.getUniqueId());
        if (flight == null) return;
        if (hitBlock) {
            flight.grounded=true;
            // Native block collision embeds it; gravity lets it fall if its supporting block is removed.
            flight.projectile.setGravity(true);
        } else {
            flight.hitEntity=true;
        }
    }
    private void tick() {
        var iterator = flights.values().iterator();
        while (iterator.hasNext()) {
            Flight flight = iterator.next();
            if (flight.hitEntity || flight.source.isCancelled() || !flight.projectile.isValid()
                    || !flight.model.isValid() || flight.projectile.getTicksLived()>1200) {
                flight.projectile.remove(); flight.model.remove(); iterator.remove(); continue;
            }
            int physicsTick = flight.projectile.getTicksLived();
            if (!flight.grounded && !flight.projectile.isInBlock() && !flight.projectile.hasDealtDamage()) {
                Vector velocity = flight.projectile.getVelocity();
                // Undo native drag after a physics step, retaining the accumulated gravity.
                if (physicsTick > flight.lastPhysicsTick) {
                    velocity = compensateDrag(velocity);
                    flight.projectile.setVelocity(velocity);
                }
                if (velocity.lengthSquared() > 1e-8)
                    flight.model.setTransformation(transformation(velocity));
            }
            flight.lastPhysicsTick = physicsTick;
            var location = flight.projectile.getLocation(); location.setYaw(0); location.setPitch(0);
            flight.model.teleport(location);
        }
        if (flights.isEmpty() && ticker != null) { ticker.cancel(); ticker=null; }
    }
    public void shutdown() {
        if (ticker != null) { ticker.cancel(); ticker=null; }
        for (Flight flight : flights.values()) { flight.projectile.remove(); flight.model.remove(); }
        flights.clear();
    }
}
