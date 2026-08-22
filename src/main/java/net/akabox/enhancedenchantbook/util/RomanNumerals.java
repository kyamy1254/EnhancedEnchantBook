package net.akabox.enhancedenchantbook.util;

import java.util.TreeMap;

/**
 * ローマ数字とアラビア数字の相互変換ユーティリティ
 */
public final class RomanNumerals {

    private static final TreeMap<Integer, String> MAP = new TreeMap<>();

    static {
        MAP.put(100, "C");
        MAP.put(90, "XC");
        MAP.put(50, "L");
        MAP.put(40, "XL");
        MAP.put(10, "X");
        MAP.put(9, "IX");
        MAP.put(5, "V");
        MAP.put(4, "IV");
        MAP.put(1, "I");
    }

    private RomanNumerals() {
    }

    /**
     * アラビア数字をローマ数字に変換 (1〜100)
     *
     * @param number 変換対象の整数
     * @return ローマ数字文字列 (例: 1 -> I, 6 -> VI, 10 -> X)
     */
    public static String toRoman(int number) {
        if (number <= 0) {
            return String.valueOf(number);
        }
        int l = MAP.floorKey(number);
        if (number == l) {
            return MAP.get(number);
        }
        return MAP.get(l) + toRoman(number - l);
    }

    /**
     * ローマ数字をアラビア数字に変換
     *
     * @param roman ローマ数字文字列
     * @return アラビア数字 (パース失敗時は -1)
     */
    public static int fromRoman(String roman) {
        if (roman == null || roman.isBlank()) {
            return -1;
        }
        String s = roman.trim().toUpperCase();
        int total = 0;
        int prevValue = 0;

        for (int i = s.length() - 1; i >= 0; i--) {
            int value = getRomanValue(s.charAt(i));
            if (value == -1) {
                return -1;
            }
            if (value < prevValue) {
                total -= value;
            } else {
                total += value;
            }
            prevValue = value;
        }
        return total > 0 ? total : -1;
    }

    private static int getRomanValue(char c) {
        return switch (c) {
            case 'I' -> 1;
            case 'V' -> 5;
            case 'X' -> 10;
            case 'L' -> 50;
            case 'C' -> 100;
            default -> -1;
        };
    }
}
