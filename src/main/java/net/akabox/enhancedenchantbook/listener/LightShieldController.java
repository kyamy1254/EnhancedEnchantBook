package net.akabox.enhancedenchantbook.listener;

import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.LightShieldEnchant;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 軽量盾 (light_shield): 盾を構えている間の移動速度低下を軽減し、構え解除時に即時リセットするコントローラ
 */
public final class LightShieldController implements Listener {

    public static final NamespacedKey LIGHT_SHIELD_KEY = new NamespacedKey("enhancedenchantbook", "light_shield_speed");

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID, Integer> activeLevels = new HashMap<>();
    private final BukkitTask ticker;

    public LightShieldController(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        this.ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void tick() {
        LightShieldEnchant lightShield = plugin.getRegistry() != null
                ? (LightShieldEnchant) plugin.getRegistry().getEnchant("light_shield")
                : null;
        for (Player player : Bukkit.getOnlinePlayers()) {
            int level = resolveActiveLevel(player, lightShield);
            if (level > 0) {
                applySpeed(player, lightShield, level);
            } else {
                clear(player);
            }
        }
    }

    private static int resolveActiveLevel(Player player, LightShieldEnchant lightShield) {
        if (lightShield == null || !lightShield.isEnabled() || player.isDead()
                || player.getGameMode() == GameMode.SPECTATOR || !player.isHandRaised()
                || player.hasCooldown(Material.SHIELD)) {
            return 0;
        }
        ItemStack active = player.getActiveItem();
        if (active.getType() != Material.SHIELD) {
            return 0;
        }
        return Math.min(3, lightShield.getLevel(active));
    }

    private void applySpeed(Player player, LightShieldEnchant lightShield, int level) {
        AttributeInstance speedAttr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speedAttr == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        double targetAmount = lightShield.getSpeedMultiplier(level);
        AttributeModifier existing = speedAttr.getModifier(LIGHT_SHIELD_KEY);
        Integer current = activeLevels.get(uuid);
        if (current != null && current == level && existing != null
                && Math.abs(existing.getAmount() - targetAmount) < 1e-6) {
            return;
        }
        speedAttr.removeModifier(LIGHT_SHIELD_KEY);
        speedAttr.addModifier(new AttributeModifier(
                LIGHT_SHIELD_KEY,
                targetAmount,
                AttributeModifier.Operation.MULTIPLY_SCALAR_1
        ));
        activeLevels.put(uuid, level);
    }

    public void clear(Player player) {
        if (player == null) {
            return;
        }
        activeLevels.remove(player.getUniqueId());
        AttributeInstance speedAttr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speedAttr != null && speedAttr.getModifier(LIGHT_SHIELD_KEY) != null) {
            speedAttr.removeModifier(LIGHT_SHIELD_KEY);
        }
    }

    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        clear(event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        clear(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShieldDisable(PlayerShieldDisableEvent event) {
        clear(event.getPlayer());
    }

    public void shutdown() {
        ticker.cancel();
        for (Player player : Bukkit.getOnlinePlayers()) {
            clear(player);
        }
        activeLevels.clear();
    }
}
