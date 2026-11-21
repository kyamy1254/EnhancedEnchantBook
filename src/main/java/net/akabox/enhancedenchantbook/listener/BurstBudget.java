package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.util.ToolIdentity;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.*;
import java.util.*;

/** A native multishot event fan-out shares one additional-ammo/durability budget per extra volley. */
public final class BurstBudget {
    private record Key(UUID player,EquipmentSlot hand,String weapon,int tick) {}
    public static final class Volley {
        final Map<Integer,Boolean> paid=new HashMap<>();
        boolean started,stopped;
        public boolean authorize(int index,java.util.function.BooleanSupplier payment) {
            if(paid.containsKey(index)) return paid.get(index);
            if(stopped) return false;
            boolean accepted=payment.getAsBoolean();paid.put(index,accepted);if(!accepted) stopped=true;
            return accepted;
        }
    }
    private final Map<Key,Volley> volleys=new HashMap<>();
    private final Map<String,Integer> ready=new HashMap<>();
    private final EnhancedEnchantBookPlugin plugin;
    public BurstBudget(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin; }
    public java.util.function.IntPredicate reserve(Player player,EntityShootBowEvent source) {
        ItemStack weapon=source.getBow();String identity=ToolIdentity.identify(weapon);
        Key key=new Key(player.getUniqueId(),source.getHand(),identity,Bukkit.getCurrentTick());
        Volley volley=volleys.computeIfAbsent(key,k->{
            Volley v=new Volley();plugin.getServer().getScheduler().runTaskLater(plugin,()->{
                volleys.remove(k,v);String gun=k.player()+":"+k.hand()+":"+k.weapon();
                Integer expiry=ready.get(gun);if(expiry!=null && expiry<=Bukkit.getCurrentTick()) ready.remove(gun,expiry);
            },240);return v;
        });
        ItemStack ammo=source.getConsumable()==null?new ItemStack(Material.ARROW):source.getConsumable().asOne();
        return index->{
            if(source.isCancelled() || !player.isOnline() || player.isDead()) return false;
            ItemStack current=source.getHand()==EquipmentSlot.OFF_HAND?player.getInventory().getItemInOffHand():player.getInventory().getItemInMainHand();
            if(!ToolIdentity.matches(current,identity) || current.getType()!=weapon.getType()) return false;
            return volley.authorize(index,()->{
                String gun=key.player()+":"+key.hand()+":"+key.weapon();
                if(!volley.started && ready.getOrDefault(gun,Integer.MIN_VALUE)>key.tick()) return false;
                if(!pay(player,current,source.getHand(),ammo)) return false;
                if(!volley.started) {
                    volley.started=true;
                    ready.put(gun,key.tick()+plugin.getConfigManager().getEnchantmentsConfig().getInt("enchantments.burst.minimum-volley-interval-ticks",10));
                }
                return true;
            });
        };
    }
    private boolean pay(Player player,ItemStack weapon,EquipmentSlot hand,ItemStack ammo) {
        if(player.getGameMode()==GameMode.CREATIVE) return true;
        boolean infinity=weapon.getType()==Material.BOW && ammo.getType()==Material.ARROW
                && weapon.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.INFINITY)>0;
        var config=plugin.getConfigManager().getEnchantmentsConfig();
        int ammoCost=infinity?0:config.getInt("enchantments.burst.extra-ammo-per-volley",1);
        int durability=config.getInt("enchantments.burst.extra-durability-per-volley",1)*(ammo.getType()==Material.FIREWORK_ROCKET?3:1);
        int total=0;var inventory=player.getInventory();
        // Exact original payload: offhand first, then storage. Armor slots and the weapon are never ammo.
        int[] slots=new int[37];slots[0]=40;for(int i=0;i<36;i++) slots[i+1]=i;
        for(int slot:slots) { ItemStack item=inventory.getItem(slot);if(item!=null && item.isSimilar(ammo)) total+=item.getAmount(); }
        if(total<ammoCost) return false;
        if(weapon.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable damage && !damage.isUnbreakable()) {
            int max=damage.hasMaxDamage()?damage.getMaxDamage():weapon.getType().getMaxDurability();
            if(max>0 && damage.getDamage()+durability>=max) return false;
        }
        int remaining=ammoCost;
        for(int slot:slots) {
            ItemStack item=inventory.getItem(slot);if(item==null || !item.isSimilar(ammo)) continue;
            int take=Math.min(remaining,item.getAmount());remaining-=take;item.setAmount(item.getAmount()-take);
            inventory.setItem(slot,item.getAmount()==0?null:item);if(remaining==0) break;
        }
        if(durability>0) player.damageItemStack(hand,durability);
        return true;
    }
    public void clear(Player player) { volleys.keySet().removeIf(key->key.player().equals(player.getUniqueId()));ready.keySet().removeIf(key->key.startsWith(player.getUniqueId()+":")); }
    public void shutdown() { volleys.clear();ready.clear(); }
}
