package net.akabox.enhancedenchantbook.enchantment;

import java.util.LinkedHashSet;
import java.util.Set;

/** Arrow transformations are mutually exclusive; burst additionally conflicts with bomb. */
public final class RangedConflicts {
    private static final Set<String> EFFECTS = Set.of("bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot", "homing_shot");
    private static final Set<String> GRAPPLER_CONFLICTS = Set.of(
            "burst", "bomb_shot", "poison_shot", "frozen_shot", "harpoon_shot",
            "trajectory_view", "recoil", "levitation_arrow");
    private static final Set<String> OVERLOAD_CONFLICTS = Set.of(
            "auto_shot", "burst", "grappler", "bomb_shot", "poison_shot",
            "frozen_shot", "harpoon_shot", "recoil", "levitation_arrow");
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
        if (id.equals("grappler")) result.addAll(GRAPPLER_CONFLICTS);
        if (GRAPPLER_CONFLICTS.contains(id)) result.add("grappler");
        if (id.equals("overload")) result.addAll(OVERLOAD_CONFLICTS);
        if (OVERLOAD_CONFLICTS.contains(id)) result.add("overload");
        return Set.copyOf(result);
    }

    /** カスタムエンチャントと排他にするバニラエンチャントID（minecraft名前空間キー）を返す。 */
    public static Set<String> vanillaForEnchant(String id) {
        if ("auto_shot".equals(id)) {
            return Set.of("quick_charge");
        }
        if ("overload".equals(id)) {
            return Set.of("quick_charge", "multishot");
        }
        return Set.of();
    }
}
