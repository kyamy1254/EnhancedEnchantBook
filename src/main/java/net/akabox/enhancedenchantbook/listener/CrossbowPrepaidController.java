package net.akabox.enhancedenchantbook.listener;

import io.papermc.paper.event.entity.EntityLoadCrossbowEvent;
import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.BurstEnchant;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.OverloadEnchant;
import net.akabox.enhancedenchantbook.util.ToolIdentity;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * クロスボウの装填時一括先払い消費（オーバーロード / バースト）と
 * オーバーロードのガトリング連射・中断時残弾返却を管理するコントローラ。
 */
public final class CrossbowPrepaidController implements Listener {

    private record VanillaAmmoChoice(int slot, ItemStack sample) {}

    private final EnhancedEnchantBookPlugin plugin;
    private final BurstBudget burstBudget;
    private final ProjectileDamage projectileDamage;
    private final RapidArrows rapidArrows;
    private final CrossbowAmmoStorage storage;
    private final Map<UUID, OverloadSession> overloadSessions = new HashMap<>();

    public CrossbowPrepaidController(EnhancedEnchantBookPlugin plugin,
                                     BurstBudget burstBudget,
                                     ProjectileDamage projectileDamage,
                                     RapidArrows rapidArrows) {
        this.plugin = plugin;
        this.burstBudget = burstBudget;
        this.projectileDamage = projectileDamage;
        this.rapidArrows = rapidArrows;
        this.storage = new CrossbowAmmoStorage(plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public CrossbowAmmoStorage getStorage() {
        return storage;
    }

    private FileConfiguration settings() {
        return plugin.getConfigManager().getEnchantmentsConfig();
    }

    private boolean soundsEnabled(String enchant) {
        return plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)
                && settings().getBoolean("enchantments." + enchant + ".sound", true);
    }

    private boolean particlesEnabled(String enchant) {
        return plugin.getConfigManager().getConfig().getBoolean("effects.particles", true)
                && settings().getBoolean("enchantments." + enchant + ".particle-effect", true);
    }

    private static boolean wouldBreakTool(ItemStack weapon) {
        if (weapon == null || !(weapon.getItemMeta() instanceof Damageable damage) || damage.isUnbreakable()) {
            return false;
        }
        int max = damage.hasMaxDamage() ? damage.getMaxDamage() : weapon.getType().getMaxDurability();
        return max > 0 && damage.getDamage() + 1 >= max;
    }

    private static void sendActionBar(Player player, String rawLegacy) {
        if (player == null || rawLegacy == null) {
            return;
        }
        player.sendActionBar(LegacyComponentSerializer.legacyAmpersand().deserialize(rawLegacy));
    }

    /** クロスボウ装填完了時にオーバーロードおよびバーストの追加弾薬を一括先払い消費する。 */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLoadCrossbow(EntityLoadCrossbowEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        ItemStack crossbow = event.getCrossbow();
        if (crossbow.getType() != Material.CROSSBOW) {
            return;
        }

        VanillaAmmoChoice choice = findVanillaLoadAmmo(player, event.shouldConsumeItem());
        OverloadEnchant overload = (OverloadEnchant) plugin.getRegistry().getEnchant("overload");
        if (overload != null && overload.isEnabled() && overload.getLevel(crossbow) > 0) {
            handleOverloadLoad(event, player, crossbow, overload, choice);
            return;
        }

        BurstEnchant burst = (BurstEnchant) plugin.getRegistry().getEnchant("burst");
        if (burst != null && burst.isEnabled() && burst.getLevel(crossbow) > 0) {
            handleBurstLoad(event, player, crossbow, burst, choice);
        }
    }

    private void handleOverloadLoad(EntityLoadCrossbowEvent event, Player player, ItemStack crossbow,
                                    OverloadEnchant overload, VanillaAmmoChoice choice) {
        if (choice == null) {
            return;
        }
        ItemStack ammoSample = choice.sample();
        if (!CrossbowAmmoStorage.isArrowAmmo(ammoSample.getType())) {
            event.setCancelled(true);
            sendActionBar(player, plugin.getConfigManager().getMessage("overload-no-firework"));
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
            extra = BurstBudget.consumeMatchingAmmoReservingSlot(
                    player.getInventory(), ammoSample, want, choice.slot());
        }

        String loadToken = UUID.randomUUID().toString();
        ItemMeta meta = crossbow.getItemMeta();
        if (meta != null) {
            storage.writePrepaidOverload(meta, extra, ammoSample, loadToken, paidWithAmmo);
            crossbow.setItemMeta(meta);
        }
        ToolIdentity.identify(crossbow);

        if (extra > 0) {
            schedulePrepaidSync(event, player, loadToken,
                    live -> {
                        CrossbowAmmoStorage.OverloadPayload existing = storage.readPrepaidOverload(live);
                        return existing == null ? null : existing.token();
                    },
                    metaToWrite -> storage.writePrepaidOverload(metaToWrite, extra, ammoSample, loadToken, paidWithAmmo));
        }

        String loadedMsg = plugin.getConfigManager().getMessage("overload-loaded")
                .replace("{count}", Integer.toString(1 + extra));
        sendActionBar(player, loadedMsg);
    }

    private void handleBurstLoad(EntityLoadCrossbowEvent event, Player player, ItemStack crossbow,
                                 BurstEnchant burst, VanillaAmmoChoice choice) {
        int lvl = Math.min(3, burst.getLevel(crossbow));
        int extraAmmoPerVolley = Math.max(0, settings().getInt("enchantments.burst.extra-ammo-per-volley", 1));
        boolean paidWithAmmo = player.getGameMode() != GameMode.CREATIVE
                && event.shouldConsumeItem() && extraAmmoPerVolley > 0;
        int prepaidVolleys;
        if (!paidWithAmmo) {
            prepaidVolleys = lvl;
        } else if (choice == null) {
            prepaidVolleys = 0;
        } else {
            int total = BurstBudget.countMatchingAmmo(player.getInventory(), choice.sample());
            CrossbowAmmoStorage.BurstPlan plan = CrossbowAmmoStorage.computeBurstTake(
                    total, 1, lvl, extraAmmoPerVolley);
            int taken = BurstBudget.consumeMatchingAmmoReservingSlot(
                    player.getInventory(), choice.sample(), plan.extraAmmoToConsume(), choice.slot());
            prepaidVolleys = Math.min(lvl, taken / extraAmmoPerVolley);
        }

        String loadToken = UUID.randomUUID().toString();
        ItemMeta meta = crossbow.getItemMeta();
        if (meta != null) {
            storage.writePrepaidBurst(meta, prepaidVolleys, loadToken, paidWithAmmo);
            crossbow.setItemMeta(meta);
        }
        ToolIdentity.identify(crossbow);

        if (prepaidVolleys > 0) {
            schedulePrepaidSync(event, player, loadToken,
                    live -> {
                        CrossbowAmmoStorage.BurstTicket existing = storage.readPrepaidBurst(live);
                        return existing == null ? null : existing.token();
                    },
                    metaToWrite -> storage.writePrepaidBurst(metaToWrite, prepaidVolleys, loadToken, paidWithAmmo));
        }
    }

    /** Paper のイベント引数がコピーの場合に備え、次tickで手持ち装填済みクロスボウのPDC/IDを同期する。 */
    private void schedulePrepaidSync(EntityLoadCrossbowEvent event, Player player, String loadToken,
                                     Function<ItemStack, String> tokenReader, Consumer<ItemMeta> metaWriter) {
        EquipmentSlot loadHand = event.getHand();
        int loadedSlot = player.getInventory().getHeldItemSlot();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) {
                return;
            }
            if (loadHand == EquipmentSlot.HAND && player.getInventory().getHeldItemSlot() != loadedSlot) {
                return;
            }
            ItemStack live = loadHand == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
            if (live.getType() != Material.CROSSBOW || !(live.getItemMeta() instanceof CrossbowMeta liveMeta)
                    || !liveMeta.hasChargedProjectiles()) {
                return;
            }
            ToolIdentity.identify(live);
            String existingToken = tokenReader.apply(live);
            if (!loadToken.equals(existingToken)) {
                ItemMeta refreshed = live.getItemMeta();
                if (refreshed != null) {
                    metaWriter.accept(refreshed);
                    live.setItemMeta(refreshed);
                }
            }
        });
    }

    private static VanillaAmmoChoice findVanillaLoadAmmo(Player player, boolean consumeItem) {
        ItemStack offhand = player.getInventory().getItemInOffHand();
        ItemStack mainhand = player.getInventory().getItemInMainHand();
        int heldSlot = player.getInventory().getHeldItemSlot();
        ItemStack[] content = player.getInventory().getStorageContents();
        Material[] types = new Material[content.length];
        int[] amounts = new int[content.length];
        for (int i = 0; i < content.length; i++) {
            ItemStack item = content[i];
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
            return (!consumeItem || player.getGameMode() == GameMode.CREATIVE)
                    ? new VanillaAmmoChoice(-1, new ItemStack(Material.ARROW))
                    : null;
        }
        ItemStack found = player.getInventory().getItem(slot);
        return found == null ? null : new VanillaAmmoChoice(slot, found.asOne());
    }

    /** オーバーロード連射タスクを開始する。 */
    public void startOverloadBarrage(Player player, ItemStack weapon, EquipmentSlot hand, OverloadEnchant enchant,
                                     CrossbowAmmoStorage.OverloadPayload payload, AbstractArrow firstArrow) {
        stopOverload(player, true, false);
        OverloadSession session = new OverloadSession(player, weapon, hand, enchant, payload, firstArrow);
        overloadSessions.put(player.getUniqueId(), session);
        session.runTaskTimer(plugin, enchant.getIntervalTicks(), enchant.getIntervalTicks());
    }

    public void stopOverload(Player player, boolean refund, boolean notify) {
        OverloadSession session = overloadSessions.get(player.getUniqueId());
        if (session != null) {
            session.stop(refund, notify);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeldChange(PlayerItemHeldEvent event) {
        OverloadSession overload = overloadSessions.get(event.getPlayer().getUniqueId());
        if (overload != null && overload.hand == EquipmentSlot.HAND && event.getNewSlot() != overload.slot) {
            overload.stop(true, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHandSwap(PlayerSwapHandItemsEvent event) {
        stopOverload(event.getPlayer(), true, true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stopOverload(event.getPlayer(), true, false);
    }

    public void shutdown() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            stopOverload(player, true, false);
        }
        for (OverloadSession dangling : List.copyOf(overloadSessions.values())) {
            dangling.stop(false, false);
        }
        overloadSessions.clear();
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
            if (settled) {
                return;
            }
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
                if (needsDurabilityNow && toolProtection && wouldBreakTool(current)) {
                    sendActionBar(player, plugin.getConfigManager().getMessage("grappler-protection"));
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
                    if (basePotion != null) {
                        arrow.setBasePotionType(basePotion);
                    }
                    for (PotionEffect effect : customEffects) {
                        arrow.addCustomEffect(effect, true);
                    }
                }
                if (extra instanceof SpectralArrow sp) {
                    sp.setGlowingTicks(glowingTicks);
                }
                extra.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                extra.setMetadata("eeb_rapid_shot", new FixedMetadataValue(plugin, true));
                projectileDamage.burst(extra, pveMult, pvpMult);
                final AbstractArrow spawned = extra;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (spawned.isValid()) {
                        spawned.remove();
                    }
                }, lifetimeTicks);

                firedAny = true;
                firedCount++;
                remaining--;
                if (needsDurabilityNow) {
                    player.damageItemStack(hand, 1);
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
                if (soundsEnabled("overload")) {
                    player.playSound(spawnBase, Sound.ITEM_CROSSBOW_SHOOT, 0.75f,
                            0.95f + (float) (ThreadLocalRandom.current().nextDouble() * 0.25));
                }
                if (particlesEnabled("overload")) {
                    Location muzzle = spawnBase.clone().add(direction.clone().multiply(0.9));
                    world.spawnParticle(Particle.CRIT, muzzle, 3, 0.1, 0.1, 0.1, 0.05);
                }
            }
            if (remaining <= 0) {
                stop(false, false);
            }
        }

        void stop(boolean refund, boolean notify) {
            if (settled) {
                return;
            }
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
        if (amount <= 0 || !paidWithAmmo || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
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
            sendActionBar(player, msg);
        }
    }
}
