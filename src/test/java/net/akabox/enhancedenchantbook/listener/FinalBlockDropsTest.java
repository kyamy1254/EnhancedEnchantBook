package net.akabox.enhancedenchantbook.listener;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static net.akabox.enhancedenchantbook.listener.OfflineFixtures.*;

class FinalBlockDropsTest {
    private final World world=proxy(World.class,(m,a)->null);
    private final List<Runnable> tasks=new ArrayList<>();
    private final List<ItemStack> received=new ArrayList<>();
    private final List<Player> sounds=new ArrayList<>();
    private int capacity=64;
    private final UUID playerId=UUID.randomUUID();
    private final PlayerInventory inventory=proxy(PlayerInventory.class,(m,a)-> {
        if(!m.equals("addItem")) return null;
        ItemStack stack=((ItemStack[])a[0])[0];int accepted=Math.min(capacity,stack.getAmount());
        if(accepted>0) received.add(stack(stack.getType(),accepted));
        return accepted==stack.getAmount()?new HashMap<>():new HashMap<>(Map.of(0,stack(stack.getType(),stack.getAmount()-accepted)));
    });
    private final Player player=proxy(Player.class,(m,a)->switch(m) {
        case "getWorld"->world;case "getUniqueId"->playerId;case "isOnline"->true;case "getInventory"->inventory;default->null;
    });
    private final BlockDropCollector collector=new BlockDropCollector(tasks::add,sounds::add);
    private class Drop {
        ItemStack stack=stack(Material.DIAMOND,3);boolean valid=true,pickup=true;UUID owner;
        final UUID id=UUID.randomUUID();
        final Item item=proxy(Item.class,(m,a)->switch(m) {
            case "getUniqueId"->id;case "getWorld"->world;case "isValid"->valid;case "canPlayerPickup"->pickup;
            case "getOwner"->owner;case "getItemStack"->stack;
            case "setItemStack"->{stack=(ItemStack)a[0];yield null;}
            case "remove"->{valid=false;yield null;}
            default->null;
        });
    }
    private BlockDropItemEvent event(Drop drop) {
        return new BlockDropItemEvent(proxy(Block.class,(m,a)->null),proxy(BlockState.class,(m,a)->null),player,new ArrayList<>(List.of(drop.item)));
    }
    @Test void lateCancellationGrantsNothingAndLeavesEventItemsUntouched() {
        var drop=new Drop();var event=event(drop);collector.arm(event);
        assertTrue(received.isEmpty());assertEquals(List.of(drop.item),event.getItems());
        event.setCancelled(true);tasks.getFirst().run();
        assertTrue(received.isEmpty());assertTrue(drop.valid);assertTrue(sounds.isEmpty());
    }
    @Test void laterRemovalReplacementAndSpawnRejectionUseOnlyFinalValidItems() {
        var original=new Drop();var event=event(original);collector.arm(event);
        var replacement=new Drop();replacement.stack=stack(Material.EMERALD,2);
        var rejected=new Drop();rejected.valid=false;
        event.getItems().clear();event.getItems().addAll(List.of(replacement.item,rejected.item));tasks.getFirst().run();
        assertEquals(1,received.size());assertEquals(Material.EMERALD,received.getFirst().getType());assertEquals(2,received.getFirst().getAmount());
        assertTrue(original.valid);assertFalse(replacement.valid);assertEquals(1,sounds.size());
        var removed=event(new Drop());collector.arm(removed);removed.getItems().clear();tasks.getLast().run();assertEquals(1,received.size());
    }
    @Test void ownerAndPickupRestrictionsPreventCollection() {
        var owned=new Drop();owned.owner=UUID.randomUUID();var blocked=new Drop();blocked.pickup=false;
        collector.arm(event(owned));collector.arm(event(blocked));tasks.getFirst().run();
        assertTrue(received.isEmpty());assertTrue(owned.valid);assertTrue(blocked.valid);assertTrue(sounds.isEmpty());
    }
    @Test void fullAndPartialInventoriesKeepExactRemaindersAndBatchTheSound() {
        capacity=0;var full=new Drop();collector.arm(event(full));tasks.getFirst().run();assertEquals(3,full.stack.getAmount());assertTrue(sounds.isEmpty());
        capacity=1;var partial=new Drop();collector.arm(event(partial));collector.arm(event(partial));tasks.getLast().run();
        assertEquals(1,received.size());assertEquals(2,partial.stack.getAmount());assertEquals(1,sounds.size());assertTrue(partial.valid);
    }
    @Test void multipleAreaDropsCollectOnceAndEmitOneBatchCallback() {
        collector.arm(event(new Drop()));collector.arm(event(new Drop()));assertEquals(1,tasks.size());
        tasks.getFirst().run();assertEquals(2,received.size());assertEquals(1,sounds.size());
        collector.flush();assertEquals(2,received.size());
    }
}
