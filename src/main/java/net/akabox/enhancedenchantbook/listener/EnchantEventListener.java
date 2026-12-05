package net.akabox.enhancedenchantbook.listener;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.*;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.*;
import net.akabox.enhancedenchantbook.enchantment.impl.farming.*;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.*;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.*;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import net.akabox.enhancedenchantbook.util.ProtectionHook;
import net.akabox.enhancedenchantbook.util.ToolIdentity;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.enchantments.Enchantment;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * カスタムエンチャントの実行管理イベントリスナー
 */
public class EnchantEventListener implements Listener {

    private final EnhancedEnchantBookPlugin plugin;
    private final Set<UUID> processingPlayers = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<UUID,Integer> deflectionReady = new HashMap<>();
    private final ProjectileDamage projectileDamage;
    private final BurstBudget burstBudget;
    private final CrossbowAmmoStorage crossbowAmmoStorage;
    private final ShieldDefense shieldDefense;
    private final Set<Projectile> counterProjectiles = new HashSet<>();
    private record PotionApplication(UUID player, PotionEffect effect) {}
    private final ScopedApplications<PotionApplication> shortenedApplications = new ScopedApplications<>();
    private record DeathReward(EntityDeathEvent event, Player killer, double healing) {}
    private final Set<DeathReward> pendingDeathRewards = new HashSet<>();
    private record SoulRetention(PlayerDeathEvent event, Player player, List<ItemStack> items, boolean consume) {}
    private final Set<SoulRetention> pendingSoulRetentions = new HashSet<>();
    private final Map<UUID, Location> pendingPickupSounds = new HashMap<>();
    private final Map<UUID, Integer> bowDrawStart = new HashMap<>();
    private org.bukkit.scheduler.BukkitTask pickupSoundTask;
    private void queuePickupSound(Player player, Location location) {
        if (!plugin.isEnabled() || !sound("telepathy")) return;
        pendingPickupSounds.putIfAbsent(player.getUniqueId(), location.clone());
        if (pickupSoundTask != null) return;
        // Center drops happen now; area drops happen next tick. Flush both as one pickup sound.
        pickupSoundTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            var batch = new HashMap<>(pendingPickupSounds);
            pendingPickupSounds.clear(); pickupSoundTask=null;
            if (!sound("telepathy")) return;
            for (var entry : batch.entrySet()) {
                Player recipient = Bukkit.getPlayer(entry.getKey());
                if (recipient != null && recipient.isOnline() && recipient.getWorld().equals(entry.getValue().getWorld()))
                    playSound(recipient,entry.getValue(),Sound.ENTITY_ITEM_PICKUP,.3f,1f);
            }
        }, 2);
    }
    private final EquipmentEffects equipmentEffects = new EquipmentEffects();
    private final HarpoonProjectiles harpoons;
    private final RapidArrows rapidArrows;
    private final FrozenWater frozenWater;
    private final AimingController aiming;
    private final SuperchargeChargeController superchargeCharge;
    private final GrapplerController grappler;
    private final LightShieldController lightShield;
    private final FlightController flight;
    private final DeathDropCollector deathDrops;
    private final BlockDropCollector blockDrops;
    private final RapidFireworks rapidFireworks;
    private final Map<UUID, BukkitRunnable> fellingTasks = new HashMap<>();
    private final Map<UUID, BukkitRunnable> veinMiningTasks = new HashMap<>();
    private final Map<UUID, OverloadSession> overloadSessions = new HashMap<>();
    private final Map<String, Long> reloadRequests = new HashMap<>();
    private final Map<UUID, Long> fellingMessages = new HashMap<>();
    private final Map<UUID, Long> veinMiningMessages = new HashMap<>();
    private final Set<UUID> freeBreaks = new HashSet<>();
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToolDamage(org.bukkit.event.player.PlayerItemDamageEvent event) {
        if (freeBreaks.contains(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    private org.bukkit.configuration.file.FileConfiguration settings() {
        return plugin.getConfigManager().getEnchantmentsConfig();
    }
    private boolean sound(String enchant) {
        return plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)
                && settings().getBoolean("enchantments." + enchant + ".sound", true);
    }
    private boolean particles(String enchant) {
        return plugin.getConfigManager().getConfig().getBoolean("effects.particles", true)
                && settings().getBoolean("enchantments." + enchant + ".particle-effect", true);
    }
    private boolean protectTool(ItemStack tool, String enchant, int required) {
        if (!settings().getBoolean("enchantments." + enchant + ".tool-protection", true)) return false;
        if (!(tool.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable damage) || damage.isUnbreakable()) return false;
        int max = damage.hasMaxDamage() ? damage.getMaxDamage() : tool.getType().getMaxDurability();
        return max > 0 && damage.getDamage() + required >= max;
    }
    private void stopFelling(Player player) {
        BukkitRunnable task = fellingTasks.remove(player.getUniqueId());
        if (task != null) task.cancel();
    }
    private void stopVeinMining(Player player) {
        BukkitRunnable task = veinMiningTasks.remove(player.getUniqueId());
        if (task != null) task.cancel();
    }
    private void stopOverload(Player player, boolean refund, boolean notify) {
        OverloadSession session = overloadSessions.get(player.getUniqueId());
        if (session != null) {
            session.stop(refund, notify);
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeldChange(PlayerItemHeldEvent event) {
        stopFelling(event.getPlayer());
        stopVeinMining(event.getPlayer());
        OverloadSession overload = overloadSessions.get(event.getPlayer().getUniqueId());
        if (overload != null && overload.hand == EquipmentSlot.HAND && event.getNewSlot() != overload.slot) {
            overload.stop(true, true);
        }
        reloadRequests.keySet().removeIf(key->key.startsWith(event.getPlayer().getUniqueId()+":"+EquipmentSlot.HAND+":"));
        migrateInventoryShields(event.getPlayer().getInventory());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHandSwap(PlayerSwapHandItemsEvent event) {
        stopFelling(event.getPlayer());
        stopVeinMining(event.getPlayer());
        stopOverload(event.getPlayer(), true, true);
        reloadRequests.keySet().removeIf(key->key.startsWith(event.getPlayer().getUniqueId()+":"));
        migrateInventoryShields(event.getPlayer().getInventory());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(org.bukkit.event.inventory.InventoryOpenEvent event) {
        migrateInventoryShields(event.getInventory());
        if (event.getPlayer() instanceof Player player) {
            migrateInventoryShields(player.getInventory());
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void observeEquipmentEffect(EntityPotionEffectEvent event) {
        if (((EntityEvent) event).getEntity() instanceof Player player) equipmentEffects.observe(player, event);
    }


    public record MineClickRecord(Location loc, BlockFace face, long timestamp) {}
    private final Map<UUID, MineClickRecord> lastMineClicks = new ConcurrentHashMap<>();

    private static final NamespacedKey AGILITY_KEY = new NamespacedKey("enhancedenchantbook", "agility_speed");
    private static final NamespacedKey ANTIGRAVITY_KEY = new NamespacedKey("enhancedenchantbook", "antigravity_gravity");
    private static final NamespacedKey LEAPING_KEY = new NamespacedKey("enhancedenchantbook", "leaping_jump");
    private static final NamespacedKey HEALTH_BOOST_KEY = new NamespacedKey("enhancedenchantbook", "health_boost_max_health");

    public EnchantEventListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        this.projectileDamage = new ProjectileDamage(plugin);
        this.burstBudget = new BurstBudget(plugin);
        this.crossbowAmmoStorage = new CrossbowAmmoStorage(plugin);
        this.shieldDefense = new ShieldDefense(plugin);
        this.rapidArrows = new RapidArrows(plugin);
        this.harpoons = new HarpoonProjectiles(plugin,rapidArrows);
        this.frozenWater = new FrozenWater(plugin);
        this.aiming = new AimingController(plugin);
        this.superchargeCharge = new SuperchargeChargeController(plugin);
        this.grappler = new GrapplerController(plugin);
        this.lightShield = new LightShieldController(plugin);
        this.flight = new FlightController(plugin);
        this.deathDrops = new DeathDropCollector(plugin,player->queuePickupSound(player,player.getLocation()));
        this.rapidFireworks = new RapidFireworks(plugin);
        this.blockDrops = new BlockDropCollector(plugin,player->queuePickupSound(player,player.getLocation()));
    }

    // =========================================================================
    // 1. ドロップ処理 (自動精錬 smelting_touch & 自動回収 telepathy)
    // =========================================================================
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDropItem(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType().isAir()) return;

        SmeltingTouchEnchant smelting = (SmeltingTouchEnchant) plugin.getRegistry().getEnchant("smelting_touch");
        TelepathyEnchant telepathy = (TelepathyEnchant) plugin.getRegistry().getEnchant("telepathy");

        boolean hasSmelt = smelting != null && smelting.isEnabled() && smelting.canEnchantItem(tool) && smelting.getLevel(tool) > 0;
        boolean hasTelepathy = telepathy != null && telepathy.isEnabled() && telepathy.getLevel(tool) > 0;

        if (hasSmelt) {
            for (Item itemEntity : event.getItems()) {
                ItemStack itemStack = itemEntity.getItemStack();
                Material result = smelting.getSmeltedResult(itemStack.getType());
                if (result != null) {
                    itemStack.setType(result);
                    itemEntity.setItemStack(itemStack);
                    if (particles("smelting_touch")) spawnParticle(player.getWorld(), Particle.FLAME, itemEntity.getLocation(), 2, 0.1, 0.1, 0.1, 0.02);
                }
            }
        }

        if (hasSmelt && sound("smelting_touch")) playSound(player, event.getBlock().getLocation(), Sound.BLOCK_FURNACE_FIRE_CRACKLE, .5f, 1f);
        if (hasTelepathy) blockDrops.arm(event);
    }

    // =========================================================================
    // 2. ブロック破壊系 (wide_mining, lumberjack, wide_harvesting, auto_plant, wide_mowing, experience_boost)
    // =========================================================================
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (ProtectionHook.isChecking()) return;
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType().isAir()) return;
        Block block = event.getBlock();
        Material original = block.getType();
        boolean mature = block.getBlockData() instanceof Ageable age && age.getAge() == age.getMaximumAge();
        ExperienceBoostEnchant exp = (ExperienceBoostEnchant) plugin.getRegistry().getEnchant("experience_boost");
        if (exp != null && exp.isEnabled() && exp.getLevel(tool) > 0)
            event.setExpToDrop((int) Math.round(event.getExpToDrop() * exp.getMultiplier(exp.getLevel(tool))));

        AutoPlantEnchant plant = (AutoPlantEnchant) plugin.getRegistry().getEnchant("auto_plant");
        if (plant != null && plant.isEnabled() && plant.getLevel(tool) > 0
                && WideHarvestingEnchant.CROPS.contains(original)
                && block.getBlockData() instanceof Ageable age && age.getAge() == age.getMaximumAge()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!event.isCancelled()) replant(player, block, original);
            });
        }
        if (processingPlayers.contains(player.getUniqueId())) return;
        boolean hasArea = List.of("wide_mining", "vein_mining", "lumberjack", "wide_harvesting", "wide_mowing").stream()
                .map(id -> plugin.getRegistry().getEnchant(id)).anyMatch(enchant -> enchant != null && enchant.isEnabled() && enchant.getLevel(tool) > 0);
        if (!hasArea) return;
        String identity = ToolIdentity.identify(tool);
        int slot = player.getInventory().getHeldItemSlot();
        BlockFace face = resolveMiningFace(player, block, lastMineClicks);
        boolean preferredTool = block.isPreferredTool(tool);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !validTool(player, identity, slot, block.getWorld())) return;
            ItemStack current = player.getInventory().getItemInMainHand();
            VeinMiningEnchant vein = (VeinMiningEnchant) plugin.getRegistry().getEnchant("vein_mining");
            boolean includeAncient = settings().getBoolean("enchantments.vein_mining.include-ancient-debris", true);
            boolean veinTarget = vein != null && vein.isEnabled() && vein.getLevel(current) > 0
                    && preferredTool && VeinMiningEnchant.isOre(original, includeAncient);
            if (veinTarget) {
                handleVeinMining(player, current, block, vein, original);
            }
            if (!validTool(player, identity, slot, block.getWorld())) return;
            WideMiningEnchant mining = (WideMiningEnchant) plugin.getRegistry().getEnchant("wide_mining");
            if (!veinTarget && mining != null && mining.isEnabled() && mining.getLevel(current) > 0
                    && (mining.isPickaxeTarget(original) || mining.isShovelTarget(original)))
                handleWideMining(player, current, block, mining, face, original);
            if (!validTool(player, identity, slot, block.getWorld())) return;
            LumberjackEnchant lumber = (LumberjackEnchant) plugin.getRegistry().getEnchant("lumberjack");
            if (lumber != null && lumber.isEnabled() && lumber.getLevel(current) > 0 && lumber.isLog(original))
                handleLumberjack(player, current, block, lumber, original);
            WideHarvestingEnchant harvest = (WideHarvestingEnchant) plugin.getRegistry().getEnchant("wide_harvesting");
            if (harvest != null && harvest.isEnabled() && harvest.getLevel(current) > 0 && harvest.isCrop(original)
                    && mature)
                handleWideHarvesting(player, current, block, harvest, original);
            WideMowingEnchant mowing = (WideMowingEnchant) plugin.getRegistry().getEnchant("wide_mowing");
            if (mowing != null && mowing.isEnabled() && mowing.getLevel(current) > 0 && WideMowingEnchant.MOWABLE.contains(original))
                handleWideMowing(player, current, block);
        });
    }

    private void replant(Player player, Block block, Material crop) {
        if (!player.isOnline() || !player.getWorld().equals(block.getWorld()) || !block.getType().isAir()) return;
        Material seed = seedFor(crop);
        if (seed == null || block.getRelative(BlockFace.DOWN).getType()
                != (crop == Material.NETHER_WART ? Material.SOUL_SAND : Material.FARMLAND)) return;
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        int slot = findSeed(player, seed);
        Item groundSeed=slot<0 ? findGroundSeed(player,block,seed) : null;
        if (!creative && slot < 0 && groundSeed==null) return;
        var replaced = block.getState();
        var data = crop.createBlockData();
        if (data instanceof Ageable age) age.setAge(0);
        // Protection plugins need to see the proposed crop, as with a normal placement.
        block.setBlockData(data, false);
        BlockPlaceEvent place = new BlockPlaceEvent(block, replaced, block.getRelative(BlockFace.DOWN),
                new ItemStack(seed), player, true, EquipmentSlot.HAND);
        try { Bukkit.getPluginManager().callEvent(place); }
        finally { if (block.getBlockData().equals(data)) replaced.update(true, false); }
        if (place.isCancelled() || !place.canBuild() || !block.getType().isAir()) return;
        slot = findSeed(player, seed);
        groundSeed=slot<0 ? findGroundSeed(player,block,seed) : null;
        if (!creative && slot < 0 && groundSeed==null) return;
        block.setBlockData(data);
        if (!creative) {
            if(slot>=0) {
                ItemStack item = player.getInventory().getItem(slot);
                item.setAmount(item.getAmount() - 1);
                player.getInventory().setItem(slot, item.getAmount() == 0 ? null : item);
            } else {
                ItemStack item=groundSeed.getItemStack();item.setAmount(item.getAmount()-1);
                if(item.getAmount()==0) groundSeed.remove(); else groundSeed.setItemStack(item);
            }
        }
    }
    static Item findGroundSeed(Player player,Block block,Material seed) {
        return block.getWorld().getNearbyEntities(block.getLocation().add(.5,.5,.5),.9,.9,.9).stream()
                .filter(entity->entity instanceof Item item && DropPickup.accessible(player,item) && item.getItemStack().getType()==seed && item.getItemStack().getAmount()>0)
                .map(entity->(Item)entity).min(Comparator.comparingDouble(item->item.getLocation().distanceSquared(block.getLocation().add(.5,.5,.5))))
                .orElse(null);
    }
    public static Material seedFor(Material crop) {
        return switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case NETHER_WART -> Material.NETHER_WART;
            default -> null;
        };
    }
    private static int findSeed(Player player, Material seed) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.getType() == seed && item.getAmount() > 0) return i;
        }
        return -1;
    }
    private static boolean validTool(Player player, String id, int slot, World world) {
        return player.isOnline() && !player.isDead() && player.getWorld().equals(world)
                && player.getInventory().getHeldItemSlot() == slot
                && ToolIdentity.matches(player.getInventory().getItemInMainHand(), id);
    }

    // =========================================================================
    // 3. 耕起範囲 (wide_plowing)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (ProtectionHook.isChecking() || event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack tool = event.getItem();
        if (tool == null || tool.getType().isAir()) return;

        WidePlowingEnchant widePlowing = (WidePlowingEnchant) plugin.getRegistry().getEnchant("wide_plowing");
        if (widePlowing != null && widePlowing.isEnabled() && widePlowing.getLevel(tool) > 0) {
            Block clicked = event.getClickedBlock();
            if (clicked != null && widePlowing.isTillable(clicked.getType())) {
                String identity = ToolIdentity.identify(player.getInventory().getItemInMainHand());
                int slot = player.getInventory().getHeldItemSlot();
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (event.useInteractedBlock() != org.bukkit.event.Event.Result.DENY
                            && event.useItemInHand() != org.bukkit.event.Event.Result.DENY
                            && validTool(player, identity, slot, clicked.getWorld()))
                        handleWidePlowing(player, player.getInventory().getItemInMainHand(), clicked);
                });
            }
        }
    }

    private void handleWidePlowing(Player player, ItemStack tool, Block center) {
        boolean tilledAny = false;
        int radius = settings().getInt("enchantments.wide_plowing.radius", 1);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) continue;
                Block b = center.getRelative(dx, 0, dz);
                Block above = b.getRelative(BlockFace.UP);
                if (above.getType().isAir() || WideMowingEnchant.MOWABLE.contains(above.getType())) {
                    if (b.getType() == Material.DIRT || b.getType() == Material.GRASS_BLOCK || b.getType() == Material.DIRT_PATH) {
                        if (ProtectionHook.canBreak(plugin, player, b) && ProtectionHook.canTill(plugin, player, b)) {
                            if (!above.getType().isAir()) {
                                if (!breakExtra(player, above, "wide_plowing")) continue;
                            }
                            b.setType(Material.FARMLAND);
                            tilledAny = true;
                            if (consumeToolDurability(player, tool)) return;
                        }
                    } else if (b.getType() == Material.COARSE_DIRT) {
                        if (ProtectionHook.canBreak(plugin, player, b) && ProtectionHook.canTill(plugin, player, b)) {
                            b.setType(Material.DIRT);
                            tilledAny = true;
                            if (consumeToolDurability(player, tool)) return;
                        }
                    }
                }
            }
        }
        if (tilledAny) {
            playSound(player, center.getLocation(), Sound.ITEM_HOE_TILL, 1.0f, 1.0f);
        }
    }

    // =========================================================================
    // 4. 近接戦闘・防御 (bloodsucking, shield_of_thorn, deflection, soulbound)
    // =========================================================================
    /** 盾ガード偏向向けに、飛来投擲物が防御者の正面（半角80度以内）から来ているか判定する。 */
    static boolean isFrontalProjectile(double defenderYawDegrees, Vector defenderPos, Vector projectilePos) {
        return isFrontalProjectile(defenderYawDegrees, defenderPos, projectilePos, 80.0);
    }

    /** 盾ガード反射向けに、飛来投擲物が防御者の正面（指定半角以内）から来ているか判定する。 */
    static boolean isFrontalProjectile(double defenderYawDegrees, Vector defenderPos, Vector projectilePos, double halfAngleDegrees) {
        double yaw = Math.toRadians(defenderYawDegrees);
        Vector facing = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector delta = projectilePos.clone().subtract(defenderPos).setY(0);
        return delta.lengthSquared() <= 1e-8 || facing.dot(delta.normalize()) >= Math.cos(Math.toRadians(halfAngleDegrees));
    }

    /** 盾移行時に適用する「反射」目標レベルを算出する。 */
    public static int resolveMigratedReflectionLevel(int oldDeflectionLevel, int existingReflectionLevel, int maxReflectionLevel) {
        if (oldDeflectionLevel <= 0) {
            return existingReflectionLevel;
        }
        return Math.max(existingReflectionLevel, Math.min(maxReflectionLevel, oldDeflectionLevel));
    }

    /** 旧仕様で盾に付与されていた「偏向 (deflection)」を「反射 (reflection)」へ強制移行する。 */
    public static boolean migrateShieldDeflection(ItemStack item, CustomEnchant deflection, CustomEnchant reflection) {
        if (item == null || item.getType() != Material.SHIELD || deflection == null || reflection == null) {
            return false;
        }
        int oldDeflectionLevel = deflection.getLevel(item);
        if (oldDeflectionLevel <= 0) {
            return false;
        }
        int existingReflection = reflection.getLevel(item);
        int targetLevel = resolveMigratedReflectionLevel(oldDeflectionLevel, existingReflection, reflection.getMaxLevel());
        deflection.removeFromItem(item);
        if (targetLevel > existingReflection) {
            reflection.applyToItem(item, targetLevel);
        }
        return true;
    }

    private void migrateInventoryShields(org.bukkit.inventory.Inventory inv) {
        if (inv == null || plugin.getRegistry() == null) {
            return;
        }
        CustomEnchant deflection = plugin.getRegistry().getEnchant("deflection");
        CustomEnchant reflection = plugin.getRegistry().getEnchant("reflection");
        if (deflection == null || reflection == null) {
            return;
        }
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (migrateShieldDeflection(item, deflection, reflection)) {
                inv.setItem(i, item);
            }
        }
    }

    private void spawnDeflectedCounter(Player player, Projectile projectile, int cooldownTicks,
                                       double damageCap, double speed, long lifetimeTicks) {
        deflectionReady.put(player.getUniqueId(), Bukkit.getCurrentTick() + cooldownTicks);
        Entity shooterEntity = projectile.getShooter() instanceof Entity s && s.isValid()
                && s.getWorld().equals(player.getWorld()) ? s : null;
        Vector shooterPosition = null;
        if (shooterEntity != null) {
            shooterPosition = (shooterEntity instanceof LivingEntity living
                    ? living.getEyeLocation() : shooterEntity.getLocation()).toVector();
        }
        Vector dir = CounterDirection.aim(player.getEyeLocation().toVector(), shooterPosition,
                projectile.getVelocity(), player.getEyeLocation().getDirection());

        Projectile counter = DeflectionProjectiles.spawnCounter(plugin, player, projectile, dir, speed, damageCap, shooterEntity);
        counterProjectiles.add(counter);
        projectile.remove(); // 飛来投擲物を完全に消去（増殖防止）

        playSound(player, player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.5f);
        spawnParticle(player.getWorld(), Particle.CRIT, player.getLocation().add(0, 1, 0), 15, 0.3, 0.3, 0.3, 0.1);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            counterProjectiles.remove(counter);
            if (counter.isValid()) counter.remove();
        }, lifetimeTicks);
    }

    /**
     * スーパーチャージ矢が盾ガードに命中した際の処理。
     * Lv3盾無効化時は盾を解除し、矢が跳ね返って無重力浮遊しないよう速度を0にして即消滅させる。
     * Lv1/Lv2等でも盾ガード時は重力軽減メタデータを解除して無重力跳ね返りを防止する。
     * @return 盾を無効化した場合 true
     */
    static boolean handleSuperchargeShieldHit(Player victim, Projectile projectile, org.bukkit.plugin.Plugin owner) {
        if (victim == null || projectile == null || !victim.isBlocking()) {
            return false;
        }
        if (projectile.hasMetadata("eeb_supercharge_bypass_shield")) {
            victim.clearActiveItem();
            victim.setCooldown(Material.SHIELD, 30);
            if (owner != null) {
                projectile.removeMetadata("eeb_supercharge_bypass_shield", owner);
                projectile.removeMetadata("eeb_supercharge_flight", owner);
            }
            projectile.setVelocity(new Vector(0, 0, 0));
            projectile.remove();
            return true;
        }
        if (projectile.hasMetadata("eeb_supercharge_flight") && owner != null) {
            projectile.removeMetadata("eeb_supercharge_flight", owner);
        }
        return false;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        // 4.1 反射 (reflection / 盾専用) & 偏向 (deflection / チェストプレート専用)
        if (event.getEntity() instanceof Player player && event.getDamager() instanceof Projectile projectile) {
            if (!projectile.hasMetadata("eeb_counter_damage_cap")
                    && deflectionReady.getOrDefault(player.getUniqueId(), Integer.MIN_VALUE) <= Bukkit.getCurrentTick()) {
                DeflectionEnchant deflection = (DeflectionEnchant) plugin.getRegistry().getEnchant("deflection");
                ReflectionEnchant reflection = (ReflectionEnchant) plugin.getRegistry().getEnchant("reflection");

                boolean blockingWithShield = player.isHandRaised() && player.isBlocking()
                        && !player.hasCooldown(Material.SHIELD)
                        && player.getActiveItem().getType() == Material.SHIELD;
                if (blockingWithShield) {
                    EquipmentSlot shieldHand = player.getActiveItemHand();
                    ItemStack heldShield = shieldHand == EquipmentSlot.OFF_HAND
                            ? player.getInventory().getItemInOffHand()
                            : player.getInventory().getItemInMainHand();
                    if (migrateShieldDeflection(heldShield, deflection, reflection)) {
                        if (shieldHand == EquipmentSlot.OFF_HAND) {
                            player.getInventory().setItemInOffHand(heldShield);
                        } else {
                            player.getInventory().setItemInMainHand(heldShield);
                        }
                    }
                    ItemStack activeShield = player.getActiveItem();
                    migrateShieldDeflection(activeShield, deflection, reflection);
                    int shieldLvl = (reflection != null && reflection.isEnabled()
                            && isFrontalProjectile(player.getLocation().getYaw(), player.getLocation().toVector(),
                            projectile.getLocation().toVector(), reflection.getGuardHalfAngle()))
                            ? Math.max(reflection.getLevel(heldShield), reflection.getLevel(activeShield))
                            : 0;
                    if (shieldLvl > 0) {
                        event.setCancelled(true);
                        damageTool(player, shieldHand, reflection.getDurabilityCost());
                        spawnDeflectedCounter(player, projectile, reflection.getCooldownTicks(),
                                reflection.getCounterDamageCap(shieldLvl), reflection.getCounterArrowSpeed(),
                                reflection.getCounterArrowLifetimeTicks());
                        return;
                    }
                }

                ItemStack chest = player.getInventory().getChestplate();
                if (deflection != null && deflection.isEnabled()) {
                    int chestLvl = deflection.getLevel(chest);
                    if (chestLvl > 0 && ThreadLocalRandom.current().nextDouble() < deflection.getDeflectChance(chestLvl)) {
                        event.setCancelled(true);
                        double damageCap = settings().getDouble("enchantments.deflection.counter-damage-cap-lv" + Math.min(3, chestLvl), 3 + Math.min(3, chestLvl));
                        double speed = settings().getDouble("enchantments.deflection.counter-arrow-speed", 3);
                        long lifetime = settings().getLong("enchantments.deflection.counter-arrow-lifetime-ticks", 200);
                        int cooldown = settings().getInt("enchantments.deflection.cooldown-ticks", 20);
                        spawnDeflectedCounter(player, projectile, cooldown, damageCap, speed, lifetime);
                        return;
                    }
                }
            }
        }

        // 4.3 スーパーチャージ (supercharge) - 盾ガード無効化
        if (event.getEntity() instanceof Player victim && event.getDamager() instanceof Projectile projectile) {
            if (handleSuperchargeShieldHit(victim, projectile, plugin)) {
                playSound(victim, victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.0f, 0.8f);
                if (particles("supercharge")) spawnParticle(victim.getWorld(), Particle.CRIT, victim.getLocation().add(0, 1, 0), 15, 0.3, 0.3, 0.3, 0.1);
            }
        }

        // 4.2 追い打ち (executioner) - 瀕死の敵への追加ダメージ
        if (event.getEntity() instanceof LivingEntity target && event.getDamager() instanceof Player player) {
            ItemStack weapon = player.getInventory().getItemInMainHand();
            ExecutionerEnchant exec = (ExecutionerEnchant) plugin.getRegistry().getEnchant("executioner");
            if (exec != null && exec.isEnabled()) {
                int lvl = Math.min(2, exec.getLevel(weapon));
                if (lvl > 0) {
                    org.bukkit.attribute.AttributeInstance maxHpAttr = target.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                    double maxHp = maxHpAttr == null ? 20.0 : maxHpAttr.getValue();
                    double ratio = target.getHealth() / maxHp;
                    if (ratio <= exec.getThreshold(lvl)) {
                        event.setDamage(event.getDamage() * exec.getDamageMultiplier(lvl));
                        if (sound("executioner")) playSound(player, player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
                        if (particles("executioner")) spawnParticle(player.getWorld(), Particle.SWEEP_ATTACK, target.getLocation().add(0, 1, 0), 1);
                    }
                }
            }
        }

    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRecoilTargetDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Projectile projectile) || !projectile.hasMetadata("eeb_recoil_knockback")) return;
        if (!(event.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) return;

        double strength = projectile.getMetadata("eeb_recoil_knockback").get(0).asDouble();
        Vector dir = projectile.getVelocity().clone();
        if (dir.lengthSquared() <= 1e-6 && projectile.getShooter() instanceof Entity shooter
                && shooter.getWorld().equals(target.getWorld())) {
            dir = target.getLocation().toVector().subtract(shooter.getLocation().toVector());
        }
        AttributeInstance kbResistAttr = target.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        double kbResist = kbResistAttr != null ? kbResistAttr.getValue() : 0.0;
        RecoilEnchant rc = (RecoilEnchant) plugin.getRegistry().getEnchant("recoil");
        double upward = rc != null ? rc.getTargetUpwardBoost() : 0.35;
        Vector kb = RecoilEnchant.calculateTargetKnockback(dir, strength, upward, kbResist);

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (target.isValid() && !target.isDead()) {
                target.setVelocity(kb);
            }
        });
        if (sound("recoil")) target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.8f);
        if (particles("recoil")) spawnParticle(target.getWorld(), Particle.CLOUD, target.getLocation().add(0, 1, 0), 12, 0.3, 0.3, 0.3, 0.15);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        ItemStack weapon = killer.getInventory().getItemInMainHand();
        double healing = 0;
        BloodsuckingEnchant blood = (BloodsuckingEnchant) plugin.getRegistry().getEnchant("bloodsucking");
        if (blood != null && blood.isEnabled() && blood.getLevel(weapon) > 0) {
            AttributeInstance max = event.getEntity().getAttribute(Attribute.MAX_HEALTH);
            int level=Math.min(3,blood.getLevel(weapon));
            double cap=settings().getDouble("enchantments.bloodsucking."+(event.getEntity() instanceof Player?"pvp-":"")+"max-heal-lv"+level,1+level);
            healing = Math.min(cap,Math.round((max == null ? 20 : max.getValue())
                    * blood.getHealRatio(level) * 2) / 2d);
        }
        ExperienceBoostEnchant exp = (ExperienceBoostEnchant) plugin.getRegistry().getEnchant("experience_boost");
        if (exp != null && exp.isEnabled() && exp.getLevel(weapon) > 0 && event.getDroppedExp() > 0)
            event.setDroppedExp((int) Math.round(event.getDroppedExp() * exp.getMultiplier(exp.getLevel(weapon))));
        if (healing > 0) {
            DeathReward reward = new DeathReward(event,killer,healing);
            pendingDeathRewards.add(reward);
            Bukkit.getScheduler().runTask(plugin, () -> finishDeathReward(reward));
        }
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void prepareFinalDeathDrops(EntityDeathEvent event) {
        Player killer=event.getEntity().getKiller();if(killer==null) return;
        var enchant=plugin.getRegistry().getEnchant("telepathy");
        if(enchant==null || !enchant.isEnabled()) return;
        ItemStack main=killer.getInventory().getItemInMainHand();
        boolean hasTelepathy=enchant.getLevel(main)>0;
        if(!hasTelepathy && event.getEntity().getLastDamageCause() instanceof EntityDamageByEntityEvent dmg
                && dmg.getDamager() instanceof Projectile) {
            ItemStack off=killer.getInventory().getItemInOffHand();
            if((off.getType()==Material.BOW || off.getType()==Material.CROSSBOW) && enchant.getLevel(off)>0) {
                hasTelepathy=true;
            }
        }
        if(hasTelepathy) deathDrops.arm(event,killer);
    }

    private void finishDeathReward(DeathReward reward) {
        if (!pendingDeathRewards.remove(reward) || reward.event().isCancelled()) return;
        Player killer = reward.killer();
        boolean canReceive = killer.isOnline() && !killer.isDead();
        if (canReceive && reward.healing() > 0) {
            AttributeInstance max = killer.getAttribute(Attribute.MAX_HEALTH);
            killer.setHealth(Math.min(max == null ? 20 : max.getValue(),killer.getHealth()+reward.healing()));
            if (sound("bloodsucking")) playSound(killer,killer.getLocation(),Sound.ENTITY_PLAYER_BURP,.6f,1.4f);
            if (particles("bloodsucking")) spawnParticle(killer.getWorld(),Particle.HEART,killer.getLocation().add(0,1.5,0),4,.3,.3,.3);
        }
    }

    // Retain the victim's bound gear before a killer's HIGHEST-priority loot reservation.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory()) return;
        Player player = event.getEntity();
        SoulboundEnchant soulbound = (SoulboundEnchant) plugin.getRegistry().getEnchant("soulbound");
        if (soulbound == null || !soulbound.isEnabled()) return;

        List<ItemStack> keepItems = new ArrayList<>();
        Iterator<ItemStack> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            if (soulbound.canEnchantItem(item) && soulbound.getLevel(item) > 0) {
                // Native death processing matches retained items by equality to preserve their slots.
                // Leave the snapshot unchanged until death is accepted, including when consuming the enchantment.
                keepItems.add(item.clone());
                it.remove();
            }
        }

        if (!keepItems.isEmpty()) {
            event.getItemsToKeep().addAll(keepItems);
            SoulRetention retention = new SoulRetention(event,player,keepItems,
                    settings().getBoolean("enchantments.soulbound.consume-on-death",false));
            pendingSoulRetentions.add(retention);
            Bukkit.getScheduler().runTask(plugin, () -> finishSoulRetention(retention));
        }
    }

    private void finishSoulRetention(SoulRetention retention) {
        if (!pendingSoulRetentions.remove(retention) || retention.event().isCancelled()
                || retention.event().getKeepInventory()) return;
        Player player=retention.player();
        if (retention.consume()) {
            var remaining=new ArrayList<>(retention.items());
            var soulbound=plugin.getRegistry().getEnchant("soulbound");
            // Consume only exact retained matches, preserving storage, armour and offhand slots.
            for (int slot=0;slot<player.getInventory().getSize() && !remaining.isEmpty();slot++) {
                ItemStack current=player.getInventory().getItem(slot);
                int match=remaining.indexOf(current);
                if (current==null || match<0) continue;
                remaining.remove(match);
                soulbound.removeFromItem(current);
                player.getInventory().setItem(slot,current);
            }
        }
        if (player.isOnline()) player.sendMessage(ChatColor.GOLD + "[魂の誓約] "
                + retention.items().size() + " 個のアイテムが死後も保持されました。");
    }

    // =========================================================================
    // 5. 射撃系 (auto_shot, burst, overload, bomb_shot, poison_shot, frozen_shot, harpoon_shot)
    // =========================================================================
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLoadCrossbow(io.papermc.paper.event.entity.EntityLoadCrossbowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack crossbow = event.getCrossbow();
        if (crossbow.getType() != Material.CROSSBOW) return;

        ItemStack ammoSample = findVanillaLoadAmmoSample(player, event.shouldConsumeItem());
        OverloadEnchant overload = (OverloadEnchant) plugin.getRegistry().getEnchant("overload");
        if (overload != null && overload.isEnabled() && overload.getLevel(crossbow) > 0) {
            if (ammoSample == null) return;
            if (!CrossbowAmmoStorage.isArrowAmmo(ammoSample.getType())) {
                event.setCancelled(true);
                sendActionBarMessage(player, plugin.getConfigManager().getMessage("overload-no-firework"));
                return;
            }
            int maxExtra = Math.max(0, overload.getMaxArrows() - 1);
            boolean paidWithAmmo = player.getGameMode() != GameMode.CREATIVE && event.shouldConsumeItem();
            int extra;
            if (!paidWithAmmo) {
                extra = maxExtra;
            } else {
                int total = BurstBudget.countMatchingAmmo(player.getInventory(), ammoSample);
                int want = CrossbowAmmoStorage.computeExtraTake(total, 1, maxExtra);
                extra = BurstBudget.consumeMatchingAmmo(player.getInventory(), ammoSample, want);
            }
            String loadToken = UUID.randomUUID().toString();
            ItemMeta meta = crossbow.getItemMeta();
            if (meta != null) {
                crossbowAmmoStorage.writePrepaidOverload(meta, extra, ammoSample, loadToken, paidWithAmmo);
                crossbow.setItemMeta(meta);
            }
            ToolIdentity.identify(crossbow);
            EquipmentSlot loadHand = event.getHand();
            int loadedSlot = player.getInventory().getHeldItemSlot();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (event.isCancelled() || !player.isOnline()) return;
                if (loadHand == EquipmentSlot.HAND && player.getInventory().getHeldItemSlot() != loadedSlot) return;
                ItemStack live = loadHand == EquipmentSlot.OFF_HAND
                        ? player.getInventory().getItemInOffHand()
                        : player.getInventory().getItemInMainHand();
                if (live.getType() != Material.CROSSBOW || !(live.getItemMeta() instanceof CrossbowMeta liveMeta)
                        || !liveMeta.hasChargedProjectiles()) return;
                ToolIdentity.identify(live);
                CrossbowAmmoStorage.OverloadPayload existing = crossbowAmmoStorage.readPrepaidOverload(live);
                if (existing == null || !loadToken.equals(existing.token())) {
                    ItemMeta refreshed = live.getItemMeta();
                    if (refreshed != null) {
                        crossbowAmmoStorage.writePrepaidOverload(refreshed, extra, ammoSample, loadToken, paidWithAmmo);
                        live.setItemMeta(refreshed);
                    }
                }
            });
            String loadedMsg = plugin.getConfigManager().getMessage("overload-loaded")
                    .replace("{count}", Integer.toString(1 + extra));
            sendActionBarMessage(player, loadedMsg);
            return;
        }

        BurstEnchant burst = (BurstEnchant) plugin.getRegistry().getEnchant("burst");
        if (burst != null && burst.isEnabled() && burst.getLevel(crossbow) > 0) {
            int lvl = Math.min(3, burst.getLevel(crossbow));
            int extraAmmoPerVolley = Math.max(0, settings().getInt("enchantments.burst.extra-ammo-per-volley", 1));
            boolean paidWithAmmo = player.getGameMode() != GameMode.CREATIVE && event.shouldConsumeItem() && extraAmmoPerVolley > 0;
            int prepaidVolleys;
            if (!paidWithAmmo) {
                prepaidVolleys = lvl;
            } else if (ammoSample == null) {
                prepaidVolleys = 0;
            } else {
                int total = BurstBudget.countMatchingAmmo(player.getInventory(), ammoSample);
                CrossbowAmmoStorage.BurstPlan plan = CrossbowAmmoStorage.computeBurstTake(total, 1, lvl, extraAmmoPerVolley);
                int taken = BurstBudget.consumeMatchingAmmo(player.getInventory(), ammoSample, plan.extraAmmoToConsume());
                prepaidVolleys = Math.min(lvl, taken / extraAmmoPerVolley);
            }
            String loadToken = UUID.randomUUID().toString();
            ItemMeta meta = crossbow.getItemMeta();
            if (meta != null) {
                crossbowAmmoStorage.writePrepaidBurst(meta, prepaidVolleys, loadToken, paidWithAmmo);
                crossbow.setItemMeta(meta);
            }
            ToolIdentity.identify(crossbow);
            EquipmentSlot loadHand = event.getHand();
            int loadedSlot = player.getInventory().getHeldItemSlot();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (event.isCancelled() || !player.isOnline()) return;
                if (loadHand == EquipmentSlot.HAND && player.getInventory().getHeldItemSlot() != loadedSlot) return;
                ItemStack live = loadHand == EquipmentSlot.OFF_HAND
                        ? player.getInventory().getItemInOffHand()
                        : player.getInventory().getItemInMainHand();
                if (live.getType() != Material.CROSSBOW || !(live.getItemMeta() instanceof CrossbowMeta liveMeta)
                        || !liveMeta.hasChargedProjectiles()) return;
                ToolIdentity.identify(live);
                CrossbowAmmoStorage.BurstTicket existing = crossbowAmmoStorage.readPrepaidBurst(live);
                if (existing == null || !loadToken.equals(existing.token())) {
                    ItemMeta refreshed = live.getItemMeta();
                    if (refreshed != null) {
                        crossbowAmmoStorage.writePrepaidBurst(refreshed, prepaidVolleys, loadToken, paidWithAmmo);
                        live.setItemMeta(refreshed);
                    }
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack bow = event.getBow();
        if (bow == null || bow.getType().isAir()) return;
        if(event.getProjectile() instanceof AbstractArrow arrow) {
            boolean rapid=java.util.stream.Stream.of("burst","auto_shot","overload").anyMatch(id->{
                CustomEnchant enchant=plugin.getRegistry().getEnchant(id);
                return enchant!=null && enchant.isEnabled() && enchant.canEnchantItem(bow) && enchant.getLevel(bow)>0;
            });
            if(rapid) {
                AbstractArrow scoped=rapidArrows.wrap(arrow);
                if(scoped!=arrow) event.setProjectile(scoped);
            }
        }
        aiming.shoot(player,bow,event);

        if (bow.getType() == Material.CROSSBOW) queueReload(player, event.getHand(), event);

        // Externally forced combinations must never execute multiple arrow transformations.
        boolean specialAmmo = event.getConsumable() != null && (event.getConsumable().getType()==Material.TIPPED_ARROW
                || event.getConsumable().getType()==Material.SPECTRAL_ARROW);
        specialAmmo |= event.getProjectile() instanceof SpectralArrow
                || event.getProjectile() instanceof Arrow ammoArrow && (ammoArrow.getItemStack().getType()==Material.TIPPED_ARROW
                || ammoArrow.getBasePotionType()!=null
                || !ammoArrow.getCustomEffects().isEmpty());
        final boolean keepSpecialAmmo = specialAmmo;
        String shotEffect = java.util.stream.Stream.of("bomb_shot", "harpoon_shot", "poison_shot", "frozen_shot")
                .filter(id -> {
                    CustomEnchant custom = plugin.getRegistry().getEnchant(id);
                    return event.getProjectile() instanceof AbstractArrow && custom != null && custom.isEnabled() && custom.getLevel(bow) > 0
                            && !(keepSpecialAmmo && (id.equals("poison_shot") || id.equals("harpoon_shot")));
                }).findFirst().orElse("");

        AbstractArrow originalArrow = event.getProjectile() instanceof AbstractArrow arrow ? arrow : null;
        ItemStack originalAmmo = originalArrow == null ? null
                : (!keepSpecialAmmo && (event.getConsumable() == null || event.getConsumable().getType() == Material.ARROW))
                ? new ItemStack(Material.ARROW)
                : originalArrow.getItemStack().clone();
        final AbstractArrow.PickupStatus originalPickup = originalArrow != null
                ? originalArrow.getPickupStatus()
                : AbstractArrow.PickupStatus.DISALLOWED;
        double originalDamage = originalArrow != null ? originalArrow.getDamage() : 0;
        boolean originalCritical = originalArrow != null && originalArrow.isCritical();
        Vector originalVelocity = originalArrow != null ? originalArrow.getVelocity().clone() : null;
        Location origin = originalArrow != null ? originalArrow.getLocation().clone() : null;
        int fireTicks = originalArrow != null ? originalArrow.getFireTicks() : 0;
        int pierce = originalArrow != null ? originalArrow.getPierceLevel() : 0;
        int glowingTicks=originalArrow instanceof SpectralArrow spectral ? spectral.getGlowingTicks() : 0;

        // 5.1 ハープーンショット (harpoon_shot)
        HarpoonShotEnchant harpoon = (HarpoonShotEnchant) plugin.getRegistry().getEnchant("harpoon_shot");
        if (shotEffect.equals("harpoon_shot")) {
            if (event.getProjectile() instanceof AbstractArrow arrow) {
                event.setProjectile(harpoons.replace(arrow, settings().getDouble("enchantments.harpoon_shot.speed", 3.0), event));
            }
        }

        // 5.2 ボムショット (bomb_shot)
        BombShotEnchant bomb = (BombShotEnchant) plugin.getRegistry().getEnchant("bomb_shot");
        if (shotEffect.equals("bomb_shot")) {
            event.getProjectile().setMetadata("eeb_bomb_shot", new FixedMetadataValue(plugin, 1));
        }

        // 5.3 ポイズンショット (poison_shot)
        PoisonShotEnchant poison = (PoisonShotEnchant) plugin.getRegistry().getEnchant("poison_shot");
        if (shotEffect.equals("poison_shot")) {
            int lvl = poison.getLevel(bow);
            if (lvl > 0 && event.getProjectile() instanceof Arrow arrow) {
                EffectArrowAmmo.remember(arrow, event.getConsumable());
                arrow.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 100, lvl - 1), true);
            }
        }

        // 5.4 フローズンショット (frozen_shot)
        FrozenShotEnchant frozen = (FrozenShotEnchant) plugin.getRegistry().getEnchant("frozen_shot");
        if (shotEffect.equals("frozen_shot")) {
            int lvl = frozen.getLevel(bow);
            if (lvl > 0 && event.getProjectile() instanceof AbstractArrow arrow) {
                if(!keepSpecialAmmo && arrow instanceof Arrow potionArrow) {
                    EffectArrowAmmo.remember(potionArrow, event.getConsumable());
                    potionArrow.addCustomEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, lvl - 1), true);
                }
                frozenWater.track(arrow, player, event);
            }
        }

        // 5.5 バースト (burst)
        OverloadEnchant overloadCheck = (OverloadEnchant) plugin.getRegistry().getEnchant("overload");
        boolean hasOverload = bow.getType() == Material.CROSSBOW && overloadCheck != null && overloadCheck.isEnabled() && overloadCheck.getLevel(bow) > 0;
        BurstEnchant burst = (BurstEnchant) plugin.getRegistry().getEnchant("burst");
        if (burst != null && burst.isEnabled() && !shotEffect.equals("bomb_shot") && !hasOverload) {
            int lvl = Math.min(3,burst.getLevel(bow));
            final double pveExtra=settings().getDouble("enchantments.burst.pve-damage-multiplier",.35);
            final double pvpExtra=settings().getDouble("enchantments.burst.pvp-damage-multiplier",.30);
            final ItemStack firedWeapon=bow.clone();
            final java.util.function.IntPredicate budget;
            final boolean allowBurstPickup;
            if (lvl <= 0) {
                budget = index -> false;
                allowBurstPickup = false;
            } else if (bow.getType() == Material.CROSSBOW) {
                final EquipmentSlot shotHand = event.getHand();
                var reservation = burstBudget.reservePrepaid(player, event, () -> {
                    CrossbowAmmoStorage.BurstTicket ticket = crossbowAmmoStorage.readPrepaidBurst(bow);
                    if (ticket != null) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            ItemStack held = shotHand == EquipmentSlot.OFF_HAND
                                    ? player.getInventory().getItemInOffHand()
                                    : player.getInventory().getItemInMainHand();
                            crossbowAmmoStorage.clearPrepaidBurst(held, ticket.token());
                        });
                    }
                    return ticket;
                });
                budget = reservation.budget();
                allowBurstPickup = reservation.paidWithAmmo() && settings().getInt("enchantments.burst.extra-ammo-per-volley", 1) > 0;
            } else {
                budget = burstBudget.reserve(player, event);
                allowBurstPickup = settings().getInt("enchantments.burst.extra-ammo-per-volley", 1) > 0;
            }
            if (lvl>0 && event.getProjectile() instanceof Firework rocket) {
                rocket.setMetadata("eeb_rapid_shot",new FixedMetadataValue(plugin,true));
                var rocketMeta = rocket.getFireworkMeta().clone();
                var rocketLocation = rocket.getLocation().clone();
                var rocketVelocity = rocket.getVelocity().clone();
                int life = rocket.getTicksToDetonate();
                Sound firingSound = bow.getType()==Material.CROSSBOW ? Sound.ITEM_CROSSBOW_SHOOT : Sound.ENTITY_ARROW_SHOOT;
                for (int i=1; i<=lvl; i++) {
                    final int volley=i;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (event.isCancelled() || !player.isOnline() || !player.getWorld().equals(rocketLocation.getWorld()) || !budget.test(volley)) return;
                        Vector velocity = rocketVelocity.clone();
                        double spread = Math.tan(Math.toRadians(settings().getDouble("enchantments.burst.spread",5)))*velocity.length();
                        velocity.add(new Vector(ThreadLocalRandom.current().nextDouble(-spread,Math.max(spread,1e-9)),
                                ThreadLocalRandom.current().nextDouble(-spread,Math.max(spread,1e-9)),
                                ThreadLocalRandom.current().nextDouble(-spread,Math.max(spread,1e-9))));
                        rocketLocation.getWorld().spawn(rocketLocation,Firework.class, extra -> {
                            extra.setFireworkMeta(rocketMeta.clone()); extra.setShooter(player); extra.setShotAtAngle(true);
                            extra.setTicksToDetonate(life); extra.setVelocity(velocity);
                            extra.setMetadata("eeb_rapid_shot",new FixedMetadataValue(plugin,true));
                            projectileDamage.burst(extra,pveExtra,pvpExtra);
                        });
                        playSound(player, rocketLocation, firingSound, 1.0f, 1.0f);
                    }, i*settings().getLong("enchantments.burst.delay-ticks",2));
                }
            }
            if (lvl > 0 && originalArrow != null) {
                event.getProjectile().setMetadata("eeb_rapid_shot", new FixedMetadataValue(plugin, true));
                int count = lvl + 1;
                Vector baseVel = originalVelocity;
                Location loc = origin;
                Sound firingSound = bow.getType()==Material.CROSSBOW ? Sound.ITEM_CROSSBOW_SHOOT : Sound.ENTITY_ARROW_SHOOT;
                var potion = originalArrow instanceof Arrow arrow ? arrow.getBasePotionType() : null;
                var effects = originalArrow instanceof Arrow arrow ? List.copyOf(arrow.getCustomEffects()) : List.<PotionEffect>of();

                for (int i = 1; i < count; i++) {
                    final int volley=i;
                    long delay = i * settings().getLong("enchantments.burst.delay-ticks", 2);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (event.isCancelled() || !player.isOnline() || !player.getWorld().equals(loc.getWorld()) || !budget.test(volley)) return;
                        AbstractArrow extra = originalArrow instanceof SpectralArrow
                                ? loc.getWorld().spawnArrow(loc,baseVel,(float)baseVel.length(),(float)settings().getDouble("enchantments.burst.spread",5),SpectralArrow.class)
                                : loc.getWorld().spawnArrow(loc,baseVel,(float)baseVel.length(),(float)settings().getDouble("enchantments.burst.spread",5),Arrow.class);
                        extra = rapidArrows.wrap(extra);
                        extra.setShooter(player);
                        extra.setDamage(originalDamage);
                        extra.setCritical(originalCritical);
                        extra.setFireTicks(fireTicks);
                        extra.setPierceLevel(pierce);
                        extra.setWeapon(firedWeapon.clone());
                        aiming.inherit(originalArrow,extra,event);
                        extra.setItemStack(originalAmmo.clone());
                        if (!keepSpecialAmmo && (shotEffect.equals("poison_shot") || shotEffect.equals("frozen_shot")))
                            EffectArrowAmmo.remember(extra, originalAmmo);
                        if(extra instanceof Arrow arrow) {
                            if (potion != null) arrow.setBasePotionType(potion);
                            for (PotionEffect effect : effects) arrow.addCustomEffect(effect, true);
                        }
                        if(extra instanceof SpectralArrow spectral) spectral.setGlowingTicks(glowingTicks);
                        if(shotEffect.equals("frozen_shot")) frozenWater.track(extra,player,event);
                        if (originalArrow.hasMetadata("eeb_levitation_lv")) {
                            extra.setMetadata("eeb_levitation_lv", new FixedMetadataValue(plugin, originalArrow.getMetadata("eeb_levitation_lv").get(0).asInt()));
                        }
                        // バーストは追加発射分の矢を消費した場合のみ元弾の回収設定を引き継ぐ
                        AbstractArrow.PickupStatus extraPickup = allowBurstPickup
                                ? originalPickup
                                : AbstractArrow.PickupStatus.CREATIVE_ONLY;
                        extra.setPickupStatus(extraPickup);
                        AbstractArrow projectile = shotEffect.equals("harpoon_shot")
                                ? harpoons.replace(extra, settings().getDouble("enchantments.harpoon_shot.speed",3), event) : extra;
                        projectile.setMetadata("eeb_rapid_shot", new FixedMetadataValue(plugin,true));
                        projectileDamage.burst(projectile,pveExtra,pvpExtra);
                        playSound(player, loc, firingSound, 1.0f, 1.0f);
                    }, delay);
                }
            }
        }
        CustomEnchant auto = plugin.getRegistry().getEnchant("auto_shot");
        if (bow.getType() == Material.CROSSBOW && auto != null && auto.isEnabled() && auto.getLevel(bow)>0)
            event.getProjectile().setMetadata("eeb_rapid_shot", new FixedMetadataValue(plugin,true));

        // 5.5b オーバーロード (overload) - クロスボウ専用・長チャージ後の超高速連射
        OverloadEnchant overload = (OverloadEnchant) plugin.getRegistry().getEnchant("overload");
        if (bow.getType() == Material.CROSSBOW && overload != null && overload.isEnabled()
                && overload.getLevel(bow) > 0 && event.getProjectile() instanceof AbstractArrow overloadFirst) {
            double pveMult = overload.getPveDamageMultiplier();
            double pvpMult = overload.getPvpDamageMultiplier();
            long lifetimeTicks = overload.getArrowLifetimeTicks();
            overloadFirst.setMetadata("eeb_rapid_shot", new FixedMetadataValue(plugin, true));
            projectileDamage.burst(overloadFirst, pveMult, pvpMult);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (overloadFirst.isValid()) overloadFirst.remove();
            }, lifetimeTicks);

            CrossbowAmmoStorage.OverloadPayload payload = crossbowAmmoStorage.readPrepaidOverload(bow);
            if (payload != null && burstBudget.claimToken(payload.token())) {
                final EquipmentSlot shotHand = event.getHand();
                ItemStack liveWeapon = shotHand == EquipmentSlot.OFF_HAND
                        ? player.getInventory().getItemInOffHand()
                        : player.getInventory().getItemInMainHand();
                ItemStack barrageWeapon = (liveWeapon.getType() == Material.CROSSBOW && liveWeapon.hasItemMeta())
                        ? liveWeapon : bow;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    ItemStack held = shotHand == EquipmentSlot.OFF_HAND
                            ? player.getInventory().getItemInOffHand()
                            : player.getInventory().getItemInMainHand();
                    crossbowAmmoStorage.clearPrepaidOverload(held, payload.token());
                });
                startOverloadBarrage(player, barrageWeapon, shotHand, overload, payload, overloadFirst);
            }
        }

        // 5.6 スーパーチャージ (supercharge) - 弓専用オーバーチャージ強化
        if (bow.getType() == Material.BOW && event.getProjectile() instanceof AbstractArrow scArrow) {
            SuperchargeEnchant sc = (SuperchargeEnchant) plugin.getRegistry().getEnchant("supercharge");
            if (sc != null && sc.isEnabled()) {
                int lvl = Math.min(3, sc.getLevel(bow));
                if (lvl > 0) {
                    int usedTicks = player.getActiveItemUsedTime();
                    Integer drawStart = bowDrawStart.remove(player.getUniqueId());
                    if (drawStart != null) {
                        usedTicks = Math.max(usedTicks, Bukkit.getCurrentTick() - drawStart);
                    }
                    int activeLvl = sc.getActiveLevel(lvl, usedTicks);
                    if (activeLvl > 0) {
                        double mult = sc.getVelocityMultiplier(activeLvl);
                        scArrow.setVelocity(scArrow.getVelocity().multiply(mult));
                        // 重力軽減: 矢の落下加速度(0.05)を毎tick相殺して直線レーザー軌道を実現
                        double gravReduction = sc.getGravityReduction(activeLvl);
                        if (gravReduction > 0) {
                            scArrow.setMetadata("eeb_supercharge_flight", new FixedMetadataValue(plugin, true));
                            new org.bukkit.scheduler.BukkitRunnable() {
                                int ticks = 0;
                                @Override
                                public void run() {
                                    if (!scArrow.isValid() || scArrow.isDead() || scArrow.isInBlock() || scArrow.isOnGround()
                                            || !scArrow.hasMetadata("eeb_supercharge_flight") || ticks++ > 120) {
                                        cancel();
                                        return;
                                    }
                                    Vector v = scArrow.getVelocity();
                                    scArrow.setVelocity(v.add(new Vector(0, 0.05 * gravReduction, 0)));
                                    if (particles("supercharge")) {
                                        scArrow.getWorld().spawnParticle(Particle.ENCHANTED_HIT, scArrow.getLocation(), 2, 0.02, 0.02, 0.02, 0.01);
                                    }
                                }
                            }.runTaskTimer(plugin, 1L, 1L);
                        }
                        // Lv3: 盾ガード無効化メタデータを付与
                        if (sc.canBypassShield(activeLvl)) {
                            scArrow.setMetadata("eeb_supercharge_bypass_shield", new FixedMetadataValue(plugin, true));
                        }
                        // 耐久追加消費
                        int extraDura = settings().getInt("enchantments.supercharge.durability-extra-lv" + activeLvl, activeLvl);
                        damageTool(player, event.getHand(), extraDura);
                        if (sound("supercharge")) playSound(player, player.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.5f, 1.8f);
                        if (particles("supercharge")) spawnParticle(player.getWorld(), Particle.ENCHANTED_HIT, scArrow.getLocation(), 20, 0.2, 0.2, 0.2, 0.3);
                    }
                }
            }
        }

        // 5.7 反動 (recoil) - 通常時は射手を逆方向へ吹き飛ばす／スニーク時は弾に吹き飛ばしを付与
        RecoilEnchant rc = (RecoilEnchant) plugin.getRegistry().getEnchant("recoil");
        if (rc != null && rc.isEnabled()) {
            int lvl = Math.min(3, rc.getLevel(bow));
            if (lvl > 0) {
                double force = event.getForce(); // 0.0〜1.0
                if (player.isSneaking()) {
                    // スニーク射撃時: 射手はノックバックせず、命中した相手を大きく吹き飛ばす
                    double targetStrength = rc.getForceMultiplier(lvl) * force * rc.getTargetKnockbackMultiplier();
                    if (targetStrength > 0.01) {
                        event.getProjectile().setMetadata("eeb_recoil_knockback", new FixedMetadataValue(plugin, targetStrength));
                        if (sound("recoil")) playSound(player, player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.5f, 1.4f);
                    }
                } else {
                    double multiplier = rc.getForceMultiplier(lvl) * force;
                    // 環境に応じた倍率上限
                    if (player.isGliding()) multiplier = Math.min(multiplier, rc.getGlidingMaxMultiplier());
                    else if (player.isInWater()) multiplier = Math.min(multiplier, rc.getSwimmingMaxMultiplier());
                    Vector projVel = event.getProjectile().getVelocity();
                    if (multiplier > 0.01 && projVel.lengthSquared() > 1e-6) {
                        // 発射方向と逆方向に吹き飛ばす (ゼロ割防止・NaNガード)
                        Vector recoilDir = projVel.clone().normalize().multiply(-1);
                        player.setVelocity(player.getVelocity().add(recoilDir.multiply(multiplier)));
                        if (sound("recoil")) playSound(player, player.getLocation(), Sound.ENTITY_TNT_PRIMED, 0.4f, 1.5f);
                    }
                }
            }
        }

        // 5.8 浮遊弾 (levitation_arrow) - 命中した敵をLevitationさせるためメタデータ付加
        if (event.getProjectile() instanceof AbstractArrow levArrow) {
            LevitationArrowEnchant lev = (LevitationArrowEnchant) plugin.getRegistry().getEnchant("levitation_arrow");
            if (lev != null && lev.isEnabled()) {
                int lvl = Math.min(2, lev.getLevel(bow));
                if (lvl > 0) {
                    levArrow.setMetadata("eeb_levitation_lv", new FixedMetadataValue(plugin, lvl));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile proj = event.getEntity();
        frozenWater.hit(proj);

        // 浮遊弾 (levitation_arrow) - 命中エンティティへLevitation付与（貫通対応: エンティティヒット時はメタデータを維持）
        if (proj.hasMetadata("eeb_levitation_lv") && event.getHitEntity() instanceof LivingEntity hitEntity) {
            int lvl = proj.getMetadata("eeb_levitation_lv").get(0).asInt();
            LevitationArrowEnchant lev = (LevitationArrowEnchant) plugin.getRegistry().getEnchant("levitation_arrow");
            if (lev != null) {
                int amplifier = lev.getLevitationAmplifier(lvl);
                int duration = lev.getLevitationDurationTicks(lvl);
                hitEntity.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, duration, amplifier, false, true, true));
                if (sound("levitation_arrow")) hitEntity.getWorld().playSound(hitEntity.getLocation(), Sound.ENTITY_SHULKER_SHOOT, 0.8f, 1.3f);
                if (particles("levitation_arrow")) spawnParticle(hitEntity.getWorld(), Particle.WITCH, hitEntity.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.1);
            }
        }

        // ブロック着弾時の処理（メタデータ削除および矢の変質防止復元）
        if (event.getHitBlock() != null) {
            proj.removeMetadata("eeb_levitation_lv", plugin);
            proj.removeMetadata("eeb_recoil_knockback", plugin);
            proj.removeMetadata("eeb_supercharge_flight", plugin);
            proj.removeMetadata("eeb_supercharge_bypass_shield", plugin);
            if (proj instanceof AbstractArrow arrow) {
                EffectArrowAmmo.restoreGrounded(arrow);
            }
        }

        if (proj.hasMetadata("eeb_bomb_shot")) {
            proj.removeMetadata("eeb_bomb_shot", plugin);
            Location loc = proj.getLocation();
            boolean breakBlocks = plugin.getConfigManager().getEnchantmentsConfig()
                    .getBoolean("enchantments.bomb_shot.break-blocks", false);
            // Use the projectile as the direct source so the shooter is not excluded from blast victims.
            boolean exploded = loc.getWorld().createExplosion(loc,
                    (float) settings().getDouble("enchantments.bomb_shot.power", 2), false, breakBlocks, proj);
            if (exploded && particles("bomb_shot")) playBombExplosion(loc);
            proj.remove();
        }
    }

    /** Compact burst using the same white animated particles as vanilla TNT, without smoke jets. */
    private void playBombExplosion(Location center) {
        Location origin = center.clone();
        for (int frame = 0; frame < 3; frame++) {
            Runnable burst = () -> {
                World world = origin.getWorld();
                if (!world.isChunkLoaded(origin.getBlockX() >> 4, origin.getBlockZ() >> 4)
                        || !particles("bomb_shot")) return;
                for (int i = 0; i < 2; i++) {
                    var random = ThreadLocalRandom.current();
                    Location point = origin.clone().add(random.nextDouble(-.35,.35),
                            random.nextDouble(-.35,.35), random.nextDouble(-.35,.35));
                    world.spawnParticle(Particle.EXPLOSION, point, 1, 0, 0, 0, 0);
                }
            };
            if (frame == 0) burst.run();
            else Bukkit.getScheduler().runTaskLater(plugin, burst, frame);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEffectArrowPickup(org.bukkit.event.player.PlayerPickupArrowEvent event) {
        ItemStack original = EffectArrowAmmo.original(event.getArrow());
        if (original != null) {
            if (original.getType() == Material.ARROW) {
                event.getItem().setItemStack(new ItemStack(Material.ARROW, 1));
            } else {
                event.getItem().setItemStack(original.clone());
            }
        } else {
            // (効果なし)矢や通常矢への意図せぬポーション混入を修復
            ItemStack item = event.getItem().getItemStack();
            if (item.getType() == Material.TIPPED_ARROW && item.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta pm) {
                if (pm.getBasePotionType() == null && pm.getCustomEffects().isEmpty()) {
                    event.getItem().setItemStack(new ItemStack(Material.ARROW, item.getAmount()));
                }
            } else if (item.getType() == Material.ARROW && item.hasItemMeta()) {
                event.getItem().setItemStack(new ItemStack(Material.ARROW, item.getAmount()));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHarpoonHit(ProjectileHitEvent event) {
        if (event.getHitBlock() != null && event.getEntity() instanceof AbstractArrow arrow)
            EffectArrowAmmo.restoreGrounded(arrow);
        if (event.getEntity() instanceof Trident trident) harpoons.hit(trident, event.getHitBlock()!=null);
    }

    // =========================================================================
    // 6. 防具・移動・バフ系 (agility, leaping, antigravity, anti_venom, night_vision)
    // =========================================================================
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        migrateInventoryShields(event.getPlayer().getInventory());
        updatePlayerModifiers(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        for (SoulRetention retention : List.copyOf(pendingSoulRetentions))
            if (retention.player().getUniqueId().equals(event.getPlayer().getUniqueId())) finishSoulRetention(retention);
        stopFelling(event.getPlayer());
        stopVeinMining(event.getPlayer());
        stopOverload(event.getPlayer(), true, false);
        removePlayerModifiers(event.getPlayer());
        equipmentEffects.clear(event.getPlayer());
        fellingMessages.remove(event.getPlayer().getUniqueId());
        veinMiningMessages.remove(event.getPlayer().getUniqueId());
        deflectionReady.remove(event.getPlayer().getUniqueId());burstBudget.clear(event.getPlayer());
        lastMineClicks.remove(event.getPlayer().getUniqueId());
        processingPlayers.remove(event.getPlayer().getUniqueId());
        bowDrawStart.remove(event.getPlayer().getUniqueId());
        reloadRequests.keySet().removeIf(key->key.startsWith(event.getPlayer().getUniqueId()+":"));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBowDraw(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            ItemStack item = event.getItem();
            if (item != null && item.getType() == Material.BOW) {
                bowDrawStart.put(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick());
            }
        }
    }

    /**
     * 採掘開始時のクリック面追跡 (左クリック)
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerMineClick(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && event.getClickedBlock() != null && event.getBlockFace() != null) {
            lastMineClicks.put(event.getPlayer().getUniqueId(),
                    new MineClickRecord(event.getClickedBlock().getLocation(), event.getBlockFace(), System.currentTimeMillis()));
        }
    }

    /**
     * ブロックダメージ時のクリック面追跡
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockDamageForMining(BlockDamageEvent event) {
        if (event.getBlock() != null && event.getBlockFace() != null) {
            lastMineClicks.put(event.getPlayer().getUniqueId(),
                    new MineClickRecord(event.getBlock().getLocation(), event.getBlockFace(), System.currentTimeMillis()));
        }
    }

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> updatePlayerModifiers(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (event.getTo() != null && (!event.getFrom().getWorld().equals(event.getTo().getWorld())
                || event.getFrom().distanceSquared(event.getTo()) > 0.0001)) stopFelling(player);
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void onAntigravityFall(EntityDamageEvent event) {
        if(!(event.getEntity() instanceof Player player) || !AntigravityEnchant.prevents(event.getDamageSource().getDamageType().getKey())) return;
        var enchant=plugin.getRegistry().getEnchant("antigravity");
        if(enchant!=null && enchant.isEnabled() && enchant.getLevel(player.getInventory().getBoots())>0) event.setCancelled(true);
        // Keep native fall distance until landing/smashing; resetting it every move disables mace smashes.
    }

    // 6.3 毒耐性 (anti_venom - 仕様書準拠: 80%短縮, 再生短縮副作用)
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (event.isCancelled()) return;
        // 26.2 changes the covariant return type of EntityPotionEffectEvent#getEntity.
        // Bind to the stable EntityEvent method so one JAR works on both versions.
        if (!(((EntityEvent) event).getEntity() instanceof Player player)) return;

        ItemStack chest = player.getInventory().getChestplate();
        AntiVenomEnchant antiVenom = (AntiVenomEnchant) plugin.getRegistry().getEnchant("anti_venom");
        if (antiVenom == null || !antiVenom.isEnabled() || antiVenom.getLevel(chest) <= 0) return;

        PotionEffect newEffect = event.getNewEffect();
        if (newEffect != null && shortenedApplications.contains(new PotionApplication(player.getUniqueId(),newEffect))) return;
        if (newEffect == null || newEffect.getDuration() == PotionEffect.INFINITE_DURATION || newEffect.getDuration() < 0) return;
        PotionEffectType type = newEffect.getType();

        double durationMult = 1.0;
        if (type == PotionEffectType.POISON || type == PotionEffectType.WITHER ||
                type == PotionEffectType.NAUSEA || type == PotionEffectType.SLOWNESS) {
            durationMult = 1 - settings().getDouble("enchantments.anti_venom.debuff-reduction", .6); // 80% 短縮
        } else if (type == PotionEffectType.REGENERATION) {
            durationMult = 1 - settings().getDouble("enchantments.anti_venom.regen-duration-penalty", .25); // 副作用: 再生効果 25% 短縮
        }

        if (durationMult < 1.0) {
            int newDuration = Math.max(1, (int) (newEffect.getDuration() * durationMult));
            PotionEffect modifiedEffect = new PotionEffect(type, newDuration, newEffect.getAmplifier(),
                    newEffect.isAmbient(), newEffect.hasParticles(), newEffect.hasIcon());
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    shortenedApplications.run(new PotionApplication(player.getUniqueId(),modifiedEffect),
                            () -> player.addPotionEffect(modifiedEffect));
                }
            });
        }
    }

    // 6.3.1 毒耐性: 魔法・毒・ウィザーダメージ 75% 軽減
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMagicDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack chest = player.getInventory().getChestplate();

        AntiVenomEnchant antiVenom = (AntiVenomEnchant) plugin.getRegistry().getEnchant("anti_venom");
        if (antiVenom != null && antiVenom.isEnabled() && antiVenom.getLevel(chest) > 0) {
            EntityDamageEvent.DamageCause cause = event.getCause();
            if (cause == EntityDamageEvent.DamageCause.MAGIC ||
                    cause == EntityDamageEvent.DamageCause.POISON ||
                    cause == EntityDamageEvent.DamageCause.WITHER) {
                event.setDamage(event.getDamage() * (1 - settings().getDouble("enchantments.anti_venom.magic-damage-reduction", .5)));
            }
        }
    }

    // 6.3.2 毒耐性 副作用: 回復ポーションの魔法回復量 10% 減少
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMagicHeal(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getRegainReason() != EntityRegainHealthEvent.RegainReason.MAGIC) return;

        ItemStack chest = player.getInventory().getChestplate();
        AntiVenomEnchant antiVenom = (AntiVenomEnchant) plugin.getRegistry().getEnchant("anti_venom");
        if (antiVenom != null && antiVenom.isEnabled() && antiVenom.getLevel(chest) > 0) {
            event.setAmount(event.getAmount() * (1 - settings().getDouble("enchantments.anti_venom.heal-penalty", .1)));
        }
    }

    public void updatePlayerModifiers(Player player) {
        if (!player.isOnline()) return;

        ItemStack boots = player.getInventory().getBoots();
        ItemStack helmet = player.getInventory().getHelmet();

        // 敏捷 (agility)
        AgilityEnchant agility = (AgilityEnchant) plugin.getRegistry().getEnchant("agility");
        AttributeInstance speedAttr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.removeModifier(AGILITY_KEY);
            if (agility != null && agility.isEnabled()) {
                int lvl = agility.getLevel(boots);
                if (lvl > 0) {
                    speedAttr.addModifier(new AttributeModifier(AGILITY_KEY, agility.getSpeedBonus(lvl), AttributeModifier.Operation.ADD_NUMBER));
                }
            }
        }

        // 反重力 (antigravity)
        AntigravityEnchant antigravity = (AntigravityEnchant) plugin.getRegistry().getEnchant("antigravity");
        AttributeInstance gravAttr = player.getAttribute(Attribute.GRAVITY);
        if (gravAttr != null) {
            gravAttr.removeModifier(ANTIGRAVITY_KEY);
            if (antigravity != null && antigravity.isEnabled() && antigravity.getLevel(boots) > 0) {
                gravAttr.addModifier(new AttributeModifier(ANTIGRAVITY_KEY, settings().getDouble("enchantments.antigravity.gravity-value", .025) - gravAttr.getBaseValue(), AttributeModifier.Operation.ADD_NUMBER));
            }
        }

        NightVisionEnchant night = (NightVisionEnchant) plugin.getRegistry().getEnchant("night_vision");
        equipmentEffects.update(player, PotionEffectType.NIGHT_VISION,
                night != null && night.isEnabled() && night.getLevel(helmet) > 0 ? 0 : -1);
        LeapingEnchant leap = (LeapingEnchant) plugin.getRegistry().getEnchant("leaping");
        int level = leap != null && leap.isEnabled() && leap.canEnchantItem(boots) ? leap.getLevel(boots) : 0;
        AttributeInstance jump=player.getAttribute(Attribute.JUMP_STRENGTH);
        if(jump!=null) {
            jump.removeModifier(LEAPING_KEY);
            if(level>0) jump.addModifier(new AttributeModifier(LEAPING_KEY,
                    Math.sqrt(settings().getDouble("enchantments.leaping.height-multiplier-lv"+Math.min(2,level),level==1?1.5:2))-1,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }

        // 体力増強 (health_boost) - 値変化時のみ更新し毎秒リセットによる回復切り捨てを防ぐ
        HealthBoostEnchant healthBoost = (HealthBoostEnchant) plugin.getRegistry().getEnchant("health_boost");
        AttributeInstance maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealthAttr != null) {
            ItemStack chest = player.getInventory().getChestplate();
            int hbLvl = (healthBoost != null && healthBoost.isEnabled() && healthBoost.canEnchantItem(chest))
                    ? healthBoost.getLevel(chest) : 0;
            double desiredBonus = hbLvl > 0 ? healthBoost.getHealthBonus(hbLvl) : 0.0;
            AttributeModifier existing = maxHealthAttr.getModifier(HEALTH_BOOST_KEY);
            if (desiredBonus > 0.0) {
                if (existing == null || Math.abs(existing.getAmount() - desiredBonus) > 1e-6) {
                    maxHealthAttr.removeModifier(HEALTH_BOOST_KEY);
                    maxHealthAttr.addModifier(new AttributeModifier(HEALTH_BOOST_KEY, desiredBonus, AttributeModifier.Operation.ADD_NUMBER));
                }
            } else if (existing != null) {
                maxHealthAttr.removeModifier(HEALTH_BOOST_KEY);
                double clampedMax = maxHealthAttr.getValue();
                if (!player.isDead() && player.getHealth() > clampedMax) {
                    player.setHealth(clampedMax);
                }
            }
        }
    }

    private void removePlayerModifiers(Player player) {
        AttributeInstance speedAttr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speedAttr != null) speedAttr.removeModifier(AGILITY_KEY);

        AttributeInstance gravAttr = player.getAttribute(Attribute.GRAVITY);
        if (gravAttr != null) gravAttr.removeModifier(ANTIGRAVITY_KEY);
        AttributeInstance jump=player.getAttribute(Attribute.JUMP_STRENGTH);
        if(jump!=null) jump.removeModifier(LEAPING_KEY);

        AttributeInstance maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealthAttr != null && maxHealthAttr.getModifier(HEALTH_BOOST_KEY) != null) {
            maxHealthAttr.removeModifier(HEALTH_BOOST_KEY);
            double clampedMax = maxHealthAttr.getValue();
            if (!player.isDead() && player.getHealth() > clampedMax) {
                player.setHealth(clampedMax);
            }
        }
    }

    public void shutdown() {
        shieldDefense.shutdown();burstBudget.shutdown();deflectionReady.clear();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            removePlayerModifiers(player);
            equipmentEffects.clear(player);
            stopFelling(player);
            stopVeinMining(player);
            stopOverload(player, true, false);
        }
        for (OverloadSession dangling : List.copyOf(overloadSessions.values())) {
            dangling.stop(false, false);
        }
        overloadSessions.clear();
        veinMiningTasks.clear();
        veinMiningMessages.clear();
        // Scheduled grants must also settle before Bukkit cancels plugin tasks.
        for (DeathReward reward : List.copyOf(pendingDeathRewards)) finishDeathReward(reward);
        for (SoulRetention retention : List.copyOf(pendingSoulRetentions)) finishSoulRetention(retention);
        counterProjectiles.forEach(Entity::remove);
        counterProjectiles.clear();
        reloadRequests.clear();
        if (pickupSoundTask != null) { pickupSoundTask.cancel(); pickupSoundTask=null; }
        pendingPickupSounds.clear();
        aiming.shutdown();
        superchargeCharge.shutdown();
        grappler.shutdown();
        lightShield.shutdown();
        flight.shutdown();
        deathDrops.shutdown();
        blockDrops.flush();
        rapidFireworks.shutdown();
        harpoons.shutdown();
        frozenWater.shutdown();
        fellingMessages.clear();
        processingPlayers.clear();
        lastMineClicks.clear();
    }

    // =========================================================================
    // ヘルパー: 採掘・伐採・草刈・収穫・耐久値消費
    // =========================================================================

    /**
     * 破壊ブロックの面を多段階で高精度に判定
     * Tier 1: 直近のクリック面キャッシュ (3000ms以内、同一ブロック座標)
     * Tier 2: 対象ブロックのBoundingBoxに対する直接レイトレース
     * Tier 2.5: ワールド内レイトレース（視線がcenterに当たっている場合）
     * Tier 3: プレイヤー視点からブロック中心への幾何学的相対ベクトルの支配主軸
     */
    public static BlockFace resolveMiningFace(Player player, Block center, Map<UUID, MineClickRecord> clickRecords) {
        if (clickRecords != null && player != null) {
            MineClickRecord record = clickRecords.get(player.getUniqueId());
            if (record != null && record.face() != null && record.loc() != null &&
                    record.loc().equals(center.getLocation()) &&
                    (System.currentTimeMillis() - record.timestamp()) < 3000L) {
                return record.face();
            }
        }

        Location eyeLoc = player.getEyeLocation();
        Vector eyeVec = eyeLoc.toVector();
        Vector dir = eyeLoc.getDirection();

        // Tier 2: 対象ブロックのBoundingBoxに対する直接レイトレース
        try {
            BoundingBox box = center.getBoundingBox();
            RayTraceResult ray = box.rayTrace(eyeVec, dir, 6.5);
            if (ray != null && ray.getHitBlockFace() != null) {
                return ray.getHitBlockFace();
            }
        } catch (Exception ignored) {
        }

        // Tier 2.5: ワールド内レイトレース
        try {
            RayTraceResult worldRay = player.getWorld().rayTraceBlocks(eyeLoc, dir, 6.5, FluidCollisionMode.NEVER, true);
            if (worldRay != null && worldRay.getHitBlock() != null &&
                    worldRay.getHitBlock().getLocation().equals(center.getLocation()) &&
                    worldRay.getHitBlockFace() != null) {
                return worldRay.getHitBlockFace();
            }
        } catch (Exception ignored) {
        }

        // Tier 3: 幾何学的フォールバック (視点からブロック中心への相対ベクトルの最大支配軸)
        Vector centerVec = center.getLocation().toVector().add(new Vector(0.5, 0.5, 0.5));
        Vector diff = eyeVec.clone().subtract(centerVec);
        double ax = Math.abs(diff.getX());
        double ay = Math.abs(diff.getY());
        double az = Math.abs(diff.getZ());

        if (ay >= ax && ay >= az) {
            return diff.getY() > 0 ? BlockFace.UP : BlockFace.DOWN;
        } else if (ax >= az) {
            return diff.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        } else {
            return diff.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
        }
    }

    /**
     * 採掘面に応じた3x3破壊ブロックリストを算出
     */
    public static List<Block> resolveMiningBlocks(Block center, BlockFace face) {
        List<Block> blocksToMine = new ArrayList<>(9);
        if (face == BlockFace.UP || face == BlockFace.DOWN) {
            // 水平平面 (X-Z面)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    blocksToMine.add(center.getRelative(dx, 0, dz));
                }
            }
        } else if (face == BlockFace.EAST || face == BlockFace.WEST) {
            // 垂直平面 (Y-Z面)
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    blocksToMine.add(center.getRelative(0, dy, dz));
                }
            }
        } else {
            // 垂直平面 (X-Y面: NORTH, SOUTH, その他)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    blocksToMine.add(center.getRelative(dx, dy, 0));
                }
            }
        }
        return blocksToMine;
    }

    /** All extra breaks take the same event/drop/XP/durability path as ordinary mining. */
    private boolean breakExtra(Player player, Block block, String enchant) {
        ItemStack tool = player.getInventory().getItemInMainHand();
        boolean free = (enchant.equals("lumberjack") && !settings().getBoolean("enchantments.lumberjack.consume-durability", true))
                || (enchant.equals("vein_mining") && !settings().getBoolean("enchantments.vein_mining.consume-durability", true));
        if (tool.getType().isAir() || !block.getWorld().equals(player.getWorld())
                || !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                || !free && protectTool(tool, enchant, 1)) return false;
        processingPlayers.add(player.getUniqueId());
        if (free) freeBreaks.add(player.getUniqueId());
        var data=block.getBlockData().clone();
        try {
            boolean broken=player.breakBlock(block);
            // Native event 2001 excludes the breaker. Extra blocks have no client prediction.
            if(broken && !data.getMaterial().isAir() && !block.getBlockData().equals(data))
                player.playEffect(block.getLocation(),Effect.STEP_SOUND,data);
            return broken;
        }
        finally { processingPlayers.remove(player.getUniqueId()); freeBreaks.remove(player.getUniqueId()); }
    }
    private void handleWideMining(Player player, ItemStack tool, Block center, WideMiningEnchant enchant, BlockFace face, Material original) {
        if (protectTool(tool, "wide_mining", settings().getInt("enchantments.wide_mining.durability-cost", 12))) return;
        String id = ToolIdentity.identify(tool); int slot = player.getInventory().getHeldItemSlot();
        int broken = 0, nominalPaid=ToolCosts.nominal(original,tool);
        for (Block target : resolveMiningBlocks(center, face)) {
            if (!validTool(player, id, slot, center.getWorld())) return;
            if (target.equals(center)) continue;
            boolean pick = tool.getType().name().endsWith("_PICKAXE") && enchant.isPickaxeTarget(target.getType());
            boolean shovel = tool.getType().name().endsWith("_SHOVEL") && enchant.isShovelTarget(target.getType());
            int cost=ToolCosts.nominal(target.getType(),tool);
            if ((pick || shovel) && breakExtra(player, target, "wide_mining")) { broken++;nominalPaid+=cost; }
        }
        // durability-cost is the total minimum for a full activation, including vanilla break costs.
        int extra = Math.max(0, settings().getInt("enchantments.wide_mining.durability-cost", 12) - nominalPaid);
        if (broken > 0 && validTool(player, id, slot, center.getWorld())) damageTool(player, extra);
        lastMineClicks.remove(player.getUniqueId());
    }
    private void handleWideHarvesting(Player player, ItemStack tool, Block center, WideHarvestingEnchant enchant, Material original) {
        if(protectTool(tool,"wide_harvesting",settings().getInt("enchantments.wide_harvesting.durability-cost",9))) return;
        String id = ToolIdentity.identify(tool); int slot = player.getInventory().getHeldItemSlot(); int broken = 0, nominalPaid=ToolCosts.nominal(original,tool);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (!validTool(player, id, slot, center.getWorld())) return;
            if (dx == 0 && dz == 0) continue;
            Block target = center.getRelative(dx, 0, dz);
            int cost=ToolCosts.nominal(target.getType(),tool);
            if (enchant.isCrop(target.getType()) && target.getBlockData() instanceof Ageable age
                    && age.getAge() == age.getMaximumAge() && breakExtra(player, target, "wide_harvesting")) { broken++;nominalPaid+=cost; }
        }
        int extra = Math.max(0, settings().getInt("enchantments.wide_harvesting.durability-cost", 9) - nominalPaid);
        if (broken > 0 && validTool(player, id, slot, center.getWorld())) damageTool(player, extra);
    }
    private void handleWideMowing(Player player, ItemStack tool, Block center) {
        String id = ToolIdentity.identify(tool); int slot = player.getInventory().getHeldItemSlot();
        int xz = settings().getInt("enchantments.wide_mowing.radius-xz", 3);
        int y = settings().getInt("enchantments.wide_mowing.radius-y", 1);
        for (int dx = -xz; dx <= xz; dx++) for (int dy = -y; dy <= y; dy++) for (int dz = -xz; dz <= xz; dz++) {
            if (!validTool(player, id, slot, center.getWorld())) return;
            if (dx == 0 && dy == 0 && dz == 0) continue;
            Block target = center.getRelative(dx, dy, dz);
            if (WideMowingEnchant.MOWABLE.contains(target.getType())) breakExtra(player, target, "wide_mowing");
        }
    }
    private void handleLumberjack(Player player, ItemStack axe, Block start, LumberjackEnchant enchant, Material original) {
        if (settings().getBoolean("enchantments.lumberjack.require-axe", true) && !axe.getType().name().endsWith("_AXE")) return;
        String mode = settings().getString("enchantments.lumberjack.activation-mode", "ALWAYS");
        if (mode.equals("SNEAK") && !player.isSneaking() || mode.equals("NOT_SNEAK") && player.isSneaking()) return;
        stopFelling(player);
        String id = ToolIdentity.identify(axe); int slot = player.getInventory().getHeldItemSlot();
        Location origin = player.getLocation().clone();
        int max = settings().getInt("enchantments.lumberjack.max-logs", 250);
        long scanBudget = (long) (settings().getDouble("enchantments.lumberjack.scan-tick-limit-ms", 1) * 1_000_000);
        long breakBudget = (long) (settings().getDouble("enchantments.lumberjack.destroy-tick-limit-ms", 3) * 1_000_000);
        boolean durability = settings().getBoolean("enchantments.lumberjack.consume-durability", true);
        Material base=enchant.getBaseLog(original);
        boolean requireNatural=settings().getBoolean("enchantments.lumberjack.require-natural-tree",true);
        BukkitRunnable task = new BukkitRunnable() {
            final Queue<Block> scan = new ArrayDeque<>(List.of(start));
            final Queue<Block> destroy = new ArrayDeque<>();
            final Set<Block> visited = new HashSet<>(Set.of(start));
            int logs;
            boolean first = true;
            boolean natural;
            @Override public void run() {
                if (!enchant.isEnabled() || !validTool(player, id, slot, start.getWorld())
                        || player.getLocation().distanceSquared(origin) > .0001) { finish(); return; }
                long deadline = System.nanoTime() + scanBudget;
                while (!scan.isEmpty() && logs < max && System.nanoTime() < deadline) {
                    Block current = scan.poll();
                    boolean log = enchant.getBaseLog(current.getType())==base;
                    if (!first && !log) continue;
                    first = false;
                    if (log) { destroy.add(current); logs++; }
                    for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                        int x = current.getX() + dx, z = current.getZ() + dz;
                        int y = current.getY() + dy;
                        if (y < start.getWorld().getMinHeight() || y >= start.getWorld().getMaxHeight()
                                || !start.getWorld().isChunkLoaded(x >> 4, z >> 4)) continue;
                        Block next = start.getWorld().getBlockAt(x, y, z);
                        if(next.getBlockData() instanceof org.bukkit.block.data.type.Leaves leaves
                                && leaves.getDistance()==1 && !leaves.isPersistent()) natural=true;
                        if(base==Material.CRIMSON_STEM && next.getType()==Material.NETHER_WART_BLOCK
                                || base==Material.WARPED_STEM && next.getType()==Material.WARPED_WART_BLOCK) natural=true;
                        if (!visited.add(next)) continue;
                        if (enchant.getBaseLog(next.getType())==base) scan.add(next);
                        // Natural leaf decay handles leaves; do not bridge into nearby trees through leaves.
                    }
                }
                if (logs >= max) scan.clear();
                // Validate the complete connected trunk before altering neighboring blocks.
                if(!scan.isEmpty()) return;
                if(requireNatural && !natural) { finish(); return; }
                deadline = System.nanoTime() + breakBudget;
                while (!destroy.isEmpty() && System.nanoTime() < deadline) {
                    if (!validTool(player, id, slot, start.getWorld())
                            || durability && protectTool(player.getInventory().getItemInMainHand(), "lumberjack", 1)) { finish(); return; }
                    Block target = destroy.poll();
                    if (enchant.isLog(target.getType()) && breakExtra(player, target, "lumberjack")) {
                        if (particles("lumberjack")) spawnParticle(player.getWorld(), Particle.HAPPY_VILLAGER, target.getLocation().add(.5,.5,.5), 2);
                    }
                }
                if (scan.isEmpty() && destroy.isEmpty()) finish();
            }
            void finish() { fellingTasks.remove(player.getUniqueId(), this); cancel(); }
        };
        fellingTasks.put(player.getUniqueId(), task);
        task.runTaskTimer(plugin, 1, 1);
        long now = System.currentTimeMillis();
        if (now - fellingMessages.getOrDefault(player.getUniqueId(), 0L)
                >= settings().getLong("enchantments.lumberjack.message-cooldown-ms", 1000)) {
            fellingMessages.put(player.getUniqueId(), now);
            player.sendActionBar(net.kyori.adventure.text.Component.text("一括伐採: 移動・持ち替えで停止"));
        }
    }

    private void handleVeinMining(Player player, ItemStack pickaxe, Block start, VeinMiningEnchant enchant, Material original) {
        if (!pickaxe.getType().name().endsWith("_PICKAXE")) return;
        String mode = settings().getString("enchantments.vein_mining.activation-mode", "ALWAYS");
        if (mode.equals("SNEAK") && !player.isSneaking() || mode.equals("NOT_SNEAK") && player.isSneaking()) return;
        int level = enchant.getLevel(pickaxe);
        if (level <= 0) return;
        boolean includeAncient = settings().getBoolean("enchantments.vein_mining.include-ancient-debris", true);
        String oreGroup = VeinMiningEnchant.oreGroup(original, includeAncient);
        if (oreGroup == null) return;

        stopVeinMining(player);
        String id = ToolIdentity.identify(pickaxe);
        int slot = player.getInventory().getHeldItemSlot();
        int maxExtra = Math.max(0, enchant.getMaxBlocks(level) - 1);
        if (maxExtra == 0) return;
        long scanBudget = (long) (settings().getDouble("enchantments.vein_mining.scan-tick-limit-ms", 1.0) * 1_000_000);
        long breakBudget = (long) (settings().getDouble("enchantments.vein_mining.destroy-tick-limit-ms", 3.0) * 1_000_000);
        boolean durability = settings().getBoolean("enchantments.vein_mining.consume-durability", true);

        BukkitRunnable task = new BukkitRunnable() {
            final Queue<Block> scan = new ArrayDeque<>(List.of(start));
            final Queue<Block> destroy = new ArrayDeque<>();
            final Set<Block> visited = new HashSet<>(Set.of(start));
            int queued = 0;
            boolean first = true;

            @Override
            public void run() {
                if (!enchant.isEnabled() || !validTool(player, id, slot, start.getWorld())) {
                    finish();
                    return;
                }
                long deadline = System.nanoTime() + scanBudget;
                while (!scan.isEmpty() && queued < maxExtra && System.nanoTime() < deadline) {
                    Block current = scan.poll();
                    String currentGroup = VeinMiningEnchant.oreGroup(current.getType(), includeAncient);
                    boolean sameGroup = oreGroup.equals(currentGroup);
                    if (!first && !sameGroup) continue;
                    first = false;
                    if (sameGroup) {
                        destroy.add(current);
                        queued++;
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                if (dx == 0 && dy == 0 && dz == 0) continue;
                                int x = current.getX() + dx;
                                int y = current.getY() + dy;
                                int z = current.getZ() + dz;
                                if (y < start.getWorld().getMinHeight() || y >= start.getWorld().getMaxHeight()
                                        || !start.getWorld().isChunkLoaded(x >> 4, z >> 4)) continue;
                                Block next = start.getWorld().getBlockAt(x, y, z);
                                if (!visited.add(next)) continue;
                                if (oreGroup.equals(VeinMiningEnchant.oreGroup(next.getType(), includeAncient))) {
                                    scan.add(next);
                                }
                            }
                        }
                    }
                }
                if (queued >= maxExtra) scan.clear();
                if (!scan.isEmpty()) return;

                deadline = System.nanoTime() + breakBudget;
                while (!destroy.isEmpty() && System.nanoTime() < deadline) {
                    if (!validTool(player, id, slot, start.getWorld())) {
                        finish();
                        return;
                    }
                    ItemStack held = player.getInventory().getItemInMainHand();
                    if (durability && protectTool(held, "vein_mining", 1)) {
                        long now = System.currentTimeMillis();
                        if (now - veinMiningMessages.getOrDefault(player.getUniqueId(), 0L) >= 1000L) {
                            veinMiningMessages.put(player.getUniqueId(), now);
                            sendActionBarMessage(player, plugin.getConfigManager().getMessage("vein-mining-protection"));
                        }
                        finish();
                        return;
                    }
                    Block target = destroy.poll();
                    if (oreGroup.equals(VeinMiningEnchant.oreGroup(target.getType(), includeAncient))
                            && target.isPreferredTool(held)
                            && breakExtra(player, target, "vein_mining")) {
                        if (particles("vein_mining")) {
                            spawnParticle(player.getWorld(), Particle.HAPPY_VILLAGER, target.getLocation().add(0.5, 0.5, 0.5), 2);
                        }
                    }
                }
                if (scan.isEmpty() && destroy.isEmpty()) finish();
            }

            void finish() {
                veinMiningTasks.remove(player.getUniqueId(), this);
                cancel();
            }
        };
        veinMiningTasks.put(player.getUniqueId(), task);
        task.runTaskTimer(plugin, 1, 1);
    }
    private static boolean isCrossbowAmmo(Material type) {
        return type == Material.ARROW || type == Material.SPECTRAL_ARROW || type == Material.TIPPED_ARROW || type == Material.FIREWORK_ROCKET;
    }

    /**
     * クロスボウの自動装填弾薬スロットを決定する。
     * オフハンドに弾薬があれば最優先(40)、オフハンドに弾薬がない場合はインベントリ内の通常矢(ARROW)を最優先し、
     * 通常矢がない場合のみ光の矢・効果付き矢・ロケット花火へフォールバックする。
     */
    static int selectCrossbowAmmoSlot(Material offhandType, int offhandAmount,
                                      Material[] storageTypes, int[] storageAmounts) {
        if (offhandType != null && isCrossbowAmmo(offhandType) && offhandAmount > 0) {
            return 40;
        }
        if (storageTypes == null || storageAmounts == null) {
            return -1;
        }
        int len = Math.min(storageTypes.length, storageAmounts.length);
        int fallback = -1;
        for (int i = 0; i < len; i++) {
            Material type = storageTypes[i];
            if (type == null || storageAmounts[i] <= 0) {
                continue;
            }
            if (type == Material.ARROW) {
                return i;
            }
            if (fallback < 0 && isCrossbowAmmo(type)) {
                fallback = i;
            }
        }
        return fallback;
    }

    public void updateAutoReload(Player player) {
        queueReload(player, EquipmentSlot.HAND, null);
        queueReload(player, EquipmentSlot.OFF_HAND, null);
    }
    private int findCrossbowAmmo(Player player) {
        ItemStack offhand = player.getInventory().getItemInOffHand();
        ItemStack[] storage = player.getInventory().getStorageContents();
        Material[] types = new Material[storage.length];
        int[] amounts = new int[storage.length];
        for (int i = 0; i < storage.length; i++) {
            ItemStack item = storage[i];
            if (item != null) {
                types[i] = item.getType();
                amounts[i] = item.getAmount();
            }
        }
        return selectCrossbowAmmoSlot(offhand.getType(), offhand.getAmount(), types, amounts);
    }
    private void queueReload(Player player, EquipmentSlot hand, EntityShootBowEvent shot) {
        if (!player.isOnline() || shot == null && player.isHandRaised()) return;
        CustomEnchant autoShot = plugin.getRegistry().getEnchant("auto_shot");
        CustomEnchant overload = plugin.getRegistry().getEnchant("overload");
        ItemStack held = hand == EquipmentSlot.OFF_HAND ? player.getInventory().getItemInOffHand() : player.getInventory().getItemInMainHand();
        if (autoShot == null || !autoShot.isEnabled() || held.getType() != Material.CROSSBOW) return;
        if (overload != null && overload.isEnabled() && overload.getLevel(held) > 0) return;
        int level = autoShot.getLevel(held);
        if (level <= 0 || !(held.getItemMeta() instanceof CrossbowMeta meta)
                || shot == null && meta.hasChargedProjectiles()) return;
        if (shot != null && (shot.getBow() == null || !held.isSimilar(shot.getBow()))) return;
        if (findCrossbowAmmo(player) < 0 && player.getGameMode() != GameMode.CREATIVE) return;
        String id = ToolIdentity.identify(held);
        int slot = player.getInventory().getHeldItemSlot();
        UUID world = player.getWorld().getUID();
        String request = player.getUniqueId() + ":" + hand + ":" + id;
        if (reloadRequests.containsKey(request)) return;
        long cooldown = net.akabox.enhancedenchantbook.enchantment.impl.ranged.AutoShotEnchant.loadingDelay(
                settings().getLong("enchantments.auto_shot.cooldown-ms", 400), level);
        long delay = Math.max(1L, (cooldown + 49) / 50);
        long token = System.nanoTime();
        reloadRequests.put(request, token);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!reloadRequests.remove(request, token)) return;
            if (shot != null && shot.isCancelled() || !player.isOnline() || player.isHandRaised()
                    || !player.getWorld().getUID().equals(world)) return;
            if (hand == EquipmentSlot.HAND && player.getInventory().getHeldItemSlot() != slot) return;
            ItemStack weapon = hand == EquipmentSlot.OFF_HAND ? player.getInventory().getItemInOffHand() : player.getInventory().getItemInMainHand();
            CustomEnchant current = plugin.getRegistry().getEnchant("auto_shot");
            if (!ToolIdentity.matches(weapon, id) || current == null || !current.isEnabled() || current.getLevel(weapon) <= 0) return;
            if (!(weapon.getItemMeta() instanceof CrossbowMeta loadedMeta) || loadedMeta.hasChargedProjectiles()) return;
            int ammoSlot = findCrossbowAmmo(player);
            boolean creative = player.getGameMode() == GameMode.CREATIVE;
            if (ammoSlot < 0 && !creative) return;
            ItemStack ammo = ammoSlot >= 0 ? player.getInventory().getItem(ammoSlot) : new ItemStack(Material.ARROW);
            ItemStack projectile = ammo.asOne();
            int count = loadedMeta.getEnchantLevel(Enchantment.MULTISHOT) > 0 ? 3 : 1;
            List<ItemStack> loaded = new ArrayList<>();
            for (int i = 0; i < count; i++) loaded.add(projectile.clone());
            loadedMeta.setChargedProjectiles(loaded);
            if (!creative) {
                ammo.setAmount(ammo.getAmount() - 1);
                player.getInventory().setItem(ammoSlot, ammo.getAmount() == 0 ? null : ammo);
            }
            BurstEnchant burst = (BurstEnchant) plugin.getRegistry().getEnchant("burst");
            if (burst != null && burst.isEnabled() && burst.getLevel(weapon) > 0) {
                int burstLvl = Math.min(3, burst.getLevel(weapon));
                int extraAmmoPerVolley = Math.max(0, settings().getInt("enchantments.burst.extra-ammo-per-volley", 1));
                boolean paidWithAmmo = !creative && extraAmmoPerVolley > 0;
                int prepaidVolleys;
                if (!paidWithAmmo) {
                    prepaidVolleys = burstLvl;
                } else {
                    int remainingTotal = BurstBudget.countMatchingAmmo(player.getInventory(), projectile);
                    CrossbowAmmoStorage.BurstPlan plan = CrossbowAmmoStorage.computeBurstTake(
                            remainingTotal, 0, burstLvl, extraAmmoPerVolley);
                    int taken = BurstBudget.consumeMatchingAmmo(player.getInventory(), projectile, plan.extraAmmoToConsume());
                    prepaidVolleys = Math.min(burstLvl, taken / extraAmmoPerVolley);
                }
                crossbowAmmoStorage.writePrepaidBurst(loadedMeta, prepaidVolleys, UUID.randomUUID().toString(), paidWithAmmo);
            }
            weapon.setItemMeta(loadedMeta);
            if (hand == EquipmentSlot.OFF_HAND) player.getInventory().setItemInOffHand(weapon);
            else player.getInventory().setItemInMainHand(weapon);
            if (sound("auto_shot")) playSound(player, player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, .8f, 1.2f);
        }, delay);
    }

    private ItemStack findVanillaLoadAmmoSample(Player player, boolean consumeItem) {
        ItemStack offhand = player.getInventory().getItemInOffHand();
        ItemStack mainhand = player.getInventory().getItemInMainHand();
        int heldSlot = player.getInventory().getHeldItemSlot();
        ItemStack[] storage = player.getInventory().getStorageContents();
        Material[] types = new Material[storage.length];
        int[] amounts = new int[storage.length];
        for (int i = 0; i < storage.length; i++) {
            ItemStack item = storage[i];
            if (item != null) {
                types[i] = item.getType();
                amounts[i] = item.getAmount();
            }
        }
        int slot = CrossbowAmmoStorage.selectVanillaLoadAmmoSlot(
                offhand.getType(), offhand.getAmount(),
                mainhand.getType(), mainhand.getAmount(), heldSlot,
                types, amounts);
        if (slot < 0) {
            return (!consumeItem || player.getGameMode() == GameMode.CREATIVE) ? new ItemStack(Material.ARROW) : null;
        }
        ItemStack found = player.getInventory().getItem(slot);
        return found == null ? null : found.asOne();
    }

    private void startOverloadBarrage(Player player, ItemStack weapon, EquipmentSlot hand, OverloadEnchant enchant,
                                      CrossbowAmmoStorage.OverloadPayload payload, AbstractArrow firstArrow) {
        stopOverload(player, true, false);
        OverloadSession session = new OverloadSession(player, weapon, hand, enchant, payload, firstArrow);
        overloadSessions.put(player.getUniqueId(), session);
        session.runTaskTimer(plugin, enchant.getIntervalTicks(), enchant.getIntervalTicks());
    }

    private final class OverloadSession extends BukkitRunnable {
        private final Player player;
        private final String weaponId;
        private final EquipmentSlot hand;
        private final int slot;
        private final UUID worldId;
        private final OverloadEnchant enchant;
        private final CrossbowAmmoStorage.OverloadPayload payload;
        private final double damage;
        private final boolean critical;
        private final int fireTicks;
        private final int pierceLevel;
        private final PotionType basePotion;
        private final List<PotionEffect> customEffects;
        private final int glowingTicks;
        private final boolean spectral;
        private final int shotsPerTick;
        private final float spread;
        private final float speed;
        private final double pveMult;
        private final double pvpMult;
        private final int durabilityEveryN;
        private final long lifetimeTicks;
        private final boolean toolProtection;
        private int remaining;
        private int firedCount;
        private boolean settled;

        private OverloadSession(Player player, ItemStack weapon, EquipmentSlot hand, OverloadEnchant enchant,
                                CrossbowAmmoStorage.OverloadPayload payload, AbstractArrow firstArrow) {
            this.player = player;
            this.weaponId = ToolIdentity.identify(weapon);
            this.hand = hand;
            this.slot = player.getInventory().getHeldItemSlot();
            this.worldId = player.getWorld().getUID();
            this.enchant = enchant;
            this.payload = payload;
            this.damage = firstArrow.getDamage();
            this.critical = firstArrow.isCritical();
            this.fireTicks = firstArrow.getFireTicks();
            this.pierceLevel = Math.max(firstArrow.getPierceLevel(), weapon.getEnchantmentLevel(Enchantment.PIERCING));
            this.basePotion = firstArrow instanceof Arrow arrow ? arrow.getBasePotionType() : null;
            this.customEffects = firstArrow instanceof Arrow arrow ? List.copyOf(arrow.getCustomEffects()) : List.of();
            this.glowingTicks = firstArrow instanceof SpectralArrow sp ? sp.getGlowingTicks() : 0;
            this.spectral = firstArrow instanceof SpectralArrow;
            this.shotsPerTick = enchant.getShotsPerTick();
            this.spread = (float) enchant.getSpread();
            this.speed = (float) enchant.getArrowSpeed();
            this.pveMult = enchant.getPveDamageMultiplier();
            this.pvpMult = enchant.getPvpDamageMultiplier();
            this.durabilityEveryN = enchant.getDurabilityEveryNArrows();
            this.lifetimeTicks = enchant.getArrowLifetimeTicks();
            this.toolProtection = settings().getBoolean("enchantments.overload.tool-protection", true);
            this.remaining = payload.extraArrows();
        }

        @Override
        public void run() {
            if (settled) return;
            if (!enchant.isEnabled() || !player.isOnline() || player.isDead()
                    || !player.getWorld().getUID().equals(worldId)) {
                stop(true, player.isOnline() && !player.isDead());
                return;
            }
            if (hand == EquipmentSlot.HAND && player.getInventory().getHeldItemSlot() != slot) {
                stop(true, true);
                return;
            }
            ItemStack current = hand == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
            if (!ToolIdentity.matches(current, weaponId) || current.getType() != Material.CROSSBOW
                    || enchant.getLevel(current) <= 0) {
                stop(true, true);
                return;
            }

            boolean creative = player.getGameMode() == GameMode.CREATIVE;
            Location spawnBase = player.getEyeLocation().clone().subtract(0, 0.1, 0);
            Vector direction = spawnBase.getDirection().clone();
            if (direction.lengthSquared() < 1e-9) {
                direction = new Vector(0, 0, 1);
            }
            World world = spawnBase.getWorld();
            boolean firedAny = false;

            for (int i = 0; i < shotsPerTick && remaining > 0; i++) {
                boolean needsDurabilityNow = !creative && ((firedCount + 1) % durabilityEveryN) == 0;
                if (needsDurabilityNow && toolProtection && protectTool(current, "overload", 1)) {
                    sendActionBarMessage(player, plugin.getConfigManager().getMessage("grappler-protection"));
                    stop(true, false);
                    return;
                }
                AbstractArrow extra = spectral
                        ? world.spawnArrow(spawnBase, direction, speed, spread, SpectralArrow.class)
                        : world.spawnArrow(spawnBase, direction, speed, spread, Arrow.class);
                extra = rapidArrows.wrap(extra);
                extra.setShooter(player);
                extra.setDamage(damage);
                extra.setCritical(critical);
                extra.setFireTicks(fireTicks);
                extra.setPierceLevel(pierceLevel);
                extra.setWeapon(current.clone());
                extra.setItemStack(payload.ammoSample().clone());
                if (extra instanceof Arrow arrow) {
                    if (basePotion != null) arrow.setBasePotionType(basePotion);
                    for (PotionEffect effect : customEffects) arrow.addCustomEffect(effect, true);
                }
                if (extra instanceof SpectralArrow sp) {
                    sp.setGlowingTicks(glowingTicks);
                }
                extra.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                extra.setMetadata("eeb_rapid_shot", new FixedMetadataValue(plugin, true));
                projectileDamage.burst(extra, pveMult, pvpMult);
                final AbstractArrow spawned = extra;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (spawned.isValid()) spawned.remove();
                }, lifetimeTicks);

                firedAny = true;
                firedCount++;
                remaining--;
                if (needsDurabilityNow) {
                    damageTool(player, hand, 1);
                    current = hand == EquipmentSlot.OFF_HAND
                            ? player.getInventory().getItemInOffHand()
                            : player.getInventory().getItemInMainHand();
                    if (!ToolIdentity.matches(current, weaponId)) {
                        stop(true, false);
                        return;
                    }
                }
            }

            if (firedAny) {
                if (sound("overload")) {
                    playSound(player, spawnBase, Sound.ITEM_CROSSBOW_SHOOT, 0.75f,
                            0.95f + (float) (ThreadLocalRandom.current().nextDouble() * 0.25));
                }
                if (particles("overload")) {
                    Location muzzle = spawnBase.clone().add(direction.clone().multiply(0.9));
                    spawnParticle(world, Particle.CRIT, muzzle, 3, 0.1, 0.1, 0.1, 0.05);
                }
            }
            if (remaining <= 0) {
                stop(false, false);
            }
        }

        void stop(boolean refund, boolean notify) {
            if (settled) return;
            settled = true;
            overloadSessions.remove(player.getUniqueId(), this);
            try {
                cancel();
            } catch (IllegalStateException ignored) {}
            burstBudget.releaseToken(payload.token());
            if (refund && remaining > 0) {
                refundOverloadArrows(player, payload.ammoSample(), remaining, payload.paidWithAmmo(), notify);
            }
            remaining = 0;
        }
    }

    private void refundOverloadArrows(Player player, ItemStack sample, int amount, boolean paidWithAmmo, boolean notify) {
        if (amount <= 0 || !paidWithAmmo || player.getGameMode() == GameMode.CREATIVE) return;
        int maxStack = Math.max(1, sample.getMaxStackSize());
        List<ItemStack> stacks = new ArrayList<>();
        int left = amount;
        while (left > 0) {
            int chunk = Math.min(maxStack, left);
            ItemStack item = sample.clone();
            item.setAmount(chunk);
            stacks.add(item);
            left -= chunk;
        }
        if (player.isDead()) {
            for (ItemStack drop : stacks) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
            return;
        }
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(stacks.toArray(ItemStack[]::new));
        for (ItemStack drop : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
        if (notify && player.isOnline()) {
            String msg = plugin.getConfigManager().getMessage("overload-refunded")
                    .replace("{count}", Integer.toString(amount));
            sendActionBarMessage(player, msg);
        }
    }

    private static void sendActionBarMessage(Player player, String rawLegacyMessage) {
        if (player == null || rawLegacyMessage == null) return;
        player.sendActionBar(LegacyComponentSerializer.legacyAmpersand().deserialize(rawLegacyMessage));
    }
    private void playSound(Player player, Location location, Sound sound, float volume, float pitch) {
        if (plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)) player.playSound(location, sound, volume, pitch);
    }
    private void spawnParticle(World world, Particle particle, Location location, int count, double... args) {
        if (!plugin.getConfigManager().getConfig().getBoolean("effects.particles", true)) return;
        if (args.length == 0) world.spawnParticle(particle, location, count);
        else world.spawnParticle(particle, location, count, args[0], args[1], args[2], args.length > 3 ? args[3] : 0);
    }
    private void damageTool(Player player, int amount) {
        damageTool(player, EquipmentSlot.HAND, amount);
    }
    private void damageTool(Player player, EquipmentSlot slot, int amount) {
        if (amount <= 0 || player.getGameMode() == GameMode.CREATIVE) return;
        EquipmentSlot targetSlot = slot == EquipmentSlot.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
        ItemStack held = targetSlot == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();
        if (held.getType().isAir()) return;
        player.damageItemStack(targetSlot, amount); // Native damage and break events on the actual held slot.
    }
    private boolean consumeToolDurability(Player player, ItemStack tool) {
        String id = ToolIdentity.identify(tool);
        damageTool(player, 1);
        return !ToolIdentity.matches(player.getInventory().getItemInMainHand(), id);
    }
}
