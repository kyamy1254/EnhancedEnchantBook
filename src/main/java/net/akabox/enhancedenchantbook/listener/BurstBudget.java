package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.util.ToolIdentity;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.*;
import java.util.*;
import java.util.function.IntPredicate;

/**
 * バースト連射の弾薬・耐久・発射間隔管理。
 * - 弓: 発射時に追加弾薬と耐久を消費（従来仕様を維持）
 * - クロスボウ: 装填時に一括先払いし、発射時は先払い済み回数と耐久のみを管理
 */
public final class BurstBudget {
    private record Key(UUID player,EquipmentSlot hand,String weapon,int tick) {}
    public static final class Volley {
        final Map<Integer,Boolean> paid=new HashMap<>();
        boolean started,stopped;
        boolean prepaidResolved;
        int prepaidLimit;
        boolean paidWithAmmo;
        String claimedToken;
        public boolean authorize(int index,java.util.function.BooleanSupplier payment) {
            if(paid.containsKey(index)) return paid.get(index);
            if(stopped) return false;
            boolean accepted=payment.getAsBoolean();paid.put(index,accepted);if(!accepted) stopped=true;
            return accepted;
        }
    }
    private final Map<Key,Volley> volleys=new HashMap<>();
    private final Map<String,Integer> ready=new HashMap<>();
    private final Set<String> consumedTokens = new HashSet<>();
    private final EnhancedEnchantBookPlugin plugin;
    public BurstBudget(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin; }

    /** 弓用: 連射タイミングで1発ずつ弾薬・耐久を検証・消費する。 */
    public IntPredicate reserve(Player player,EntityShootBowEvent source) {
        ItemStack weapon=source.getBow();String identity=ToolIdentity.identify(weapon);
        Key key=new Key(player.getUniqueId(),source.getHand(),identity,Bukkit.getCurrentTick());
        Volley volley = getOrCreateVolley(key);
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

    /** クロスボウの先払いバースト予約結果。 */
    public record PrepaidReservation(IntPredicate budget, boolean paidWithAmmo) {}

    /**
     * クロスボウ用: 装填時に先払い済みのバースト回数を用いて発射許可を管理する。
     * 矢の消費は装填時に完了しているため発射時は耐久と発射間隔のみ確認し、Multishotの同一tick発射も共有する。
     */
    public PrepaidReservation reservePrepaid(Player player, EntityShootBowEvent source,
                                             java.util.function.Supplier<CrossbowAmmoStorage.BurstTicket> ticketReader) {
        ItemStack weapon = source.getBow();
        ItemStack liveHeld = source.getHand() == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();
        ItemStack identitySource = (liveHeld != null && liveHeld.getType() == weapon.getType() && liveHeld.hasItemMeta())
                ? liveHeld : weapon;
        String identity = ToolIdentity.identify(identitySource);
        Key key = new Key(player.getUniqueId(), source.getHand(), identity, Bukkit.getCurrentTick());
        Volley volley = getOrCreateVolley(key);
        if (!volley.prepaidResolved) {
            volley.prepaidResolved = true;
            CrossbowAmmoStorage.BurstTicket ticket = ticketReader.get();
            if (ticket != null && consumedTokens.add(ticket.token())) {
                volley.prepaidLimit = ticket.volleys();
                volley.paidWithAmmo = ticket.paidWithAmmo();
                volley.claimedToken = ticket.token();
            } else {
                volley.prepaidLimit = 0;
                volley.paidWithAmmo = false;
            }
        }
        ItemStack ammo = source.getConsumable() != null
                ? source.getConsumable().asOne()
                : new ItemStack(source.getProjectile() instanceof org.bukkit.entity.Firework
                        ? Material.FIREWORK_ROCKET : Material.ARROW);
        IntPredicate predicate = index -> {
            if (index > volley.prepaidLimit || source.isCancelled() || !player.isOnline() || player.isDead()) {
                return false;
            }
            ItemStack current = source.getHand() == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
            if (!ToolIdentity.matches(current, identity) || current.getType() != weapon.getType()) {
                return false;
            }
            return volley.authorize(index, () -> {
                String gun = key.player() + ":" + key.hand() + ":" + key.weapon();
                if (!volley.started && ready.getOrDefault(gun, Integer.MIN_VALUE) > key.tick()) {
                    return false;
                }
                if (!payDurabilityOnly(player, current, source.getHand(), ammo)) {
                    return false;
                }
                if (!volley.started) {
                    volley.started = true;
                    ready.put(gun, key.tick() + plugin.getConfigManager().getEnchantmentsConfig()
                            .getInt("enchantments.burst.minimum-volley-interval-ticks", 10));
                }
                return true;
            });
        };
        return new PrepaidReservation(predicate, volley.paidWithAmmo);
    }

    /** 指定オーバーロード装填トークンを1回限りの消費として登録する。 */
    public boolean claimToken(String token) {
        return token != null && !token.isBlank() && consumedTokens.add(token);
    }

    /** 指定トークンを消費済みセットから後始末する。 */
    public void releaseToken(String token) {
        if (token != null) {
            consumedTokens.remove(token);
        }
    }

    private Volley getOrCreateVolley(Key key) {
        return volleys.computeIfAbsent(key, k -> {
            Volley v = new Volley();
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                volleys.remove(k, v);
                if (v.claimedToken != null) {
                    consumedTokens.remove(v.claimedToken);
                }
                String gun = k.player() + ":" + k.hand() + ":" + k.weapon();
                Integer expiry = ready.get(gun);
                if (expiry != null && expiry <= Bukkit.getCurrentTick()) {
                    ready.remove(gun, expiry);
                }
            }, 240);
            return v;
        });
    }

    /**
     * プレイヤーの所持品（オフハンド優先→インベントリ収納枠）から {@code ammoSample} と一致する弾薬をカウントする。
     */
    public static int countMatchingAmmo(PlayerInventory inventory, ItemStack ammoSample) {
        if (inventory == null || ammoSample == null) {
            return 0;
        }
        int total = 0;
        for (int slot : ammoSlotOrder()) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && item.isSimilar(ammoSample)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    /**
     * プレイヤーの所持品から指定数だけ一致弾薬を消費する。
     * @return 実際に消費できた本数
     */
    public static int consumeMatchingAmmo(PlayerInventory inventory, ItemStack ammoSample, int exactAmount) {
        return consumeMatchingAmmoReservingSlot(inventory, ammoSample, exactAmount, -1);
    }

    /**
     * プレイヤーの所持品から、バニラ初弾用の {@code reservedSlot} に最低1本を残した状態で
     * 他スロットを優先して一致弾薬を {@code exactAmount} 本消費する。
     * @return 実際に消費できた本数
     */
    public static int consumeMatchingAmmoReservingSlot(PlayerInventory inventory, ItemStack ammoSample,
                                                       int exactAmount, int reservedSlot) {
        if (inventory == null || ammoSample == null || exactAmount <= 0) {
            return 0;
        }
        int[] order = ammoSlotOrder();
        int[] amounts = new int[order.length];
        int reservedOrderIndex = -1;
        for (int i = 0; i < order.length; i++) {
            int slot = order[i];
            if (slot == reservedSlot) {
                reservedOrderIndex = i;
            }
            ItemStack item = inventory.getItem(slot);
            if (item != null && item.isSimilar(ammoSample)) {
                amounts[i] = item.getAmount();
            }
        }
        int[] takes = CrossbowAmmoStorage.planSlotConsumption(amounts, reservedOrderIndex, exactAmount);
        int takenTotal = 0;
        for (int i = 0; i < order.length; i++) {
            int take = takes[i];
            if (take <= 0) {
                continue;
            }
            int slot = order[i];
            ItemStack item = inventory.getItem(slot);
            if (item == null) {
                continue;
            }
            int actual = Math.min(take, item.getAmount());
            item.setAmount(item.getAmount() - actual);
            inventory.setItem(slot, item.getAmount() == 0 ? null : item);
            takenTotal += actual;
        }
        return takenTotal;
    }

    private static int[] ammoSlotOrder() {
        int[] slots = new int[37];
        slots[0] = 40;
        for (int i = 0; i < 36; i++) {
            slots[i + 1] = i;
        }
        return slots;
    }

    private boolean pay(Player player,ItemStack weapon,EquipmentSlot hand,ItemStack ammo) {
        if(player.getGameMode()==GameMode.CREATIVE) return true;
        boolean infinity=weapon.getType()==Material.BOW && ammo.getType()==Material.ARROW
                && weapon.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.INFINITY)>0;
        var config=plugin.getConfigManager().getEnchantmentsConfig();
        int ammoCost=infinity?0:config.getInt("enchantments.burst.extra-ammo-per-volley",1);
        int durability=config.getInt("enchantments.burst.extra-durability-per-volley",1)*(ammo.getType()==Material.FIREWORK_ROCKET?3:1);
        var inventory=player.getInventory();
        int total = countMatchingAmmo(inventory, ammo);
        if(total<ammoCost) return false;
        if(!hasEnoughDurability(weapon, durability)) return false;
        consumeMatchingAmmo(inventory, ammo, ammoCost);
        if(durability>0) player.damageItemStack(hand,durability);
        return true;
    }

    private boolean payDurabilityOnly(Player player, ItemStack weapon, EquipmentSlot hand, ItemStack ammo) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        var config = plugin.getConfigManager().getEnchantmentsConfig();
        int durability = config.getInt("enchantments.burst.extra-durability-per-volley", 1)
                * (ammo.getType() == Material.FIREWORK_ROCKET ? 3 : 1);
        if (!hasEnoughDurability(weapon, durability)) {
            return false;
        }
        if (durability > 0) {
            player.damageItemStack(hand, durability);
        }
        return true;
    }

    private static boolean hasEnoughDurability(ItemStack weapon, int durability) {
        if (durability <= 0) {
            return true;
        }
        if (weapon.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable damage && !damage.isUnbreakable()) {
            int max = damage.hasMaxDamage() ? damage.getMaxDamage() : weapon.getType().getMaxDurability();
            return max <= 0 || damage.getDamage() + durability < max;
        }
        return true;
    }

    public void clear(Player player) { volleys.keySet().removeIf(key->key.player().equals(player.getUniqueId()));ready.keySet().removeIf(key->key.startsWith(player.getUniqueId()+":")); }
    public void shutdown() { volleys.clear();ready.clear();consumedTokens.clear(); }
}
