package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import java.util.*;

/** Confirm damage-event acceptance before reflecting; special parries counter mace/spear frontal pressure. */
public final class ShieldDefense implements Listener {
    private final EnhancedEnchantBookPlugin plugin;
    private record Parry(UUID attacker,int tick) {}
    private final Map<UUID,Integer> ready=new HashMap<>();
    private final Map<UUID,Parry> parries=new HashMap<>();
    private boolean reflecting;
    public ShieldDefense(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin;plugin.getServer().getPluginManager().registerEvents(this,plugin); }
    private double value(String key,double fallback) { return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.shield_of_thorn."+key,fallback); }
    public static boolean special(Material weapon) { return weapon==Material.MACE || weapon!=null && weapon.name().endsWith("_SPEAR"); }
    public static boolean window(int usedTicks,int delay,int duration) { return usedTicks>=delay && usedTicks<delay+duration; }
    public static double reflect(double blocked,double ratio,double cap) { return Math.min(Math.max(0,blocked)*Math.max(0,ratio),Math.max(0,cap)); }
    private int guarded(Player defender,LivingEntity attacker) {
        if(reflecting || !defender.isHandRaised() || !defender.isBlocking() || defender.hasCooldown(Material.SHIELD)
                || defender.getActiveItem().getType()!=Material.SHIELD) return 0;
        var enchant=plugin.getRegistry().getEnchant("shield_of_thorn");
        if(enchant==null || !enchant.isEnabled()) return 0;
        double yaw=Math.toRadians(defender.getLocation().getYaw());
        Vector facing=new Vector(-Math.sin(yaw),0,Math.cos(yaw)),delta=attacker.getLocation().toVector().subtract(defender.getLocation().toVector()).setY(0);
        if(delta.lengthSquared()>1e-8 && facing.dot(delta.normalize())<Math.cos(Math.toRadians(value("guard-half-angle",80)))) return 0;
        return Math.min(3,enchant.getLevel(defender.getActiveItem()));
    }
    private boolean timed(Player player,LivingEntity attacker) {
        return attacker.getEquipment()!=null && special(attacker.getEquipment().getItemInMainHand().getType())
                && window(player.getActiveItemUsedTime(),5,(int)value("parry-window-ticks",8));
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void disabling(io.papermc.paper.event.player.PlayerShieldDisableEvent event) {
        if(!(event.getDamager() instanceof LivingEntity attacker) || guarded(event.getPlayer(),attacker)<=0 || !timed(event.getPlayer(),attacker)) return;
        Player player=event.getPlayer();int tick=Bukkit.getCurrentTick();Parry parry=parries.get(player.getUniqueId());
        if(ready.getOrDefault(player.getUniqueId(),Integer.MIN_VALUE)>tick
                && !(parry!=null && parry.tick()==tick && parry.attacker().equals(attacker.getUniqueId()))) return;
        event.setCancelled(true);
    }
    @SuppressWarnings("deprecation")
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent event) {
        if(!(event.getEntity() instanceof Player player) || !(event.getDamager() instanceof LivingEntity attacker)) return;
        int level=guarded(player,attacker);if(level<=0) return;
        int tick=Bukkit.getCurrentTick();
        boolean parry=timed(player,attacker) && ready.getOrDefault(player.getUniqueId(),Integer.MIN_VALUE)<=tick;
        double nativeBlocked=event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                ? Math.max(0,-event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING)):0;
        double prevented=0;
        if(parry) {
            double before=event.getDamage(),limit=value("parry-incoming-cap-lv"+level,10-level*2);
            double after=Math.min(before,limit);event.setDamage(after);prevented=Math.max(0,before-after);
            ready.put(player.getUniqueId(),tick+(int)value("parry-cooldown-ticks",30));
            parries.put(player.getUniqueId(),new Parry(attacker.getUniqueId(),tick));
        }
        if(nativeBlocked<=0 && prevented<=0) return;
        final double additional=prevented;
        final double guardedBase=event.getDamage();
        plugin.getServer().getScheduler().runTask(plugin,()->{
            if(event.isCancelled()) {
                Parry reservation=parries.get(player.getUniqueId());
                if(parry && reservation!=null && reservation.tick()==tick && reservation.attacker().equals(attacker.getUniqueId())) {ready.remove(player.getUniqueId());parries.remove(player.getUniqueId());}
                return;
            }
            if(!player.isOnline() || player.isDead() || !attacker.isValid() || attacker.isDead() || !attacker.getWorld().equals(player.getWorld())) return;
            double blocked=event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                    ? Math.max(0,-event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING)):0;
            double ratio=parry?value("parry-reflect-ratio-lv"+level,.5+.25*level):value("base-damage-multiplier",0)+value("damage-multiplier-per-level",.25)*level;
            double cap=parry?value("parry-"+(attacker instanceof Player?"pvp":"pve")+"-cap-lv"+level,attacker instanceof Player?4+2*level:4+4*level)
                    :value(attacker instanceof Player?"pvp-reflect-cap":"pve-reflect-cap",attacker instanceof Player?4:8);
            double acceptedAdditional=Math.abs(event.getDamage()-guardedBase)<1e-8?additional:0;
            double damage=reflect(blocked+acceptedAdditional,ratio,cap);if(damage<=0) return;
            reflecting=true;try {attacker.damage(damage,player);} finally {reflecting=false;}
            if(plugin.getConfigManager().getConfig().getBoolean("effects.sounds",true)) player.getWorld().playSound(player.getLocation(),parry?Sound.ITEM_SHIELD_BLOCK:Sound.ENCHANT_THORNS_HIT,.8f,parry?1.6f:1.2f);
        });
    }
    @EventHandler public void quit(PlayerQuitEvent event) {ready.remove(event.getPlayer().getUniqueId());parries.remove(event.getPlayer().getUniqueId());}
    public void shutdown() {ready.clear();parries.clear();}
}
