package net.akabox.enhancedenchantbook.loot;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.EnchantmentTier;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** All plugin reward routes share the same bounded, low-level-biased book distribution. */
public final class RewardBooks {
    public record Reward(ItemStack book,EnchantmentTier tier,int level) {}
    private RewardBooks() {}
    public static int level(int maximum,double promotion,java.util.random.RandomGenerator random) {
        int level=1;while(level<Math.max(1,Math.min(255,maximum)) && random.nextDouble()<promotion) level++;return level;
    }
    public static int price(int base,int perLevel,int level) {return (int)Math.max(1,Math.min(64,(long)base+(long)perLevel*level));}
    public static int naturalCeiling(int nativeMax,int configuredLimit,int extra) {
        return Math.max(nativeMax,Math.min(configuredLimit-1,nativeMax+Math.max(0,extra)));
    }
    public static boolean treasure(Material type,boolean enchanted) {
        return switch(type) {
            case ENCHANTED_BOOK,NAME_TAG,NAUTILUS_SHELL,SADDLE -> true;
            case BOW,FISHING_ROD -> enchanted;
            default -> false;
        };
    }
    public static Reward create(EnhancedEnchantBookPlugin plugin) {
        var random=ThreadLocalRandom.current();var config=plugin.getConfigManager();var loot=config.getLootConfig();
        List<Enchantment> extended=new ArrayList<>();
        if(config.getVanillaLimitsConfig().getBoolean("enabled",true)) for(Enchantment enchant:Registry.ENCHANTMENT) {
            if(enchant.getKey().getNamespace().equals("minecraft") && config.getVanillaLimitsConfig().getInt("limits."+enchant.getKey().getKey(),enchant.getMaxLevel())>enchant.getMaxLevel()+1
                    && loot.getInt("books.max-extra-levels",1)>0) extended.add(enchant);
        }
        if(!extended.isEmpty() && random.nextDouble()<loot.getDouble("books.overlevel-chance",.20)) {
            Enchantment enchant=extended.get(random.nextInt(extended.size()));
            int maximum=naturalCeiling(enchant.getMaxLevel(),config.getVanillaLimitsConfig().getInt("limits."+enchant.getKey().getKey()),loot.getInt("books.max-extra-levels",1));
            if(maximum>enchant.getMaxLevel()) {
                int level=enchant.getMaxLevel()+level(maximum-enchant.getMaxLevel(),loot.getDouble("books.level-up-chance",.25),random);
                ItemStack book=new ItemStack(Material.ENCHANTED_BOOK);var meta=(EnchantmentStorageMeta)book.getItemMeta();meta.addStoredEnchant(enchant,level,true);book.setItemMeta(meta);
                return new Reward(book,EnchantmentTier.RARE,level);
            }
        }
        var enchant=plugin.getRegistry().getRandomWeightedEnchant();if(enchant==null) return null;
        int level=level(enchant.getMaxLevel(),loot.getDouble("books.level-up-chance",.25),random);
        return new Reward(enchant.createBook(level),enchant.getTier(),level);
    }
}
