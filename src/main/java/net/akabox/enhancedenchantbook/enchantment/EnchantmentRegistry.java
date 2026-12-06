package net.akabox.enhancedenchantbook.enchantment;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.armor.*;
import net.akabox.enhancedenchantbook.enchantment.impl.combat.*;
import net.akabox.enhancedenchantbook.enchantment.impl.farming.*;
import net.akabox.enhancedenchantbook.enchantment.impl.forestry.*;
import net.akabox.enhancedenchantbook.enchantment.impl.mining.*;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.*;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 全カスタムエンチャントの登録および管理レジストリ
 */
public class EnchantmentRegistry {

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<String, CustomEnchant> enchantsById = new LinkedHashMap<>();
    private final Map<NamespacedKey, CustomEnchant> enchantsByKey = new HashMap<>();

    public EnchantmentRegistry(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAll() {
        enchantsById.clear();
        enchantsByKey.clear();

        // 採掘・採取系 (Mining & Gathering)
        register(new WideMiningEnchant(plugin));
        register(new VeinMiningEnchant(plugin));
        register(new SmeltingTouchEnchant(plugin));
        register(new TelepathyEnchant(plugin));
        register(new ExperienceBoostEnchant(plugin));

        // 林業系 (Forestry)
        register(new LumberjackEnchant(plugin));

        // 農業・栽培系 (Agriculture & Farming)
        register(new WideHarvestingEnchant(plugin));
        register(new AutoPlantEnchant(plugin));
        register(new WideMowingEnchant(plugin));
        register(new WidePlowingEnchant(plugin));

        // 近接戦闘・防御系 (Combat & Defense)
        register(new BloodsuckingEnchant(plugin));
        register(new ShieldOfThornEnchant(plugin));
        register(new DeflectionEnchant(plugin));
        register(new ReflectionEnchant(plugin));
        register(new LightShieldEnchant(plugin));
        register(new SoulboundEnchant(plugin));
        register(new ExecutionerEnchant(plugin));

        // 遠隔射撃系 (Ranged Combat)
        register(new AutoShotEnchant(plugin));
        register(new BurstEnchant(plugin));
        register(new BombShotEnchant(plugin));
        register(new PoisonShotEnchant(plugin));
        register(new FrozenShotEnchant(plugin));
        register(new HarpoonShotEnchant(plugin));
        register(new TrajectoryViewEnchant(plugin));
        register(new HomingShotEnchant(plugin));
        register(new SuperchargeEnchant(plugin));
        register(new RecoilEnchant(plugin));
        register(new LevitationArrowEnchant(plugin));
        register(new GrapplerEnchant(plugin));
        register(new OverloadEnchant(plugin));

        // 防具・機動力系 (Armor & Mobility)
        register(new AgilityEnchant(plugin));
        register(new LeapingEnchant(plugin));
        register(new AntigravityEnchant(plugin));
        register(new AntiVenomEnchant(plugin));
        register(new NightVisionEnchant(plugin));
        register(new FlightEnchant(plugin));
        register(new HealthBoostEnchant(plugin));
        register(new AcrobaticsEnchant(plugin));

        if (plugin != null) {
            plugin.getLogger().info("Registered " + enchantsById.size() + " custom enchantments.");
        }
    }

    private void register(CustomEnchant enchant) {
        enchantsById.put(enchant.getId().toLowerCase(), enchant);
        enchantsByKey.put(enchant.getKey(), enchant);
    }

    public CustomEnchant getEnchant(String idOrKey) {
        if (idOrKey == null) return null;
        String clean = idOrKey.trim().toLowerCase();
        if (clean.contains(":")) {
            return getEnchant(NamespacedKey.fromString(clean));
        }
        return enchantsById.get(clean);
    }

    public CustomEnchant getEnchant(NamespacedKey key) {
        if (key == null) return null;
        return enchantsByKey.get(key);
    }

    public Collection<CustomEnchant> getAllEnchants() {
        return Collections.unmodifiableCollection(enchantsById.values());
    }

    public List<CustomEnchant> getEnabledEnchants() {
        List<CustomEnchant> list = new ArrayList<>();
        for (CustomEnchant enchant : enchantsById.values()) {
            if (enchant.isEnabled()) {
                list.add(enchant);
            }
        }
        return list;
    }

    public List<CustomEnchant> getApplicableEnchants(ItemStack item) {
        List<CustomEnchant> list = new ArrayList<>();
        for (CustomEnchant enchant : getEnabledEnchants()) {
            if (enchant.canEnchantItem(item)) {
                list.add(enchant);
            }
        }
        return list;
    }

    /**
     * 重み付けに基づいたランダムカスタムエンチャントの選択
     */
    public CustomEnchant getRandomWeightedEnchant() {
        List<CustomEnchant> enabled = getEnabledEnchants();
        if (enabled.isEmpty()) return null;

        int totalWeight = 0;
        for (CustomEnchant e : enabled) {
            totalWeight += e.getTier().getDefaultWeight();
        }

        int roll = ThreadLocalRandom.current().nextInt(totalWeight);
        int current = 0;
        for (CustomEnchant e : enabled) {
            current += e.getTier().getDefaultWeight();
            if (roll < current) {
                return e;
            }
        }
        return enabled.get(0);
    }

    /**
     * 該当アイテムに適用中のすべてのカスタムエンチャントを取得
     */
    public Map<CustomEnchant, Integer> getEnchantsOnItem(ItemStack item) {
        Map<CustomEnchant, Integer> map = new LinkedHashMap<>();
        if (item == null || !item.hasItemMeta()) return map;

        for (CustomEnchant enchant : enchantsById.values()) {
            int level = enchant.getLevel(item);
            if (level > 0) {
                map.put(enchant, level);
            }
        }
        return map;
    }
}
