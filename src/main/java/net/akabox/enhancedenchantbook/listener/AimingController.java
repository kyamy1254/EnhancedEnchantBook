package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.HomingShotEnchant;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import java.time.Duration;
import net.akabox.enhancedenchantbook.util.ToolIdentity;
import org.bukkit.*;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import java.util.*;

/** One bounded ticker owns charging locks, private previews and in-flight guidance. */
public final class AimingController implements Listener {
    private final EnhancedEnchantBookPlugin plugin;
    private final ClientGlow glow;
    private final Map<UUID,Lock> locks=new HashMap<>();
    private final Map<UUID,Flight> flights=new HashMap<>();
    private final Map<UUID,TargetSearch<LivingEntity>> searches=new HashMap<>();
    private final BukkitTask ticker;
    private int ticks;
    private record Weapon(ItemStack item,EquipmentSlot hand,boolean charging) {}
    private static final class Lock {
        final LivingEntity target;
        final String weapon;
        final EquipmentSlot hand;
        final int start,level,stageTicks;
        final BossBar bar=BossBar.bossBar(Component.empty(),0,BossBar.Color.YELLOW,BossBar.Overlay.PROGRESS);
        int stage;
        boolean barVisible;
        Lock(LivingEntity target,String weapon,EquipmentSlot hand,int start,int level,int stageTicks) {
            this.target=target;this.weapon=weapon;this.hand=hand;this.start=start;this.level=level;this.stageTicks=stageTicks;
        }
    }
    private record Flight(AbstractArrow arrow,LivingEntity target,EntityShootBowEvent source,int expires,double turnDegrees) {}
    public AimingController(EnhancedEnchantBookPlugin plugin) {
        this.plugin=plugin;glow=new ClientGlow(plugin);Bukkit.getPluginManager().registerEvents(this,plugin);
        ticker=Bukkit.getScheduler().runTaskTimer(plugin,this::tick,1,1);
    }
    private double value(String enchant,String key,double fallback) { return plugin.getConfigManager().getEnchantmentsConfig().getDouble("enchantments."+enchant+"."+key,fallback); }
    private boolean has(ItemStack item,String id) { CustomEnchant enchant=plugin.getRegistry().getEnchant(id);return enchant!=null && enchant.isEnabled() && enchant.canEnchantItem(item) && enchant.getLevel(item)>0; }
    private static boolean loadedLine(Location from,Location to) {
        if(!from.getWorld().equals(to.getWorld())) return false;
        Vector delta=to.toVector().subtract(from.toVector());int steps=Math.max(1,(int)Math.ceil(delta.length()/4));
        for(int i=0;i<=steps;i++) {
            Location point=from.clone().add(delta.clone().multiply((double)i/steps));
            if(!from.getWorld().isChunkLoaded(point.getBlockX()>>4,point.getBlockZ()>>4)) return false;
        }
        return true;
    }
    private static boolean clearLine(Location from,Location to) {
        if(!loadedLine(from,to)) return false;
        Vector delta=to.toVector().subtract(from.toVector());double length=delta.length();
        return length<1e-8 || from.getWorld().rayTraceBlocks(from,delta,length,FluidCollisionMode.NEVER,false)==null;
    }
    private boolean eligible(Player player,LivingEntity target) {
        if(target==player || target instanceof ArmorStand || !target.isValid() || target.isDead() || target.isInvulnerable()
                || !target.getWorld().equals(player.getWorld()) || !player.canSee(target) || target.hasPotionEffect(PotionEffectType.INVISIBILITY)) return false;
        if(target instanceof Player other) {
            if(!player.getWorld().getPVP() || other.getGameMode()==GameMode.SPECTATOR || other.getGameMode()==GameMode.CREATIVE) return false;
            var team=player.getScoreboard().getEntryTeam(player.getName());
            if(team!=null && team.hasEntry(other.getName()) && !team.allowFriendlyFire()) return false;
        }
        return true;
    }
    private boolean aimed(Player player,LivingEntity target,double cone) {
        if(!eligible(player,target)) return false;
        Location eye=player.getEyeLocation();Vector delta=aimPoint(target).toVector().subtract(eye.toVector());
        double range=value("homing_shot","lock-range",64);
        return delta.lengthSquared()>1e-8 && delta.lengthSquared()<=range*range
                && AimingMath.withinCone(eye.getDirection(),delta,cone)
                && clearLine(eye,aimPoint(target));
    }
    private Location aimPoint(LivingEntity target) { return HomingTarget.location(target,plugin.getConfigManager().getEnchantmentsConfig().getString("enchantments.homing_shot.dragon-target-part","HEAD")); }
    private double acquisitionCone() { return value("homing_shot","lock-cone-degrees",12); }
    private boolean retained(Player player,Lock lock) {
        return aimed(player,lock.target,AimingMath.lockCone(lock.stage==3,acquisitionCone(),value("homing_shot","lock-retain-cone-degrees",27)));
    }
    private LivingEntity select(Player player) {
        double range=value("homing_shot","lock-range",64);
        Location eye=player.getEyeLocation();Vector direction=eye.getDirection();
        var candidates=player.getWorld().getNearbyEntities(eye,range,range,range).stream()
                .map(HomingTarget::owner).filter(Objects::nonNull).distinct()
                .filter(entity->eligible(player,entity))
                .filter(entity->aimPoint(entity).distanceSquared(eye)<=range*range)
                .filter(entity->AimingMath.withinCone(direction,aimPoint(entity).toVector().subtract(eye.toVector()),acquisitionCone()))
                .sorted(Comparator.comparingDouble(entity-> {
                    Vector delta=aimPoint(entity).toVector().subtract(eye.toVector());
                    return delta.lengthSquared()<1e-8?2:1-direction.dot(delta.normalize());
                })).toList();
        return searches.computeIfAbsent(player.getUniqueId(),id->new TargetSearch<>())
                .next(candidates,32,entity->aimed(player,entity,acquisitionCone()));
    }
    private Weapon held(Player player) {
        if(player.isHandRaised() && player.getActiveItem().getType()==Material.BOW) {
            EquipmentSlot hand=player.getActiveItemHand();
            return new Weapon(hand==EquipmentSlot.OFF_HAND?player.getInventory().getItemInOffHand():player.getInventory().getItemInMainHand(),hand,true);
        }
        for(EquipmentSlot hand:List.of(EquipmentSlot.HAND,EquipmentSlot.OFF_HAND)) {
            ItemStack item=hand==EquipmentSlot.OFF_HAND?player.getInventory().getItemInOffHand():player.getInventory().getItemInMainHand();
            if(item.getType()==Material.CROSSBOW && item.getItemMeta() instanceof CrossbowMeta meta && meta.hasChargedProjectiles()) return new Weapon(item,hand,false);
        }
        return null;
    }
    private void tick() {
        ticks++;
        for(Player player:Bukkit.getOnlinePlayers()) {
            Weapon weapon=player.isDead() || player.getGameMode()==GameMode.SPECTATOR ? null:held(player);
            if(weapon!=null && weapon.charging() && has(weapon.item(),"homing_shot")) { if(ticks%2==0) updateLock(player,weapon); }
            else clear(player);
            if(weapon!=null && ticks%Math.max(1,(int)value("trajectory_view","preview-ticks",5))==0
                    && has(weapon.item(),"trajectory_view") && !has(weapon.item(),"harpoon_shot") && !has(weapon.item(),"homing_shot")) preview(player,weapon);
        }
        var iterator=flights.values().iterator();
        while(iterator.hasNext()) {
            Flight flight=iterator.next();AbstractArrow arrow=flight.arrow();LivingEntity target=flight.target();
            CustomEnchant enchant=plugin.getRegistry().getEnchant("homing_shot");
            if(flight.source().isCancelled() || !arrow.isValid() || arrow.isInBlock() || arrow.getTicksLived()>=flight.expires()
                    || !(arrow.getShooter() instanceof Player shooter) || !shooter.isOnline() || shooter.isDead() || !eligible(shooter,target)
                    || enchant==null || !enchant.isEnabled() || !target.isValid() || target.isDead() || !arrow.getWorld().equals(target.getWorld())
                    || arrow.getLocation().distanceSquared(aimPoint(target))>Math.pow(value("homing_shot","tracking-range",64),2)
                    || !clearLine(arrow.getLocation(),aimPoint(target))) { iterator.remove();continue; }
            Vector to=aimPoint(target).toVector().subtract(arrow.getLocation().toVector());
            arrow.setVelocity(AimingMath.turn(arrow.getVelocity(),to,flight.turnDegrees()));
        }
    }
    private boolean sounds() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.sounds",true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.homing_shot.sound",true);
    }
    private void captureSound(Player player,int stage) {
        if(sounds()) player.playSound(player.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,.65f,stage==1?.7f:stage==2?1.15f:1.7f);
    }
    private void updateLock(Player player,Weapon weapon) {
        String identity=ToolIdentity.identify(weapon.item());
        int level=plugin.getRegistry().getEnchant("homing_shot").getLevel(weapon.item());
        Lock lock=locks.get(player.getUniqueId());
        if(lock!=null && (!lock.weapon.equals(identity) || lock.hand!=weapon.hand() || lock.level!=level || !retained(player,lock))) {
            clear(player);lock=null;
        }
        if(lock==null) {
            LivingEntity target=select(player);
            if(target==null) return;
            lock=new Lock(target,identity,weapon.hand(),player.getTicksLived(),level,(int)value("homing_shot","lock-stage-ticks",10));
            locks.put(player.getUniqueId(),lock);
        }
        int elapsed=player.getTicksLived()-lock.start;
        int duration=lock.stageTicks;
        int stage=AimingMath.lockStage(elapsed,duration);
        if(stage!=lock.stage) {
            lock.stage=stage;
            captureSound(player,stage);
            if(lock.target instanceof Player targetPlayer && targetPlayer.isOnline()) {
                if(stage==3) {
                    targetPlayer.sendActionBar(Component.text("§c☠ "+player.getName()+" にロックオンされた！"));
                    if(sounds()) targetPlayer.playSound(targetPlayer.getLocation(),Sound.BLOCK_NOTE_BLOCK_PLING,1.0f,2.0f);
                } else if(stage>=1) {
                    targetPlayer.sendActionBar(Component.text("§e⚠ "+player.getName()+" に狙われている！"));
                }
            }
        } else if(stage==3 && ticks%20==0 && lock.target instanceof Player targetPlayer && targetPlayer.isOnline()) {
            targetPlayer.sendActionBar(Component.text("§c☠ "+player.getName()+" にロックオンされた！"));
        }
        boolean gauge=plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.homing_shot.charge-gauge",true);
        String style=plugin.getConfigManager().getEnchantmentsConfig().getString("enchantments.homing_shot.charge-gauge-style","SUBTITLE");
        if(gauge && style.equals("SUBTITLE")) {
            if(lock.barVisible) { player.hideBossBar(lock.bar);lock.barVisible=false; }
            var config=plugin.getConfigManager().getEnchantmentsConfig();
            String prefix="enchantments.homing_shot.charge-gauge-";
            Component lights=AimingGauge.lights(stage,config.getString(prefix+"symbol","_"),
                    AimingGauge.color(config.getString(prefix+"inactive-color","DARK_GRAY")),
                    AimingGauge.color(config.getString(prefix+"active-color","RED")),
                    AimingGauge.color(config.getString(prefix+"complete-color","GREEN")));
            // Use a short natural expiry; clearing all titles on release would erase another plugin's UI.
            player.showTitle(Title.title(Component.empty(),lights,Title.Times.times(Duration.ZERO,
                    Duration.ofMillis(config.getLong(prefix+"display-ticks",6)*50),Duration.ZERO)));
        } else if(gauge) {
            float progress=AimingMath.lockProgress(elapsed,duration);
            lock.bar.progress(progress).color(stage==3?BossBar.Color.GREEN:BossBar.Color.YELLOW)
                    .name(Component.text("ホーミング弾 Lv"+level+"  "+(stage==3?"捕捉完了・射撃可能": "捕捉中 "+Math.round(progress*100)+"%")));
            if(!lock.barVisible) { player.showBossBar(lock.bar);lock.barVisible=true; }
        } else if(lock.barVisible) { player.hideBossBar(lock.bar);lock.barVisible=false; }
        if(ticks%4==0 || stage==1) glow.show(player,lock.target,true);
    }
    public void shoot(Player player,ItemStack bow,EntityShootBowEvent event) {
        if(bow.getType()!=Material.BOW || !has(bow,"homing_shot") || !(event.getProjectile() instanceof AbstractArrow arrow)) return;
        for(String other:List.of("bomb_shot","poison_shot","frozen_shot","harpoon_shot")) if(has(bow,other)) { clear(player);return; }
        arrow.setMetadata("eeb_homing_damage",new FixedMetadataValue(plugin,value("homing_shot","damage-multiplier",.75)));
        Lock lock=locks.get(player.getUniqueId());
        if(lock!=null && lock.hand==event.getHand() && ToolIdentity.matches(bow,lock.weapon) && lock.level==plugin.getRegistry().getEnchant("homing_shot").getLevel(bow) && retained(player,lock)
                && AimingMath.lockStage(player.getTicksLived()-lock.start,lock.stageTicks)==3) {
            if(lock.stage<3) captureSound(player,3);
            guide(arrow,lock.target,event,((HomingShotEnchant)plugin.getRegistry().getEnchant("homing_shot")).turnDegrees(lock.level));
        }
        clear(player);
    }
    private void guide(AbstractArrow arrow,LivingEntity target,EntityShootBowEvent source,double turnDegrees) {
        arrow.setMetadata("eeb_homing_target",new FixedMetadataValue(plugin,target.getUniqueId()));
        arrow.setMetadata("eeb_homing_turn",new FixedMetadataValue(plugin,turnDegrees));
        flights.put(arrow.getUniqueId(),new Flight(arrow,target,source,arrow.getTicksLived()+(int)value("homing_shot","tracking-lifetime-ticks",100),turnDegrees));
    }
    public void inherit(AbstractArrow original,AbstractArrow extra,EntityShootBowEvent source) {
        var damage=original.getMetadata("eeb_homing_damage").stream().filter(value->value.getOwningPlugin()==plugin).findFirst();
        damage.ifPresent(value->extra.setMetadata("eeb_homing_damage",new FixedMetadataValue(plugin,value.asDouble())));
        original.getMetadata("eeb_homing_target").stream().filter(value->value.getOwningPlugin()==plugin).findFirst().ifPresent(value->{
            Entity target=Bukkit.getEntity((UUID)value.value());if(target instanceof LivingEntity living && living.isValid() && !living.isDead()) {
                original.getMetadata("eeb_homing_turn").stream().filter(turn->turn.getOwningPlugin()==plugin).findFirst()
                        .ifPresent(turn->guide(extra,living,source,turn.asDouble()));
            }
        });
    }
    private void preview(Player player,Weapon weapon) {
        if(!plugin.getConfigManager().getConfig().getBoolean("effects.particles",true)) return;
        if(weapon.item().getType()==Material.CROSSBOW && weapon.item().getItemMeta() instanceof CrossbowMeta meta
                && meta.getChargedProjectiles().stream().anyMatch(item->item.getType()==Material.FIREWORK_ROCKET)) return;
        double speed=weapon.charging()?3*AimingMath.bowCharge(player.getActiveItemUsedTime()):3.15;
        if(speed<.3) return;
        Location point=player.getEyeLocation().subtract(0,.1,0),start=point.clone();
        Vector velocity=point.getDirection().multiply(speed);
        Vector movement=player.getVelocity();velocity.add(new Vector(movement.getX(),player.isOnGround()?0:movement.getY(),movement.getZ()));
        if(velocity.lengthSquared()<1e-8) return;
        int steps=(int)value("trajectory_view","preview-steps",24);
        double range=value("trajectory_view","preview-range",32),minimum=value("trajectory_view","preview-min-distance",4);
        int budget=(int)value("trajectory_view","preview-max-points",64);
        for(int i=0;i<steps;i++) {
            double fraction=AimingMath.rangeFraction(point.toVector().subtract(start.toVector()),velocity,range);
            if(fraction<1e-8) break;
            Vector segment=velocity.clone().multiply(fraction);
            Location next=point.clone().add(segment);
            if(!loadedLine(point,next)) break;
            var collision=point.getWorld().rayTraceBlocks(point,segment,segment.length(),FluidCollisionMode.NEVER,false);
            Location end=collision==null ? next:collision.getHitPosition().toLocation(point.getWorld());
            budget=drawTrail(player,start,point,end,minimum,budget);
            if(collision!=null) {
                Vector normal=collision.getHitBlockFace()==null ? velocity.clone().multiply(-1).normalize():collision.getHitBlockFace().getDirection();
                drawImpact(player,end,normal);break;
            }
            if(fraction<1) break;
            point=next;
            var data=point.getBlock().getBlockData();
            boolean water=point.getBlock().getType()==Material.WATER || data instanceof Waterlogged logged && logged.isWaterlogged();
            velocity=AimingMath.nextVelocity(velocity,water);
        }
    }
    private int drawTrail(Player player,Location start,Location from,Location to,double minimum,int budget) {
        Vector delta=to.toVector().subtract(from.toVector());
        int samples=Math.max(1,(int)Math.ceil(delta.length()/value("trajectory_view","preview-point-spacing",.75)));
        for(int i=1;i<=samples && budget>0;i++) {
            Location point=from.clone().add(delta.clone().multiply((double)i/samples));
            if(!AimingMath.outsideNearClip(point.toVector().subtract(start.toVector()),minimum)) continue;
            player.spawnParticle(previewParticle(),point,1,0,0,0,0);budget--;
        }
        return budget;
    }
    private Particle previewParticle() {
        return Particle.valueOf(plugin.getConfigManager().getEnchantmentsConfig().getString("enchantments.trajectory_view.preview-particle","HAPPY_VILLAGER"));
    }
    private void drawImpact(Player player,Location hit,Vector normal) {
        Location center=hit.clone().add(normal.clone().multiply(.04));
        player.spawnParticle(previewParticle(),center,1,0,0,0,0);
        for(Vector offset:AimingMath.impactRing(normal,value("trajectory_view","impact-radius",.28)))
            player.spawnParticle(previewParticle(),center.clone().add(offset),1,0,0,0,0);
    }
    public void clear(Player player) {
        searches.remove(player.getUniqueId());
        Lock old=locks.remove(player.getUniqueId());
        if(old!=null) {
            glow.show(player,old.target,false);
            if(old.barVisible) player.hideBossBar(old.bar);
            if(old.target instanceof Player targetPlayer && targetPlayer.isOnline()) {
                targetPlayer.sendActionBar(Component.empty());
            }
        }
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) { clear(event.getPlayer()); }
    @EventHandler(ignoreCancelled=true) public void onHeld(PlayerItemHeldEvent event) { clear(event.getPlayer()); }
    @EventHandler(ignoreCancelled=true) public void onSwap(PlayerSwapHandItemsEvent event) { clear(event.getPlayer()); }
    @EventHandler public void onWorld(PlayerChangedWorldEvent event) { clear(event.getPlayer()); }
    @EventHandler public void onDeath(PlayerDeathEvent event) { clear(event.getEntity()); }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void onHit(ProjectileHitEvent event) {
        if(!event.isCancelled()) flights.remove(event.getEntity().getUniqueId());
    }
    public void shutdown() { ticker.cancel();for(Player player:Bukkit.getOnlinePlayers()) clear(player);locks.clear();flights.clear(); }
}
