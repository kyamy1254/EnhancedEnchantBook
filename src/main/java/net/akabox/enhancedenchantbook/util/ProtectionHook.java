package net.akabox.enhancedenchantbook.util;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

/**
 * 外部保護プラグイン (WorldGuard, Towny, GriefPrevention等) との連携判定
 */
public final class ProtectionHook {
    private static boolean checking;
    public static boolean isChecking() { return checking; }

    private ProtectionHook() {
    }

    /**
     * 指定ブロックをプレイヤーが破壊可能かどうかを擬似イベントで判定
     *
     * @param plugin プラグインインスタンス
     * @param player プレイヤー
     * @param block  対象ブロック
     * @return 破壊可能なら true, 保護等でキャンセルされた場合は false
     */
    public static boolean canBreak(EnhancedEnchantBookPlugin plugin, Player player, Block block) {
        if (!plugin.getConfigManager().getConfig().getBoolean("protection.check-block-break", true)) {
            return true;
        }

        BlockBreakEvent testEvent = new BlockBreakEvent(block, player);
        checking = true;
        try { Bukkit.getPluginManager().callEvent(testEvent); }
        finally { checking = false; }
        return !testEvent.isCancelled();
    }
    public static boolean canTill(EnhancedEnchantBookPlugin plugin, Player player, Block block) {
        if (!plugin.getConfigManager().getConfig().getBoolean("protection.check-block-break", true)) return true;
        var event = new org.bukkit.event.player.PlayerInteractEvent(player, org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(), block, org.bukkit.block.BlockFace.UP, org.bukkit.inventory.EquipmentSlot.HAND);
        checking = true;
        try { Bukkit.getPluginManager().callEvent(event); }
        finally { checking = false; }
        return event.useInteractedBlock() != org.bukkit.event.Event.Result.DENY && event.useItemInHand() != org.bukkit.event.Event.Result.DENY;
    }
}
