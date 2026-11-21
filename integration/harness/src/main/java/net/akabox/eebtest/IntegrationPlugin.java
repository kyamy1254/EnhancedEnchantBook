package net.akabox.eebtest;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.listener.EnchantEventListener;
import net.akabox.enhancedenchantbook.enchanting.EnchantingTableListener;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.enchantments.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.enchantment.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.inventory.view.EnchantmentView;
import org.bukkit.event.inventory.*;
import net.akabox.enhancedenchantbook.gui.EnchantmentMenuGUI;
import net.akabox.enhancedenchantbook.listener.FrozenWater;
import net.akabox.enhancedenchantbook.listener.FrozenWaterStorage;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.util.Vector;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import java.util.*;

/** Installed only in disposable test servers, never in the production plugin JAR. */
public final class IntegrationPlugin extends JavaPlugin implements Listener {
    private EnhancedEnchantBookPlugin target;
    private Player player;
    private World world;
    private final Set<Block> deniedBreaks = new HashSet<>(), deniedPlaces = new HashSet<>();
    private final Queue<Step> steps = new ArrayDeque<>();
    private record Step(int ticks, Runnable work) {}
    private ItemStack crossbow, replacement;
    private Villager villager;
    private int expEvents;
    private Arrow frozenArrow;
    private Trident airHarpoon, waterHarpoon;
    private final List<Arrow> effectArrows=new ArrayList<>();
    private Trident groundedHarpoon;
    private ItemDisplay groundedModel;
    private Location beforePickup;
    private boolean rocketTracking;
    private Firework burstRocket;
    private final List<Firework> burstRockets=new ArrayList<>();
    private boolean expTracking;
    private final Map<UUID,String> deathModes=new HashMap<>();
    private final Set<UUID> deniedDamage=new HashSet<>();
    private final Set<Block> deniedFades=new HashSet<>();
    private Zombie deathMob;
    private LivingEntity effectTarget;
    private Arrow counter;
    private Inventory originalMenu;
    private String deathMode;
    private String blockAuditMode;
    private final List<Item> auditDrops=new ArrayList<>();
    private final Set<UUID> deniedHits=new HashSet<>();
    private boolean suppressCropDrops;
    private Item auditSeed;
    @EventHandler(priority=EventPriority.HIGHEST)
    public void finalBlockDrops(BlockDropItemEvent event) {
        if(blockAuditMode==null || !event.getBlock().equals(center())) return;
        auditDrops.addAll(event.getItems());
        for(Item item:event.getItems()) {
            item.setPickupDelay(200);
            if(blockAuditMode.equals("edited")) item.setItemStack(new ItemStack(Material.EMERALD,2));
            if(blockAuditMode.equals("owned")) item.setOwner(UUID.randomUUID());
            if(blockAuditMode.equals("blocked")) item.setCanPlayerPickup(false);
        }
        if(blockAuditMode.equals("canceled")) event.setCancelled(true);
        if(blockAuditMode.equals("removed")) event.getItems().clear();
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void finalBlockSpawn(ItemSpawnEvent event) {
        if("spawn-canceled".equals(blockAuditMode) && event.getEntity().getLocation().distanceSquared(center().getLocation())<4) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void finalHitCancellation(ProjectileHitEvent event) {
        if(event.getHitEntity()!=null && deniedHits.contains(event.getHitEntity().getUniqueId())) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void suppressReplantTestDrops(BlockBreakEvent event) {
        if(suppressCropDrops && event.getBlock().equals(center())) event.setDropItems(false);
    }


    @EventHandler(priority=EventPriority.NORMAL)
    public void prepareDeath(EntityDeathEvent event) {
        String mode=deathModes.get(event.getEntity().getUniqueId());
        if (mode==null) return;
        if (!(event instanceof PlayerDeathEvent)) {
            event.getDrops().clear();event.getDrops().add(new ItemStack(Material.DIAMOND));
        }
        if (mode.equals("early")) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void cancelLateDeath(EntityDeathEvent event) {
        String mode=deathModes.get(event.getEntity().getUniqueId());
        if ("late".equals(mode)) event.setCancelled(true);
        if ("edited".equals(mode)) { event.getDrops().clear();event.getDrops().add(new ItemStack(Material.EMERALD,2)); }
        if ("removed".equals(mode)) event.getDrops().clear();
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void cancelHarpoonDamage(EntityDamageByEntityEvent event) {
        if (deniedDamage.contains(event.getEntity().getUniqueId())) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void protectFade(BlockFadeEvent event) {
        if (deniedFades.contains(event.getBlock())) event.setCancelled(true);
    }

    @Override public void onEnable() {
        target = (EnhancedEnchantBookPlugin) Bukkit.getPluginManager().getPlugin("EnhancedEnchantBook");
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                check(target != null && target.isEnabled(), "target plugin is enabled");
                for (var enchant : target.getRegistry().getAllEnchants()) {
                    check(Enchantment.getByKey(enchant.getKey()) != null, "canonical registry " + enchant.getId());
                    check(enchant.getLevel(enchant.createBook(1)) == 1, "native book " + enchant.getId());
                }
                pass("startup-current-native-enchantments-and-26-books");
                getLogger().info("EEB_TEST_READY");
                NativeTestPlayer.create(Bukkit.getWorlds().getFirst(),getDataFolder().toPath().resolve("transport"));
            } catch (Throwable ex) { fail(ex); }
        }, 40);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectBreak(BlockBreakEvent e) { if (deniedBreaks.contains(e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectPlace(BlockPlaceEvent e) { if (deniedPlaces.contains(e.getBlockPlaced())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void experience(BlockBreakEvent e) { if (expTracking && e.getExpToDrop() > 0) expEvents++; }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void rocketLaunch(ProjectileLaunchEvent event) {
        if(rocketTracking && event.getEntity() instanceof Firework firework && firework.hasMetadata("eeb_rapid_shot")) burstRockets.add(firework);
    }
    @EventHandler public void join(PlayerJoinEvent event) {
        if (!event.getPlayer().getName().equals("EEBTest")) return;
        player = event.getPlayer(); world = player.getWorld();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { prepare(); defineSteps(); next(); } catch (Throwable ex) { fail(ex); }
        }, 10);
    }
    private void prepare() {
        if ("1".equals(System.getenv("EEB_TEST_RESTART"))) {
            Block saved = world.getBlockAt(12,78,12);
            check(saved.getState() instanceof Chest, "storage chest survives restart");
            var inventory = ((Chest)saved.getState()).getInventory();
            check(target.getRegistry().getEnchant("agility").getLevel(inventory.getItem(0)) == 2, "canonical saved book survives restart");
            check(target.getRegistry().getEnchant("agility").getLevel(inventory.getItem(1)) == 2, "canonical saved boots survive restart");
            pass("restart-preserves-current-native-book-and-equipment");
            Chunk restored=world.getChunkAt(34,34);
            check(restored.getBlock(2,80,2).getType()==Material.WATER,"persisted ice becomes water after restart");
            check(!restored.getPersistentDataContainer().has(FrozenWater.RESTORE_KEY),"restored restart journal is cleared");
            pass("restart-restores-unloaded-frozen-water-journal");
        }
        player.setGameMode(GameMode.SURVIVAL); player.setAllowFlight(true); player.setFlying(true);
        world.getChunkAt(0,0).load();
        for (int x=0;x<10;x++) for (int z=0;z<10;z++) {
            world.getBlockAt(x,77,z).setType(Material.STONE);
            for (int y=78;y<88;y++) world.getBlockAt(x,y,z).setType(Material.AIR);
        }
        player.teleport(new Location(world,3.5,79,3.5)); player.setFlying(true);
        player.getInventory().clear(); player.setLevel(100);
    }
    private Block center() { return world.getBlockAt(3,78,5); }
    private ItemStack tool(Material material, String... enchants) {
        ItemStack item = new ItemStack(material);
        for (String enchant : enchants) target.getRegistry().getEnchant(enchant).applyToItem(item,1);
        player.getInventory().setHeldItemSlot(0); player.getInventory().setItemInMainHand(item); return item;
    }
    private int amount(Material material) {
        return Arrays.stream(player.getInventory().getContents()).filter(Objects::nonNull)
                .filter(item -> item.getType()==material).mapToInt(ItemStack::getAmount).sum();
    }
    private void crop() {
        center().getRelative(BlockFace.DOWN).setType(Material.FARMLAND);
        Ageable age=(Ageable)Material.WHEAT.createBlockData(); age.setAge(age.getMaximumAge()); center().setBlockData(age);
    }
    private void add(int delay,Runnable runnable) { steps.add(new Step(delay,runnable)); }
    private void defineSteps() {
        add(1,this::tablePowerScenarios);
        balanceSteps();
        add(1, this::soulboundRestrictions);
        auditedDropAndReplantSteps();
        add(1, () -> {
            player.getInventory().clear(); tool(Material.DIAMOND_PICKAXE,"wide_mining","smelting_touch","telepathy");
            NativeTestPlayer.drainBreakEffects();NativeTestPlayer.drainSounds();
            for(int x=2;x<=4;x++) for(int z=4;z<=6;z++) world.getBlockAt(x,78,z).setType(Material.IRON_ORE);
            deniedBreaks.add(world.getBlockAt(4,78,5));
            Bukkit.getPluginManager().callEvent(new PlayerInteractEvent(player,org.bukkit.event.block.Action.LEFT_CLICK_BLOCK,
                    player.getInventory().getItemInMainHand(),center(),BlockFace.UP,EquipmentSlot.HAND));
            check(player.breakBlock(center()), "central break succeeds");
        });
        add(4, () -> {
            check(deniedBreaks.iterator().next().getType()==Material.IRON_ORE,"protected neighboring ore remains");
            check(amount(Material.IRON_INGOT)==8,"all eight allowed ores smelt and reach inventory exactly once");
            check(amount(Material.RAW_IRON)==0,"no unprocessed range drops");
            check(new HashSet<>(NativeTestPlayer.drainBreakEffects()).size()==7,"breaker receives native effect for each allowed extra ore");
            check(NativeTestPlayer.drainSounds().stream().filter("minecraft:entity.item.pickup"::equals).count()==1,
                    "central and seven extra ore pickups send exactly one pickup sound");
            pass("area-telepathy-one-pickup-sound");
            pass("area-protection-smelting-telepathy"); deniedBreaks.clear();
        });
        add(1, () -> {
            for(int x=2;x<=4;x++) for(int z=4;z<=6;z++) world.getBlockAt(x,78,z).setType(Material.COAL_ORE);
            tool(Material.DIAMOND_PICKAXE,"wide_mining","experience_boost"); expEvents=0;expTracking=true;
            NativeTestPlayer.drainBreakEffects();
            Bukkit.getPluginManager().callEvent(new PlayerInteractEvent(player,org.bukkit.event.block.Action.LEFT_CLICK_BLOCK,
                    player.getInventory().getItemInMainHand(),center(),BlockFace.UP,EquipmentSlot.HAND));
            player.breakBlock(center());
        });
        add(4, () -> { expTracking=false;check(expEvents==9,"XP events on center and all eight neighbors");
            check(new HashSet<>(NativeTestPlayer.drainBreakEffects()).size()==8,"eight extra block effects; origin is normally client-predicted");pass("area-experience-events"); });
        add(1, () -> {
            for(int x=2;x<=4;x++) for(int z=4;z<=6;z++) world.getBlockAt(x,78,z).setType(Material.IRON_ORE);
            deniedBreaks.add(center()); tool(Material.DIAMOND_PICKAXE,"wide_mining"); check(!player.breakBlock(center()),"late cancellation respected");
        });
        add(3, () -> {
            check(world.getBlockAt(2,78,4).getType()==Material.IRON_ORE,"canceled center does not break its neighbors");
            deniedBreaks.clear(); pass("canceled-origin-no-area-side-effects");
        });
        add(1, () -> {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,100,0));
            var listener=target.getEventListener();listener.updatePlayerModifiers(player);
            check(player.hasPotionEffect(PotionEffectType.NIGHT_VISION),"ordinary short night vision survives without equipment");
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            ItemStack helmet=new ItemStack(Material.DIAMOND_HELMET);target.getRegistry().getEnchant("night_vision").applyToItem(helmet,1);
            player.getInventory().setHelmet(helmet);listener.updatePlayerModifiers(player);
            check(player.hasPotionEffect(PotionEffectType.NIGHT_VISION),"equipment applies effect");
            check(player.getPotionEffect(PotionEffectType.NIGHT_VISION).getDuration()>400,"equipment night vision above flashing threshold");
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,600,0));
            player.getInventory().setHelmet(null);listener.updatePlayerModifiers(player);
            check(player.getPotionEffect(PotionEffectType.NIGHT_VISION).getDuration()>500,"replacement external effect survives removal");
            pass("equipment-and-external-potion-ownership");
        });
        add(1, () -> {
            player.getInventory().clear(); tool(Material.DIAMOND_HOE,"auto_plant");
            player.getInventory().setItem(8,new ItemStack(Material.WHEAT_SEEDS,2)); crop();player.breakBlock(center());
        });
        add(3, () -> {
            check(center().getType()==Material.WHEAT && ((Ageable)center().getBlockData()).getAge()==0,"crop replanted at age zero");
            check(amount(Material.WHEAT_SEEDS)==1,"one seed consumed");pass("replant-consumes-one-seed");
            crop();deniedPlaces.add(center());player.breakBlock(center());
        });
        add(3, () -> {
            check(center().getType().isAir(),"protected replant remains empty");check(amount(Material.WHEAT_SEEDS)==1,"denied place consumes no seed");
            deniedPlaces.clear();pass("replant-placement-protection");crop();player.breakBlock(center());center().setType(Material.STONE);
        });
        add(3, () -> { check(center().getType()==Material.STONE,"new block is never overwritten by replant");pass("replant-does-not-overwrite"); });
        add(1, () -> {
            player.getInventory().clear();tool(Material.DIAMOND_HOE,"wide_harvesting","auto_plant");
            player.getInventory().setItem(8,new ItemStack(Material.WHEAT_SEEDS,9));
            for(int x=2;x<=4;x++) for(int z=4;z<=6;z++) {
                Block crop=world.getBlockAt(x,78,z);crop.getRelative(BlockFace.DOWN).setType(Material.FARMLAND);
                Ageable data=(Ageable)Material.WHEAT.createBlockData();data.setAge(data.getMaximumAge());crop.setBlockData(data);
            }
            player.breakBlock(center());
        });
        add(5, () -> {
            for(int x=2;x<=4;x++) for(int z=4;z<=6;z++) {
                Block crop=world.getBlockAt(x,78,z);
                check(crop.getType()==Material.WHEAT && ((Ageable)crop.getBlockData()).getAge()==0,"range crop replanted at zero");
            }
            check(((org.bukkit.inventory.meta.Damageable)player.getInventory().getItemInMainHand().getItemMeta()).getDamage()==9,"zero-hardness crops still pay all nine nominal durability points");
            pass("range-harvest-zero-hardness-durability");
            check(amount(Material.WHEAT_SEEDS)==0,"range replant consumes nine seeds");pass("range-harvest-and-replant-together");
        });
        add(1, () -> {
            var item=tool(Material.DIAMOND_AXE,"lumberjack");
            target.getConfigManager().getEnchantmentsConfig().set("enchantments.lumberjack.destroy-tick-limit-ms",.05);
            for(int y=78;y<87;y++) world.getBlockAt(3,y,5).setType(Material.OAK_LOG);
            naturalLeaf();
            player.breakBlock(center());player.getInventory().setHeldItemSlot(1);
        });
        add(4, () -> { check(world.getBlockAt(3,79,5).getType()==Material.OAK_LOG,"switching tool stops queued felling");pass("felling-tool-switch-cancellation"); });
        add(1, () -> {
            tool(Material.DIAMOND_AXE,"lumberjack");center().setType(Material.OAK_LOG);player.breakBlock(center());
            player.teleport(player.getLocation().add(1,0,0));
        });
        add(4, () -> { check(world.getBlockAt(3,80,5).getType()==Material.OAK_LOG,"movement stops queued felling");pass("felling-movement-cancellation"); });
        add(1,()-> {
            for(int y=78;y<87;y++) world.getBlockAt(3,y,5).setType(Material.AIR);
            for(int y=78;y<=80;y++) world.getBlockAt(3,y,5).setType(Material.OAK_LOG);
            naturalLeaf();tool(Material.DIAMOND_AXE,"lumberjack");player.breakBlock(center());
        });
        add(12,()-> {
            check(world.getBlockAt(3,79,5).getType().isAir() && world.getBlockAt(3,80,5).getType().isAir(),"natural trunk is felled after leaf validation");
            pass("felling-natural-tree-success");
            world.getBlockAt(4,81,5).setType(Material.AIR);
            for(int y=78;y<=80;y++) world.getBlockAt(3,y,5).setType(Material.OAK_LOG);
            tool(Material.DIAMOND_AXE,"lumberjack");player.breakBlock(center());
        });
        add(12,()-> {
            check(world.getBlockAt(3,79,5).getType()==Material.OAK_LOG,"log construction without natural leaves remains");
            pass("felling-protects-log-buildings");
        });
        add(1, () -> {
            player.getInventory().clear(); crossbow=tool(Material.CROSSBOW,"auto_shot");crossbow.addUnsafeEnchantment(Enchantment.MULTISHOT,1);
            target.getConfigManager().getEnchantmentsConfig().set("enchantments.auto_shot.cooldown-ms",500);
            player.getInventory().setItemInMainHand(crossbow);
            player.getInventory().setItem(8,new ItemStack(Material.TIPPED_ARROW,2));
            for(int i=0;i<3;i++) shoot(crossbow);
        });
        add(14, () -> {
            var loaded=((CrossbowMeta)player.getInventory().getItemInMainHand().getItemMeta()).getChargedProjectiles();
            check(loaded.size()==3 && loaded.stream().allMatch(i->i.getType()==Material.TIPPED_ARROW),"multishot loads three original ammo clones");
            check(amount(Material.TIPPED_ARROW)==1,"three projectile events consume only one ammo");pass("crossbow-multishot-one-ammo");
            var meta=(CrossbowMeta)crossbow.getItemMeta();meta.setChargedProjectiles(List.of());crossbow.setItemMeta(meta);
            player.getInventory().setItemInMainHand(crossbow);shoot(crossbow);
            replacement=new ItemStack(Material.CROSSBOW);target.getRegistry().getEnchant("auto_shot").applyToItem(replacement,1);
            player.getInventory().setItemInMainHand(replacement);
            target.getConfigManager().getEnchantmentsConfig().set("enchantments.auto_shot.cooldown-ms",2000);
        });
        add(14, () -> { check(!((CrossbowMeta)player.getInventory().getItemInMainHand().getItemMeta()).hasChargedProjectiles(),"old shot timer cannot load replacement early");pass("crossbow-original-weapon-only"); });
        add(35, () -> {
            check(((CrossbowMeta)player.getInventory().getItemInMainHand().getItemMeta()).hasChargedProjectiles(),"holding replacement eventually starts its own reload");
            pass("held-crossbow-reloads-without-firing");
        });
        add(1,()-> {
            player.getInventory().clear(); crossbow=tool(Material.CROSSBOW,"auto_shot");
            target.getConfigManager().getEnchantmentsConfig().set("enchantments.auto_shot.cooldown-ms",500);
            player.getInventory().setItem(8,new ItemStack(Material.ARROW,8));
            var rockets=rockets(3); player.getInventory().setItemInOffHand(rockets);
        });
        add(14,()-> {
            var loaded=((CrossbowMeta)player.getInventory().getItemInMainHand().getItemMeta()).getChargedProjectiles();
            var expected=rockets(1);
            check(loaded.size()==1 && loaded.getFirst().isSimilar(expected),"offhand fireworks have priority and retain metadata");
            check(amount(Material.ARROW)==8 && amount(Material.FIREWORK_ROCKET)==2,"firework reload consumes exactly one offhand rocket");
            pass("offhand-firework-priority-and-metadata");
            var meta=(CrossbowMeta)player.getInventory().getItemInMainHand().getItemMeta();meta.setChargedProjectiles(List.of());
            crossbow=player.getInventory().getItemInMainHand(); crossbow.setItemMeta(meta);player.getInventory().setItemInMainHand(crossbow);
            ItemStack tipped=new ItemStack(Material.TIPPED_ARROW,3);var potion=(PotionMeta)tipped.getItemMeta();
            potion.setBasePotionType(PotionType.HEALING);tipped.setItemMeta(potion);player.getInventory().setItemInOffHand(tipped);
        });
        add(14,()-> {
            var ammo=((CrossbowMeta)player.getInventory().getItemInMainHand().getItemMeta()).getChargedProjectiles().getFirst();
            check(ammo.getType()==Material.TIPPED_ARROW && ((PotionMeta)ammo.getItemMeta()).getBasePotionType()==PotionType.HEALING,"offhand tipped arrows retain their potion");
            check(amount(Material.ARROW)==8 && amount(Material.TIPPED_ARROW)==2,"inventory arrows are not consumed ahead of offhand ammo");
            pass("offhand-effect-arrow-priority");
        });
        add(1,()-> {
            player.getInventory().clear(); tool(Material.DIAMOND_HOE,"wide_mowing");
            for(int x=2;x<=4;x++)for(int z=4;z<=6;z++) {
                world.getBlockAt(x,77,z).setType(Material.DIRT);world.getBlockAt(x,78,z).setType(Material.SHORT_GRASS);
            }
            deniedBreaks.add(world.getBlockAt(4,78,5));NativeTestPlayer.drainBreakEffects();player.breakBlock(center());
        });
        add(4,()-> {
            check(deniedBreaks.iterator().next().getType()==Material.SHORT_GRASS,"grass mowing respects player protection");
            check(new HashSet<>(NativeTestPlayer.drainBreakEffects()).size()==7,"all seven allowed extra grasses emit native break effects to breaker");
            deniedBreaks.clear();pass("mowing-native-player-break-and-effects");
        });
        add(1,()-> {
            player.getInventory().setBoots(null);player.getInventory().setLeggings(null);
            var listener=target.getEventListener();listener.updatePlayerModifiers(player);
            var jump=player.getAttribute(org.bukkit.attribute.Attribute.JUMP_STRENGTH);
            double ordinary=jump.getValue();
            var invalidLeggings=new ItemStack(Material.DIAMOND_LEGGINGS);
            invalidLeggings.addUnsafeEnchantment(Enchantment.getByKey(new NamespacedKey("enhancedenchantbook","leaping")),2);
            player.getInventory().setLeggings(invalidLeggings);listener.updatePlayerModifiers(player);
            check(Math.abs(jump.getValue()-ordinary)<1e-8,"unsupported leaping leggings never activate the jump modifier");
            var boots=new ItemStack(Material.DIAMOND_BOOTS);target.getRegistry().getEnchant("leaping").applyToItem(boots,2);
            player.getInventory().setBoots(boots);listener.updatePlayerModifiers(player);
            check(jump.getValue()>ordinary,"leaping boots increase native jump strength");
            player.getInventory().setBoots(null);listener.updatePlayerModifiers(player);
            check(Math.abs(jump.getValue()-ordinary)<1e-8,"removing boots clears only the equipment jump modifier");
            player.getInventory().setLeggings(null);pass("leaping-boots-only-and-unsupported-leggings-inactive");
        });
        add(1,()-> {
            player.getInventory().clear();var weapon=tool(Material.BOW,"harpoon_shot");
            world.getBlockAt(10,80,9).setType(Material.STONE);
            var arrow=world.spawnArrow(new Location(world,10.5,80.5,7.5),new org.bukkit.util.Vector(0,0,1),3,0);
            arrow.setShooter(player);arrow.setCritical(false);
            var shot=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true);
            Bukkit.getPluginManager().callEvent(shot);groundedHarpoon=(Trident)shot.getProjectile();
            groundedModel=world.getNearbyEntities(groundedHarpoon.getLocation(),.5,.5,.5).stream()
                    .filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast).findFirst().orElseThrow();
        });
        add(6,()-> {
            check(groundedHarpoon.isValid() && groundedHarpoon.isInBlock(),"actual native collision leaves harpoon embedded in stone");
            check(groundedModel.isValid() && groundedModel.getLocation().distanceSquared(groundedHarpoon.getLocation())<.01,"small model survives and follows embedded trident");
            check(groundedHarpoon.getPickupStatus()==AbstractArrow.PickupStatus.DISALLOWED,"grounded harpoon forbids pickup");
            beforePickup=player.getLocation();player.setGameMode(GameMode.CREATIVE);player.teleport(groundedHarpoon.getLocation());
        });
        add(20,()-> {
            check(groundedHarpoon.isValid() && groundedModel.isValid() && amount(Material.TRIDENT)==0,"creative player cannot recover a free trident");
            player.teleport(beforePickup);player.setGameMode(GameMode.SURVIVAL);
            pass("harpoon-native-ground-collision-model-and-no-pickup");
            groundedHarpoon.setTicksLived(1201);
        });
        add(2,()-> {
            check(!groundedHarpoon.isValid() && !groundedModel.isValid(),"expired grounded harpoon cleans up projectile and display together");
            world.getBlockAt(10,80,9).setType(Material.AIR);pass("harpoon-grounded-expiry-cleans-up-model");
        });
        add(1,()-> {
            for(int x=16;x<=40;x++) for(int y=82;y<=86;y++) for(int z=5;z<=7;z++)
                world.getBlockAt(x,y,z).setType(Material.WATER);
            var weapon=tool(Material.BOW,"harpoon_shot");
            var air=world.spawnArrow(new Location(world,16.5,90.5,10.5),new org.bukkit.util.Vector(1,0,0),3,0);
            var water=world.spawnArrow(new Location(world,16.5,85.5,6.5),new org.bukkit.util.Vector(1,0,0),3,0);
            air.setShooter(player);water.setShooter(player);
            var airShot=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),air,EquipmentSlot.HAND,1,true);
            var waterShot=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),water,EquipmentSlot.HAND,1,true);
            Bukkit.getPluginManager().callEvent(airShot);Bukkit.getPluginManager().callEvent(waterShot);
            airHarpoon=(Trident)airShot.getProjectile();waterHarpoon=(Trident)waterShot.getProjectile();
        });
        add(5,()-> {
            for(var projectile:List.of(airHarpoon,waterHarpoon)) {
                check(projectile.isValid() && projectile.hasGravity() && projectile.getVelocity().getY()<-.15,
                        "harpoon accumulates arrow gravity in air and water");
                check(Math.abs(projectile.getVelocity().getX()-3)<.05,"water and air drag do not accumulate horizontal slowdown");
            }
            check(airHarpoon.getLocation().getY()<90.4 && waterHarpoon.getLocation().getY()<85.4,"both trajectories visibly fall");
            airHarpoon.remove();waterHarpoon.remove();
            for(int x=16;x<=40;x++) for(int y=82;y<=86;y++) for(int z=5;z<=7;z++)
                world.getBlockAt(x,y,z).setType(Material.AIR);
            pass("harpoon-air-water-gravity-and-retained-speed");
        });
        add(1,()-> {
            player.getInventory().clear();beforePickup=player.getLocation();
            int x=11;
            for(String id:List.of("poison_shot","frozen_shot")) {
                world.getBlockAt(x,80,9).setType(Material.STONE);
                var arrow=world.spawnArrow(new Location(world,x+.5,80.5,7.5),new org.bukkit.util.Vector(0,0,1),3,0);
                arrow.setShooter(player);arrow.setPickupStatus(AbstractArrow.PickupStatus.ALLOWED);
                Bukkit.getPluginManager().callEvent(new EntityShootBowEvent(player,tool(Material.BOW,id),new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true));
                check(!arrow.getCustomEffects().isEmpty(),"enchantment effect still exists while airborne");
                check(net.akabox.enhancedenchantbook.listener.EffectArrowAmmo.original(arrow).getType()==Material.ARROW,"original normal ammo saved on projectile");
                effectArrows.add(arrow);x++;
            }
        });
        add(8,()-> {
            for(var arrow:effectArrows) check(arrow.isInBlock() && arrow.getItemStack().getType()==Material.ARROW,
                    "actual native block collision restores normal arrow before inventory capacity and pickup checks");
            player.teleport(effectArrows.getFirst().getLocation());
        });
        add(12,()-> player.teleport(effectArrows.getLast().getLocation()));
        add(12,()-> {
            check(effectArrows.stream().noneMatch(Arrow::isValid) && amount(Material.ARROW)==2 && amount(Material.TIPPED_ARROW)==0,
                    "survival pickup returns two normal arrows, never free potion arrows");
            player.teleport(beforePickup);world.getBlockAt(11,80,9).setType(Material.AIR);world.getBlockAt(12,80,9).setType(Material.AIR);
            effectArrows.clear();pass("effect-arrow-native-collision-and-original-ammo-pickup");
        });
        add(1,()-> rangedScenarios());
        add(1,()-> {
            var weapon=tool(Material.CROSSBOW,"burst");target.getRegistry().getEnchant("burst").applyToItem(weapon,3);
            player.getInventory().clear();player.getInventory().setItemInMainHand(weapon);player.getInventory().setItemInOffHand(rockets(16));rocketTracking=true;burstRockets.clear();NativeTestPlayer.drainSounds();
            burstRocket=world.spawn(player.getEyeLocation(),Firework.class,f->{
                f.setFireworkMeta((FireworkMeta)rockets(1).getItemMeta());f.setTicksToDetonate(100);f.setShotAtAngle(true);
                f.setVelocity(new org.bukkit.util.Vector(0,0,.1));f.setShooter(player);
            });
            Bukkit.getPluginManager().callEvent(new EntityShootBowEvent(player,player.getInventory().getItemInMainHand(),rockets(1),burstRocket,EquipmentSlot.HAND,1,true));
        });
        add(9,()-> {
            rocketTracking=false;check(burstRockets.size()==3,"burst adds three actual fireworks");
            check(amount(Material.FIREWORK_ROCKET)==13,"three extra rocket volleys consume three exact rockets");
            check(((org.bukkit.inventory.meta.Damageable)player.getInventory().getItemInMainHand().getItemMeta()).getDamage()==9,"extra rocket volleys cost three durability each");
            pass("burst-rocket-exact-ammo-and-native-durability-budget");
            for(var rocket:burstRockets) {
                check(rocket.getFireworkMeta().equals(burstRocket.getFireworkMeta()),"burst fireworks keep original effects and power");rocket.remove();
            }
            var sounds=NativeTestPlayer.drainSounds();
            check(sounds.stream().filter("minecraft:item.crossbow.shoot"::equals).count()==3,"each extra burst rocket sends the crossbow firing sound");
            check(sounds.stream().noneMatch("minecraft:entity.arrow.shoot"::equals),"crossbow burst never uses the bow firing sound");
            pass("crossbow-burst-rocket-firing-sounds");
            burstRocket.remove();burstRockets.clear();pass("firework-burst-retains-original-rocket-metadata");
        });
        add(1,()-> {
            NativeTestPlayer.drainParticles();
            player.getInventory().clear();player.setHealth(20);player.setNoDamageTicks(0);
            double saved=target.getConfigManager().getEnchantmentsConfig().getDouble("enchantments.bomb_shot.power",2);
            target.getConfigManager().getEnchantmentsConfig().set("enchantments.bomb_shot.power",.5);
            try {
                var weapon=tool(Material.BOW,"bomb_shot");
                var arrow=world.spawnArrow(player.getLocation().add(.2,.2,0),new org.bukkit.util.Vector(0,0,1),1,0);arrow.setShooter(player);
                Bukkit.getPluginManager().callEvent(new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true));
                Bukkit.getPluginManager().callEvent(new ProjectileHitEvent(arrow));
                check(player.getHealth()<20,"bomb's native explosion can damage its own shooter");
                pass("bomb-native-self-damage");
            } finally { target.getConfigManager().getEnchantmentsConfig().set("enchantments.bomb_shot.power",saved);player.setHealth(20); }
        });
        add(4,()-> {
            var particles=NativeTestPlayer.drainParticles();
            check(particles.stream().filter("minecraft:explosion"::equals).count()==6,"compact TNT-style animation emits six vanilla white explosion particles");
            check(particles.stream().noneMatch(p->p.equals("minecraft:large_smoke") || p.equals("minecraft:smoke")),"no spherical smoke jets are added");
            pass("bomb-compact-vanilla-particles-without-smoke-jets");
        });
        add(1,()-> {
            var weapon=tool(Material.BOW,"frozen_shot");
            world.getBlockAt(8,78,8).setType(Material.WATER);world.getBlockAt(9,78,8).setType(Material.WATER);
            deniedBreaks.add(world.getBlockAt(9,78,8));
            frozenArrow=world.spawnArrow(new Location(world,8.5,78.5,8.5),new org.bukkit.util.Vector(0,0,1),0,0);
            frozenArrow.setGravity(false);frozenArrow.setShooter(player);
            Bukkit.getPluginManager().callEvent(new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),frozenArrow,EquipmentSlot.HAND,1,true));
        });
        add(3,()-> {
            check(world.getBlockAt(8,78,8).getType()==Material.FROSTED_ICE,"frozen shot freezes nearby water during flight");
            check(world.getBlockAt(9,78,8).getType()==Material.WATER,"protected water never freezes");
            frozenArrow.remove();deniedBreaks.clear();pass("frozen-flight-water-and-protection");
        });
        add(110,()-> {
            check(world.getBlockAt(8,78,8).getType()==Material.WATER,"temporary frost restores water");
            pass("frozen-temporary-water-restoration");
        });
        add(1,()-> {
            player.getInventory().clear();player.setOp(true);
            Object originalAutoCap=target.getConfigManager().getEnchantmentsConfig().get("enchantments.auto_shot.max-level");
            try {
                target.getConfigManager().getEnchantmentsConfig().set("enchantments.auto_shot.max-level",1);
                check(Bukkit.dispatchCommand(player,"eeb admin testkit ranged"),"testkit command is registered");
                var auto=target.getRegistry().getEnchant("auto_shot");
                for(int level=1;level<=3;level++) {
                    final int expected=level;
                    check(Arrays.stream(player.getInventory().getStorageContents()).filter(Objects::nonNull)
                            .anyMatch(item->item.getType()==Material.CROSSBOW && item.hasItemMeta()
                                    && item.getItemMeta().hasDisplayName() && item.getItemMeta().getDisplayName().contains("自動装填 Lv"+expected)
                                    && auto.getLevel(item)==expected),"ranged kit preserves requested native auto-reload level "+expected+" under a configured Lv1 cap");
                }
            } finally { target.getConfigManager().getEnchantmentsConfig().set("enchantments.auto_shot.max-level",originalAutoCap); }
            long weapons=Arrays.stream(player.getInventory().getStorageContents()).filter(Objects::nonNull)
                    .filter(i->i.getType()==Material.BOW || i.getType()==Material.CROSSBOW).count();
            check(weapons==22,"command supplies all twenty-two separate test weapons");
            for(var item:player.getInventory().getStorageContents()) if(item!=null) {
                var enchants=target.getRegistry().getEnchantsOnItem(item);
                for(var enchant:enchants.keySet()) {
                    check(enchant.canEnchantItem(item),"testkit only supplies applicable enchantments");
                    for(var other:enchants.keySet()) if(enchant!=other) check(!enchant.conflictsWith(other),"testkit contains no exclusive pair");
                }
            }
            pass("testkit-twenty-two-nonconflicting-weapons");
            player.getInventory().clear();
            check(Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"execute as EEBTest run function enhancedenchantbook:test_all"),"generated native function is available");
            check(amount(Material.FIREWORK_ROCKET)==32,"function parsed fireworks component and supplied the ammo");
            check(Arrays.stream(player.getInventory().getContents()).filter(Objects::nonNull)
                    .anyMatch(i->i.getType()==Material.CROSSBOW && target.getRegistry().getEnchant("harpoon_shot").getLevel(i)>0),"generated function supplies native test weapons");
            pass("testkit-native-function-and-firework-components");
            world.getNearbyEntities(player.getLocation(),3,3,3).stream()
                    .filter(entity->entity instanceof Item).forEach(Entity::remove);
            player.getInventory().clear();
            check(Bukkit.dispatchCommand(player,"eeb testkit armor"),"armor testkit command succeeds");
            for(var item:player.getInventory().getContents()) if(item!=null && target.getRegistry().getEnchant("leaping").getLevel(item)>0)
                check(item.getType().name().endsWith("_BOOTS"),"armor testkit puts leaping only on boots");
            pass("testkit-leaping-on-boots-only");
            player.getInventory().clear();player.setOp(false);
        });
        add(1, () -> {
            Block table=world.getBlockAt(7,78,7);table.setType(Material.ENCHANTING_TABLE);
            EnchantmentView view=(EnchantmentView)player.openEnchanting(table.getLocation(),true);
            ItemStack sword=new ItemStack(Material.DIAMOND_SWORD);
            EnchantmentOffer[] offers={new EnchantmentOffer(Enchantment.SHARPNESS,5,10),new EnchantmentOffer(Enchantment.SHARPNESS,5,20),new EnchantmentOffer(Enchantment.SHARPNESS,5,30)};
            var listener=new EnchantingTableListener(target);
            var prepare=new PrepareItemEnchantEvent(player,view,table,sword,offers,30);listener.onPrepareItemEnchant(prepare);
            var result=new HashMap<Enchantment,Integer>();result.put(Enchantment.SHARPNESS,5);
            var apply=new EnchantItemEvent(player,view,table,sword,offers[2].getCost(),result,Enchantment.SHARPNESS,5,2);listener.onEnchantItem(apply);
            check(!apply.isCancelled() && result.get(Enchantment.SHARPNESS)==offers[2].getEnchantmentLevel(),"preview equals application");
            player.closeInventory();pass("enchanting-preview-equals-result");
        });
        add(1, () -> {
            villager=world.spawn(new Location(world,8,79,8),Villager.class);villager.setProfession(Villager.Profession.LIBRARIAN);villager.setVillagerLevel(5);
            var loot=target.getConfigManager().getLootConfig();
            Object oldChance=loot.get("villagers.librarian-master-chance"),oldMix=loot.get("books.overlevel-chance");
            loot.set("villagers.librarian-master-chance",1d);loot.set("books.overlevel-chance",0d);
            try {
            var recipe=new MerchantRecipe(new ItemStack(Material.NAME_TAG),12);recipe.addIngredient(new ItemStack(Material.EMERALD,20));
            var event=new VillagerAcquireTradeEvent(villager,recipe);Bukkit.getPluginManager().callEvent(event);
            check(!target.getRegistry().getEnchantsOnItem(event.getRecipe().getResult()).isEmpty(),"master librarian trades custom book");
            check(event.getRecipe().getIngredients().size()==2,"trade requires emeralds and a book");var result=event.getRecipe();
            var ce=target.getRegistry().getEnchantsOnItem(result.getResult()).keySet().iterator().next();
            int lv=ce.getLevel(result.getResult());String tier=ce.getTier().name();
            int expected=net.akabox.enhancedenchantbook.loot.RewardBooks.price(loot.getInt("villagers.tier-base-price."+tier),loot.getInt("villagers.price-per-level"),lv);
            check(result.getIngredients().getFirst().getAmount()==expected && expected>=38,"higher rarity/level book price");
            check(result.getMaxUses()==loot.getInt("villagers.tier-max-uses."+tier) && result.shouldIgnoreDiscounts(),"tier restock limit and discount protection");
            villager.setRecipes(List.of(result));
            var duplicate=new VillagerAcquireTradeEvent(villager,recipe);Bukkit.getPluginManager().callEvent(duplicate);
            check(duplicate.getRecipe()==recipe,"no second enhanced trade is installed");
            pass("master-librarian-rarity-price-discounts-and-existing-trade");
            villager.remove();pass("master-librarian-trade");
            } finally {loot.set("villagers.librarian-master-chance",oldChance);loot.set("books.overlevel-chance",oldMix);}
        });
        add(1, () -> {
            var agility=target.getRegistry().getEnchant("agility");
            var nativeAgility=Enchantment.getByKey(agility.getKey());
            var book=agility.createBook(2);
            check(((EnchantmentStorageMeta)book.getItemMeta()).getStoredEnchantLevel(nativeAgility)==2,"book contains the native stored enchantment");
            agility.applyToItem(book,1);check(agility.getLevel(book)==1,"updating book synchronizes level");
            check(((EnchantmentStorageMeta)book.getItemMeta()).getStoredEnchantLevel(nativeAgility)==1,"book native level is updated");
            agility.applyToItem(book,300);check(agility.getLevel(book)==255,"level is bounded at 255");
            agility.removeFromItem(book);check(agility.getLevel(book)==0,"book removal clears level");
            check(!((EnchantmentStorageMeta)book.getItemMeta()).hasStoredEnchant(nativeAgility),"native stored component is removed");
            var boots=new ItemStack(Material.DIAMOND_BOOTS);boots.addUnsafeEnchantment(Enchantment.UNBREAKING,3);
            agility.applyToItem(boots,2);check(boots.getEnchantmentLevel(nativeAgility)==2,"equipment native level is applied");
            agility.removeFromItem(boots);check(agility.getLevel(boots)==0 && boots.getEnchantmentLevel(Enchantment.UNBREAKING)==3,"removing custom enchantment preserves vanilla enchants");
            check(!boots.getItemMeta().getPersistentDataContainer().has(agility.getKey(),PersistentDataType.INTEGER),"current persistent level is removed with native level");
            agility.applyToItem(boots,2);agility.applyToItem(book,2);
            check(!boots.getItemMeta().getPersistentDataContainer().has(agility.getKey()),"native level does not write redundant PDC");
            pass("current-native-book-and-equipment-level-lifecycle");
            Block chest=world.getBlockAt(12,78,12);chest.setType(Material.CHEST);
            ((Chest)chest.getState()).getInventory().setItem(0,book);
            ((Chest)chest.getState()).getInventory().setItem(1,boots);
            world.save();
            pass("native-item-world-storage");
        });
        reviewRegressionSteps();
        aimingRegressionSteps();
        costRegressionSteps();
    }
    private org.bukkit.inventory.view.AnvilView costView;
    private void costRegressionSteps() {
        add(1, () -> {
            player.closeInventory(); player.getInventory().clear();
            Block table=world.getBlockAt(19,78,19); table.setType(Material.ENCHANTING_TABLE);
            for(int y=0;y<=1;y++) for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
                if(x==0 && z==0) continue;
                table.getRelative(x,y,z).setType(Math.abs(x)==2 || Math.abs(z)==2 ? Material.BOOKSHELF : Material.AIR);
            }
            player.setEnchantmentSeed(123456);
            var view=(EnchantmentView)player.openEnchanting(table.getLocation(),true);
            var sword=new ItemStack(Material.DIAMOND_SWORD);
            view.getTopInventory().setItem(0,sword.clone());
            String expected=offerSignature(view.getOffers());
            check(view.getOffers()[2]!=null && view.getOffers()[2].getCost()==60,"thirty shelves offer requirement sixty");
            for(int i=0;i<20;i++) {
                view.getTopInventory().setItem(0,null);
                view.getTopInventory().setItem(0,new ItemStack(Material.BOW));
                view.getTopInventory().setItem(0,sword.clone());
                check(expected.equals(offerSignature(view.getOffers())),"same seed and item preserve every clue and price");
            }
            view.getTopInventory().setItem(0,null); player.closeInventory();
            view=(EnchantmentView)player.openEnchanting(table.getLocation(),true);
            view.getTopInventory().setItem(0,sword.clone());
            check(expected.equals(offerSignature(view.getOffers())),"reopening cannot reroll prices");
            view.getTopInventory().setItem(0,null);player.closeInventory();
            pass("enchanting-reinsert-switch-and-reopen-stable-seed-prices");
        });
        add(1, () -> {
            player.setGameMode(GameMode.SURVIVAL);player.setLevel(100);player.getInventory().clear();
            Block block=world.getBlockAt(18,78,18);block.setType(Material.ANVIL);
            costView=(org.bukkit.inventory.view.AnvilView)player.openAnvil(block.getLocation(),true);
            var inv=costView.getTopInventory();var agility=target.getRegistry().getEnchant("agility");
            inv.setFirstItem(agility.createBook(1));inv.setSecondItem(agility.createBook(1));
            check(inv.getResult()!=null && agility.getLevel(inv.getResult())==2,"native custom book merge result");
            check(costView.getRepairCost()==4,"custom level II costs four once, not eight");
            for(int i=0;i<12;i++) {
                inv.setSecondItem(null);inv.setSecondItem(agility.createBook(1));
                check(costView.getRepairCost()==4,"repeated prepares cannot accumulate custom XP charges");
            }
            pass("anvil-native-custom-fee-once-and-repeat-cost-stable");
            inv.setFirstItem(new ItemStack(Material.BOOK));inv.setSecondItem(agility.createBook(1));
        });
        add(2, () -> {
            var inv=costView.getTopInventory();
            check(inv.getResult()!=null && costView.getRepairCost()==2,"plain-book fallback survives native post-event cost reset");
            check(inv.getResult().getItemMeta() instanceof Repairable repair && repair.getRepairCost()==1,"fallback keeps prior work metadata");
            pass("anvil-plain-book-deferred-cost-and-prior-work");
            var first=new ItemStack(Material.DIAMOND_SWORD);first.addUnsafeEnchantment(Enchantment.SHARPNESS,5);
            var book=new ItemStack(Material.ENCHANTED_BOOK);var stored=(EnchantmentStorageMeta)book.getItemMeta();
            stored.addStoredEnchant(Enchantment.SHARPNESS,5,true);book.setItemMeta(stored);
            inv.setFirstItem(first);inv.setSecondItem(book);
            check(inv.getResult()!=null && inv.getResult().getEnchantmentLevel(Enchantment.SHARPNESS)==6,"limit breakthrough still merges V plus V to VI");
            check(costView.getRepairCost()==6,"V native fee plus one missing level costs six");
            var left=new ItemStack(Material.ENCHANTED_BOOK);var leftMeta=(EnchantmentStorageMeta)left.getItemMeta();
            leftMeta.addStoredEnchant(Enchantment.SHARPNESS,5,true);left.setItemMeta(leftMeta);
            var right=new ItemStack(Material.ENCHANTED_BOOK);var rightMeta=(EnchantmentStorageMeta)right.getItemMeta();
            rightMeta.addStoredEnchant(Enchantment.SMITE,5,true);rightMeta.addStoredEnchant(Enchantment.UNBREAKING,1,true);right.setItemMeta(rightMeta);
            inv.setFirstItem(left);inv.setSecondItem(right);
            check(inv.getResult()!=null && inv.getResult().getItemMeta() instanceof EnchantmentStorageMeta resultMeta
                    && resultMeta.hasStoredEnchant(Enchantment.SHARPNESS) && resultMeta.hasStoredEnchant(Enchantment.UNBREAKING)
                    && !resultMeta.hasStoredEnchant(Enchantment.SMITE),"partial book combination cannot reintroduce native-rejected conflicting enchants");
            inv.setFirstItem(new ItemStack(Material.DIAMOND_PICKAXE));inv.setSecondItem(null);
            try {
                Object handle=costView.getClass().getMethod("getHandle").invoke(costView);
                handle.getClass().getMethod("setItemName",String.class).invoke(handle,"Cost regression");
            } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
            check(costView.getRepairCost()==1,"rename-only uses native one-level cost");
            pass("anvil-overlevel-delta-and-native-rename-cost");
        });
        add(2, () -> {
            check(costView.getRepairCost()==1,"stale deferred combine does not overwrite a newer rename");
            var inv=costView.getTopInventory();var damaged=new ItemStack(Material.DIAMOND_PICKAXE);
            var meta=(org.bukkit.inventory.meta.Damageable)damaged.getItemMeta();meta.setDamage(1000);damaged.setItemMeta(meta);
            inv.setFirstItem(damaged);inv.setSecondItem(new ItemStack(Material.DIAMOND,3));
            check(costView.getRepairItemCountCost()==3,"material repair keeps native three-item consumption");
            inv.setFirstItem(null);inv.setSecondItem(null);player.closeInventory();
        });
        add(2, () -> {
            check(!(player.getOpenInventory() instanceof org.bukkit.inventory.view.AnvilView),"closed view is never reopened by deferred updates");
            pass("anvil-stale-update-and-native-repair-item-count");
        });
    }
    private static String offerSignature(EnchantmentOffer[] offers) {
        return Arrays.stream(offers).map(o->o==null?"null":o.getEnchantment().getKey()+":"+o.getEnchantmentLevel()+":"+o.getCost()).toList().toString();
    }

    private Zombie balanceAttacker;
    private double balanceHealth;
    @SuppressWarnings("deprecation")
    private void balanceSteps() {
        add(1,()-> {
            player.getInventory().clear();player.setGameMode(GameMode.SURVIVAL);player.setNoDamageTicks(0);
            var budget=new net.akabox.enhancedenchantbook.listener.BurstBudget(target);
            var weapon=tool(Material.CROSSBOW,"burst");
            player.getInventory().setItemInOffHand(new ItemStack(Material.ARROW,16));
            player.getInventory().setItem(8,new ItemStack(Material.ARROW,16));
            var payment=new ArrayList<java.util.function.IntPredicate>();var sources=new ArrayList<EntityShootBowEvent>();
            var originals=new ArrayList<Arrow>();
            try {
                for(int lane=0;lane<3;lane++) {
                    var arrow=world.spawnArrow(player.getEyeLocation(),new Vector(0,0,1),1,0);originals.add(arrow);
                    var shot=new EntityShootBowEvent(player,player.getInventory().getItemInMainHand(),new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true);
                    sources.add(shot);payment.add(budget.reserve(player,shot));
                }
                for(int index=1;index<=3;index++) for(var permit:payment) check(permit.test(index),"all native multishot lanes share a paid extra volley");
                check(player.getInventory().getItemInOffHand().getAmount()==13 && player.getInventory().getItem(8).getAmount()==16,"three lanes spend three offhand ammo, not nine");
                check(((org.bukkit.inventory.meta.Damageable)player.getInventory().getItemInMainHand().getItemMeta()).getDamage()==3,"native multishot shares one durability cost per extra volley");
                sources.getFirst().setCancelled(true);check(!payment.getFirst().test(4),"canceled source cannot spend more ammo");
                player.getInventory().setItemInMainHand(new ItemStack(Material.CROSSBOW));
                check(!payment.get(1).test(4) && amount(Material.ARROW)==29,"switching identical weapon type still cancels old identity budget");
                pass("burst-multishot-shared-budget-offhand-cancel-and-switch");
            } finally {budget.shutdown();originals.forEach(Entity::remove);player.getInventory().clear();}
            var enemy=world.spawn(player.getLocation().add(0,3,3),Zombie.class);enemy.setAI(false);enemy.setGravity(false);
            for(boolean pvp:new boolean[]{false,true}) for(boolean rocket:new boolean[]{false,true}) {
                Projectile shot=rocket?world.spawn(player.getEyeLocation(),Firework.class):world.spawnArrow(player.getEyeLocation(),new Vector(0,0,1),1,0);
                shot.setMetadata("eeb_burst_pve",new org.bukkit.metadata.FixedMetadataValue(target,.35));
                shot.setMetadata("eeb_burst_pvp",new org.bukkit.metadata.FixedMetadataValue(target,.30));
                shot.setMetadata("eeb_homing_damage",new org.bukkit.metadata.FixedMetadataValue(target,.75));
                var event=new EntityDamageByEntityEvent(shot,pvp?player:enemy,EntityDamageEvent.DamageCause.PROJECTILE,40);
                Bukkit.getPluginManager().callEvent(event);
                check(Math.abs(event.getDamage()-(pvp?9:10.5))<1e-8,"native projectile damage composes homing and burst once");shot.remove();
            }
            enemy.remove();pass("balance-arrow-rocket-pve-pvp-composed-damage");
            player.getInventory().setBoots(tool(Material.DIAMOND_BOOTS,"antigravity"));player.setFallDistance(12);
            var fall=new EntityDamageEvent(player,EntityDamageEvent.DamageCause.FALL,org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.FALL).build(),10);
            Bukkit.getPluginManager().callEvent(fall);check(fall.isCancelled() && player.getFallDistance()==12,"fall protection preserves native mace fall-distance input");
            var pearl=new EntityDamageEvent(player,EntityDamageEvent.DamageCause.FALL,org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.ENDER_PEARL).build(),5);
            Bukkit.getPluginManager().callEvent(pearl);check(!pearl.isCancelled(),"pearl damage is not a real fall");
            player.setFallDistance(0);player.getInventory().clear();pass("antigravity-fall-only-preserves-mace-distance");
            var loot=target.getConfigManager().getLootConfig();Object chance=loot.get("fishing.treasure-chance");loot.set("fishing.treasure-chance",1d);
            var hook=player.launchProjectile(FishHook.class);
            try {
                for(Material type:List.of(Material.COD,Material.STICK,Material.NAME_TAG)) {
                    var caught=world.dropItem(player.getLocation().add(0,4,0),new ItemStack(type));
                    Bukkit.getPluginManager().callEvent(new PlayerFishEvent(player,caught,hook,EquipmentSlot.HAND,PlayerFishEvent.State.CAUGHT_FISH));
                    check(caught.getItemStack().getType()==(type==Material.NAME_TAG?Material.ENCHANTED_BOOK:type),"only treasure is replaced even with chance one");caught.remove();
                }
            } finally {hook.remove();loot.set("fishing.treasure-chance",chance);}
            pass("fishing-reward-only-replaces-native-treasure");
            player.getInventory().setItemInMainHand(tool(Material.SHIELD,"shield_of_thorn"));
            target.getRegistry().getEnchant("shield_of_thorn").applyToItem(player.getInventory().getItemInMainHand(),3);
            var loc=player.getLocation();loc.setYaw(0);loc.setPitch(0);player.teleport(loc);
            balanceAttacker=world.spawn(loc.clone().add(0,0,2),Zombie.class);balanceAttacker.setAI(false);balanceAttacker.setGravity(false);
            NativeTestPlayer.usingBow(player,true);
        });
        add(6,()-> {
            check(player.isBlocking(),"native shield is active after startup delay");balanceHealth=balanceAttacker.getHealth();
            var values=new EnumMap<EntityDamageEvent.DamageModifier,Double>(EntityDamageEvent.DamageModifier.class);
            values.put(EntityDamageEvent.DamageModifier.BASE,8d);values.put(EntityDamageEvent.DamageModifier.BLOCKING,-8d);
            var functions=new EnumMap<EntityDamageEvent.DamageModifier,com.google.common.base.Function<Double,Double>>(EntityDamageEvent.DamageModifier.class);
            functions.put(EntityDamageEvent.DamageModifier.BASE,x->0d);functions.put(EntityDamageEvent.DamageModifier.BLOCKING,x->-x);
            Bukkit.getPluginManager().callEvent(new EntityDamageByEntityEvent(balanceAttacker,player,EntityDamageEvent.DamageCause.ENTITY_ATTACK,values,functions));
        });
        add(2,()-> {
            check(balanceAttacker.getHealth()<balanceHealth,"accepted actual BLOCKING damage reflects through native damage pipeline");
            balanceAttacker.setNoDamageTicks(0);balanceHealth=balanceAttacker.getHealth();
            var values=new EnumMap<EntityDamageEvent.DamageModifier,Double>(EntityDamageEvent.DamageModifier.class);
            values.put(EntityDamageEvent.DamageModifier.BASE,8d);values.put(EntityDamageEvent.DamageModifier.BLOCKING,-8d);
            var functions=new EnumMap<EntityDamageEvent.DamageModifier,com.google.common.base.Function<Double,Double>>(EntityDamageEvent.DamageModifier.class);
            functions.put(EntityDamageEvent.DamageModifier.BASE,x->0d);functions.put(EntityDamageEvent.DamageModifier.BLOCKING,x->-x);
            var denied=new EntityDamageByEntityEvent(balanceAttacker,player,EntityDamageEvent.DamageCause.ENTITY_ATTACK,values,functions);
            deniedDamage.add(player.getUniqueId());Bukkit.getPluginManager().callEvent(denied);deniedDamage.remove(player.getUniqueId());
            NativeTestPlayer.usingBow(player,false);
        });
        add(2,()-> {
            check(balanceAttacker.getHealth()==balanceHealth,"late canceled attack produces no reflected damage");pass("thorn-blocked-damage-and-late-cancel");
            balanceAttacker.getEquipment().setItemInMainHand(new ItemStack(Material.MACE));
            balanceAttacker.teleport(player.getLocation().add(0,3,0));NativeTestPlayer.usingBow(player,true);
        });
        add(6,()-> {
            var disable=new io.papermc.paper.event.player.PlayerShieldDisableEvent(player,balanceAttacker,100);Bukkit.getPluginManager().callEvent(disable);
            check(disable.isCancelled(),"timed overhead mace parry prevents shield disable");
            var hit=new EntityDamageByEntityEvent(balanceAttacker,player,EntityDamageEvent.DamageCause.ENTITY_ATTACK,40);Bukkit.getPluginManager().callEvent(hit);
            check(hit.getDamage()==4,"level III timed mace parry caps raw incoming damage");
            var repeat=new EntityDamageByEntityEvent(balanceAttacker,player,EntityDamageEvent.DamageCause.ENTITY_ATTACK,40);Bukkit.getPluginManager().callEvent(repeat);
            check(repeat.getDamage()==40,"parry cooldown prevents repeated caps");
            var secondDisable=new io.papermc.paper.event.player.PlayerShieldDisableEvent(player,balanceAttacker,100);
            balanceAttacker.teleport(player.getLocation().add(0,0,-2));Bukkit.getPluginManager().callEvent(secondDisable);
            check(!secondDisable.isCancelled(),"rear attacker does not receive frontal shield protection");
        });
        add(2,()-> {
            NativeTestPlayer.usingBow(player,false);balanceAttacker.remove();player.getInventory().clear();
            pass("thorn-timed-mace-overhead-parry-cooldown-and-rear");
        });
    }


    private void tablePowerScenarios() {
        var config=target.getConfigManager().getConfig();String root="enchanting_table.";
        var paths=List.of("custom-chance","level-chance-multiplier","custom-tier-chance-multipliers.EPIC","custom-tier-chance-multipliers.LEGENDARY");
        var saved=new HashMap<String,Object>();for(String path:paths)saved.put(path,config.get(root+path));
        Block table=world.getBlockAt(7,78,7);table.setType(Material.ENCHANTING_TABLE);
        var burst=Enchantment.getByKey(target.getRegistry().getEnchant("burst").getKey());
        var soul=Enchantment.getByKey(target.getRegistry().getEnchant("soulbound").getKey());
        try {
            config.set(root+"level-chance-multiplier",1d);config.set(root+"custom-tier-chance-multipliers.EPIC",1d);
            config.set(root+"custom-tier-chance-multipliers.LEGENDARY",0d);
            for(boolean allowed:new boolean[]{false,true}) {
                config.set(root+"custom-chance",allowed?1d:0d);
                EnchantmentView view=(EnchantmentView)player.openEnchanting(table.getLocation(),true);
                var listener=new EnchantingTableListener(target);var book=new ItemStack(Material.BOOK);
                EnchantmentOffer[] offers={new EnchantmentOffer(burst,3,10),new EnchantmentOffer(burst,3,20),new EnchantmentOffer(burst,3,30)};
                listener.onPrepareItemEnchant(new PrepareItemEnchantEvent(player,view,table,book,offers,30));
                var clue=offers[2];check(clue.getEnchantment().equals(burst)==allowed,"power gate changes the visible candidate consistently");
                var additions=new HashMap<Enchantment,Integer>();additions.put(burst,3);additions.put(soul,1);
                var event=new EnchantItemEvent(player,view,table,book,clue.getCost(),additions,clue.getEnchantment(),clue.getEnchantmentLevel(),2);
                listener.onEnchantItem(event);check(!event.isCancelled(),"accepted preview remains payable");
                check(additions.get(clue.getEnchantment())==clue.getEnchantmentLevel(),"power gate preview and actual level match");
                check(!additions.containsKey(soul) && additions.containsKey(burst)==allowed,"hidden additions obey the same rarity gates");
                player.closeInventory();
            }
            pass("table-power-gates-preview-result-and-hidden-additions");
            config.set(root+"custom-chance",1d);
            EnchantmentView view=(EnchantmentView)player.openEnchanting(table.getLocation(),true);
            var listener=new EnchantingTableListener(target);var book=new ItemStack(Material.BOOK);
            EnchantmentOffer[] offers={new EnchantmentOffer(burst,3,10),new EnchantmentOffer(burst,3,20),new EnchantmentOffer(burst,3,30)};
            listener.onPrepareItemEnchant(new PrepareItemEnchantEvent(player,view,table,book,offers,30));
            config.set(root+"custom-tier-chance-multipliers.EPIC",0d);
            var additions=new HashMap<Enchantment,Integer>();additions.put(burst,3);
            var event=new EnchantItemEvent(player,view,table,book,offers[2].getCost(),additions,burst,offers[2].getEnchantmentLevel(),2);
            listener.onEnchantItem(event);check(event.isCancelled(),"changed odds invalidate a stale preview before charging XP");
            pass("table-probability-change-rejects-stale-preview");
        } finally {player.closeInventory();for(String path:paths)config.set(root+path,saved.get(path));}
    }

    private void reviewRegressionSteps() {
        add(1, () -> {
            player.getInventory().clear();
            ItemStack boots=tool(Material.DIAMOND_BOOTS,"agility");
            var agility=target.getRegistry().getEnchant("agility");
            var meta=boots.getItemMeta();meta.getPersistentDataContainer().set(agility.getKey(),PersistentDataType.INTEGER,2);
            boots.setItemMeta(meta);
            boots.removeEnchantment(Enchantment.getByKey(agility.getKey()));
            check(agility.getLevel(boots)==0,"stale persistent level cannot reactivate removed native enchantment");
            pass("native-removal-ignores-stale-persistent-level");
            agility.applyToItem(boots,2);
            check(!boots.getItemMeta().getPersistentDataContainer().has(agility.getKey()),"normal application discards old cached level");
            meta=boots.getItemMeta();meta.getPersistentDataContainer().set(agility.getKey(),PersistentDataType.INTEGER,2);boots.setItemMeta(meta);
            var view=player.openGrindstone(player.getLocation(),true);
            check(view!=null,"native grindstone menu opens");
            ((GrindstoneInventory)view.getTopInventory()).setUpperItem(boots);
        });
        add(2, () -> {
            var inventory=(GrindstoneInventory)player.getOpenInventory().getTopInventory();
            ItemStack result=inventory.getResult();
            check(result!=null && target.getRegistry().getEnchant("agility").getLevel(result)==0,"native grindstone result has no hidden agility");
            check(result.getEnchantments().isEmpty(),"native grindstone removes non-curse enchantment component");
            player.closeInventory();pass("grindstone-native-result-has-no-hidden-effects");
        });
        for (String mode:List.of("early","late","success","full")) {
            add(1, () -> {
                deathMode=mode;player.getInventory().clear();player.setFoodLevel(0);player.setHealth(10);
                tool(Material.DIAMOND_SWORD,"bloodsucking","telepathy");
                if (mode.equals("full")) for(int i=1;i<36;i++) player.getInventory().setItem(i,new ItemStack(Material.COBBLESTONE,64));
                deathMob=world.spawn(new Location(world,9,82,9),Zombie.class);deathMob.setAI(false);deathMob.setGravity(false);
                deathModes.put(deathMob.getUniqueId(),mode);deathMob.damage(1000,player);
                check(amount(Material.DIAMOND)==0 && player.getHealth()==10,"death grants are deferred until final cancellation is known");
            });
            add(2, () -> {
                if (deathMode.equals("early") || deathMode.equals("late")) {
                    check(!deathMob.isDead() && amount(Material.DIAMOND)==0 && player.getHealth()==10,"canceled death cannot heal or grant loot");
                } else {
                    check(player.getHealth()>10,"accepted death heals once");
                    if (deathMode.equals("success")) check(amount(Material.DIAMOND)==1,"accepted death grants exactly one reserved drop");
                    else {
                        check(amount(Material.DIAMOND)==0,"full inventory does not swallow reserved loot");
                        var drops=world.getNearbyEntities(new Location(world,9,82,9),3,3,3).stream()
                                .filter(e->e instanceof Item item && item.getItemStack().getType()==Material.DIAMOND).map(e->(Item)e).toList();
                        check(drops.stream().mapToInt(item->item.getItemStack().getAmount()).sum()==1,"full inventory returns exactly one drop to death location");
                        drops.forEach(Entity::remove);
                    }
                }
                deathModes.remove(deathMob.getUniqueId());deathMob.remove();
                // Each branch must pass before the aggregate scenario is recorded below.
            });
        }
        add(1, () -> {
            player.getInventory().clear();player.setFoodLevel(20);
            pass("death-early-late-cancel-and-successful-rewards");pass("death-full-inventory-returns-reserved-loot");
            var soul=target.getRegistry().getEnchant("soulbound");
            var config=target.getConfigManager().getEnchantmentsConfig();String path="enchantments.soulbound.consume-on-death";Object old=config.get(path);
            try {
                config.set(path,true);
                for (String mode:List.of("early","late")) {
                    var item=new ItemStack(Material.DIAMOND_PICKAXE);soul.applyToItem(item,1);
                    deathModes.put(player.getUniqueId(),mode);
                    var event=new PlayerDeathEvent(player,org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(),
                            new ArrayList<>(List.of(item)),0,(net.kyori.adventure.text.Component)null,false);
                    event.setKeepInventory(false);Bukkit.getPluginManager().callEvent(event);
                    check(event.isCancelled() && soul.getLevel(item)==1,"canceled player death cannot consume original soulbound item");
                    if(mode.equals("early")) check(event.getItemsToKeep().isEmpty(),"already canceled death has no retained side effects");
                }
                pass("canceled-player-death-preserves-original-soulbound");
            } finally { deathModes.remove(player.getUniqueId());config.set(path,old); }
        });
        add(1, () -> {
            player.getInventory().clear();
            var soul=target.getRegistry().getEnchant("soulbound");
            var items=new ArrayList<ItemStack>();
            for(int slot=0;slot<41;slot++) {
                Material material=switch(slot) {
                    case 36 -> Material.DIAMOND_BOOTS; case 37 -> Material.DIAMOND_LEGGINGS;
                    case 38 -> Material.DIAMOND_CHESTPLATE;case 39 -> Material.DIAMOND_HELMET;
                    case 40 -> Material.SHIELD;default -> Material.DIAMOND_PICKAXE;
                };
                var item=new ItemStack(material);soul.applyToItem(item,1);player.getInventory().setItem(slot,item);items.add(item.clone());
            }
            var config=target.getConfigManager().getEnchantmentsConfig();String path="enchantments.soulbound.consume-on-death";Object old=config.get(path);
            var originalKiller=player.getKiller();
            try {
                config.set(path,true);
                var held=player.getInventory().getItemInMainHand();target.getRegistry().getEnchant("telepathy").applyToItem(held,1);
                player.getInventory().setItemInMainHand(held);items.set(0,held.clone());
                // An API-level self-killer fixture exercises telepathy without a second fake connection.
                player.setKiller(player);
                var event=new PlayerDeathEvent(player,org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(),
                        new ArrayList<>(items),0,(net.kyori.adventure.text.Component)null,false);
                event.setKeepInventory(false);Bukkit.getPluginManager().callEvent(event);
                check(event.getDrops().isEmpty() && event.getItemsToKeep().equals(items),"all 41 slots use unchanged native retention snapshots");
                check(soul.getLevel(player.getInventory().getChestplate())==1,"consumption is deferred until final death state");
            } finally { player.setKiller(originalKiller);config.set(path,old); }
        });
        add(2, () -> {
            var soul=target.getRegistry().getEnchant("soulbound");
            for(int slot=0;slot<41;slot++) {
                var item=player.getInventory().getItem(slot);
                check(item!=null && item.getAmount()==1 && soul.getLevel(item)==0,"retained storage/armor/offhand items remain in their slots after consumption");
            }
            pass("soulbound-full-inventory-and-armor-consumption-after-final-death");
            player.getInventory().clear();
        });
        add(1, () -> {
            player.getInventory().clear();
            for(String id:List.of("poison_shot","frozen_shot")) {
                ItemStack bow=tool(Material.CROSSBOW,id);player.getInventory().setItemInOffHand(new ItemStack(Material.SPECTRAL_ARROW));
                Arrow arrow=world.spawnArrow(player.getEyeLocation(),new Vector(0,0,1),1,0);arrow.setBasePotionType(null);
                var event=new EntityShootBowEvent(player,bow,new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true);
                Bukkit.getPluginManager().callEvent(event);
                check(arrow.hasCustomEffect(id.equals("poison_shot")?PotionEffectType.POISON:PotionEffectType.SLOWNESS),"loaded normal arrow uses its own ammo despite changed offhand");
                event.setCancelled(true);arrow.remove();
            }
            player.getInventory().setItemInOffHand(null);pass("loaded-crossbow-ammo-independent-of-current-offhand");
            harpoonPower();
        });
        add(1, () -> {
            player.getInventory().setChestplate(tool(Material.DIAMOND_CHESTPLATE,"anti_venom"));
            for (var type:List.of(PotionEffectType.POISON,PotionEffectType.SLOWNESS,PotionEffectType.REGENERATION)) player.removePotionEffect(type);
            player.addPotionEffect(new PotionEffect(PotionEffectType.POISON,200,0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,200,1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,200,0));
        });
        add(2, () -> {
            for (var type:List.of(PotionEffectType.POISON,PotionEffectType.SLOWNESS)) {
                var effect=player.getPotionEffect(type);check(effect!=null && effect.getDuration()>=75 && effect.getDuration()<=80,"external plugin debuff shortened only once");
            }
            var regen=player.getPotionEffect(PotionEffectType.REGENERATION);check(regen!=null && regen.getDuration()>=145 && regen.getDuration()<=150,"external regeneration receives duration penalty once");
            pass("anti-venom-external-plugin-effects-shortened-once");
            for (var type:List.of(PotionEffectType.POISON,PotionEffectType.SLOWNESS,PotionEffectType.REGENERATION)) player.removePotionEffect(type);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,PotionEffect.INFINITE_DURATION,0));
        });
        add(2, () -> {
            check(player.getPotionEffect(PotionEffectType.SLOWNESS).getDuration()==PotionEffect.INFINITE_DURATION,"infinite effects stay infinite");
            player.removePotionEffect(PotionEffectType.SLOWNESS);player.getInventory().setChestplate(null);
            pass("anti-venom-infinite-duration-preserved");
            target.getMenuGUI().open(player,EnchantmentMenuGUI.Category.ALL,1);
            originalMenu=player.getOpenInventory().getTopInventory();clickCategory(1);clickCategory(4);
            check(player.getOpenInventory().getTopInventory()==originalMenu,"click does not replace inventory during event");
        });
        add(2, () -> {
            var holder=(EnchantmentMenuGUI.GUIHolder)player.getOpenInventory().getTopInventory().getHolder();
            check(holder.getCategory()==EnchantmentMenuGUI.Category.RANGED,"latest queued category wins");
            pass("catalog-deferred-navigation-latest-click-wins");
            clickCategory(2);player.closeInventory();
        });
        add(2, () -> {
            check(!(player.getOpenInventory().getTopInventory().getHolder() instanceof EnchantmentMenuGUI.GUIHolder),"closing menu cancels queued reopen");
            pass("catalog-close-cancels-queued-navigation");
            deflectionCounter();
        });
        add(2, () -> {
            check(counter.isValid() && counter.getVelocity().getY()<0,"counter arrow falls under gravity");
        });
        add(10, () -> {
            check(!counter.isValid(),"counter arrow expires independently of collision");
            player.getInventory().setChestplate(null);pass("deflection-shooter-aim-gravity-and-timed-cleanup");
            harpoonEffects(false,false);
        });
        add(2, () -> {
            check(effectTarget.hasPotionEffect(PotionEffectType.POISON),"original tipped arrow keeps base potion");
            var effect=effectTarget.getPotionEffect(PotionEffectType.SLOWNESS);
            check(effect!=null && effect.getDuration()>=16 && effect.getDuration()<=20 && effect.getAmplifier()==1,"harpoon preserves custom effect with actual duration scale");
            effectTarget.remove();pass("harpoon-skips-tipped-ammo-and-preserves-native-effects");harpoonEffects(true,false);
        });
        add(2, () -> {
            check(!effectTarget.hasPotionEffect(PotionEffectType.POISON) && !effectTarget.hasPotionEffect(PotionEffectType.SLOWNESS),"canceled damage cannot grant carried effects");
            deniedDamage.remove(effectTarget.getUniqueId());effectTarget.remove();pass("harpoon-special-ammo-canceled-hit-has-no-effects");harpoonEffects(false,true);
        });
        add(2, () -> {
            var glow=effectTarget.getPotionEffect(PotionEffectType.GLOWING);
            check(glow!=null && glow.getDuration()>=95 && glow.getDuration()<=100,"spectral harpoon retains native glowing duration");
            effectTarget.remove();pass("harpoon-skips-spectral-ammo-and-preserves-glowing");
            harpoonEffects(false,false,true,false);
        });
        add(4, () -> {
            var slow=effectTarget.getPotionEffect(PotionEffectType.SLOWNESS);
            check(slow!=null && slow.getDuration()>=14 && slow.getDuration()<=20,"burst harpoons keep arrow duration scale");
            effectTarget.remove();pass("harpoon-special-ammo-burst-preserves-duration-component");
            harpoonEffects(false,false,false,true);
        });
        add(3, () -> {
            check(effectTarget.getHealth()>3,"healing arrow effect still heals after physical harpoon damage");
            effectTarget.remove();pass("harpoon-skipped-tipped-ammo-keeps-instant-healing");
            frozenJournalUnload();
        });
        add(80, () -> {
            check(!world.isChunkLoaded(32,32),"waiting ice restoration must not force-load unloaded chunks");
            Chunk chunk=world.getChunkAt(32,32);
            check(chunk.getBlock(2,80,2).getType()==Material.WATER,"expired reservation restores on chunk reload");
            check(((org.bukkit.block.data.Levelled)chunk.getBlock(2,80,2).getBlockData()).getLevel()==7,"flowing water level survives unload");
            check(!chunk.getPersistentDataContainer().has(FrozenWater.RESTORE_KEY),"successful restoration clears chunk journal");
            pass("frozen-journal-unload-reload-preserves-flowing-water");
            Block block=chunk.getBlock(2,80,2);block.setType(Material.FROSTED_ICE,false);deniedFades.add(block);
            saveIceFixture(chunk,System.currentTimeMillis()-1);
            Bukkit.getPluginManager().callEvent(new ChunkLoadEvent(chunk,false));
            check(block.getType()==Material.FROSTED_ICE && chunk.getPersistentDataContainer().has(FrozenWater.RESTORE_KEY),"denied restoration retains reservation");
            deniedFades.clear();Bukkit.getPluginManager().callEvent(new ChunkLoadEvent(chunk,false));
            check(block.getType()==Material.WATER && !chunk.getPersistentDataContainer().has(FrozenWater.RESTORE_KEY),"restoration retries after protection releases");
            pass("frozen-denied-restoration-keeps-journal-and-retries");
            Chunk restart=world.getChunkAt(34,34);isolateIce(restart);saveIceFixture(restart,System.currentTimeMillis()+1000);
            Bukkit.getPluginManager().callEvent(new ChunkLoadEvent(restart,false));
            check(world.unloadChunk(34,34,true),"restart fixture chunk can be saved and unloaded");world.save();
            pass("frozen-restart-reservation-saved-in-unloaded-chunk");
        });
        add(1,this::commandPermissions);
    }
    private void commandPermissions() {
        var commands=new net.akabox.enhancedenchantbook.command.EnhancedEnchantCommand(target);
        var attachment=player.addAttachment(this);
        ItemStack held=player.getInventory().getItemInMainHand().clone();
        int books=amount(Material.ENCHANTED_BOOK);
        try {
            attachment.setPermission("enhancedenchantbook.admin",false);
            attachment.setPermission("enhancedenchantbook.use",true);
            attachment.setPermission("enhancedenchantbook.gui",true);
            attachment.setPermission("enhancedenchantbook.extract",true);
            check(!commands.onTabComplete(player,null,"eeb",new String[]{""}).contains("admin"),"general root hides admin");
            for(String[] args:List.of(new String[]{"admin","give",player.getName(),"auto_shot","3"},new String[]{"give",player.getName(),"auto_shot","3"})) {
                check(commands.onTabComplete(player,null,"eeb",args).isEmpty(),"deep admin completion is denied");
                commands.onCommand(player,null,"eeb",args);
            }
            check(amount(Material.ENCHANTED_BOOK)==books && player.getInventory().getItemInMainHand().equals(held),"denied commands do not mutate inventory");
            pass("commands-general-admin-permissions-and-deep-completion");
            attachment.setPermission("enhancedenchantbook.gui",false);
            var inventory=player.getOpenInventory().getTopInventory();
            commands.onCommand(player,null,"eeb",new String[]{"menu"});
            check(player.getOpenInventory().getTopInventory()==inventory,"denied menu does not open");
            var roots=commands.onTabComplete(player,null,"eeb",new String[]{""});
            check(!roots.contains("menu") && roots.contains("extract"),"individual user grants affect completion");
            pass("commands-individual-user-permission-denials");
            attachment.setPermission("enhancedenchantbook.admin",true);
            attachment.setPermission("enhancedenchantbook.use",false);
            attachment.setPermission("enhancedenchantbook.extract",false);
            check(commands.canUse(player),"admin-only account can use the root");
            check(commands.onTabComplete(player,null,"eeb",new String[]{"admin","give",player.getName(),"auto_shot",""}).equals(List.of("1","2","3")),"give levels complete through the admin group");
            pass("commands-admin-only-root-and-give-level-completion");
            check(!commands.onTabComplete(Bukkit.getConsoleSender(),null,"eeb",new String[]{"admin",""}).contains("book"),"console excludes player-only leaves");
            commands.onCommand(player,null,"eeb",new String[]{"admin","book","auto_shot","invalid"});
            check(amount(Material.ENCHANTED_BOOK)==books && player.getInventory().getItemInMainHand().equals(held),"invalid level does not grant or modify items");
            pass("commands-console-context-and-invalid-level-no-mutation");
        } finally { player.removeAttachment(attachment); }
    }
    private void clickCategory(int slot) {
        var event=new InventoryClickEvent(player.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,
                ClickType.LEFT,InventoryAction.PICKUP_ALL);
        Bukkit.getPluginManager().callEvent(event);check(event.isCancelled(),"catalog navigation click stays canceled");
    }
    private void deflectionCounter() {
        var settings=target.getConfigManager().getEnchantmentsConfig();
        String chance="enchantments.deflection.chance-lv1", lifetime="enchantments.deflection.counter-arrow-lifetime-ticks";
        Object oldChance=settings.get(chance),oldLifetime=settings.get(lifetime);
        Zombie shooter=world.spawn(player.getLocation().clone().add(0,0,-8),Zombie.class);shooter.setAI(false);shooter.setGravity(false);
        try {
            settings.set(chance,1);settings.set(lifetime,10);
            player.getInventory().setChestplate(tool(Material.DIAMOND_CHESTPLATE,"deflection"));
            Location gaze=player.getLocation();gaze.setYaw(0);gaze.setPitch(0);player.teleport(gaze);
            Set<UUID> before=new HashSet<>();world.getEntitiesByClass(Arrow.class).forEach(a->before.add(a.getUniqueId()));
            Arrow incoming=world.spawnArrow(player.getEyeLocation().clone().add(0,0,-1),new Vector(0,0,1),1,0);incoming.setShooter(shooter);
            double health=player.getHealth();incoming.hitEntity(player);
            counter=world.getEntitiesByClass(Arrow.class).stream().filter(a->!before.contains(a.getUniqueId()) && a.isValid() && a.getShooter()==player).findFirst().orElseThrow();
            check(counter.getVelocity().getZ()<0 && counter.hasGravity() && counter.getPickupStatus()==AbstractArrow.PickupStatus.DISALLOWED,"counter targets shooter behind gaze and cannot be collected");
            check(player.getHealth()==health,"deflected projectile does not damage player");
        } finally { settings.set(chance,oldChance);settings.set(lifetime,oldLifetime);shooter.remove(); }
    }
    private void harpoonEffects(boolean cancel,boolean spectral) {
        harpoonEffects(cancel,spectral,false,false);
    }
    private void harpoonPower() {
        ItemStack weapon=tool(Material.BOW,"harpoon_shot");weapon.addUnsafeEnchantment(Enchantment.POWER,5);
        Cow arrowTarget=world.spawn(new Location(world,8,85,6),Cow.class);
        Cow harpoonTarget=world.spawn(new Location(world,8,85,8),Cow.class);
        arrowTarget.setAI(false);arrowTarget.setGravity(false);harpoonTarget.setAI(false);harpoonTarget.setGravity(false);
        arrowTarget.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).setBaseValue(40);arrowTarget.setHealth(40);
        harpoonTarget.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).setBaseValue(40);harpoonTarget.setHealth(40);
        try {
            Arrow nativeArrow=world.spawnArrow(arrowTarget.getEyeLocation().clone().add(0,0,-1),new Vector(0,0,1),3,0);
            nativeArrow.setDamage(2);nativeArrow.setCritical(false);nativeArrow.setShooter(player);nativeArrow.setWeapon(weapon.clone());
            double arrowHealth=arrowTarget.getHealth();nativeArrow.hitEntity(arrowTarget);double expected=arrowHealth-arrowTarget.getHealth();nativeArrow.remove();
            Arrow original=world.spawnArrow(harpoonTarget.getEyeLocation().clone().add(0,0,-1),new Vector(0,0,1),3,0);
            original.setDamage(2);original.setCritical(false);original.setShooter(player);original.setWeapon(weapon.clone());
            var event=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),original,EquipmentSlot.HAND,1,true);Bukkit.getPluginManager().callEvent(event);
            double harpoonHealth=harpoonTarget.getHealth();((Trident)event.getProjectile()).hitEntity(harpoonTarget);
            check(Math.abs(expected-(harpoonHealth-harpoonTarget.getHealth()))<1e-6,"Power V harpoon damage matches actual native arrow before armour");
            pass("harpoon-power-damage-matches-native-arrow");
        } finally { arrowTarget.remove();harpoonTarget.remove(); }
    }
    private void harpoonEffects(boolean cancel,boolean spectral,boolean burst,boolean healing) {
        effectTarget=healing ? world.spawn(new Location(world,8,84,8),Cow.class) : world.spawn(new Location(world,8,84,8),Zombie.class);
        effectTarget.setAI(false);effectTarget.setGravity(false);
        if (healing) effectTarget.setHealth(3);
        ItemStack weapon=burst ? tool(Material.CROSSBOW,"harpoon_shot","burst") : tool(Material.CROSSBOW,"harpoon_shot");
        AbstractArrow original;
        ItemStack ammo;
        if (spectral) {
            ammo=new ItemStack(Material.SPECTRAL_ARROW);
            var arrow=world.spawnArrow(effectTarget.getEyeLocation().clone().add(0,0,-1),new Vector(0,0,1),1,0,SpectralArrow.class);
            arrow.setGlowingTicks(100);original=arrow;
        } else {
            ammo=new ItemStack(Material.TIPPED_ARROW);var meta=(PotionMeta)ammo.getItemMeta();meta.setBasePotionType(healing?PotionType.HEALING:PotionType.POISON);
            meta.addCustomEffect(new PotionEffect(PotionEffectType.SLOWNESS,80,1),true);ammo.setItemMeta(meta);
            ammo.setData(io.papermc.paper.datacomponent.DataComponentTypes.POTION_DURATION_SCALE,.25f);
            Arrow arrow=world.spawnArrow(effectTarget.getEyeLocation().clone().add(0,0,-1),new Vector(0,0,1),1,0);arrow.setItemStack(ammo.clone());original=arrow;
        }
        if(burst) {player.getInventory().setItemInMainHand(weapon);var stock=ammo.clone();stock.setAmount(16);player.getInventory().setItemInOffHand(stock);}
        original.setShooter(player);original.setCritical(false);original.setDamage(1);original.setWeapon(weapon.clone());
        var event=new EntityShootBowEvent(player,burst?player.getInventory().getItemInMainHand():weapon,ammo,original,EquipmentSlot.HAND,1,true);Bukkit.getPluginManager().callEvent(event);
        check((spectral ? event.getProjectile() instanceof SpectralArrow : event.getProjectile() instanceof Arrow),"special ammo keeps original arrow entity instead of harpoon");
        if(cancel) deniedDamage.add(effectTarget.getUniqueId());
        original=(AbstractArrow)event.getProjectile();
        original.hitEntity(effectTarget);
    }
    private void isolateIce(Chunk chunk) {
        Block block=chunk.getBlock(2,80,2);
        for(var face:List.of(BlockFace.UP,BlockFace.DOWN,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST)) block.getRelative(face).setType(Material.STONE,false);
        block.setType(Material.FROSTED_ICE,false);
    }
    private void saveIceFixture(Chunk chunk,long expiry) {
        Block block=chunk.getBlock(2,80,2);
        String journal=FrozenWaterStorage.encode(List.of(new FrozenWaterStorage.SavedIce(block.getX(),block.getY(),block.getZ(),7,expiry)));
        chunk.getPersistentDataContainer().set(FrozenWater.RESTORE_KEY,PersistentDataType.STRING,journal);
    }
    private void frozenJournalUnload() {
        Chunk chunk=world.getChunkAt(32,32);isolateIce(chunk);saveIceFixture(chunk,System.currentTimeMillis()+1000);
        Bukkit.getPluginManager().callEvent(new ChunkLoadEvent(chunk,false));
        check(world.unloadChunk(32,32,true),"test fixture chunk can be saved and unloaded");
    }

    private void soulboundRestrictions() {
        var soulbound=target.getRegistry().getEnchant("soulbound");
        var config=target.getConfigManager().getEnchantmentsConfig();
        String path="enchantments.soulbound.consume-on-death";
        Object original=config.get(path);
        try {
            for (boolean consume:new boolean[]{false,true}) {
                config.set(path,consume);
                var gear=new ArrayList<ItemStack>();
                for(Material material:new Material[]{Material.DIAMOND_PICKAXE,Material.BOW,
                        Material.NETHERITE_CHESTPLATE,Material.SHIELD,Material.ELYTRA}) {
                    var item=new ItemStack(material);soulbound.applyToItem(item,1);gear.add(item);
                }
                var food=new ItemStack(Material.APPLE);soulbound.applyToItem(food,1);
                var book=soulbound.createBook(1);
                var drops=new ArrayList<ItemStack>(gear);drops.add(food);drops.add(book);
                var death=new PlayerDeathEvent(player,
                        org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(),
                        drops,0,(net.kyori.adventure.text.Component)null,false);
                death.setKeepInventory(false);
                Bukkit.getPluginManager().callEvent(death);
                check(death.getDrops().equals(List.of(food,book)),"unsupported food and book remain death drops");
                check(death.getItemsToKeep().size()==gear.size(),"only equipment retained without duplication");
                for (int i=0;i<gear.size();i++) {
                    check(soulbound.getLevel(gear.get(i))==1,"original equipment never changes before death is accepted");
                    ItemStack kept=death.getItemsToKeep().get(i);
                    check(kept.equals(gear.get(i)) && soulbound.getLevel(kept)==1,"unchanged retention snapshot preserves native inventory-slot matching");
                }
                check(soulbound.getLevel(food)==1 && soulbound.getLevel(book)==1,"unsupported enchant data preserved");
                death=new PlayerDeathEvent(player,
                        org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(),
                        new ArrayList<>(List.of(food,book)),0,(net.kyori.adventure.text.Component)null,false);
                death.setKeepInventory(true);Bukkit.getPluginManager().callEvent(death);
                check(death.getItemsToKeep().isEmpty() && death.getDrops().size()==2,"keepInventory does not add duplicate retained items");
            }
            pass("soulbound-equipment-only-death-event-and-consumption");
        } finally { config.set(path,original); }
    }
    private void shoot(ItemStack weapon) {
        Arrow arrow=world.spawnArrow(player.getEyeLocation(),player.getLocation().getDirection(),1,0);
        var event=new EntityShootBowEvent(player,weapon,new ItemStack(Material.TIPPED_ARROW),arrow,EquipmentSlot.HAND,1,true);
        Bukkit.getPluginManager().callEvent(event);arrow.remove();
    }
    private ItemStack rockets(int amount) {
        var item=new ItemStack(Material.FIREWORK_ROCKET,amount);var meta=(FireworkMeta)item.getItemMeta();meta.setPower(1);
        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.RED,Color.ORANGE).trail(true).build());
        item.setItemMeta(meta);return item;
    }
    private void naturalLeaf() {
        var leaf=(org.bukkit.block.data.type.Leaves)Material.OAK_LEAVES.createBlockData();leaf.setDistance(1);leaf.setPersistent(false);
        world.getBlockAt(4,81,5).setBlockData(leaf,false);
    }
    private void rangedScenarios() {
        player.getInventory().clear();
        for(String id:List.of("bomb_shot","poison_shot","frozen_shot","harpoon_shot")) {
            var weapon=tool(Material.CROSSBOW,id); var rocket=world.spawn(player.getEyeLocation(),Firework.class);
            rocket.setFireworkMeta((FireworkMeta)rockets(1).getItemMeta());
            var event=new EntityShootBowEvent(player,weapon,rockets(1),rocket,EquipmentSlot.HAND,1,true);
            Bukkit.getPluginManager().callEvent(event);
            check(event.getProjectile()==rocket && !rocket.hasMetadata("eeb_bomb_shot"),"fireworks unchanged by "+id);
            check(rocket.getFireworkMeta().equals(rockets(1).getItemMeta()),"firework visuals retained "+id);rocket.remove();
        }
        pass("all-special-shot-enchants-preserve-fireworks");
        for(String id:List.of("poison_shot","frozen_shot")) {
            var weapon=tool(Material.BOW,id);var ammo=new ItemStack(Material.TIPPED_ARROW);var meta=(PotionMeta)ammo.getItemMeta();
            meta.setBasePotionType(PotionType.HEALING);ammo.setItemMeta(meta);player.getInventory().setItemInOffHand(ammo);
            var arrow=world.spawnArrow(player.getEyeLocation(),new org.bukkit.util.Vector(0,0,1),1,0);arrow.setBasePotionType(PotionType.HEALING);
            var event=new EntityShootBowEvent(player,weapon,ammo,arrow,EquipmentSlot.HAND,1,true);Bukkit.getPluginManager().callEvent(event);
            check(arrow.getBasePotionType()==PotionType.HEALING && arrow.getCustomEffects().isEmpty(),"special ammo not overwritten by "+id);
            event.setCancelled(true);arrow.remove();
        }
        player.getInventory().setItemInOffHand(null);pass("special-effect-arrow-keeps-native-potion");
        var bow=tool(Material.BOW,"harpoon_shot");
        Arrow original=world.spawnArrow(player.getEyeLocation(),new org.bukkit.util.Vector(0,0,1),3,0); original.setDamage(2);original.setCritical(false);original.setShooter(player);
        var shot=new EntityShootBowEvent(player,bow,new ItemStack(Material.ARROW),original,EquipmentSlot.HAND,1,true);
        Bukkit.getPluginManager().callEvent(shot);
        check(shot.getProjectile() instanceof Trident,"harpoon uses actual Trident collision and water physics");
        var trident=(Trident)shot.getProjectile();
        check(trident.hasGravity() && trident.getDamage()==6 && trident.getPickupStatus()==AbstractArrow.PickupStatus.DISALLOWED,"arrow-equivalent trident damage without item duplication");
        trident.remove(); pass("harpoon-real-trident-and-arrow-damage");
        for(Material material:List.of(Material.BOW,Material.CROSSBOW)) {
            var weapon=tool(material,"harpoon_shot");
            var partial=world.spawnArrow(player.getEyeLocation(),new org.bukkit.util.Vector(0,0,1),1.5f,0);
            partial.setShooter(player);partial.setCritical(false);
            var partialShot=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),partial,EquipmentSlot.HAND,.5f,true);
            Bukkit.getPluginManager().callEvent(partialShot);
            check(Math.abs(partialShot.getProjectile().getVelocity().length()-(material==Material.BOW ? 1.5:3))<1e-6,
                    "bow charge scales harpoon speed while crossbow keeps configured speed");
            partialShot.getProjectile().remove();
        }
        pass("harpoon-bow-charge-and-fixed-crossbow-speed");
        var zombie=world.spawn(new Location(world,8,80,8),Zombie.class);zombie.setAI(false);zombie.setGravity(false);
        try {
            for(int i=0;i<2;i++) {
                var weapon=tool(Material.BOW,"burst");
                var arrow=world.spawnArrow(zombie.getLocation().add(0,0,-1),new org.bukkit.util.Vector(0,0,1),1,0);arrow.setDamage(2);arrow.setCritical(false);arrow.setShooter(player);
                var event=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true);
                Bukkit.getPluginManager().callEvent(event); arrow=(Arrow)event.getProjectile(); double hp=zombie.getHealth();arrow.hitEntity(zombie);
                check(zombie.getHealth()<hp,"each rapid arrow damages despite the preceding hit's cooldown"); event.setCancelled(true);arrow.remove();
            }
            pass("rapid-arrows-bypass-native-hurt-cooldown");
            for(String kind:List.of("burst","auto_shot")) for(boolean collisionCanceled:new boolean[]{true,false}) {
                var weapon=tool(kind.equals("burst")?Material.BOW:Material.CROSSBOW,kind);
                var fixtureArrow=world.spawnArrow(zombie.getLocation().add(0,0,-1),new Vector(0,0,1),1,0);
                fixtureArrow.setShooter(player);fixtureArrow.setCritical(false);fixtureArrow.setDamage(2);
                var key=new NamespacedKey(this,"rapid_fixture");fixtureArrow.getPersistentDataContainer().set(key,PersistentDataType.STRING,"kept");
                var source=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),fixtureArrow,EquipmentSlot.HAND,1,true);
                Bukkit.getPluginManager().callEvent(source);var rapid=(AbstractArrow)source.getProjectile();
                try {
                    Object handle=rapid.getClass().getMethod("getHandle").invoke(rapid);
                    check(handle.getClass().getName().contains("ScopedNative"),"scoped native bridge active for "+kind);
                    check("kept".equals(rapid.getPersistentDataContainer().get(key,PersistentDataType.STRING)),"native snapshot preserves plugin data");
                    zombie.setNoDamageTicks(17);zombie.setLastDamage(8);double before=zombie.getHealth();
                    (collisionCanceled?deniedHits:deniedDamage).add(zombie.getUniqueId());rapid.hitEntity(zombie);
                    check(zombie.getHealth()==before && zombie.getNoDamageTicks()==17 && zombie.getLastDamage()==8,"denied rapid hit restores immediately");
                    deniedHits.clear();deniedDamage.clear();zombie.damage(1,player);
                    check(zombie.getHealth()==before,"unrelated same-tick attack still observes fixtureArrow hurt cooldown");
                } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
                finally { deniedHits.clear();deniedDamage.clear();source.setCancelled(true);rapid.remove(); }
            }
            pass("rapid-arrow-denied-hit-restores-same-tick-hurt-state");
        } finally { zombie.remove(); }
    }

    private LivingEntity aimTarget;
    private org.bukkit.scoreboard.Team aimRealTeam;
    private Arrow guidedArrow;
    private EntityShootBowEvent guidedShot;
    private Cow rocketVictim,rocketBystander;
    private void aimingRegressionSteps() {
        add(1,()-> {
            player.setOp(true);player.getInventory().clear();
            Block anvil=world.getBlockAt(6,79,6);anvil.setType(Material.ANVIL);
            var view=(org.bukkit.inventory.view.AnvilView)player.openAnvil(anvil.getLocation(),true);
            var inventory=(AnvilInventory)view.getTopInventory();
            inventory.setFirstItem(new ItemStack(Material.BOOK,16));
            inventory.setSecondItem(target.getRegistry().getEnchant("agility").createBook(1));
            var event=new PrepareAnvilEvent(view,new ItemStack(Material.ENCHANTED_BOOK));
            Bukkit.getPluginManager().callEvent(event);
            check(event.getResult()==null && inventory.getFirstItem().getAmount()==16,"stacked books are rejected without consuming extras");
            inventory.setFirstItem(new ItemStack(Material.BOOK));
            event=new PrepareAnvilEvent(view,null);Bukkit.getPluginManager().callEvent(event);
            check(event.getResult()!=null && target.getRegistry().getEnchant("agility").getLevel(event.getResult())==1,"one plain book still combines");
            player.closeInventory();player.setOp(false);pass("anvil-rejects-stacked-plain-books-preserves-input");
        });
        for(String mode:List.of("edited","removed")) {
            add(1,()-> {
                player.getInventory().clear();tool(Material.DIAMOND_SWORD,"telepathy");
                deathMode=mode;deathMob=world.spawn(new Location(world,9,82,9),Zombie.class);deathMob.setAI(false);
                deathModes.put(deathMob.getUniqueId(),mode);deathMob.damage(1000,player);
            });
            add(3,()-> {
                check(amount(Material.DIAMOND)==0,"replaced death drops cannot reappear from old snapshots");
                check(amount(Material.EMERALD)==(deathMode.equals("edited")?2:0),"final death edits determine actual collected drops");
                deathModes.remove(deathMob.getUniqueId());deathMob.remove();
            });
        }
        add(1,()->pass("death-final-drop-edits-and-removal-respected"));
        add(1,()-> {
            player.getInventory().clear();tool(Material.BOW,"homing_shot");
            player.getInventory().setItem(8,new ItemStack(Material.ARROW,64));
            for(int x=0;x<=14;x++) for(int z=0;z<=14;z++) for(int y=90;y<=96;y++) world.getBlockAt(x,y,z).setType(Material.AIR,false);
            player.teleport(new Location(world,4,91,2,0,0));player.setFlying(true);
            aimTarget=world.spawn(new Location(world,4,91,12),Cow.class);aimTarget.setAI(false);aimTarget.setGravity(false);
            aimRealTeam=player.getScoreboard().registerNewTeam("eebt_"+UUID.randomUUID().toString().substring(0,8));
            aimRealTeam.setColor(ChatColor.AQUA);aimRealTeam.addEntry(aimTarget.getUniqueId().toString());
            NativeTestPlayer.drainTargetTeams();
            NativeTestPlayer.drainGlows();NativeTestPlayer.drainSounds();NativeTestPlayer.drainSubtitles();NativeTestPlayer.usingBow(player,true);
        });
        add(26,()-> {
            var glows=NativeTestPlayer.drainGlows();var sounds=NativeTestPlayer.drainSounds();
            check(!aimTarget.isGlowing() && glows.contains(aimTarget.getEntityId()+":true"),"private target metadata never sets server-wide glowing");
            check(sounds.stream().filter(v->v.endsWith("experience_orb.pickup")).count()==3,"capture has exactly three XP sounds");
            check(NativeTestPlayer.drainTargetTeams().stream().anyMatch(v->v.contains("|ADD|ADD|RED|"+aimTarget.getUniqueId())),"only the viewer receives a red target-team creation packet");
            check(aimRealTeam.hasEntry(aimTarget.getUniqueId().toString()) && aimRealTeam.getColor()==ChatColor.AQUA,"real server team and color stay unchanged");
            check(NativeTestPlayer.drainSubtitles().contains("_ _ _"),"capture sends the private three-light subtitle");
            pass("homing-charge-three-stage-private-glow");
            player.setRotation(-20,0);
        });
        add(4,()-> {
            check(NativeTestPlayer.drainSounds().stream().noneMatch(v->v.endsWith("experience_orb.pickup")),"wide retention does not restart the charge sounds");
            var weapon=player.getInventory().getItemInMainHand();
            guidedArrow=world.spawnArrow(player.getEyeLocation(),new Vector(0,0,1),1,0);guidedArrow.setShooter(player);guidedArrow.setCritical(false);
            guidedShot=new EntityShootBowEvent(player,weapon,new ItemStack(Material.ARROW),guidedArrow,EquipmentSlot.HAND,1,true);
            Bukkit.getPluginManager().callEvent(guidedShot);NativeTestPlayer.usingBow(player,false);
            check(guidedArrow.hasMetadata("eeb_homing_target") && guidedArrow.hasGravity(),"completed charge snapshots a target while keeping native gravity");
            check(guidedArrow.getMetadata("eeb_homing_turn").stream().filter(v->v.getOwningPlugin()==target).findFirst().orElseThrow().asDouble()==3,"Lv1 snapshots three degrees per tick");
            pass("homing-complete-retains-target-outside-acquisition-cone");
            try {
                var field=EnchantEventListener.class.getDeclaredField("aiming");field.setAccessible(true);
                Object controller=field.get(target.getEventListener());var flightField=controller.getClass().getDeclaredField("flights");flightField.setAccessible(true);
                var canceled=new ProjectileHitEvent(guidedArrow,aimTarget);canceled.setCancelled(true);Bukkit.getPluginManager().callEvent(canceled);
                check(((Map<?,?>)flightField.get(controller)).containsKey(guidedArrow.getUniqueId()),"canceled collision retains guidance");
                pass("homing-canceled-collision-retains-guidance");
            } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }

            check(NativeTestPlayer.drainGlows().contains(aimTarget.getEntityId()+":false"),"release restores actual client flags");
            check(NativeTestPlayer.drainTargetTeams().stream().anyMatch(v->v.startsWith(aimRealTeam.getName()+"|null|ADD|NONE|"+aimTarget.getUniqueId())),"release rejoins the current real team in this viewer's client");
            pass("homing-private-red-team-restores-real-team");
            aimTarget.teleport(aimTarget.getLocation().add(3,0,0));
        });
        add(2,()-> {
            check(guidedArrow.getVelocity().getX()>0,"arrow turns toward the moving locked target");
            pass("homing-guidance-keeps-gravity-and-moves-toward-target");
            guidedShot.setCancelled(true);guidedArrow.remove();aimTarget.remove();aimRealTeam.unregister();
            var victim=world.spawn(new Location(world,5,92,5),Cow.class);victim.setAI(false);victim.setGravity(false);
            try {
                double[] damage=new double[2];
                for(int i=0;i<2;i++) {
                    victim.setHealth(10);victim.setNoDamageTicks(0);
                    var bow=i==0?tool(Material.BOW):tool(Material.BOW,"homing_shot");
                    var arrow=world.spawnArrow(victim.getEyeLocation().clone().add(0,0,-1),new Vector(0,0,1),1,0);arrow.setShooter(player);arrow.setCritical(false);arrow.setDamage(4);
                    var shot=new EntityShootBowEvent(player,bow,new ItemStack(Material.ARROW),arrow,EquipmentSlot.HAND,1,true);Bukkit.getPluginManager().callEvent(shot);
                    arrow.hitEntity(victim);damage[i]=10-victim.getHealth();shot.setCancelled(true);arrow.remove();
                }
                check(damage[0]>0 && Math.abs(damage[1]-.75*damage[0])<1e-6,"unlocked homing shots also have exactly 0.75 native arrow damage");
                pass("homing-damage-three-quarters-of-native-arrow");
            } finally { victim.remove(); }
            tool(Material.BOW,"trajectory_view");player.getInventory().setItem(8,new ItemStack(Material.ARROW,64));
            player.setRotation(0,0);
            for(int x=2;x<=6;x++) for(int y=90;y<=95;y++) world.getBlockAt(x,y,10).setType(Material.STONE,false);
            NativeTestPlayer.drainParticles();NativeTestPlayer.drainGrowthPoints();NativeTestPlayer.usingBow(player,true);
        });
        add(25,()-> {
            check(NativeTestPlayer.drainParticles().contains("minecraft:happy_villager"),"charged bow receives private bone-meal growth particles");
            var points=NativeTestPlayer.drainGrowthPoints();var eye=player.getEyeLocation().subtract(0,.1,0);
            check(!points.isEmpty() && points.stream().allMatch(v->new Location(world,v[0],v[1],v[2]).distanceSquared(eye)>=16-1e-6),"no nearby trail particles obstruct the first four blocks");
            check(points.stream().filter(v->Math.abs(v[2]-9.96)<1e-4).count()>=13,"predicted wall impact has a complete surface ring plus its center");
            pass("trajectory-near-clip-and-highlighted-wall-impact");
            for(int x=2;x<=6;x++) for(int y=90;y<=95;y++) world.getBlockAt(x,y,10).setType(Material.AIR,false);
            NativeTestPlayer.usingBow(player,false);pass("trajectory-charged-bow-private-particles");
            var crossbow=tool(Material.CROSSBOW,"trajectory_view");var meta=(CrossbowMeta)crossbow.getItemMeta();meta.setChargedProjectiles(List.of(rockets(1)));crossbow.setItemMeta(meta);
            player.getInventory().setItemInMainHand(crossbow);NativeTestPlayer.drainParticles();
        });
        add(10,()-> {
            check(!NativeTestPlayer.drainParticles().contains("minecraft:happy_villager"),"firework loading does not show an arrow prediction");pass("trajectory-firework-loaded-crossbow-skips-preview");
            player.getInventory().clear();
            rocketVictim=world.spawn(new Location(world,10,92,10),Cow.class);rocketVictim.setAI(false);rocketVictim.setGravity(false);
            rocketBystander=world.spawn(new Location(world,10,92,11),Cow.class);rocketBystander.setAI(false);rocketBystander.setGravity(false);
            rocketVictim.setNoDamageTicks(17);rocketVictim.setLastDamage(9);
            rocketBystander.setNoDamageTicks(17);rocketBystander.setLastDamage(9);
            var rocket=world.spawn(new Location(world,10,92,10),Firework.class);
            rocket.setMetadata("eeb_rapid_shot",new org.bukkit.metadata.FixedMetadataValue(target,true));
            Bukkit.getPluginManager().callEvent(new FireworkExplodeEvent(rocket));
            check(rocketVictim.getNoDamageTicks()==17 && rocketBystander.getNoDamageTicks()==17,"starless rocket does not open hurt windows");
            rocket.remove();pass("rapid-starless-firework-keeps-hurt-state");
            var explosive=world.spawn(new Location(world,10,92,10),Firework.class);explosive.setFireworkMeta((FireworkMeta)rockets(1).getItemMeta());
            explosive.setMetadata("eeb_rapid_shot",new org.bukkit.metadata.FixedMetadataValue(target,true));explosive.setShooter(player);
            deniedDamage.add(rocketBystander.getUniqueId());
            Bukkit.getPluginManager().callEvent(new FireworkExplodeEvent(explosive));explosive.remove();
        });
        add(2,()-> {
            check(rocketVictim.getHealth()<10,"starred rapid rocket damages the victim through preceding cooldown");
            check(rocketBystander.getHealth()==10 && rocketBystander.getLastDamage()==9,"protected victim keeps health and previous hurt damage");
            check(rocketVictim.getLastDamage()==9,"accepted victim hurt state is restored before unrelated damage");
            deniedDamage.remove(rocketBystander.getUniqueId());rocketVictim.remove();rocketBystander.remove();
            pass("rapid-firework-native-damage-protection-and-scoped-hurt-state");
        });
    }

    private void auditedDropAndReplantSteps() {
        for(String mode:List.of("canceled","removed","edited","spawn-canceled","owned","blocked","full")) {
            add(1,()-> {
                player.getInventory().clear();tool(Material.DIAMOND_PICKAXE,"telepathy");
                if(mode.equals("full")) for(int slot=1;slot<36;slot++) player.getInventory().setItem(slot,new ItemStack(Material.STONE,64));
                blockAuditMode=mode;auditDrops.clear();center().setType(Material.STONE);player.breakBlock(center());
            });
            add(3,()-> {
                check(amount(Material.EMERALD)==(mode.equals("edited")?2:0),"final drop edits determine collected contents: "+mode);
                check(amount(Material.COBBLESTONE)==0,"no canceled, removed, blocked, owned or overflowing loot granted: "+mode);
                if(Set.of("owned","blocked","full").contains(mode)) check(auditDrops.stream().anyMatch(Item::isValid),"uncollected item stays in world: "+mode);
                auditDrops.forEach(Item::remove);auditDrops.clear();blockAuditMode=null;
            });
        }
        add(1,()->pass("block-collection-final-cancel-edit-spawn-owner-and-full-inventory"));
        for(String mode:List.of("foreign","blocked","own","unowned")) {
            add(1,()-> {
                player.getInventory().clear();tool(Material.DIAMOND_HOE,"auto_plant");
                world.getNearbyEntities(center().getLocation(),2,2,2).stream().filter(e->e instanceof Item).forEach(Entity::remove);
                crop();auditSeed=world.dropItem(center().getLocation().add(.5,.5,.5),new ItemStack(Material.WHEAT_SEEDS));
                auditSeed.setPickupDelay(200);
                if(mode.equals("foreign")) auditSeed.setOwner(UUID.randomUUID());
                if(mode.equals("own")) auditSeed.setOwner(player.getUniqueId());
                if(mode.equals("blocked")) auditSeed.setCanPlayerPickup(false);
                suppressCropDrops=true;player.breakBlock(center());
            });
            add(3,()-> {
                boolean allowed=mode.equals("own") || mode.equals("unowned");
                check(allowed?center().getType()==Material.WHEAT:center().getType().isAir(),"replant respects seed access: "+mode);
                check(allowed?!auditSeed.isValid():auditSeed.isValid() && auditSeed.getItemStack().getAmount()==1,"one eligible seed consumed and denied seed untouched: "+mode);
                auditSeed.remove();suppressCropDrops=false;
            });
        }
        add(1,()->pass("replant-ground-seed-owner-and-pickup-permissions"));
    }

    private void next() {
        Step step=steps.poll();
        if(step==null) { getLogger().info("EEB_TEST_COMPLETE");return; }
        Bukkit.getScheduler().runTaskLater(this,()->{try {step.work().run();next();}catch(Throwable ex){fail(ex);}},step.ticks());
    }
    private static void check(boolean condition,String message) { if(!condition)throw new AssertionError(message); }
    private void pass(String scenario) { getLogger().info("EEB_TEST_PASS: "+scenario); }
    private void fail(Throwable ex) { getLogger().severe("EEB_TEST_FAIL: "+ex);ex.printStackTrace();steps.clear(); }
}
