package net.akabox.enhancedenchantbook.enchantment;

import java.util.LinkedHashSet;
import java.util.Set;

/** Arrow transformations are mutually exclusive; burst additionally conflicts with bomb. */
public final class RangedConflicts {
    private static final Set<String> EFFECTS = Set.of("bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot", "homing_shot");
    private RangedConflicts() {}
    public static Set<String> forEnchant(String id) {
        Set<String> result = new LinkedHashSet<>();
        if (EFFECTS.contains(id)) { result.addAll(EFFECTS); result.remove(id); }
        if (id.equals("bomb_shot")) { result.add("burst"); result.add("levitation_arrow"); }
        if (id.equals("burst")) { result.add("bomb_shot"); result.add("supercharge"); }
        if (id.equals("supercharge")) { result.add("burst"); result.add("bomb_shot"); }
        if (id.equals("harpoon_shot")) result.add("levitation_arrow");
        if (id.equals("levitation_arrow")) { result.add("bomb_shot"); result.add("harpoon_shot"); }
        if(id.equals("trajectory_view")) result.addAll(Set.of("homing_shot","harpoon_shot"));
        if(id.equals("homing_shot") || id.equals("harpoon_shot")) result.add("trajectory_view");
        return Set.copyOf(result);
    }
}
