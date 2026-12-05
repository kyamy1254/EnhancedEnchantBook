package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PrepaidAmmoAndOverloadTest {

    @Test
    void overloadAmmoRestrictionAllowsAllArrowTypesAndRejectsFireworks() {
        assertTrue(CrossbowAmmoStorage.isArrowAmmo(Material.ARROW));
        assertTrue(CrossbowAmmoStorage.isArrowAmmo(Material.SPECTRAL_ARROW));
        assertTrue(CrossbowAmmoStorage.isArrowAmmo(Material.TIPPED_ARROW));
        assertFalse(CrossbowAmmoStorage.isArrowAmmo(Material.FIREWORK_ROCKET));
        assertTrue(CrossbowAmmoStorage.isFireworkAmmo(Material.FIREWORK_ROCKET));
    }

    @Test
    void vanillaCrossbowAmmoSlotPrioritizesOffhandIncludingFireworksAndOnlyArrowsInStorage() {
        Material[] storageWithFireworkAndArrow = {Material.FIREWORK_ROCKET, Material.ARROW};
        int[] amounts = {64, 16};

        // オフハンドに花火があればオフハンド優先（オーバーロードではこれを見て装填キャンセル）
        assertEquals(40, CrossbowAmmoStorage.selectVanillaLoadAmmoSlot(
                Material.FIREWORK_ROCKET, 5, storageWithFireworkAndArrow, amounts));

        // オフハンドが空ならストレージ内の花火は無視して矢スロットを選ぶ
        assertEquals(1, CrossbowAmmoStorage.selectVanillaLoadAmmoSlot(
                Material.AIR, 0, storageWithFireworkAndArrow, amounts));

        // オフハンドに矢がない & ストレージに花火のみなら装填対象なし (-1)
        assertEquals(-1, CrossbowAmmoStorage.selectVanillaLoadAmmoSlot(
                Material.SHIELD, 1, new Material[]{Material.FIREWORK_ROCKET}, new int[]{32}));

        // オフハンドにクロスボウ・メインハンドにロケット花火を持っている場合はメインハンドスロットが選ばれる（オーバーロードで装填拒否できる）
        assertEquals(3, CrossbowAmmoStorage.selectVanillaLoadAmmoSlot(
                Material.CROSSBOW, 1, Material.FIREWORK_ROCKET, 16, 3,
                storageWithFireworkAndArrow, amounts));
    }

    @Test
    void prepaidCalculationsAlwaysReservePrimaryArrowAndNeverWasteRemainders() {
        // オーバーロード: 1本目はバニラが消費するため残りのみ一括消費
        assertEquals(0, CrossbowAmmoStorage.computeExtraTake(0, 1, 63));
        assertEquals(0, CrossbowAmmoStorage.computeExtraTake(1, 1, 63));
        assertEquals(19, CrossbowAmmoStorage.computeExtraTake(20, 1, 63));
        assertEquals(63, CrossbowAmmoStorage.computeExtraTake(64, 1, 63));
        assertEquals(63, CrossbowAmmoStorage.computeExtraTake(128, 1, 63));

        // クリエイティブ / consumeItem=false 時
        assertEquals(63, CrossbowAmmoStorage.computeExtraTake(64, 0, 63));

        // クロスボウバースト: 初弾1本を残したうえで、extra-ammo-per-volley 単位でのみ先払い（端数消費なし）
        var planInsufficient = CrossbowAmmoStorage.computeBurstTake(1, 1, 3, 1);
        assertEquals(0, planInsufficient.prepaidVolleys());
        assertEquals(0, planInsufficient.extraAmmoToConsume());

        var planPartial = CrossbowAmmoStorage.computeBurstTake(3, 1, 3, 1);
        assertEquals(2, planPartial.prepaidVolleys());
        assertEquals(2, planPartial.extraAmmoToConsume());

        // extra-ammo-per-volley=2、手持ち4本 → 初弾1本を引いた残り3本から1回分(2本)だけ消費し端数1本を残す
        var planOddRemainder = CrossbowAmmoStorage.computeBurstTake(4, 1, 3, 2);
        assertEquals(1, planOddRemainder.prepaidVolleys());
        assertEquals(2, planOddRemainder.extraAmmoToConsume());

        // extra-ammo-per-volley=0 なら手持ちが1本以上あれば満額発射、消費0
        var freeVolley = CrossbowAmmoStorage.computeBurstTake(1, 1, 3, 0);
        assertEquals(3, freeVolley.prepaidVolleys());
        assertEquals(0, freeVolley.extraAmmoToConsume());
    }

    @Test
    void slotConsumptionReservesPrimarySlotToPreventCrossbowAmmoMismatch() {
        // オフハンド(idx=0): ARROW x1, 別スロット(idx=2): ARROW x10
        // 10本先払いする場合、予約スロット0は1本残してスロット2から全10本消費すること
        int[] amounts = {1, 0, 10};
        int[] takes = CrossbowAmmoStorage.planSlotConsumption(amounts, 0, 10);
        assertArrayEquals(new int[]{0, 0, 10}, takes);

        // オフハンド(idx=0)のみに20本ある場合: 初弾1本を残して19本のみ消費すること
        int[] singleStack = {20};
        int[] singleTakes = CrossbowAmmoStorage.planSlotConsumption(singleStack, 0, 63);
        assertArrayEquals(new int[]{19}, singleTakes);

        // オフハンド(idx=0)に5本、スロット1(idx=1)に10本、wantExtra=12:
        // スロット1から10本、予約スロット0から残りの2本（初弾1本は必ず残る）を消費すること
        int[] split = {5, 10};
        int[] splitTakes = CrossbowAmmoStorage.planSlotConsumption(split, 0, 12);
        assertArrayEquals(new int[]{2, 10}, splitTakes);
    }
}
