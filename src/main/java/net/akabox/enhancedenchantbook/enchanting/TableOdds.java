package net.akabox.enhancedenchantbook.enchanting;

import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

/** Immutable table-only policy: candidate gates, not unconditional result probabilities. */
public record TableOdds(double customChance,double overlevelChance,double levelMultiplier,
                        Map<EnchantmentTier,Double> tiers,Map<String,Double> overlevels) {
    public TableOdds {tiers=Map.copyOf(tiers);overlevels=Map.copyOf(overlevels);}
    public static double tierDefault(EnchantmentTier tier) {
        return switch(tier) {case COMMON->1;case UNCOMMON->.6;case RARE->.3;case EPIC->.15;case LEGENDARY->.05;case MYTHIC->.01;};
    }
    public static TableOdds from(ConfigurationSection config) {
        String root="enchanting_table.";
        var tiers=new EnumMap<EnchantmentTier,Double>(EnchantmentTier.class);
        for(var tier:EnchantmentTier.values()) tiers.put(tier,config.getDouble(root+"custom-tier-chance-multipliers."+tier.name(),tierDefault(tier)));
        var overlevels=new HashMap<String,Double>();
        overlevels.put("sharpness",.5);overlevels.put("power",.35);overlevels.put("protection",.35);
        overlevels.put("efficiency",.5);overlevels.put("unbreaking",.5);overlevels.put("density",.2);overlevels.put("breach",.2);
        var section=config.getConfigurationSection(root+"overlevel-chance-multipliers");
        if(section!=null) for(String id:section.getKeys(false)) overlevels.put(id,section.getDouble(id));
        return new TableOdds(config.getDouble(root+"custom-chance",.05),config.getDouble(root+"overlevel-chance",.05),
                config.getDouble(root+"level-chance-multiplier",.5),tiers,overlevels);
    }
    private static double probability(double chance) {return Double.isFinite(chance)?Math.max(0,Math.min(1,chance)):0;}
    public double custom(EnchantmentTier tier,int level) {
        return probability(customChance*tiers.getOrDefault(tier,tierDefault(tier))*Math.pow(levelMultiplier,Math.max(0,level-1)));
    }
    public double overlevel(String id,int extraLevels) {
        return probability(overlevelChance*overlevels.getOrDefault(id,1d)*Math.pow(levelMultiplier,Math.max(0,extraLevels-1)));
    }
    public boolean customAllowed(int seed,int button,String id,EnchantmentTier tier,int level) {
        return TableChances.allowed(seed,button,101^id.hashCode(),custom(tier,level));
    }
    public boolean overlevelAllowed(int seed,int button,String id,int extraLevels) {
        return TableChances.allowed(seed,button,202^id.hashCode(),overlevel(id,extraLevels));
    }
}
