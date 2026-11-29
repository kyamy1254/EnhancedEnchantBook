package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.*;

import static net.akabox.enhancedenchantbook.listener.OfflineFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 討伐ドロップ直接回収フォールバック（DeathDropCollector.collectDirectly）のテスト
 */
class DeathDropFallbackTest {
    private final World world = proxy(World.class, (m, a) -> null);
    private final World otherWorld = proxy(World.class, (m, a) -> null);
    private final DamageSource damageSource = proxy(DamageSource.class, (m, a) -> null);
    private final List<ItemStack> received = new ArrayList<>();
    private final List<Player> sounds = new ArrayList<>();
    private int capacity = 64;
    private boolean online = true;
    private boolean dead = false;
    private World killerWorld = world;

    private final PlayerInventory inventory = proxy(PlayerInventory.class, (m, a) -> {
        if (!m.equals("addItem")) return null;
        ItemStack stack = ((ItemStack[]) a[0])[0];
        int accepted = Math.min(capacity, stack.getAmount());
        if (accepted > 0) {
            received.add(stack(stack.getType(), accepted));
            capacity -= accepted;
        }
        return accepted == stack.getAmount()
                ? new HashMap<>()
                : new HashMap<>(Map.of(0, stack(stack.getType(), stack.getAmount() - accepted)));
    });

    private final Player killer = proxy(Player.class, (m, a) -> switch (m) {
        case "getWorld" -> killerWorld;
        case "isOnline" -> online;
        case "isDead" -> dead;
        case "getInventory" -> inventory;
        default -> null;
    });

    private final LivingEntity mob = proxy(LivingEntity.class, (m, a) -> switch (m) {
        case "getWorld" -> world;
        default -> null;
    });

    private EntityDeathEvent deathEvent(ItemStack... drops) {
        return new EntityDeathEvent(mob, damageSource, new ArrayList<>(Arrays.asList(drops)));
    }

    @Test
    void collectsAllMobDropsAndPlaysSoundOnce() {
        var event = deathEvent(stack(Material.ROTTEN_FLESH, 2), stack(Material.IRON_INGOT, 1));
        assertTrue(DeathDropCollector.collectDirectly(event, killer, sounds::add));
        assertTrue(event.getDrops().isEmpty());
        assertEquals(2, received.size());
        assertEquals(1, sounds.size());
    }

    @Test
    void partialInventoryLeavesExactRemainderInEventDrops() {
        capacity = 2;
        var event = deathEvent(stack(Material.BONE, 5));
        assertTrue(DeathDropCollector.collectDirectly(event, killer, sounds::add));
        assertEquals(1, received.size());
        assertEquals(2, received.getFirst().getAmount());
        assertEquals(1, event.getDrops().size());
        assertEquals(Material.BONE, event.getDrops().getFirst().getType());
        assertEquals(3, event.getDrops().getFirst().getAmount());
        assertEquals(1, sounds.size());
    }

    @Test
    void fullInventoryCollectsNothingAndSkipsSound() {
        capacity = 0;
        var event = deathEvent(stack(Material.GUNPOWDER, 3));
        assertFalse(DeathDropCollector.collectDirectly(event, killer, sounds::add));
        assertEquals(1, event.getDrops().size());
        assertEquals(3, event.getDrops().getFirst().getAmount());
        assertTrue(sounds.isEmpty());
    }

    @Test
    void cancelledOrUnavailableKillerCollectsNothing() {
        var cancelled = deathEvent(stack(Material.STRING, 2));
        cancelled.setCancelled(true);
        assertFalse(DeathDropCollector.collectDirectly(cancelled, killer, sounds::add));
        assertEquals(1, cancelled.getDrops().size());

        online = false;
        assertFalse(DeathDropCollector.collectDirectly(deathEvent(stack(Material.STRING, 2)), killer, sounds::add));
        online = true;

        dead = true;
        assertFalse(DeathDropCollector.collectDirectly(deathEvent(stack(Material.STRING, 2)), killer, sounds::add));
        dead = false;

        killerWorld = otherWorld;
        assertFalse(DeathDropCollector.collectDirectly(deathEvent(stack(Material.STRING, 2)), killer, sounds::add));
        assertTrue(sounds.isEmpty());
    }
}
