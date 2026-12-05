package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 自動装填 (auto_shot) の弾薬選択優先順位テスト
 */
class AutoShotAmmoPriorityTest {

    @Test
    @DisplayName("オフハンドが空または非弾薬の場合、インベントリ後半にあっても通常矢が最優先で選ばれること")
    void selectsPlainArrowOverFireworksAndSpecialArrowsWhenOffhandEmpty() {
        Material[] types = new Material[]{
                Material.FIREWORK_ROCKET,
                Material.TIPPED_ARROW,
                Material.SPECTRAL_ARROW,
                Material.ARROW
        };
        int[] amounts = new int[]{16, 8, 4, 32};

        int slot = EnchantEventListener.selectCrossbowAmmoSlot(Material.AIR, 0, types, amounts);
        assertEquals(3, slot);

        // 盾など非弾薬がオフハンドにある場合も通常矢が最優先
        assertEquals(3, EnchantEventListener.selectCrossbowAmmoSlot(Material.SHIELD, 1, types, amounts));
    }

    @Test
    @DisplayName("オフハンドに弾薬（花火・効果付き矢・光の矢）がある場合はオフハンド(40)が最優先されること")
    void offhandAmmoTakesPriorityOverInventoryPlainArrow() {
        Material[] types = new Material[]{Material.ARROW};
        int[] amounts = new int[]{64};

        assertEquals(40, EnchantEventListener.selectCrossbowAmmoSlot(Material.FIREWORK_ROCKET, 5, types, amounts));
        assertEquals(40, EnchantEventListener.selectCrossbowAmmoSlot(Material.TIPPED_ARROW, 1, types, amounts));
        assertEquals(40, EnchantEventListener.selectCrossbowAmmoSlot(Material.SPECTRAL_ARROW, 2, types, amounts));
    }

    @Test
    @DisplayName("通常矢が存在しない場合はインベントリ内の特殊矢・花火へフォールバックすること")
    void fallsBackToOtherAmmoWhenNoPlainArrowExists() {
        Material[] types = new Material[]{
                null,
                Material.STONE,
                Material.SPECTRAL_ARROW,
                Material.FIREWORK_ROCKET
        };
        int[] amounts = new int[]{0, 64, 8, 16};

        assertEquals(2, EnchantEventListener.selectCrossbowAmmoSlot(Material.AIR, 0, types, amounts));
    }

    @Test
    @DisplayName("利用可能な弾薬が一切ない場合は-1を返すこと")
    void returnsMinusOneWhenNoAmmoAvailable() {
        Material[] types = new Material[]{Material.STONE, Material.ARROW};
        int[] amounts = new int[]{1, 0};

        assertEquals(-1, EnchantEventListener.selectCrossbowAmmoSlot(Material.AIR, 0, types, amounts));
        assertEquals(-1, EnchantEventListener.selectCrossbowAmmoSlot(null, 0, null, null));
    }
}
