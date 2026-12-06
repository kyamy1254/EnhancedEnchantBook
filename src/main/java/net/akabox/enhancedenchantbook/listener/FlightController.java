package net.akabox.enhancedenchantbook.listener;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.FlightEnchant;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 飛行 (flight): ミシックのブーツ装備中のクリエイティブ飛行許可、耐久・空腹消費、低耐久保護を管理するコントローラ
 */
public final class FlightController implements Listener {

    private static final long SAFE_LANDING_MS = 10_000L;

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID, FlightState> activeFlights = new HashMap<>();
    private final Map<UUID, GrapplerController.FallProtection> safeLandingProtections = new HashMap<>();
    private final BukkitTask ticker;

    private static final class FlightState {
        final float previousFlySpeed;
        int flyingTicks;

        FlightState(float previousFlySpeed) {
            this.previousFlySpeed = previousFlySpeed;
        }
    }

    public FlightController(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        this.ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    /** 指定ゲームモード・ブーツ装着有無・低耐久状態から飛行を継続できるか判定する。 */
    public static boolean canSustainFlight(GameMode mode, boolean hasBoots, boolean lowDurability) {
        return mode != null && mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR
                && hasBoots && !lowDurability;
    }

    /** 飛行tick累積値が消費間隔に達したか判定する。 */
    public static boolean shouldConsumeInterval(int flyingTicks, int intervalTicks) {
        return intervalTicks > 0 && flyingTicks >= intervalTicks;
    }

    private boolean soundsEnabled() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.flight.sound", true);
    }

    private boolean particlesEnabled() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.particles", true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.flight.particle-effect", true);
    }

    private FlightEnchant getEnchant() {
        return plugin.getRegistry() != null
                ? (FlightEnchant) plugin.getRegistry().getEnchant("flight")
                : null;
    }

    private void tick() {
        long now = System.currentTimeMillis();
        updateSafeLandings(now);
        FlightEnchant flight = getEnchant();

        for (Player player : Bukkit.getOnlinePlayers()) {
            evaluatePlayer(player, flight, now);
        }
    }

    private void updateSafeLandings(long now) {
        if (safeLandingProtections.isEmpty()) {
            return;
        }
        var it = safeLandingProtections.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            boolean inSafeMedium = p.isInWater() || p.isClimbing() || p.isFlying();
            if (entry.getValue().shouldClear(p.isOnGround(), inSafeMedium, now)) {
                it.remove();
            }
        }
    }

    private void evaluatePlayer(Player player, FlightEnchant flight, long now) {
        UUID uuid = player.getUniqueId();
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            // クリエイティブ・スペクテイターの飛行権限には一切干渉しない
            activeFlights.remove(uuid);
            return;
        }

        if (flight == null || !flight.isEnabled() || player.isDead()) {
            disableManagedFlight(player, false, now);
            return;
        }

        ItemStack boots = player.getInventory().getBoots();
        boolean hasBoots = boots != null && boots.getType() != Material.AIR
                && flight.canEnchantItem(boots) && flight.getLevel(boots) > 0;
        int cost = flight.getDurabilityCost();
        boolean lowDurability = hasBoots && flight.isToolProtectionEnabled()
                && GrapplerController.wouldBreakTool(boots, Math.max(1, cost));

        if (!canSustainFlight(mode, hasBoots, lowDurability)) {
            disableManagedFlight(player, lowDurability && !player.isOnGround(), now);
            return;
        }

        FlightState state = activeFlights.get(uuid);
        if (state == null) {
            if (player.getAllowFlight()) {
                // 他プラグイン等による既存飛行許可がある場合は管理対象にしない
                return;
            }
            state = new FlightState(player.getFlySpeed());
            activeFlights.put(uuid, state);
            player.setAllowFlight(true);
            player.setFlySpeed(flight.getFlySpeed());
            return;
        }

        if (!player.getAllowFlight()) {
            player.setAllowFlight(true);
        }
        float targetSpeed = flight.getFlySpeed();
        if (Math.abs(player.getFlySpeed() - targetSpeed) > 1e-5f) {
            player.setFlySpeed(targetSpeed);
        }

        if (!player.isFlying()) {
            return;
        }

        state.flyingTicks += 2;
        if (particlesEnabled() && state.flyingTicks % 6 == 0) {
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(0.0, 0.05, 0.0),
                    1, 0.15, 0.02, 0.15, 0.0);
        }

        int interval = flight.getDurabilityIntervalTicks();
        if (!shouldConsumeInterval(state.flyingTicks, interval)) {
            return;
        }
        state.flyingTicks -= interval;

        float exhaustion = flight.getExhaustionPerInterval();
        if (exhaustion > 0.0f) {
            player.setExhaustion(player.getExhaustion() + exhaustion);
        }
        if (cost > 0) {
            player.damageItemStack(EquipmentSlot.FEET, cost);
        }

        ItemStack updatedBoots = player.getInventory().getBoots();
        boolean stillSafe = updatedBoots != null && !updatedBoots.getType().isAir()
                && flight.getLevel(updatedBoots) > 0
                && (!flight.isToolProtectionEnabled()
                || !GrapplerController.wouldBreakTool(updatedBoots, Math.max(1, cost)));
        if (!stillSafe) {
            disableManagedFlight(player, !player.isOnGround(), now);
        }
    }

    private void disableManagedFlight(Player player, boolean grantSafeLanding, long now) {
        UUID uuid = player.getUniqueId();
        FlightState state = activeFlights.remove(uuid);
        if (state == null) {
            return;
        }
        GameMode mode = player.getGameMode();
        if (mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR) {
            if (player.isFlying()) {
                player.setFlying(false);
            }
            player.setAllowFlight(false);
            player.setFlySpeed(state.previousFlySpeed);
        }
        if (grantSafeLanding) {
            safeLandingProtections.put(uuid, new GrapplerController.FallProtection(now + SAFE_LANDING_MS, now, true));
            player.setFallDistance(0.0f);
            player.sendActionBar(GrapplerController.durabilityWarningComponent(plugin.getConfigManager().getLanguage()));
            if (soundsEnabled()) {
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.4f, 1.5f);
            }
        }
    }

    /** 指定プレイヤーに飛行破損時の安全着地保護が残っているか返す。 */
    public boolean hasActiveSafeLanding(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        GrapplerController.FallProtection prot = safeLandingProtections.get(uuid);
        return prot != null && !prot.isExpired(System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        GrapplerController.FallProtection prot = safeLandingProtections.remove(player.getUniqueId());
        if (prot == null || prot.isExpired(System.currentTimeMillis())) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                evaluatePlayer(event.getPlayer(), getEnchant(), System.currentTimeMillis());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        if (event.getNewGameMode() == GameMode.CREATIVE || event.getNewGameMode() == GameMode.SPECTATOR) {
            FlightState state = activeFlights.remove(player.getUniqueId());
            if (state != null) {
                player.setFlySpeed(state.previousFlySpeed);
            }
        } else {
            disableManagedFlight(player, false, System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        disableManagedFlight(player, false, System.currentTimeMillis());
        safeLandingProtections.remove(player.getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        disableManagedFlight(player, false, System.currentTimeMillis());
        safeLandingProtections.remove(player.getUniqueId());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        safeLandingProtections.remove(player.getUniqueId());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                evaluatePlayer(player, getEnchant(), System.currentTimeMillis());
            }
        });
    }

    public void shutdown() {
        ticker.cancel();
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            disableManagedFlight(player, false, now);
        }
        activeFlights.clear();
        safeLandingProtections.clear();
    }
}
