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
    private final Map<UUID, Double> activeHarpoonArrows = new ConcurrentHashMap<>();
    private final Set<UUID> activeFrozenArrows = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<UUID, Long> autoShotCooldowns = new ConcurrentHashMap<>();

    public record MineClickRecord(Location loc, BlockFace face, long timestamp) {}
    private final Map<UUID, MineClickRecord> lastMineClicks = new ConcurrentHashMap<>();

    private static final NamespacedKey AGILITY_KEY = new NamespacedKey("enhancedenchantbook", "agility_speed");
    private static final NamespacedKey ANTIGRAVITY_KEY = new NamespacedKey("enhancedenchantbook", "antigravity_gravity");

    public EnchantEventListener(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    // =========================================================================
    // 1. ドロップ処理 (自動精錬 smelting_touch & 精神感応 telepathy)
    // =========================================================================
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDropItem(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType().isAir()) return;

        SmeltingTouchEnchant smelting = (SmeltingTouchEnchant) plugin.getRegistry().getEnchant("smelting_touch");
        TelepathyEnchant telepathy = (TelepathyEnchant) plugin.getRegistry().getEnchant("telepathy");

        boolean hasSmelt = smelting != null && smelting.isEnabled() && smelting.getLevel(tool) > 0;
        boolean hasTelepathy = telepathy != null && telepathy.isEnabled() && telepathy.getLevel(tool) > 0;

        if (hasSmelt) {
            for (Item itemEntity : event.getItems()) {
                ItemStack itemStack = itemEntity.getItemStack();
                Material result = smelting.getSmeltedResult(itemStack.getType());
                if (result != null) {
                    itemStack.setType(result);
                    itemEntity.setItemStack(itemStack);
                    player.getWorld().spawnParticle(Particle.FLAME, itemEntity.getLocation(), 2, 0.1, 0.1, 0.1, 0.02);
                }
            }
        }

        if (hasTelepathy) {
            Iterator<Item> it = event.getItems().iterator();
            while (it.hasNext()) {
                Item itemEntity = it.next();
                HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(itemEntity.getItemStack());
                if (leftover.isEmpty()) {
                    it.remove();
                } else {
                    itemEntity.setItemStack(leftover.get(0));
                }
            }
        }
    }

    // =========================================================================
    // 2. ブロック破壊系 (wide_mining, lumberjack, wide_harvesting, auto_plant, wide_mowing, experience_boost)
    // =========================================================================
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (processingPlayers.contains(player.getUniqueId())) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType().isAir()) return;

        Block block = event.getBlock();

        // 2.1 採掘範囲 (wide_mining)
        WideMiningEnchant wideMining = (WideMiningEnchant) plugin.getRegistry().getEnchant("wide_mining");
        if (wideMining != null && wideMining.isEnabled() && wideMining.getLevel(tool) > 0) {
            if (wideMining.isPickaxeTarget(block.getType()) || wideMining.isShovelTarget(block.getType())) {
                handleWideMining(player, tool, block, wideMining);
            }
        }

        // 2.2 一括伐採 (lumberjack)
        LumberjackEnchant lumberjack = (LumberjackEnchant) plugin.getRegistry().getEnchant("lumberjack");
        if (lumberjack != null && lumberjack.isEnabled() && lumberjack.getLevel(tool) > 0) {
            if (lumberjack.isLog(block.getType())) {
                handleLumberjack(player, tool, block, lumberjack);
            }
        }

        // 2.3 収穫範囲 (wide_harvesting)
        WideHarvestingEnchant wideHarvesting = (WideHarvestingEnchant) plugin.getRegistry().getEnchant("wide_harvesting");
        if (wideHarvesting != null && wideHarvesting.isEnabled() && wideHarvesting.getLevel(tool) > 0) {
            if (wideHarvesting.isCrop(block.getType()) && block.getBlockData() instanceof Ageable ageable) {
                if (ageable.getAge() >= ageable.getMaximumAge()) {
                    handleWideHarvesting(player, tool, block, wideHarvesting);
                }
            }
        }

        // 2.4 種蒔き効率 (auto_plant - 単体収穫時)
        AutoPlantEnchant autoPlant = (AutoPlantEnchant) plugin.getRegistry().getEnchant("auto_plant");
        if (autoPlant != null && autoPlant.isEnabled() && autoPlant.getLevel(tool) > 0) {
            if (WideHarvestingEnchant.CROPS.contains(block.getType()) && block.getBlockData() instanceof Ageable ageable) {
                if (ageable.getAge() >= ageable.getMaximumAge()) {
                    Material cropType = block.getType();
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        Block below = block.getRelative(BlockFace.DOWN);
                        if (below.getType() == Material.FARMLAND || below.getType() == Material.SOUL_SAND) {
                            block.setType(cropType);
                            if (block.getBlockData() instanceof Ageable newAgeable) {
                                newAgeable.setAge(0);
                                block.setBlockData(newAgeable);
                            }
                        }
                    });
                }
            }
        }

        // 2.5 草刈特効 (wide_mowing)
        WideMowingEnchant wideMowing = (WideMowingEnchant) plugin.getRegistry().getEnchant("wide_mowing");
        if (wideMowing != null && wideMowing.isEnabled() && wideMowing.getLevel(tool) > 0) {
            if (WideMowingEnchant.MOWABLE.contains(block.getType())) {
                handleWideMowing(player, tool, block);
            }
        }

        // 2.6 叡智 (experience_boost - 採掘経験値増加)
        ExperienceBoostEnchant expBoost = (ExperienceBoostEnchant) plugin.getRegistry().getEnchant("experience_boost");
        if (expBoost != null && expBoost.isEnabled()) {
            int lvl = expBoost.getLevel(tool);
            if (lvl > 0 && event.getExpToDrop() > 0) {
                event.setExpToDrop((int) Math.round(event.getExpToDrop() * expBoost.getMultiplier(lvl)));
            }
        }
    }

    // =========================================================================
    // 3. 耕起範囲 (wide_plowing)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack tool = event.getItem();
        if (tool == null || tool.getType().isAir()) return;

        WidePlowingEnchant widePlowing = (WidePlowingEnchant) plugin.getRegistry().getEnchant("wide_plowing");
        if (widePlowing != null && widePlowing.isEnabled() && widePlowing.getLevel(tool) > 0) {
            Block clicked = event.getClickedBlock();
            if (clicked != null && widePlowing.isTillable(clicked.getType())) {
                handleWidePlowing(player, tool, clicked);
            }
        }
    }

    private void handleWidePlowing(Player player, ItemStack tool, Block center) {
        boolean tilledAny = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block b = center.getRelative(dx, 0, dz);
                Block above = b.getRelative(BlockFace.UP);
                if (above.getType().isAir() || WideMowingEnchant.MOWABLE.contains(above.getType())) {
                    if (b.getType() == Material.DIRT || b.getType() == Material.GRASS_BLOCK || b.getType() == Material.DIRT_PATH) {
                        if (ProtectionHook.canBreak(plugin, player, b)) {
                            if (!above.getType().isAir()) {
                                above.breakNaturally();
                            }
                            b.setType(Material.FARMLAND);
                            tilledAny = true;
                            if (consumeToolDurability(player, tool)) return;
                        }
                    } else if (b.getType() == Material.COARSE_DIRT) {
                        if (ProtectionHook.canBreak(plugin, player, b)) {
                            b.setType(Material.DIRT);
                            tilledAny = true;
                            if (consumeToolDurability(player, tool)) return;
                        }
                    }
                }
            }
        }
        if (tilledAny) {
            player.playSound(center.getLocation(), Sound.ITEM_HOE_TILL, 1.0f, 1.0f);
        }
    }

    // =========================================================================
    // 4. 近接戦闘・防御 (bloodsucking, shield_of_thorn, deflection, soulbound)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        // 4.1 偏向 (deflection) - 飛び道具の完全無効化＆カウンター射出 (矢dupe完全防止)
        if (event.getEntity() instanceof Player player && event.getDamager() instanceof Projectile projectile) {
            ItemStack chest = player.getInventory().getChestplate();
            DeflectionEnchant deflection = (DeflectionEnchant) plugin.getRegistry().getEnchant("deflection");
            if (deflection != null && deflection.isEnabled()) {
                int lvl = deflection.getLevel(chest);
                if (lvl > 0 && ThreadLocalRandom.current().nextDouble() <= deflection.getDeflectChance(lvl)) {
                    event.setCancelled(true);
                    projectile.remove(); // 飛来矢を完全に消去（矢dupe防止）

                    player.playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.5f);
                    player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 15, 0.3, 0.3, 0.3, 0.1);

                    // 反射カウンター矢の射出 (拾得不可)
                    Vector dir = player.getEyeLocation().getDirection().normalize().multiply(3.0);
                    Arrow counterArrow = player.getWorld().spawnArrow(player.getEyeLocation().add(dir.clone().normalize()), dir, 3.0f, 0.0f);
                    counterArrow.setShooter(player);
                    counterArrow.setCritical(true);
                    counterArrow.setDamage(8.0);
                    counterArrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                    return;
                }
            }
        }

        // 4.2 棘の盾 (shield_of_thorn)
        if (event.getEntity() instanceof Player player && player.isBlocking() && event.getDamager() instanceof LivingEntity attacker) {
            ItemStack shield = player.getInventory().getItemInMainHand().getType() == Material.SHIELD ?
                    player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();

            ShieldOfThornEnchant shieldOfThorn = (ShieldOfThornEnchant) plugin.getRegistry().getEnchant("shield_of_thorn");
            if (shieldOfThorn != null && shieldOfThorn.isEnabled()) {
                int lvl = shieldOfThorn.getLevel(shield);
                if (lvl > 0) {
                    double mult = shieldOfThorn.getDamageMultiplier(lvl);
                    double counterDamage = event.getDamage() * mult;
                    attacker.damage(counterDamage, player);
                    player.playSound(player.getLocation(), Sound.ENCHANT_THORNS_HIT, 1.0f, 1.2f);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;

        ItemStack weapon = killer.getInventory().getItemInMainHand();

        // 吸血 (bloodsucking)
        BloodsuckingEnchant bloodsucking = (BloodsuckingEnchant) plugin.getRegistry().getEnchant("bloodsucking");
        if (bloodsucking != null && bloodsucking.isEnabled()) {
            int lvl = bloodsucking.getLevel(weapon);
            if (lvl > 0) {
                AttributeInstance maxHpAttr = event.getEntity().getAttribute(Attribute.MAX_HEALTH);
                double mobMaxHp = maxHpAttr != null ? maxHpAttr.getValue() : 20.0;
                double healAmount = mobMaxHp * bloodsucking.getHealRatio(lvl);

                AttributeInstance playerMaxHp = killer.getAttribute(Attribute.MAX_HEALTH);
                double maxPlayerHp = playerMaxHp != null ? playerMaxHp.getValue() : 20.0;

                killer.setHealth(Math.min(maxPlayerHp, killer.getHealth() + healAmount));
                killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_BURP, 0.6f, 1.4f);
                killer.getWorld().spawnParticle(Particle.HEART, killer.getLocation().add(0, 1.5, 0), 4, 0.3, 0.3, 0.3);
            }
        }

        // 精神感応 (telepathy - 討伐ドロップの回収)
        TelepathyEnchant telepathy = (TelepathyEnchant) plugin.getRegistry().getEnchant("telepathy");
        if (telepathy != null && telepathy.isEnabled() && telepathy.getLevel(weapon) > 0) {
            Iterator<ItemStack> it = event.getDrops().iterator();
            while (it.hasNext()) {
                ItemStack drop = it.next();
                HashMap<Integer, ItemStack> leftover = killer.getInventory().addItem(drop);
                if (leftover.isEmpty()) {
                    it.remove();
                }
            }
        }

        // 叡智 (experience_boost - モブ討伐経験値増加)
        ExperienceBoostEnchant expBoost = (ExperienceBoostEnchant) plugin.getRegistry().getEnchant("experience_boost");
        if (expBoost != null && expBoost.isEnabled()) {
            int lvl = expBoost.getLevel(weapon);
            if (lvl > 0 && event.getDroppedExp() > 0) {
                event.setDroppedExp((int) Math.round(event.getDroppedExp() * expBoost.getMultiplier(lvl)));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        SoulboundEnchant soulbound = (SoulboundEnchant) plugin.getRegistry().getEnchant("soulbound");
        if (soulbound == null || !soulbound.isEnabled()) return;

        List<ItemStack> keepItems = new ArrayList<>();
        Iterator<ItemStack> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            if (soulbound.getLevel(item) > 0) {
                keepItems.add(item);
                it.remove();
            }
        }

        if (!keepItems.isEmpty()) {
            event.getItemsToKeep().addAll(keepItems);
            player.sendMessage(ChatColor.GOLD + "[魂の誓約] " + keepItems.size() + " 個のアイテムが死後も保持されました。");
        }
    }

    // =========================================================================
    // 5. 射撃系 (auto_shot, burst, bomb_shot, poison_shot, frozen_shot, harpoon_shot)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack bow = event.getBow();
        if (bow == null || bow.getType().isAir()) return;

        // 5.0 自動装填 (auto_shot - クロスボウ再装填 & 仕様書準拠クールダウン: Lv1=1.0s, Lv2=0.5s)
        AutoShotEnchant autoShot = (AutoShotEnchant) plugin.getRegistry().getEnchant("auto_shot");
        if (autoShot != null && autoShot.isEnabled() && autoShot.getLevel(bow) > 0 && bow.getType() == Material.CROSSBOW) {
            int lvl = autoShot.getLevel(bow);
            long delayTicks = (lvl >= 2) ? 10L : 20L; // Lv1: 1秒 (20t), Lv2: 0.5秒 (10t)

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                ItemStack mainHand = player.getInventory().getItemInMainHand();
                ItemStack offHand = player.getInventory().getItemInOffHand();
                ItemStack crossbow = mainHand.getType() == Material.CROSSBOW ? mainHand : (offHand.getType() == Material.CROSSBOW ? offHand : null);
                if (crossbow == null) return;

                if (crossbow.getItemMeta() instanceof org.bukkit.inventory.meta.CrossbowMeta meta) {
                    if (!meta.getChargedProjectiles().isEmpty()) return;

                    ItemStack foundAmmo = null;
                    for (ItemStack item : player.getInventory().getContents()) {
                        if (item != null && (item.getType() == Material.ARROW || item.getType() == Material.SPECTRAL_ARROW ||
                                item.getType() == Material.TIPPED_ARROW || item.getType() == Material.FIREWORK_ROCKET)) {
                            foundAmmo = item;
                            break;
                        }
                    }

                    if (foundAmmo != null || player.getGameMode() == GameMode.CREATIVE) {
                        ItemStack chargedProj = (foundAmmo != null ? foundAmmo.clone() : new ItemStack(Material.ARROW));
                        chargedProj.setAmount(1);
                        List<ItemStack> projList = new ArrayList<>();
                        projList.add(chargedProj);
                        meta.setChargedProjectiles(projList);
                        crossbow.setItemMeta(meta);

                        if (foundAmmo != null && player.getGameMode() != GameMode.CREATIVE) {
                            foundAmmo.setAmount(foundAmmo.getAmount() - 1);
                        }
                        player.updateInventory();
                        player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 0.8f, 1.2f);
                    }
                }
            }, delayTicks);
        }

        // 5.1 ハープーンショット (harpoon_shot)
        HarpoonShotEnchant harpoon = (HarpoonShotEnchant) plugin.getRegistry().getEnchant("harpoon_shot");
        if (harpoon != null && harpoon.isEnabled() && harpoon.getLevel(bow) > 0) {
            if (event.getProjectile() instanceof AbstractArrow arrow) {
                arrow.setGravity(false);
                Vector vel = arrow.getVelocity().normalize().multiply(3.0);
                arrow.setVelocity(vel);
                activeHarpoonArrows.put(arrow.getUniqueId(), 3.0);
            }
        }

        // 5.2 ボムショット (bomb_shot)
        BombShotEnchant bomb = (BombShotEnchant) plugin.getRegistry().getEnchant("bomb_shot");
        if (bomb != null && bomb.isEnabled() && bomb.getLevel(bow) > 0) {
            event.getProjectile().setMetadata("eeb_bomb_shot", new FixedMetadataValue(plugin, 1));
        }

        // 5.3 ポイズンショット (poison_shot)
        PoisonShotEnchant poison = (PoisonShotEnchant) plugin.getRegistry().getEnchant("poison_shot");
        if (poison != null && poison.isEnabled()) {
            int lvl = poison.getLevel(bow);
            if (lvl > 0 && event.getProjectile() instanceof Arrow arrow) {
                arrow.setBasePotionType(lvl >= 2 ? PotionType.STRONG_POISON : PotionType.POISON);
            }
        }

        // 5.4 フローズンショット (frozen_shot)
        FrozenShotEnchant frozen = (FrozenShotEnchant) plugin.getRegistry().getEnchant("frozen_shot");
        if (frozen != null && frozen.isEnabled()) {
            int lvl = frozen.getLevel(bow);
            if (lvl > 0 && event.getProjectile() instanceof Arrow arrow) {
                arrow.setBasePotionType(lvl >= 2 ? PotionType.STRONG_SLOWNESS : PotionType.SLOWNESS);
                activeFrozenArrows.add(arrow.getUniqueId());
            }
        }

        // 5.5 バースト (burst)
        BurstEnchant burst = (BurstEnchant) plugin.getRegistry().getEnchant("burst");
        if (burst != null && burst.isEnabled()) {
            int lvl = burst.getLevel(bow);
            if (lvl > 0 && event.getProjectile() instanceof AbstractArrow baseArrow) {
                int count = lvl + 1;
                Vector baseVel = baseArrow.getVelocity().clone();
                Location loc = baseArrow.getLocation().clone();

                for (int i = 1; i < count; i++) {
                    long delay = i * 2L;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        Arrow extra = player.getWorld().spawnArrow(loc, baseVel, (float) baseVel.length(), 5.0f);
                        extra.setShooter(player);
                        extra.setDamage(baseArrow.getDamage());
                        extra.setCritical(baseArrow.isCritical());
                        extra.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                        player.playSound(loc, Sound.ENTITY_ARROW_SHOOT, 1.0f, 1.0f);
                    }, delay);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile proj = event.getEntity();
        activeHarpoonArrows.remove(proj.getUniqueId());
        activeFrozenArrows.remove(proj.getUniqueId());

        if (proj.hasMetadata("eeb_bomb_shot") || proj.hasMetadata("rppacks_bomb_shot")) {
            proj.removeMetadata("eeb_bomb_shot", plugin);
            Location loc = proj.getLocation();
            boolean breakBlocks = plugin.getConfigManager().getEnchantmentsConfig()
                    .getBoolean("enchantments.bomb_shot.break-blocks", false);
            loc.getWorld().createExplosion(loc, 2.0f, false, breakBlocks);
            proj.remove();
        }
    }

    // =========================================================================
    // 6. 防具・移動・バフ系 (agility, leaping, antigravity, anti_venom, night_vision)
    // =========================================================================
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        updatePlayerModifiers(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        removePlayerModifiers(event.getPlayer());
        lastMineClicks.remove(event.getPlayer().getUniqueId());
        processingPlayers.remove(event.getPlayer().getUniqueId());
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
        ItemStack boots = player.getInventory().getBoots();

        // 6.1 反重力 (antigravity - 落下ダメージの完全無効化)
        AntigravityEnchant antigravity = (AntigravityEnchant) plugin.getRegistry().getEnchant("antigravity");
        if (antigravity != null && antigravity.isEnabled() && antigravity.getLevel(boots) > 0) {
            if (player.getVelocity().getY() < 0) {
                player.setFallDistance(0.0f);
            }
        }
    }

    // 6.3 毒耐性 (anti_venom - 仕様書準拠: 80%短縮, 再生短縮副作用)
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (event.isCancelled()) return;
        if (event.getCause() == EntityPotionEffectEvent.Cause.PLUGIN) return;
        if (!(event.getEntity() instanceof Player player)) return;

        ItemStack chest = player.getInventory().getChestplate();
        AntiVenomEnchant antiVenom = (AntiVenomEnchant) plugin.getRegistry().getEnchant("anti_venom");
        if (antiVenom == null || !antiVenom.isEnabled() || antiVenom.getLevel(chest) <= 0) return;

        PotionEffect newEffect = event.getNewEffect();
        if (newEffect == null || newEffect.getDuration() == PotionEffect.INFINITE_DURATION || newEffect.getDuration() < 0) return;
        PotionEffectType type = newEffect.getType();

        double durationMult = 1.0;
        if (type == PotionEffectType.POISON || type == PotionEffectType.WITHER ||
                type == PotionEffectType.NAUSEA || type == PotionEffectType.SLOWNESS) {
            durationMult = 0.20; // 80% 短縮
        } else if (type == PotionEffectType.REGENERATION) {
            durationMult = 0.75; // 副作用: 再生効果 25% 短縮
        }

        if (durationMult < 1.0) {
            int newDuration = Math.max(1, (int) (newEffect.getDuration() * durationMult));
            PotionEffect modifiedEffect = new PotionEffect(type, newDuration, newEffect.getAmplifier(),
                    newEffect.isAmbient(), newEffect.hasParticles(), newEffect.hasIcon());
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    player.addPotionEffect(modifiedEffect);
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
                event.setDamage(event.getDamage() * 0.25);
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
            event.setAmount(event.getAmount() * 0.90);
        }
    }

    public void updatePlayerModifiers(Player player) {
        if (!player.isOnline()) return;

        ItemStack boots = player.getInventory().getBoots();
        ItemStack helmet = player.getInventory().getHelmet();
        ItemStack leggings = player.getInventory().getLeggings();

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
                gravAttr.addModifier(new AttributeModifier(ANTIGRAVITY_KEY, -0.055, AttributeModifier.Operation.ADD_NUMBER));
            }
        }

        // 暗視 (night_vision)
        NightVisionEnchant nightVision = (NightVisionEnchant) plugin.getRegistry().getEnchant("night_vision");
        if (nightVision != null && nightVision.isEnabled()) {
            if (nightVision.getLevel(helmet) > 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 400, 0, false, false, false));
            } else if (player.hasPotionEffect(PotionEffectType.NIGHT_VISION)) {
                PotionEffect current = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
                if (current != null && current.getDuration() <= 400) {
                    player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                }
            }
        }

        // 跳躍 (leaping - 暗視と同様の常時維持＆脱衣時即時解除)
        LeapingEnchant leaping = (LeapingEnchant) plugin.getRegistry().getEnchant("leaping");
        if (leaping != null && leaping.isEnabled()) {
            int lvl = Math.max(leaping.getLevel(leggings), leaping.getLevel(boots));
            if (lvl > 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 400, lvl - 1, false, false, false));
            } else if (player.hasPotionEffect(PotionEffectType.JUMP_BOOST)) {
                PotionEffect current = player.getPotionEffect(PotionEffectType.JUMP_BOOST);
                if (current != null && current.getDuration() <= 400) {
                    player.removePotionEffect(PotionEffectType.JUMP_BOOST);
                }
            }
        }
    }

    private void removePlayerModifiers(Player player) {
        AttributeInstance speedAttr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speedAttr != null) speedAttr.removeModifier(AGILITY_KEY);

        AttributeInstance gravAttr = player.getAttribute(Attribute.GRAVITY);
        if (gravAttr != null) gravAttr.removeModifier(ANTIGRAVITY_KEY);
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

    private void handleWideMining(Player player, ItemStack tool, Block center, WideMiningEnchant enchant) {
        boolean isPick = tool.getType().name().endsWith("_PICKAXE");
        boolean isShovel = tool.getType().name().endsWith("_SHOVEL");

        BlockFace face = resolveMiningFace(player, center, lastMineClicks);
        List<Block> blocksToMine = resolveMiningBlocks(center, face);

        processingPlayers.add(player.getUniqueId());
        try {
            for (Block target : blocksToMine) {
                if (target.getLocation().equals(center.getLocation())) continue;

                if (isPick && enchant.isPickaxeTarget(target.getType())) {
                    if (ProtectionHook.canBreak(plugin, player, target)) {
                        target.breakNaturally(tool);
                        if (consumeToolDurability(player, tool)) break;
                    }
                } else if (isShovel && enchant.isShovelTarget(target.getType())) {
                    if (ProtectionHook.canBreak(plugin, player, target)) {
                        target.breakNaturally(tool);
                        if (consumeToolDurability(player, tool)) break;
                    }
                }
            }
        } finally {
            processingPlayers.remove(player.getUniqueId());
            lastMineClicks.remove(player.getUniqueId());
        }
    }

    private void handleWideHarvesting(Player player, ItemStack tool, Block center, WideHarvestingEnchant enchant) {
        AutoPlantEnchant autoPlant = (AutoPlantEnchant) plugin.getRegistry().getEnchant("auto_plant");
        boolean hasAutoPlant = autoPlant != null && autoPlant.isEnabled() && autoPlant.getLevel(tool) > 0;

        processingPlayers.add(player.getUniqueId());
        try {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    Block target = center.getRelative(dx, 0, dz);
                    if (enchant.isCrop(target.getType()) && target.getBlockData() instanceof Ageable ageable) {
                        if (ageable.getAge() >= ageable.getMaximumAge()) {
                            if (ProtectionHook.canBreak(plugin, player, target)) {
                                Material cropType = target.getType();
                                target.breakNaturally(tool);
                                if (hasAutoPlant) {
                                    Bukkit.getScheduler().runTask(plugin, () -> {
                                        Block below = target.getRelative(BlockFace.DOWN);
                                        if (below.getType() == Material.FARMLAND || below.getType() == Material.SOUL_SAND) {
                                            target.setType(cropType);
                                            if (target.getBlockData() instanceof Ageable newAgeable) {
                                                newAgeable.setAge(0);
                                                target.setBlockData(newAgeable);
                                            }
                                        }
                                    });
                                }
                                if (consumeToolDurability(player, tool)) break;
                            }
                        }
                    }
                }
            }
        } finally {
            processingPlayers.remove(player.getUniqueId());
        }
    }

    private void handleWideMowing(Player player, ItemStack tool, Block center) {
        processingPlayers.add(player.getUniqueId());
        try {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block target = center.getRelative(dx, dy, dz);
                        if (WideMowingEnchant.MOWABLE.contains(target.getType())) {
                            if (ProtectionHook.canBreak(plugin, player, target)) {
                                target.breakNaturally(tool);
                                if (consumeToolDurability(player, tool)) return;
                            }
                        }
                    }
                }
            }
        } finally {
            processingPlayers.remove(player.getUniqueId());
        }
    }

    private void handleLumberjack(Player player, ItemStack axe, Block startLog, LumberjackEnchant enchant) {
        processingPlayers.add(player.getUniqueId());
        List<Block> logs = new ArrayList<>();
        List<Block> leaves = new ArrayList<>();
        Queue<Block> queue = new ArrayDeque<>();
        Set<Block> visited = new HashSet<>();

        queue.add(startLog);
        visited.add(startLog);

        int maxLogs = plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments.lumberjack.max-logs", 250);

        while (!queue.isEmpty() && logs.size() < maxLogs) {
            Block curr = queue.poll();
            if (enchant.isLog(curr.getType())) {
                logs.add(curr);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            Block neighbor = curr.getRelative(dx, dy, dz);
                            if (!visited.contains(neighbor)) {
                                visited.add(neighbor);
                                if (enchant.isLog(neighbor.getType())) {
                                    queue.add(neighbor);
                                } else if (LumberjackEnchant.LEAF_MATERIALS.contains(neighbor.getType())) {
                                    leaves.add(neighbor);
                                }
                            }
                        }
                    }
                }
            }
        }

        new BukkitRunnable() {
            int logIdx = 0;
            int leafIdx = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    processingPlayers.remove(player.getUniqueId());
                    cancel();
                    return;
                }

                long startTime = System.nanoTime();
                long limitNanos = 1_000_000L; // 1tick 1ms 制限

                // 1. 原木の破壊処理 (1ms タイムバジェット & 耐久値減少)
                while (logIdx < logs.size()) {
                    if (System.nanoTime() - startTime >= limitNanos) {
                        return; // 1ms到達のため次tickへ繰り越し
                    }
                    Block b = logs.get(logIdx++);
                    if (enchant.isLog(b.getType()) && ProtectionHook.canBreak(plugin, player, b)) {
                        b.breakNaturally(axe);
                        if (consumeToolDurability(player, axe)) {
                            processingPlayers.remove(player.getUniqueId());
                            cancel();
                            return;
                        }
                    }
                }

                // 2. 葉の破壊処理 (1ms タイムバジェット)
                while (leafIdx < leaves.size()) {
                    if (System.nanoTime() - startTime >= limitNanos) {
                        return; // 1ms到達のため次tickへ繰り越し
                    }
                    Block b = leaves.get(leafIdx++);
                    if (LumberjackEnchant.LEAF_MATERIALS.contains(b.getType()) && ProtectionHook.canBreak(plugin, player, b)) {
                        b.breakNaturally();
                    }
                }

                // 全ブロック処理完了
                if (logIdx >= logs.size() && leafIdx >= leaves.size()) {
                    processingPlayers.remove(player.getUniqueId());
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /**
     * 範囲系スキル発動時のツール耐久値消費 (耐久力エンチャント判定付き)
     */
    private boolean consumeToolDurability(Player player, ItemStack tool) {
        if (player.getGameMode() == GameMode.CREATIVE) return false;
        if (tool == null || !tool.hasItemMeta()) return false;
        ItemMeta meta = tool.getItemMeta();
        if (!(meta instanceof org.bukkit.inventory.meta.Damageable damageable)) return false;

        // 耐久力 (Unbreaking) エンチャントの確率判定
        if (meta.hasEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING)) {
            int unbreakingLevel = meta.getEnchantLevel(org.bukkit.enchantments.Enchantment.UNBREAKING);
            if (ThreadLocalRandom.current().nextDouble() < ((double) unbreakingLevel / (unbreakingLevel + 1))) {
                return false; // 耐久値減少を回避
            }
        }

        int maxDur = tool.getType().getMaxDurability();
        int currentDamage = damageable.getDamage() + 1;
        damageable.setDamage(currentDamage);
        tool.setItemMeta(damageable);

        if (currentDamage >= maxDur) {
            player.getInventory().setItemInMainHand(null);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
            return true; // ツール破損
        }
        return false;
    }
}
