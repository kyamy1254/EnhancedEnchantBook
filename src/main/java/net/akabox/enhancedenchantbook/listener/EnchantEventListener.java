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
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitRunnable;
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
    // 2. ブロック破壊系 (採掘・林業・農業・精錬・テレポート)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (processingPlayers.contains(player.getUniqueId())) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType().isAir()) return;

        Block block = event.getBlock();
        Material blockType = block.getType();

        // 2.1 一括伐採 (lumberjack)
        LumberjackEnchant lumberjack = (LumberjackEnchant) plugin.getRegistry().getEnchant("lumberjack");
        if (lumberjack != null && lumberjack.isEnabled() && lumberjack.getLevel(tool) > 0 && lumberjack.isLog(blockType)) {
            handleLumberjack(player, tool, block, lumberjack);
            return;
        }

        // 2.2 採掘範囲 (wide_mining)
        WideMiningEnchant wideMining = (WideMiningEnchant) plugin.getRegistry().getEnchant("wide_mining");
        if (wideMining != null && wideMining.isEnabled() && wideMining.getLevel(tool) > 0) {
            handleWideMining(player, tool, block, wideMining);
        }

        // 2.3 収穫範囲 (wide_harvesting)
        WideHarvestingEnchant wideHarvesting = (WideHarvestingEnchant) plugin.getRegistry().getEnchant("wide_harvesting");
        if (wideHarvesting != null && wideHarvesting.isEnabled() && wideHarvesting.getLevel(tool) > 0 && wideHarvesting.isCrop(blockType)) {
            handleWideHarvesting(player, tool, block, wideHarvesting);
        }

        // 2.4 種蒔き効率 (auto_plant)
        AutoPlantEnchant autoPlant = (AutoPlantEnchant) plugin.getRegistry().getEnchant("auto_plant");
        if (autoPlant != null && autoPlant.isEnabled() && autoPlant.getLevel(tool) > 0 && block.getBlockData() instanceof Ageable ageable) {
            if (ageable.getAge() >= ageable.getMaximumAge()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (block.getType().isAir() || block.getType() == Material.WATER) {
                        block.setType(blockType);
                    }
                });
            }
        }

        // 2.5 草刈特効 (wide_mowing)
        WideMowingEnchant wideMowing = (WideMowingEnchant) plugin.getRegistry().getEnchant("wide_mowing");
        if (wideMowing != null && wideMowing.isEnabled() && wideMowing.getLevel(tool) > 0 && wideMowing.isMowable(blockType)) {
            handleWideMowing(player, tool, block);
        }

        // 2.6 叡智 (experience_boost - 経験値増加)
        ExperienceBoostEnchant expBoost = (ExperienceBoostEnchant) plugin.getRegistry().getEnchant("experience_boost");
        if (expBoost != null && expBoost.isEnabled()) {
            int lvl = expBoost.getLevel(tool);
            if (lvl > 0 && event.getExpToDrop() > 0) {
                event.setExpToDrop((int) Math.round(event.getExpToDrop() * expBoost.getMultiplier(lvl)));
            }
        }
    }

    // =========================================================================
    // 3. 耕起 (wide_plowing)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null) return;

        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool.getType().isAir()) return;

        WidePlowingEnchant widePlowing = (WidePlowingEnchant) plugin.getRegistry().getEnchant("wide_plowing");
        if (widePlowing != null && widePlowing.isEnabled() && widePlowing.getLevel(tool) > 0 && widePlowing.isTillable(block.getType())) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Block target = block.getRelative(dx, 0, dz);
                    Block above = target.getRelative(0, 1, 0);
                    if (widePlowing.isTillable(target.getType()) && (above.getType().isAir() || above.getType() == Material.SHORT_GRASS)) {
                        if (ProtectionHook.canBreak(plugin, player, target)) {
                            target.setType(Material.FARMLAND);
                            if (above.getType() == Material.SHORT_GRASS) above.setType(Material.AIR);
                        }
                    }
                }
            }
            player.playSound(block.getLocation(), Sound.ITEM_HOE_TILL, 1.0f, 1.0f);
        }
    }

    // =========================================================================
    // 4. 近接戦闘・防御 (bloodsucking, shield_of_thorn, deflection, soulbound)
    // =========================================================================
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        // 4.1 偏向 (deflection)
        if (event.getEntity() instanceof Player player && event.getDamager() instanceof Projectile projectile) {
            ItemStack chest = player.getInventory().getChestplate();
            DeflectionEnchant deflection = (DeflectionEnchant) plugin.getRegistry().getEnchant("deflection");
            if (deflection != null && deflection.isEnabled()) {
                int lvl = deflection.getLevel(chest);
                if (lvl > 0 && ThreadLocalRandom.current().nextDouble() <= deflection.getDeflectChance(lvl)) {
                    event.setCancelled(true);
                    player.playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.5f);
                    player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 15, 0.3, 0.3, 0.3, 0.1);

                    // 反射カウンター矢の射出
                    Vector dir = player.getEyeLocation().getDirection().normalize().multiply(3.0);
                    Arrow counterArrow = player.getWorld().spawnArrow(player.getEyeLocation().add(dir.clone().normalize()), dir, 3.0f, 0.0f);
                    counterArrow.setShooter(player);
                    counterArrow.setCritical(true);
                    counterArrow.setDamage(8.0);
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

        // 5.0 自動装填 (auto_shot - クロスボウ即座再装填)
        AutoShotEnchant autoShot = (AutoShotEnchant) plugin.getRegistry().getEnchant("auto_shot");
        if (autoShot != null && autoShot.isEnabled() && autoShot.getLevel(bow) > 0 && bow.getType() == Material.CROSSBOW) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                ItemStack held = player.getInventory().getItemInMainHand();
                if (held.getType() != Material.CROSSBOW) {
                    held = player.getInventory().getItemInOffHand();
                }
                if (held.getType() == Material.CROSSBOW && held.getItemMeta() instanceof org.bukkit.inventory.meta.CrossbowMeta meta) {
                    for (ItemStack item : player.getInventory().getContents()) {
                        if (item != null && (item.getType() == Material.ARROW || item.getType() == Material.SPECTRAL_ARROW ||
                                item.getType() == Material.TIPPED_ARROW || item.getType() == Material.FIREWORK_ROCKET)) {
                            ItemStack proj = item.clone();
                            proj.setAmount(1);
                            meta.addChargedProjectile(proj);
                            held.setItemMeta(meta);
                            if (player.getGameMode() != GameMode.CREATIVE) {
                                item.setAmount(item.getAmount() - 1);
                            }
                            player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 0.8f, 1.2f);
                            break;
                        }
                    }
                }
            });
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
    // 6. 防具・移動・バフ系 (agility, leaping, antigravity, anti_venom, night_vision, water_walker)
    // =========================================================================
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        updatePlayerModifiers(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        removePlayerModifiers(event.getPlayer());
    }

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> updatePlayerModifiers(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        ItemStack boots = player.getInventory().getBoots();

        // 6.1 水面歩行 (water_walker)
        WaterWalkerEnchant waterWalker = (WaterWalkerEnchant) plugin.getRegistry().getEnchant("water_walker");
        if (waterWalker != null && waterWalker.isEnabled() && waterWalker.getLevel(boots) > 0) {
            if (!player.isSneaking() && !player.isFlying()) {
                Location to = event.getTo();
                Block feetBlock = to.getBlock();
                Block belowBlock = feetBlock.getRelative(BlockFace.DOWN);

                // 水面に接しているか足元が水の場合
                if (feetBlock.getType() == Material.WATER) {
                    double targetY = feetBlock.getY() + 1.0;
                    if (to.getY() < targetY + 0.1 && to.getY() >= targetY - 0.7) {
                        Location adjusted = to.clone();
                        adjusted.setY(targetY);
                        event.setTo(adjusted);

                        Vector vel = player.getVelocity();
                        if (vel.getY() < 0) {
                            vel.setY(0);
                            player.setVelocity(vel);
                        }
                        player.setFallDistance(0);

                        if (event.getFrom().getX() != to.getX() || event.getFrom().getZ() != to.getZ()) {
                            player.getWorld().spawnParticle(Particle.SPLASH, adjusted, 3, 0.2, 0.0, 0.2, 0.1);
                        }
                    }
                } else if (belowBlock.getType() == Material.WATER && feetBlock.getType().isAir()) {
                    double targetY = belowBlock.getY() + 1.0;
                    if (to.getY() <= targetY + 0.05 && to.getY() >= targetY - 0.2) {
                        Vector vel = player.getVelocity();
                        if (vel.getY() < 0) {
                            vel.setY(0);
                            player.setVelocity(vel);
                        }
                        player.setFallDistance(0);

                        if (event.getFrom().getX() != to.getX() || event.getFrom().getZ() != to.getZ()) {
                            player.getWorld().spawnParticle(Particle.SPLASH, to.clone().add(0, 0.05, 0), 2, 0.1, 0.0, 0.1, 0.05);
                        }
                    }
                }
            }
        }

        // 6.2 反重力落下リセット (antigravity)
        AntigravityEnchant antigravity = (AntigravityEnchant) plugin.getRegistry().getEnchant("antigravity");
        if (antigravity != null && antigravity.isEnabled() && antigravity.getLevel(boots) > 0) {
            if (player.getVelocity().getY() < 0) {
                player.setFallDistance(0.0f);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack chest = player.getInventory().getChestplate();

        AntiVenomEnchant antiVenom = (AntiVenomEnchant) plugin.getRegistry().getEnchant("anti_venom");
        if (antiVenom != null && antiVenom.isEnabled() && antiVenom.getLevel(chest) > 0) {
            PotionEffect newEffect = event.getNewEffect();
            if (newEffect != null) {
                PotionEffectType type = newEffect.getType();
                if (type == PotionEffectType.POISON || type == PotionEffectType.WITHER ||
                        type == PotionEffectType.NAUSEA || type == PotionEffectType.SLOWNESS) {
                    int duration = (int) (newEffect.getDuration() * 0.20);
                    event.setCancelled(true);
                    player.addPotionEffect(new PotionEffect(type, duration, newEffect.getAmplifier(), newEffect.isAmbient(), newEffect.hasParticles()));
                }
            }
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

        // 跳躍 (leaping)
        LeapingEnchant leaping = (LeapingEnchant) plugin.getRegistry().getEnchant("leaping");
        if (leaping != null && leaping.isEnabled()) {
            int lvl = Math.max(leaping.getLevel(leggings), leaping.getLevel(boots));
            if (lvl > 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 400, lvl - 1, false, false, false));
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
    // ヘルパー: 採掘・伐採・草刈
    // =========================================================================
    private void handleWideMining(Player player, ItemStack tool, Block center, WideMiningEnchant enchant) {
        boolean isPick = tool.getType().name().endsWith("_PICKAXE");
        boolean isShovel = tool.getType().name().endsWith("_SHOVEL");

        processingPlayers.add(player.getUniqueId());
        try {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block target = center.getRelative(dx, dy, dz);
                        Material mat = target.getType();

                        if ((isPick && enchant.isPickaxeTarget(mat)) || (isShovel && enchant.isShovelTarget(mat))) {
                            if (ProtectionHook.canBreak(plugin, player, target)) {
                                target.breakNaturally(tool);
                            }
                        }
                    }
                }
            }
        } finally {
            processingPlayers.remove(player.getUniqueId());
        }
    }

    private void handleWideHarvesting(Player player, ItemStack tool, Block center, WideHarvestingEnchant enchant) {
        processingPlayers.add(player.getUniqueId());
        try {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    Block target = center.getRelative(dx, 0, dz);
                    if (enchant.isCrop(target.getType()) && target.getBlockData() instanceof Ageable ageable) {
                        if (ageable.getAge() >= ageable.getMaximumAge()) {
                            if (ProtectionHook.canBreak(plugin, player, target)) {
                                target.breakNaturally(tool);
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

                int processed = 0;
                while (logIdx < logs.size() && processed < 10) {
                    Block log = logs.get(logIdx++);
                    if (ProtectionHook.canBreak(plugin, player, log)) {
                        log.breakNaturally(axe);
                        processed++;
                    }
                }

                while (leafIdx < leaves.size() && processed < 20) {
                    Block leaf = leaves.get(leafIdx++);
                    if (ProtectionHook.canBreak(plugin, player, leaf)) {
                        leaf.breakNaturally(axe);
                        processed++;
                    }
                }

                if (logIdx >= logs.size() && leafIdx >= leaves.size()) {
                    processingPlayers.remove(player.getUniqueId());
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }
}
