package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.*;
import org.bukkit.event.block.BlockDropItemEvent;
import java.util.*;
import java.util.function.Consumer;

/** Read the final event list after block/drop/spawn listeners; never search nearby items. */
public final class BlockDropCollector {
    private final Runnable schedule;
    private final Consumer<Player> pickupSound;
    private final List<BlockDropItemEvent> pending=new ArrayList<>();
    private boolean scheduled;
    public BlockDropCollector(EnhancedEnchantBookPlugin plugin,Consumer<Player> pickupSound) {
        this.pickupSound=pickupSound;
        schedule=()->Bukkit.getScheduler().runTask(plugin,this::flush);
    }
    BlockDropCollector(Consumer<Runnable> scheduler,Consumer<Player> pickupSound) {
        this.pickupSound=pickupSound;schedule=()->scheduler.accept(this::flush);
    }
    public void arm(BlockDropItemEvent event) {
        pending.add(event);
        if(!scheduled) { scheduled=true;schedule.run(); }
    }
    public void flush() {
        scheduled=false;
        var batch=List.copyOf(pending);pending.clear();
        Set<UUID> visited=new HashSet<>();Set<Player> collected=new HashSet<>();
        for(var event:batch) {
            if(event.isCancelled()) continue;
            Player receiver=event.getPlayer();
            for(Item item:List.copyOf(event.getItems()))
                if(visited.add(item.getUniqueId()) && DropPickup.collect(receiver,item)) collected.add(receiver);
        }
        collected.forEach(pickupSound);
    }
}
