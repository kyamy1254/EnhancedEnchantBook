package net.akabox.enhancedenchantbook.anvil;

/** Pure cost arithmetic: native fees are already included and must never be charged twice. */
public final class AnvilCosts {
    private AnvilCosts() {}

    public static int mergeLevel(int first, int second, int limit) {
        return Math.max(first, Math.min(Math.max(1, limit), first > 0 && first == second ? first + 1 : second));
    }

    public static int missingLevels(int desired, int nativeResult) {
        return Math.max(0, desired - nativeResult);
    }

    public static int total(int nativeCost, long supplement, double multiplier, boolean bypass, int cap) {
        double added = Math.ceil(Math.max(0, supplement) * Math.max(0, multiplier));
        long cost = (long) Math.min(Integer.MAX_VALUE - 1.0, Math.max(0, nativeCost) + added);
        return (int) Math.max(1, bypass ? Math.min(cost, Math.max(1, cap)) : cost);
    }

    public static int nextPriorWork(int first, int second) {
        return (int) Math.min(Integer.MAX_VALUE, 2L * Math.max(0, Math.max(first, second)) + 1);
    }

    public static boolean renamed(String requested, String current, boolean customName) {
        return requested != null && (requested.isBlank() ? customName : !requested.equals(current));
    }

    public static boolean tooExpensive(int cost, boolean bypass, boolean creative) {
        return !bypass && !creative && cost >= 40;
    }
}
