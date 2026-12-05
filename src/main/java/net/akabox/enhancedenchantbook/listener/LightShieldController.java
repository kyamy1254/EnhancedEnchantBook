package net.akabox.enhancedenchantbook.listener;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.UseEffects;
import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.LightShieldEnchant;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

/**
 * 軽量盾 (light_shield): 盾アイテムの minecraft:use_effects データコンポーネントへ構え中速度係数を同期し、
 * 持ち替え・構え解除時の瞬間的な高速移動を構造的に防止するコントローラ。
 */
public final class LightShieldController implements Listener {

    /** 旧バージョンで付与された属性修飾子のクリーンアップ用キー。 */
    public static final NamespacedKey LIGHT_SHIELD_KEY = new NamespacedKey("enhancedenchantbook", "light_shield_speed");

    /** 本コントローラが管理する USE_EFFECTS を識別する PDC マーカーキー。 */
    public static final NamespacedKey LIGHT_SHIELD_MANAGED_KEY = new NamespacedKey("enhancedenchantbook", "light_shield_use_effects");

    private final EnhancedEnchantBookPlugin plugin;
    private final BukkitTask ticker;

    public LightShieldController(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        this.ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    /** 既存の USE_EFFECTS 値が目標設定と一致しているかを判定する純粋ヘルパー。 */
    public static boolean isUseEffectsSynced(float currentSpeedMultiplier, boolean currentCanSprint,
                                             boolean currentInteractVibrations, float targetSpeedMultiplier) {
        return Math.abs(currentSpeedMultiplier - targetSpeedMultiplier) < 1e-4f
                && !currentCanSprint
                && currentInteractVibrations;
    }

    private LightShieldEnchant getEnchant() {
        return plugin.getRegistry() != null
                ? (LightShieldEnchant) plugin.getRegistry().getEnchant("light_shield")
                : null;
    }

    private void tick() {
        LightShieldEnchant lightShield = getEnchant();
        for (Player player : Bukkit.getOnlinePlayers()) {
            syncHeldShields(player, lightShield);
        }
    }

    private void syncHeldShields(Player player, LightShieldEnchant lightShield) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerInventory inv = player.getInventory();
        syncShield(inv.getItemInMainHand(), lightShield);
        syncShield(inv.getItemInOffHand(), lightShield);
    }

    private void syncInventoryShields(Player player, LightShieldEnchant lightShield) {
        if (player == null) {
            return;
        }
        PlayerInventory inv = player.getInventory();
        for (ItemStack item : inv.getContents()) {
            syncShield(item, lightShield);
        }
        syncShield(inv.getItemInOffHand(), lightShield);
    }

    /**
     * 盾アイテムの軽量盾レベルに応じて DataComponentTypes.USE_EFFECTS を同期する。
     * 注意: setItemMeta は DataComponent を上書きし得るため、必ず PDC 更新・setItemMeta を先に呼び、
     * その後に setData / resetData を実行する。
     */
    public void syncShield(ItemStack item, LightShieldEnchant lightShield) {
        if (item == null || item.getType() != Material.SHIELD) {
            return;
        }
        int level = (lightShield != null && lightShield.isEnabled()) ? Math.min(3, lightShield.getLevel(item)) : 0;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        boolean managed = meta.getPersistentDataContainer().has(LIGHT_SHIELD_MANAGED_KEY, PersistentDataType.BYTE);

        if (level > 0) {
            float target = lightShield.getUseSpeedMultiplier(level);
            if (managed && item.hasData(DataComponentTypes.USE_EFFECTS)) {
                UseEffects existing = item.getData(DataComponentTypes.USE_EFFECTS);
                if (existing != null && isUseEffectsSynced(existing.speedMultiplier(), existing.canSprint(),
                        existing.interactVibrations(), target)) {
                    return;
                }
            }
            if (!managed) {
                meta.getPersistentDataContainer().set(LIGHT_SHIELD_MANAGED_KEY, PersistentDataType.BYTE, (byte) 1);
                item.setItemMeta(meta);
            }
            item.setData(DataComponentTypes.USE_EFFECTS, UseEffects.useEffects()
                    .speedMultiplier(target)
                    .canSprint(false)
                    .interactVibrations(true)
                    .build());
        } else if (managed) {
            meta.getPersistentDataContainer().remove(LIGHT_SHIELD_MANAGED_KEY);
            item.setItemMeta(meta);
            item.resetData(DataComponentTypes.USE_EFFECTS);
        }
    }

    private static void clearLegacyAttribute(Player player) {
        if (player == null) {
            return;
        }
        AttributeInstance speedAttr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speedAttr != null && speedAttr.getModifier(LIGHT_SHIELD_KEY) != null) {
            speedAttr.removeModifier(LIGHT_SHIELD_KEY);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        clearLegacyAttribute(player);
        syncInventoryShields(player, getEnchant());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        LightShieldEnchant lightShield = getEnchant();
        syncShield(player.getInventory().getItem(event.getNewSlot()), lightShield);
        syncShield(player.getInventory().getItemInOffHand(), lightShield);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        LightShieldEnchant lightShield = getEnchant();
        syncShield(event.getMainHandItem(), lightShield);
        syncShield(event.getOffHandItem(), lightShield);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        syncHeldShields(event.getPlayer(), getEnchant());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) {
            syncShield(event.getItem().getItemStack(), getEnchant());
        }
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        syncShield(event.getResult(), getEnchant());
    }

    @EventHandler
    public void onPrepareGrindstone(PrepareGrindstoneEvent event) {
        syncShield(event.getResult(), getEnchant());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        Player player = event.getEnchanter();
        Bukkit.getScheduler().runTask(plugin, () -> syncInventoryShields(player, getEnchant()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () -> syncHeldShields(player, getEnchant()));
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () -> syncHeldShields(player, getEnchant()));
        }
    }

    public void shutdown() {
        ticker.cancel();
        for (Player player : Bukkit.getOnlinePlayers()) {
            clearLegacyAttribute(player);
        }
    }
}
