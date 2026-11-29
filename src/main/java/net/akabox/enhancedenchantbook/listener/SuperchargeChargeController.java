package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.SuperchargeEnchant;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** スーパーチャージ付き弓の段階到達とフルチャージ完了を「チャージ完了！」表示・効果音・パーティクルで通知する。 */
public final class SuperchargeChargeController implements Listener {
    private static final int MIN_DISPLAY_TICKS = 5;

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID, ChargeState> states = new HashMap<>();
    private final BukkitTask ticker;
    private int ticks;

    private static final class ChargeState {
        int lastActiveLevel;
        int maxLevel;
        boolean barShown;

        ChargeState(int lastActiveLevel, int maxLevel) {
            this.lastActiveLevel = lastActiveLevel;
            this.maxLevel = maxLevel;
        }
    }

    public SuperchargeChargeController(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        this.ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private boolean soundsEnabled() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.supercharge.sound", true);
    }

    private boolean particlesEnabled() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.particles", true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.supercharge.particle-effect", true);
    }

    private void tick() {
        ticks++;
        SuperchargeEnchant sc = (SuperchargeEnchant) plugin.getRegistry().getEnchant("supercharge");
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (sc == null || !sc.isEnabled() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR
                    || !player.isHandRaised() || player.getActiveItem().getType() != Material.BOW) {
                clear(player);
                continue;
            }
            EquipmentSlot hand = player.getActiveItemHand();
            ItemStack bow = hand == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
            if (bow.getType() != Material.BOW) {
                clear(player);
                continue;
            }
            int enchantLevel = Math.min(3, sc.getLevel(bow));
            if (enchantLevel <= 0) {
                clear(player);
                continue;
            }
            int usedTicks = player.getActiveItemUsedTime();
            if (usedTicks < MIN_DISPLAY_TICKS) {
                continue;
            }

            int activeLvl = sc.getActiveLevel(enchantLevel, usedTicks);
            ChargeState state = states.computeIfAbsent(player.getUniqueId(), id -> new ChargeState(0, enchantLevel));
            if (state.maxLevel != enchantLevel) {
                state.maxLevel = enchantLevel;
                state.lastActiveLevel = Math.min(state.lastActiveLevel, activeLvl);
            }

            boolean stageUp = activeLvl > state.lastActiveLevel;
            if (stageUp) {
                if (soundsEnabled()) {
                    float pitch = activeLvl == 1 ? 1.1f : activeLvl == 2 ? 1.5f : 1.9f;
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.75f, pitch);
                    if (activeLvl >= enchantLevel) {
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.6f);
                    }
                }
                if (particlesEnabled()) {
                    Location front = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.9));
                    player.getWorld().spawnParticle(Particle.ENCHANTED_HIT, front, 8, 0.15, 0.15, 0.15, 0.05);
                }
                state.lastActiveLevel = activeLvl;
            }

            if (activeLvl >= enchantLevel) {
                if (stageUp || ticks % 10 == 0) {
                    Component notice = SuperchargeGauge.completionNotice(enchantLevel, activeLvl);
                    if (notice != null) {
                        player.sendActionBar(notice);
                        state.barShown = true;
                    }
                }
                if (particlesEnabled() && ticks % 3 == 0) {
                    Location front = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.8));
                    player.getWorld().spawnParticle(Particle.END_ROD, front, 2, 0.12, 0.12, 0.12, 0.01);
                }
            }
        }
    }

    public void clear(Player player) {
        ChargeState old = states.remove(player.getUniqueId());
        if (old != null && old.barShown && player.isOnline()) {
            player.sendActionBar(Component.empty());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) { clear(event.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) { clear(event.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) { clear(event.getPlayer()); }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) { clear(event.getPlayer()); }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) { clear(event.getEntity()); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onShoot(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player player) {
            clear(player);
        }
    }

    public void shutdown() {
        ticker.cancel();
        for (Player player : Bukkit.getOnlinePlayers()) {
            clear(player);
        }
        states.clear();
    }
}
