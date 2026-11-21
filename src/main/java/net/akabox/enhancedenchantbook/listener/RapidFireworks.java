package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.*;
import org.bukkit.damage.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.util.Vector;
import java.util.*;

/** Native visuals, per-victim native damage events, and immediately restored hurt state. */
public final class RapidFireworks implements Listener {
    private final EnhancedEnchantBookPlugin plugin;
    private final ScopedApplications<UUID> applying=new ScopedApplications<>();
    private final Map<UUID,Blast> pending=new HashMap<>();
    private record Victim(LivingEntity entity,double damage) {}
    private record Blast(FireworkExplodeEvent event,Firework rocket,List<Victim> victims,Entity shooter) {}
    public RapidFireworks(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin;Bukkit.getPluginManager().registerEvents(this,plugin); }
    private boolean rapid(Firework rocket) { return rocket.getMetadata("eeb_rapid_shot").stream().anyMatch(value->value.getOwningPlugin()==plugin); }
    @EventHandler(priority=EventPriority.LOWEST)
    public void onNativeDamage(EntityDamageByEntityEvent event) {
        if(event.getDamager() instanceof Firework rocket && rapid(rocket) && !applying.contains(rocket.getUniqueId())) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void onExplode(FireworkExplodeEvent event) {
        Firework rocket=event.getEntity();if(!rapid(rocket) || pending.containsKey(rocket.getUniqueId()) || rocket.hasMetadata("eeb_rapid_processed")) return;
        int stars=rocket.getFireworkMeta().getEffectsSize();if(stars==0) return;
        Location origin=rocket.getLocation();double base=5+2*stars;
        List<Victim> victims=new ArrayList<>();
        LivingEntity attached=rocket.getAttachedTo();
        if(attached!=null) victims.add(new Victim(attached,base));
        for(Entity candidate:rocket.getNearbyEntities(5,5,5)) {
            if(!(candidate instanceof LivingEntity target) || target==attached || !target.isValid()) continue;
            double distance=origin.distance(target.getLocation());
            if(distance>5 || !exposed(origin,target)) continue;
            double damage=damage(stars,distance);
            if(damage>0) victims.add(new Victim(target,damage));
        }
        Blast blast=new Blast(event,rocket,List.copyOf(victims),rocket.getShooter() instanceof Entity entity ? entity:null);
        pending.put(rocket.getUniqueId(),blast);Bukkit.getScheduler().runTask(plugin,()->apply(blast));
    }
    public static double damage(int stars,double distance) {
        return stars<=0 || distance<0 || distance>=5 ? 0 : (5+2*stars)*Math.sqrt((5-distance)/5);
    }
    private static boolean exposed(Location origin,LivingEntity target) {
        for(double fraction:new double[]{0,.5}) {
            Location to=target.getLocation().add(0,target.getHeight()*fraction,0);
            Vector delta=to.toVector().subtract(origin.toVector());double distance=delta.length();
            if(distance<1e-8 || origin.getWorld().rayTraceBlocks(origin,delta,distance,FluidCollisionMode.NEVER,false)==null) return true;
        }
        return false;
    }
    private void apply(Blast blast) {
        if(!pending.remove(blast.rocket().getUniqueId(),blast) || blast.event().isCancelled()) return;
        blast.rocket().setMetadata("eeb_rapid_processed",new org.bukkit.metadata.FixedMetadataValue(plugin,true));
        var builder=DamageSource.builder(DamageType.FIREWORKS).withDirectEntity(blast.rocket());
        if(blast.shooter()!=null) builder.withCausingEntity(blast.shooter());
        DamageSource source=builder.build();
        applying.run(blast.rocket().getUniqueId(),()-> {
            for(Victim victim:blast.victims()) {
                LivingEntity target=victim.entity();if(!target.isValid() || target.isDead() || !target.getWorld().equals(blast.rocket().getWorld())) continue;
                HurtWindow.run(target::getNoDamageTicks,target::getLastDamage,target::setNoDamageTicks,target::setLastDamage,target::isValid,()->target.damage(victim.damage(),source));
            }
        });
    }
    public void shutdown() { for(Blast blast:List.copyOf(pending.values())) apply(blast); }
}
