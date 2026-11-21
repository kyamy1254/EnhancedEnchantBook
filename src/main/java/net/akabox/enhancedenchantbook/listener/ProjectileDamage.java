package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.metadata.FixedMetadataValue;

/** One final base-damage adjustment, after native Power/speed/crit and before native armor. */
public final class ProjectileDamage implements Listener {
    private final EnhancedEnchantBookPlugin plugin;
    public ProjectileDamage(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin;plugin.getServer().getPluginManager().registerEvents(this,plugin); }
    public void burst(Entity projectile,double pve,double pvp) {
        projectile.setMetadata("eeb_burst_pve",new FixedMetadataValue(plugin,pve));
        projectile.setMetadata("eeb_burst_pvp",new FixedMetadataValue(plugin,pvp));
    }
    private double own(Entity entity,String key,double fallback) {
        return entity.getMetadata(key).stream().filter(v->v.getOwningPlugin()==plugin).findFirst().map(v->v.asDouble()).orElse(fallback);
    }
    public static double adjusted(double raw,double homing,double extra,double counterCap) {
        return Math.max(0,Math.min(raw*Math.max(0,homing)*Math.max(0,extra),counterCap));
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent event) {
        Entity projectile=event.getDamager();
        if(!(projectile instanceof Projectile)) return;
        double extra=own(projectile,event.getEntity() instanceof Player?"eeb_burst_pvp":"eeb_burst_pve",1);
        double homing=own(projectile,"eeb_homing_damage",1);
        double cap=own(projectile,"eeb_counter_damage_cap",Double.POSITIVE_INFINITY);
        if(extra!=1 || homing!=1 || Double.isFinite(cap)) event.setDamage(adjusted(event.getDamage(),homing,extra,cap));
    }
}
