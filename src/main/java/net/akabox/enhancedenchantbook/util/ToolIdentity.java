package net.akabox.enhancedenchantbook.util;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.UUID;

/** Identity survives Bukkit's ItemStack wrappers and durability changes. */
public final class ToolIdentity {
    private static final NamespacedKey KEY = new NamespacedKey("enhancedenchantbook", "tool_identity");
    private ToolIdentity() {}
    public static String identify(ItemStack item) {
        var meta = item.getItemMeta();
        String id = meta.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        if (id == null) {
            id = UUID.randomUUID().toString();
            meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id);
            item.setItemMeta(meta);
        }
        return id;
    }
    public static boolean matches(ItemStack item, String id) {
        return item != null && !item.getType().isAir() && item.hasItemMeta()
                && id.equals(item.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING));
    }
}
