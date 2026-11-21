package net.akabox.enhancedenchantbook.listener;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import java.util.*;

/** Only remove effects we applied. External effects retain their remaining lifetime. */
public final class EquipmentEffects {
    private static final int DURATION = 600;
    private static final int REFRESH_BELOW = 400;
    private record Owned(int amplifier, PotionEffect external, int externalTick) {}
    private final Map<UUID, Map<PotionEffectType, Owned>> owned = new HashMap<>();
    private boolean changing;

    public void update(Player player, PotionEffectType type, int amplifier) {
        var effects = owned.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        Owned state = effects.get(type);
        PotionEffect current = player.getPotionEffect(type);
        if (amplifier < 0) {
            if (state != null) {
                effects.remove(type);
                changing = true;
                try {
                    if (current != null && current.getAmplifier() == state.amplifier()) player.removePotionEffect(type);
                    PotionEffect external = remaining(state, player.getTicksLived());
                    if (external != null) player.addPotionEffect(external);
                } finally { changing = false; }
            }
            if (effects.isEmpty()) owned.remove(player.getUniqueId());
            return;
        }
        // A longer or stronger external effect does not need an equipment replacement.
        if (state == null && current != null && current.getAmplifier() >= amplifier
                && (type != PotionEffectType.NIGHT_VISION || current.getAmplifier() > amplifier
                || current.isInfinite() || current.getDuration() > REFRESH_BELOW)) return;
        if (state != null && current != null && current.getAmplifier() == amplifier
                && (current.isInfinite() || current.getDuration() > REFRESH_BELOW)) return;
        PotionEffect external = state == null ? current : remaining(state, player.getTicksLived());
        changing = true;
        try {
            if (current != null && state != null && current.getAmplifier() == state.amplifier()
                    && current.getAmplifier() != amplifier) player.removePotionEffect(type);
            boolean applied = player.addPotionEffect(new PotionEffect(type, DURATION, amplifier, false, false, false));
            if (applied) effects.put(type, new Owned(amplifier, external, player.getTicksLived()));
        } finally { changing = false; }
    }

    public void observe(Player player, EntityPotionEffectEvent event) {
        if (changing || event.isCancelled()) return;
        var effects = owned.get(player.getUniqueId());
        if (effects == null) return;
        Owned state = effects.get(event.getModifiedType());
        if (state == null) return;
        PotionEffect incoming = event.getNewEffect();
        if (incoming == null) {
            effects.remove(event.getModifiedType()); // Milk, death, expiration and other plugins own this removal.
        } else if (event.isOverride()) {
            effects.remove(event.getModifiedType()); // External effect now owns the visible slot.
        } else {
            // Vanilla hides weaker effects; retain it explicitly for immediate equipment removal.
            PotionEffect old = remaining(state, player.getTicksLived());
            if (old == null || incoming.getAmplifier() > old.getAmplifier()
                    || incoming.getAmplifier() == old.getAmplifier() && longer(incoming, old))
                effects.put(event.getModifiedType(), new Owned(state.amplifier(), incoming, player.getTicksLived()));
        }
    }
    private static boolean longer(PotionEffect a, PotionEffect b) {
        return a.isInfinite() || !b.isInfinite() && a.getDuration() > b.getDuration();
    }
    private static PotionEffect remaining(Owned state, int tick) {
        PotionEffect e = state.external();
        if (e == null) return null;
        int duration = e.isInfinite() ? PotionEffect.INFINITE_DURATION : e.getDuration() - Math.max(0, tick - state.externalTick());
        if (duration != PotionEffect.INFINITE_DURATION && duration <= 0) return null;
        return new PotionEffect(e.getType(), duration, e.getAmplifier(), e.isAmbient(), e.hasParticles(), e.hasIcon());
    }
    public void clear(Player player) {
        update(player, PotionEffectType.NIGHT_VISION, -1);
        update(player, PotionEffectType.JUMP_BOOST, -1);
        owned.remove(player.getUniqueId());
    }
}
