package net.akabox.enhancedenchantbook.command;

import org.bukkit.Material;
import java.util.*;
import java.util.function.Function;
import net.akabox.enhancedenchantbook.enchantment.CustomEnchant;

/** Shared by /eeb testkit and the datapack function to prevent conflicting fixture weapons. */
public final class TestKitLayout {
    private TestKitLayout() {}
    public record Weapon(Material material, String name, Map<String,Integer> custom, Map<String,Integer> vanilla) {}
    /** Comparison fixtures match test_all, independently of normal acquisition level caps. */
    public static Map<String,Integer> resolveCustomLevels(Weapon weapon,Function<String,CustomEnchant> lookup) {
        Map<String,Integer> result=new LinkedHashMap<>();
        List<CustomEnchant> accepted=new ArrayList<>();
        for(var entry:weapon.custom().entrySet()) {
            CustomEnchant enchant=lookup.apply(entry.getKey());
            if(enchant==null || !enchant.isEnabled() || !enchant.canEnchantMaterial(weapon.material())
                    || accepted.stream().anyMatch(enchant::conflictsWith)) continue;
            result.put(entry.getKey(),Math.max(1,Math.min(255,entry.getValue())));
            accepted.add(enchant);
        }
        return Collections.unmodifiableMap(result);
    }
    public static List<Weapon> ranged() {
        List<Weapon> result=new ArrayList<>();
        result.add(new Weapon(Material.BOW,"比較用: 通常弓",Map.of(),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"比較用: 通常クロスボウ",Map.of(),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"自動装填 Lv1",Map.of("auto_shot",1),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"自動装填 Lv2",Map.of("auto_shot",2),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"自動装填 Lv3",Map.of("auto_shot",3),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"自動装填 + 拡散",Map.of("auto_shot",3),Map.of("multishot",1)));
        for (Material material : List.of(Material.BOW,Material.CROSSBOW)) {
            result.add(new Weapon(material,"バースト",material==Material.CROSSBOW
                    ? Map.of("auto_shot",3,"burst",3):Map.of("burst",3),Map.of()));
            for (String id : List.of("bomb_shot","poison_shot","frozen_shot","harpoon_shot")) {
                var enchants=new LinkedHashMap<String,Integer>();
                enchants.put(id,id.equals("poison_shot") || id.equals("frozen_shot") ? 2:1);
                if (material==Material.CROSSBOW) enchants.put("auto_shot",3);
                String label=switch(id) {case "bomb_shot"->"ボム";case "poison_shot"->"毒";case "frozen_shot"->"氷";default->"ハープーン";};
                result.add(new Weapon(material,label,Map.copyOf(enchants),Map.of()));
            }
        }
        result.add(new Weapon(Material.BOW,"弾道予測",Map.of("trajectory_view",1),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"弾道予測 + 自動装填",Map.of("trajectory_view",1,"auto_shot",3),Map.of()));
        for(int level=1;level<=3;level++)
            result.add(new Weapon(Material.BOW,"ホーミング弾 Lv"+level,Map.of("homing_shot",level),Map.of()));
        result.add(new Weapon(Material.BOW,"ホーミング弾 + バースト",Map.of("homing_shot",3,"burst",3),Map.of()));
        result.add(new Weapon(Material.BOW,"スーパーチャージ Lv3",Map.of("supercharge",3),Map.of()));
        result.add(new Weapon(Material.BOW,"反動 Lv3",Map.of("recoil",3),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"反動 + 自動装填",Map.of("auto_shot",3,"recoil",3),Map.of()));
        result.add(new Weapon(Material.BOW,"浮遊弾 Lv2",Map.of("levitation_arrow",2),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"浮遊弾 + 自動装填",Map.of("auto_shot",3,"levitation_arrow",2),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"グラップラー Lv3",Map.of("grappler",3),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"グラップラー + 自動装填",Map.of("grappler",3,"auto_shot",3),Map.of()));
        result.add(new Weapon(Material.CROSSBOW,"オーバーロード",Map.of("overload",1),Map.of("piercing",4)));
        return List.copyOf(result);
    }
}
