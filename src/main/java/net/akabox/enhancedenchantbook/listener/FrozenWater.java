package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.util.ProtectionHook;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

/** Water reservations survive unloading/restarts in the owning chunk's PDC. */
public final class FrozenWater implements Listener {
    public static final NamespacedKey RESTORE_KEY = new NamespacedKey("enhancedenchantbook","frozen_water_restore");
    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID,Flight> flights = new HashMap<>();
    private final Map<Position,FrozenWaterStorage.SavedIce> ice = new HashMap<>();
    private final Map<ChunkPosition,Map<Position,FrozenWaterStorage.SavedIce>> journals = new HashMap<>();
    private final Set<Position> restoring = new HashSet<>();
    private final Set<String> invalidJournals = new HashSet<>();
    private record Flight(Projectile projectile, Player shooter, EntityShootBowEvent source) {}
    private record Position(UUID world,int x,int y,int z) {
        static Position of(Block block) { return new Position(block.getWorld().getUID(),block.getX(),block.getY(),block.getZ()); }
        ChunkPosition chunk() { return new ChunkPosition(world,x>>4,z>>4); }
    }
    private record ChunkPosition(UUID world,int x,int z) {}
    private BukkitTask ticker;
    private int ticks;
    public FrozenWater(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
        for (World world : plugin.getServer().getWorlds()) for (Chunk chunk : world.getLoadedChunks()) recover(chunk);
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) { recover(event.getChunk()); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onNaturalFade(BlockFadeEvent event) {
        Position at = Position.of(event.getBlock());
        if (event.getBlock().getType()==Material.FROSTED_ICE && ice.containsKey(at) && !restoring.contains(at)) event.setCancelled(true);
    }
    private void recover(Chunk chunk) {
        if (!chunk.isLoaded()) return;
        String journal = chunk.getPersistentDataContainer().get(RESTORE_KEY,PersistentDataType.STRING);
        if (journal == null) return;
        String identity = chunk.getWorld().getUID()+":"+chunk.getX()+":"+chunk.getZ();
        try {
            for (var saved : FrozenWaterStorage.decode(journal,chunk.getX(),chunk.getZ(),
                    chunk.getWorld().getMinHeight(),chunk.getWorld().getMaxHeight()))
                remember(new Position(chunk.getWorld().getUID(),saved.x(),saved.y(),saved.z()),saved);
            invalidJournals.remove(identity);
            restoreDue(false);
            ensureTicker();
        } catch (IllegalArgumentException ex) {
            if (invalidJournals.add(identity)) plugin.getLogger().warning("Invalid frozen-water journal in "+identity+": "+ex.getMessage());
        }
    }
    private void ensureTicker() {
        if (ticker == null && (!flights.isEmpty() || !ice.isEmpty()))
            ticker = plugin.getServer().getScheduler().runTaskTimer(plugin,this::tick,1,1);
    }
    public void track(Projectile projectile, Player player, EntityShootBowEvent source) {
        flights.put(projectile.getUniqueId(),new Flight(projectile,player,source));
        ensureTicker();
    }
    public void hit(Projectile projectile) {
        Flight flight = flights.remove(projectile.getUniqueId());
        if (flight != null && !flight.source().isCancelled()) { freeze(flight); ensureTicker(); }
    }
    private void freeze(Flight flight) {
        if (!flight.shooter().isOnline() || !flight.shooter().getWorld().equals(flight.projectile().getWorld())) return;
        Location at = flight.projectile().getLocation(); World world = at.getWorld();
        for (int dx=-2;dx<=2;dx++) for (int dy=-2;dy<=2;dy++) for (int dz=-2;dz<=2;dz++) {
            int x=at.getBlockX()+dx,y=at.getBlockY()+dy,z=at.getBlockZ()+dz;
            if (y<world.getMinHeight() || y>=world.getMaxHeight() || !world.isChunkLoaded(x>>4,z>>4)) continue;
            if (new Location(world,x+.5,y+.5,z+.5).distanceSquared(at)>2.25) continue;
            Chunk chunk=world.getChunkAt(x>>4,z>>4);
            if (invalidJournals.contains(world.getUID()+":"+chunk.getX()+":"+chunk.getZ())) continue;
            Block block=world.getBlockAt(x,y,z);
            if (block.getType()!=Material.WATER || ice.size()>=4096 || !ProtectionHook.canBreak(plugin,flight.shooter(),block)) continue;
            var water=block.getBlockData();
            var state=block.getState(); state.setBlockData(Material.FROSTED_ICE.createBlockData());
            var event=new EntityBlockFormEvent(flight.shooter(),block,state); Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled() || !block.getBlockData().equals(water) || state.getType()!=Material.FROSTED_ICE) continue;
            Position position=Position.of(block);
            var saved=new FrozenWaterStorage.SavedIce(x,y,z,((Levelled)water).getLevel(),System.currentTimeMillis()+5000);
            remember(position,saved);
            persist(chunk);
            block.setBlockData(state.getBlockData());
        }
    }
    private void tick() {
        ticks++;
        var iterator=flights.values().iterator();
        while (iterator.hasNext()) {
            Flight flight=iterator.next(); Projectile projectile=flight.projectile();
            var enchant=plugin.getRegistry().getEnchant("frozen_shot");
            if (flight.source().isCancelled() || !projectile.isValid() || projectile.getTicksLived()>1200
                    || enchant==null || !enchant.isEnabled() || projectile instanceof AbstractArrow arrow && arrow.isInBlock()) {
                iterator.remove(); continue;
            }
            freeze(flight);
        }
        if (ticks % 20 == 0) restoreDue(false);
        if (flights.isEmpty() && ice.isEmpty() && ticker != null) { ticker.cancel(); ticker=null; }
    }
    private void restoreDue(boolean all) {
        long now=System.currentTimeMillis();
        for (var entry : List.copyOf(ice.entrySet())) {
            if (!all && entry.getValue().expiresAt()>now) continue;
            Position at=entry.getKey(); World world=Bukkit.getWorld(at.world());
            if (world==null || !world.isChunkLoaded(at.x()>>4,at.z()>>4)) continue;
            Block block=world.getBlockAt(at.x(),at.y(),at.z());
            boolean settled=block.getType()!=Material.FROSTED_ICE;
            if (!settled) {
                var state=block.getState();
                Levelled water=(Levelled)Material.WATER.createBlockData();water.setLevel(entry.getValue().waterLevel());
                state.setBlockData(water);
                var event=new BlockFadeEvent(block,state);
                restoring.add(at);
                try { Bukkit.getPluginManager().callEvent(event); }
                finally { restoring.remove(at); }
                if (!event.isCancelled() && block.getType()==Material.FROSTED_ICE)
                    settled=state.update(true);
                else settled=block.getType()!=Material.FROSTED_ICE;
            }
            if (settled && ice.remove(at,entry.getValue())) {
                var journal=journals.get(at.chunk());
                if (journal!=null) { journal.remove(at); if (journal.isEmpty()) journals.remove(at.chunk()); }
                persist(block.getChunk());
            }
        }
    }
    private void persist(Chunk chunk) {
        var journal=journals.get(new ChunkPosition(chunk.getWorld().getUID(),chunk.getX(),chunk.getZ()));
        var pdc=chunk.getPersistentDataContainer();
        if (journal==null || journal.isEmpty()) pdc.remove(RESTORE_KEY);
        else pdc.set(RESTORE_KEY,PersistentDataType.STRING,FrozenWaterStorage.encode(journal.values()));
    }
    private void remember(Position at,FrozenWaterStorage.SavedIce saved) {
        ice.put(at,saved);
        journals.computeIfAbsent(at.chunk(),ignored->new HashMap<>()).put(at,saved);
    }
    public void shutdown() {
        if (ticker!=null) { ticker.cancel(); ticker=null; }
        restoreDue(true);
        ice.clear(); journals.clear(); flights.clear(); restoring.clear(); invalidJournals.clear();
    }
}
