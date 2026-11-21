package net.akabox.enhancedenchantbook.listener;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static net.akabox.enhancedenchantbook.listener.OfflineFixtures.*;

class GroundSeedAccessTest {
    @Test void actualSeedSelectionSkipsForeignOwnedAndUnpickableDropsButAllowsFreshHarvest() {
        UUID receiver=UUID.randomUUID();World[] world={null};List<Entity> items=new ArrayList<>();
        world[0]=proxy(World.class,(m,a)->m.equals("getNearbyEntities")?items:null);
        Player player=proxy(Player.class,(m,a)->switch(m) {case "getWorld"->world[0];case "getUniqueId"->receiver;case "isOnline"->true;default->null;});
        Block block=proxy(Block.class,(m,a)->switch(m) {case "getWorld"->world[0];case "getLocation"->new Location(world[0],0,0,0);default->null;});
        for(UUID owner:new UUID[]{UUID.randomUUID(),receiver,null}) for(boolean pickup:new boolean[]{false,true}) {
            items.clear();
            Item seed=proxy(Item.class,(m,a)->switch(m) {
                case "getWorld"->world[0];case "getOwner"->owner;case "canPlayerPickup"->pickup;case "isValid"->true;
                case "getItemStack"->stack(Material.WHEAT_SEEDS,2);case "getLocation"->new Location(world[0],.5,.5,.5);
                case "getPickupDelay"->10;default->null;
            });items.add(seed);
            Item selected=EnchantEventListener.findGroundSeed(player,block,Material.WHEAT_SEEDS);
            if(pickup && (owner==null || owner.equals(receiver))) assertSame(seed,selected);else assertNull(selected);
        }
    }
}
