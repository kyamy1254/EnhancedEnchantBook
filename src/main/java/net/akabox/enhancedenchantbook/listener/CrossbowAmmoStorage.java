package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * クロスボウの装填時一括先払い弾薬（バースト / オーバーロード）の計算およびPDC永続化を管理する。
 */
public final class CrossbowAmmoStorage {

    /** バースト装填時の消費・発射計画。 */
    public record BurstPlan(int prepaidVolleys, int extraAmmoToConsume) {}

    /** オーバーロード装填時の先払い弾薬データ。 */
    public record OverloadPayload(int extraArrows, ItemStack ammoSample, String token, boolean paidWithAmmo) {}

    private final NamespacedKey burstVolleysKey;
    private final NamespacedKey burstTokenKey;
    private final NamespacedKey burstPaidKey;
    private final NamespacedKey overloadCountKey;
    private final NamespacedKey overloadAmmoKey;
    private final NamespacedKey overloadTokenKey;
    private final NamespacedKey overloadPaidKey;

    public CrossbowAmmoStorage(Plugin plugin) {
        this.burstVolleysKey = new NamespacedKey(plugin, "prepaid_burst_volleys");
        this.burstTokenKey = new NamespacedKey(plugin, "prepaid_burst_token");
        this.burstPaidKey = new NamespacedKey(plugin, "prepaid_burst_paid");
        this.overloadCountKey = new NamespacedKey(plugin, "prepaid_overload_count");
        this.overloadAmmoKey = new NamespacedKey(plugin, "prepaid_overload_ammo");
        this.overloadTokenKey = new NamespacedKey(plugin, "prepaid_overload_token");
        this.overloadPaidKey = new NamespacedKey(plugin, "prepaid_overload_paid");
    }

    /** オーバーロードが許可する矢系弾薬か判定する（ロケット花火は除外）。 */
    public static boolean isArrowAmmo(Material type) {
        return type == Material.ARROW || type == Material.SPECTRAL_ARROW || type == Material.TIPPED_ARROW;
    }

    /** ロケット花火か判定する。 */
    public static boolean isFireworkAmmo(Material type) {
        return type == Material.FIREWORK_ROCKET;
    }

    /**
     * バニラクロスボウ装填仕様と同じ優先順（オフハンドの矢/花火 → インベントリの矢）で装填対象スロットを特定する。
     * メインハンドを確認しない簡易版（互換用）。
     */
    public static int selectVanillaLoadAmmoSlot(Material offhandType, int offhandAmount,
                                                Material[] storageTypes, int[] storageAmounts) {
        return selectVanillaLoadAmmoSlot(offhandType, offhandAmount, null, 0, -1, storageTypes, storageAmounts);
    }

    /**
     * バニラクロスボウ装填仕様と同じ優先順（オフハンドの矢/花火 → メインハンドの矢/花火 → インベントリの矢）で装填対象スロットを特定する。
     */
    public static int selectVanillaLoadAmmoSlot(Material offhandType, int offhandAmount,
                                                Material mainhandType, int mainhandAmount, int heldSlot,
                                                Material[] storageTypes, int[] storageAmounts) {
        if (offhandType != null && offhandAmount > 0 && (isArrowAmmo(offhandType) || isFireworkAmmo(offhandType))) {
            return 40;
        }
        if (heldSlot >= 0 && mainhandType != null && mainhandAmount > 0
                && (isArrowAmmo(mainhandType) || isFireworkAmmo(mainhandType))) {
            return heldSlot;
        }
        if (storageTypes == null || storageAmounts == null) {
            return -1;
        }
        int len = Math.min(storageTypes.length, storageAmounts.length);
        for (int i = 0; i < len; i++) {
            Material type = storageTypes[i];
            if (type != null && storageAmounts[i] > 0 && isArrowAmmo(type)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 初弾（バニラ装填1本分）を残した上で追加先払いできる最大本数を算出する。
     */
    public static int computeExtraTake(int totalAvailable, int reserveForVanillaPrimary, int maxExtra) {
        int remaining = Math.max(0, totalAvailable - Math.max(0, reserveForVanillaPrimary));
        return Math.min(remaining, Math.max(0, maxExtra));
    }

    /**
     * バースト用の先払い回数と消費弾数を算出する。1回分に満たない端数の矢は消費しない。
     */
    public static BurstPlan computeBurstTake(int totalAvailable, int reserveForVanillaPrimary,
                                             int maxVolleys, int ammoPerVolley) {
        if (maxVolleys <= 0) {
            return new BurstPlan(0, 0);
        }
        if (ammoPerVolley <= 0) {
            return new BurstPlan(maxVolleys, 0);
        }
        int usable = Math.max(0, totalAvailable - Math.max(0, reserveForVanillaPrimary));
        int volleys = Math.min(maxVolleys, usable / ammoPerVolley);
        return new BurstPlan(volleys, volleys * ammoPerVolley);
    }

    /**
     * 初弾1本を消費する優先スロット {@code reservedIndex} に最低1本を残しつつ、
     * 他スロットから優先して {@code wantExtra} 本を消費する各スロット消費計画を算出する。
     */
    public static int[] planSlotConsumption(int[] amounts, int reservedIndex, int wantExtra) {
        if (amounts == null) {
            return new int[0];
        }
        int[] takes = new int[amounts.length];
        int remaining = Math.max(0, wantExtra);
        if (remaining == 0) {
            return takes;
        }
        for (int i = 0; i < amounts.length && remaining > 0; i++) {
            if (i == reservedIndex || amounts[i] <= 0) {
                continue;
            }
            int take = Math.min(remaining, amounts[i]);
            takes[i] = take;
            remaining -= take;
        }
        if (remaining > 0 && reservedIndex >= 0 && reservedIndex < amounts.length) {
            int availableInReserved = Math.max(0, amounts[reservedIndex] - 1);
            takes[reservedIndex] = Math.min(remaining, availableInReserved);
        }
        return takes;
    }

    /** バーストの先払い回数をアイテムメタに書き込む。 */
    public void writePrepaidBurst(ItemMeta meta, int volleys, String token, boolean paidWithAmmo) {
        if (meta == null) {
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (volleys <= 0) {
            pdc.remove(burstVolleysKey);
            pdc.remove(burstTokenKey);
            pdc.remove(burstPaidKey);
            return;
        }
        pdc.set(burstVolleysKey, PersistentDataType.INTEGER, volleys);
        pdc.set(burstTokenKey, PersistentDataType.STRING, token);
        pdc.set(burstPaidKey, PersistentDataType.BYTE, (byte) (paidWithAmmo ? 1 : 0));
    }

    /** バーストの先払い回数とトークンを読み取る（存在しない場合は null）。 */
    public BurstTicket readPrepaidBurst(ItemStack crossbow) {
        if (crossbow == null || !crossbow.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer pdc = crossbow.getItemMeta().getPersistentDataContainer();
        Integer volleys = pdc.get(burstVolleysKey, PersistentDataType.INTEGER);
        String token = pdc.get(burstTokenKey, PersistentDataType.STRING);
        if (volleys == null || volleys <= 0 || token == null || token.isBlank()) {
            return null;
        }
        Byte paid = pdc.get(burstPaidKey, PersistentDataType.BYTE);
        return new BurstTicket(volleys, token, paid != null && paid == (byte) 1);
    }

    public record BurstTicket(int volleys, String token, boolean paidWithAmmo) {}

    /** 指定トークンに一致する場合のみバーストPDCを除去する。 */
    public void clearPrepaidBurst(ItemStack crossbow, String expectedToken) {
        if (crossbow == null || !crossbow.hasItemMeta()) {
            return;
        }
        ItemMeta meta = crossbow.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String currentToken = pdc.get(burstTokenKey, PersistentDataType.STRING);
        if (expectedToken != null && !expectedToken.equals(currentToken)) {
            return;
        }
        pdc.remove(burstVolleysKey);
        pdc.remove(burstTokenKey);
        pdc.remove(burstPaidKey);
        crossbow.setItemMeta(meta);
    }

    /** オーバーロードの先払い弾数と弾薬種別をアイテムメタに書き込む。 */
    public void writePrepaidOverload(ItemMeta meta, int extraArrows, ItemStack ammoSample, String token, boolean paidWithAmmo) {
        if (meta == null) {
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (extraArrows <= 0 || ammoSample == null || !isArrowAmmo(ammoSample.getType())) {
            pdc.remove(overloadCountKey);
            pdc.remove(overloadAmmoKey);
            pdc.remove(overloadTokenKey);
            pdc.remove(overloadPaidKey);
            return;
        }
        pdc.set(overloadCountKey, PersistentDataType.INTEGER, extraArrows);
        pdc.set(overloadAmmoKey, PersistentDataType.BYTE_ARRAY, ammoSample.asOne().serializeAsBytes());
        pdc.set(overloadTokenKey, PersistentDataType.STRING, token);
        pdc.set(overloadPaidKey, PersistentDataType.BYTE, (byte) (paidWithAmmo ? 1 : 0));
    }

    /** オーバーロードの先払い弾薬情報を読み取る（存在しない場合は null）。 */
    public OverloadPayload readPrepaidOverload(ItemStack crossbow) {
        if (crossbow == null || !crossbow.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer pdc = crossbow.getItemMeta().getPersistentDataContainer();
        Integer count = pdc.get(overloadCountKey, PersistentDataType.INTEGER);
        byte[] bytes = pdc.get(overloadAmmoKey, PersistentDataType.BYTE_ARRAY);
        String token = pdc.get(overloadTokenKey, PersistentDataType.STRING);
        if (count == null || count <= 0 || bytes == null || bytes.length == 0 || token == null || token.isBlank()) {
            return null;
        }
        Byte paid = pdc.get(overloadPaidKey, PersistentDataType.BYTE);
        try {
            ItemStack sample = ItemStack.deserializeBytes(bytes);
            if (!isArrowAmmo(sample.getType())) {
                return null;
            }
            return new OverloadPayload(count, sample.asOne(), token, paid != null && paid == (byte) 1);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 指定トークンに一致する場合のみオーバーロードPDCを除去する。 */
    public void clearPrepaidOverload(ItemStack crossbow, String expectedToken) {
        if (crossbow == null || !crossbow.hasItemMeta()) {
            return;
        }
        ItemMeta meta = crossbow.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String currentToken = pdc.get(overloadTokenKey, PersistentDataType.STRING);
        if (expectedToken != null && !expectedToken.equals(currentToken)) {
            return;
        }
        pdc.remove(overloadCountKey);
        pdc.remove(overloadAmmoKey);
        pdc.remove(overloadTokenKey);
        pdc.remove(overloadPaidKey);
        crossbow.setItemMeta(meta);
    }
}
