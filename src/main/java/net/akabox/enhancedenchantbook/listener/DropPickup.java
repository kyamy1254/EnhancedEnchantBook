package net.akabox.enhancedenchantbook.listener;

import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import java.util.Map;

/** Ownership applies to automatic collection and seed consumption, independently of pickup delay. */
final class DropPickup {
    private DropPickup() {}
    static boolean accessible(Player player,Item item) {
        return item.isValid() && player.isOnline() && !player.isDead() && player.getWorld().equals(item.getWorld())
                && item.canPlayerPickup() && (item.getOwner()==null || item.getOwner().equals(player.getUniqueId()));
    }
    static boolean collect(Player player,Item item) {
        if(!accessible(player,item)) return false;
        ItemStack stack=item.getItemStack().clone();int before=stack.getAmount();
        if(before<=0 || switch(stack.getType()) { case AIR,CAVE_AIR,VOID_AIR -> true;default -> false; }) return false;
        Map<Integer,ItemStack> rest=player.getInventory().addItem(stack);
        int after=rest.values().stream().mapToInt(ItemStack::getAmount).sum();
        if(after==0) item.remove();
        else if(after<before) { ItemStack remainder=item.getItemStack().clone();remainder.setAmount(after);item.setItemStack(remainder); }
        return after<before;
    }
}
