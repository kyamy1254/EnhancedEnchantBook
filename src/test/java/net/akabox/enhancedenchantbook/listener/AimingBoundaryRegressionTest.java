package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.config.ConfigManager;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.*;
import org.bukkit.util.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.util.*;
import org.bukkit.util.Vector;
import static org.junit.jupiter.api.Assertions.*;
import static net.akabox.enhancedenchantbook.listener.OfflineFixtures.*;

class AimingBoundaryRegressionTest {
    @Test void cancelledCollisionRetainsTrackingAndAcceptedCollisionEndsIt() throws Exception {
        var controller=allocate(AimingController.class);Map<UUID,Object> flights=new HashMap<>();UUID id=UUID.randomUUID();
        flights.put(id,null);field(controller,"flights",flights);
        Arrow arrow=proxy(Arrow.class,(m,a)->m.equals("getUniqueId")?id:null);
        var hit=new ProjectileHitEvent(arrow);hit.setCancelled(true);controller.onHit(hit);assertTrue(flights.containsKey(id));
        hit.setCancelled(false);controller.onHit(hit);assertFalse(flights.containsKey(id));
        assertTrue(AimingController.class.getMethod("onHit",ProjectileHitEvent.class).getAnnotation(org.bukkit.event.EventHandler.class).ignoreCancelled());
    }
    @Test void finalPartialPhysicsStepStillFindsAnInRangeWallAndNeverMarksTheRangeLimitAsImpact() throws Exception {
        assertEquals(13,preview(30));assertEquals(13,preview(32));assertEquals(0,preview(34));assertEquals(0,preview(Double.POSITIVE_INFINITY));
    }
    private long preview(double wallZ) throws Exception {
        YamlConfiguration global=new YamlConfiguration();global.set("effects.particles",true);
        var config=new ConfigManager(null);field(config,"config",global);field(config,"enchantmentsConfig",new YamlConfiguration());
        var plugin=allocate(EnhancedEnchantBookPlugin.class);field(plugin,"configManager",config);
        var controller=allocate(AimingController.class);field(controller,"plugin",plugin);
        BlockData air=proxy(BlockData.class,(m,a)->m.equals("getMaterial")?Material.AIR:null);
        Block block=proxy(Block.class,(m,a)->switch(m) {case "getType"->Material.AIR;case "getBlockData"->air;default->null;});
        World world=proxy(World.class,(m,a)->switch(m) {
            case "isChunkLoaded"->true;case "getBlockAt"->block;
            case "rayTraceBlocks"->{
                Location from=(Location)a[0];Vector direction=((Vector)a[1]).clone().normalize();double length=(double)a[2];
                double distance=(wallZ-from.getZ())/direction.getZ();
                yield distance>=0 && distance<=length+1e-10 ? new RayTraceResult(from.toVector().add(direction.multiply(distance)),block,BlockFace.NORTH):null;
            }
            default->null;
        });
        List<Location> particles=new ArrayList<>();
        Player player=proxy(Player.class,(m,a)->switch(m) {
            case "getActiveItemUsedTime"->20;case "getEyeLocation"->new Location(world,.5,10,.5);
            case "getVelocity"->new Vector();case "isOnGround"->true;
            case "spawnParticle"->{particles.add(((Location)a[1]).clone());yield null;}
            default->null;
        });
        Class<?> weapon=Class.forName(AimingController.class.getName()+"$Weapon");
        Constructor<?> constructor=weapon.getDeclaredConstructor(ItemStack.class,EquipmentSlot.class,boolean.class);constructor.setAccessible(true);
        Object held=constructor.newInstance(stack(Material.BOW,1),EquipmentSlot.HAND,true);
        Method preview=AimingController.class.getDeclaredMethod("preview",Player.class,weapon);preview.setAccessible(true);preview.invoke(controller,player,held);
        return particles.stream().filter(p->Math.abs(p.getZ()-(wallZ-.04))<1e-6).count();
    }
    @Test void sphereClippingIncludesExactBoundaryAndPreservesInputVectors() {
        Vector from=new Vector(30,0,0),step=new Vector(3,0,0);
        assertEquals(2d/3,AimingMath.rangeFraction(from,step,32),1e-9);assertEquals(new Vector(30,0,0),from);assertEquals(new Vector(3,0,0),step);
        assertEquals(1,AimingMath.rangeFraction(new Vector(29,0,0),step,32));
        assertEquals(0,AimingMath.rangeFraction(new Vector(32,0,0),step,32));
        assertEquals(0,AimingMath.rangeFraction(new Vector(33,0,0),step,32));
        assertEquals(1,AimingMath.rangeFraction(new Vector(),new Vector(1,0,0),32));
    }
}
