package net.akabox.enhancedenchantbook.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Extra potion effects belong to this shot, never to the ammunition recovered from it. */
public final class EffectArrowAmmo {
    private static final NamespacedKey ORIGINAL = new NamespacedKey("enhancedenchantbook", "original_arrow_ammo");
    private EffectArrowAmmo() {}

    public static void remember(AbstractArrow arrow) {
        var data = arrow.getPersistentDataContainer();
        if (!data.has(ORIGINAL, PersistentDataType.BYTE_ARRAY)) {
            ItemStack original = arrow.getItemStack().clone();
            original.setAmount(1);
            data.set(ORIGINAL, PersistentDataType.BYTE_ARRAY, original.serializeAsBytes());
        }
    }

    public static ItemStack original(AbstractArrow arrow) {
        byte[] bytes = arrow.getPersistentDataContainer().get(ORIGINAL, PersistentDataType.BYTE_ARRAY);
        return bytes == null ? null : ItemStack.deserializeBytes(bytes);
    }

    public static void restoreGrounded(AbstractArrow arrow) {
        ItemStack original = original(arrow);
        if (original != null) arrow.setItemStack(original);
    }
}
