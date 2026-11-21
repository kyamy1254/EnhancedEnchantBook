package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.Consumer;

/** Collect exact newly spawned drops, after all death/drop/spawn listeners have finished. */
public final class DeathDropCollector implements Listener {
    private final EnhancedEnchantBookPlugin plugin;
    private final Consumer<Player> pickupSound;
    private final Deque<Spawn> spawning=new ArrayDeque<>();
    private final Map<UUID,Pending> pending=new LinkedHashMap<>();
    private boolean scheduled, warned;
    private record Pending(EntityDeathEvent event,Player receiver,Item item) {}
    private static final class Spawn {
        final EntityDeathEvent event; final Player receiver; final ItemStack expected; boolean claimed;
        Spawn(EntityDeathEvent event,Player receiver,ItemStack expected) { this.event=event;this.receiver=receiver;this.expected=expected; }
    }
    public DeathDropCollector(EnhancedEnchantBookPlugin plugin,Consumer<Player> pickupSound) {
        this.plugin=plugin;this.pickupSound=pickupSound;
        Bukkit.getPluginManager().registerEvents(this,plugin);
    }
    static List<?> nativeDrops(List<?> view) throws ReflectiveOperationException {
        // Player deaths use a local drop list, unlike LivingEntity's field. The event's
        // transforming view points to the exact list CraftEventFactory will spawn.
        if(!view.getClass().getName().equals("io.papermc.paper.util.TransformingRandomAccessList"))
            throw new NoSuchFieldException("Native death-drop view is unavailable");
        Field field=view.getClass().getDeclaredField("fromList");field.setAccessible(true);
        Object backing=field.get(view);
        if(backing instanceof List<?> list) return list;
        throw new NoSuchFieldException("Native death-drop backing list is unavailable");
    }
    /** The Bukkit drop list and every stack stay untouched; only native spawn callbacks are decorated. */
    @SuppressWarnings("unchecked") public boolean arm(EntityDeathEvent event,Player receiver) {
        if(!Bukkit.isPrimaryThread() || event.isCancelled() || event.getDrops().isEmpty()) return false;
        try {
            Object handle=event.getEntity().getClass().getMethod("getHandle").invoke(event.getEntity());
            List<Object> drops=(List<Object>)nativeDrops(event.getDrops());
            Class<?> type=Class.forName("net.minecraft.world.entity.Entity$DefaultDrop");
            Method stackMethod=type.getMethod("stack"),itemMethod=type.getMethod("item"),consumerMethod=type.getMethod("dropConsumer");
            if(drops.size()!=event.getDrops().size()) return false;
            for(int i=0;i<drops.size();i++) if(drops.get(i)==null || stackMethod.invoke(drops.get(i))!=event.getDrops().get(i)) return false;
            Class<?> nativeItem=Class.forName("net.minecraft.world.item.Item");
            Class<?> nativeStack=Class.forName("net.minecraft.world.item.ItemStack");
            Constructor<?> constructor=type.getConstructor(nativeItem,ItemStack.class,Consumer.class);
            Method toNative=Class.forName("org.bukkit.craftbukkit.inventory.CraftItemType").getMethod("bukkitToMinecraft",org.bukkit.Material.class);
            Method toBukkit=Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack").getMethod("asBukkitCopy",nativeStack);
            List<Object> decorated=new ArrayList<>();
            for(Object original:drops) {
                ItemStack stack=(ItemStack)stackMethod.invoke(original);
                Object item=toNative.invoke(null,stack.getType());
                Consumer<Object> previous=(Consumer<Object>)consumerMethod.invoke(original);
                boolean nativeConsumer=previous!=null && itemMethod.invoke(original)==item;
                Consumer<Object> consumer=argument -> {
                    Spawn context=new Spawn(event,receiver,stack.clone());spawning.push(context);
                    try {
                        if(nativeConsumer) previous.accept(argument);
                        else {
                            ItemStack copy=(ItemStack)toBukkit.invoke(null,argument);
                            // This is also CraftEventFactory's fallback for added/replaced mob drops.
                            if(event.getEntity() instanceof Player) {
                                Object dropped=handle.getClass().getMethod("drop",nativeStack,boolean.class,boolean.class).invoke(handle,argument,true,false);
                                if(dropped!=null) claim(context,(Item)dropped.getClass().getMethod("getBukkitEntity").invoke(dropped));
                            } else event.getEntity().getWorld().dropItem(event.getEntity().getLocation(),copy,itemEntity->claim(context,itemEntity));
                        }
                    } catch(ReflectiveOperationException exception) { throw new IllegalStateException("Cannot spawn final death drop",exception); }
                    finally { spawning.pop(); }
                };
                decorated.add(constructor.newInstance(item,stack,consumer));
            }
            for(int i=0;i<decorated.size();i++) drops.set(i,decorated.get(i));
            return true;
        } catch(ReflectiveOperationException | RuntimeException exception) {
            if(!warned) { warned=true;plugin.getLogger().warning("Death-drop collection bridge unavailable; preserving normal drops: "+exception); }
            return false;
        }
    }
    private void claim(Spawn context,Item item) {
        if(context.claimed) return;
        context.claimed=true;
        pending.putIfAbsent(item.getUniqueId(),new Pending(context.event,context.receiver,item));
        if(!scheduled) { scheduled=true;Bukkit.getScheduler().runTask(plugin,this::flush); }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void onEntityDrop(EntityDropItemEvent event) {
        Spawn context=spawning.peek();
        if(context!=null && event.getEntity().getUniqueId().equals(context.event.getEntity().getUniqueId())) claim(context,event.getItemDrop());
    }
    @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Spawn context=spawning.peek();
        // Player death callbacks do not always emit EntityDropItemEvent. Match only the one
        // new stack created inside this exact native drop callback; never scan nearby items.
        if(context!=null && context.event.getEntity() instanceof Player && !context.claimed
                && event.getEntity().getWorld().equals(context.event.getEntity().getWorld())
                && event.getEntity().getItemStack().equals(context.expected)) claim(context,event.getEntity());
    }
    public void flush() {
        scheduled=false;
        List<Pending> batch=List.copyOf(pending.values());pending.clear();
        Set<Player> collected=new HashSet<>();
        for(Pending entry:batch) {
            Item item=entry.item();Player receiver=entry.receiver();
            if(!entry.event().isCancelled() && DropPickup.collect(receiver,item)) collected.add(receiver);
        }
        collected.forEach(pickupSound);
    }
    public void shutdown() { flush();spawning.clear(); }
}
