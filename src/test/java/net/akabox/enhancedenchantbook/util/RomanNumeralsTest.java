package net.akabox.enhancedenchantbook.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RomanNumeralsTest {

    @Test
    void testToRoman() {
        assertEquals("I", RomanNumerals.toRoman(1));
        assertEquals("II", RomanNumerals.toRoman(2));
        assertEquals("III", RomanNumerals.toRoman(3));
        assertEquals("IV", RomanNumerals.toRoman(4));
        assertEquals("V", RomanNumerals.toRoman(5));
        assertEquals("VI", RomanNumerals.toRoman(6));
        assertEquals("VII", RomanNumerals.toRoman(7));
        assertEquals("VIII", RomanNumerals.toRoman(8));
        assertEquals("IX", RomanNumerals.toRoman(9));
        assertEquals("X", RomanNumerals.toRoman(10));
        assertEquals("XI", RomanNumerals.toRoman(11));
        assertEquals("XV", RomanNumerals.toRoman(15));
        assertEquals("XX", RomanNumerals.toRoman(20));
        assertEquals("XL", RomanNumerals.toRoman(40));
        assertEquals("L", RomanNumerals.toRoman(50));
        assertEquals("XC", RomanNumerals.toRoman(90));
        assertEquals("C", RomanNumerals.toRoman(100));
    }

    @Test
    void testFromRoman() {
        assertEquals(1, RomanNumerals.fromRoman("I"));
        assertEquals(5, RomanNumerals.fromRoman("V"));
        assertEquals(6, RomanNumerals.fromRoman("VI"));
        assertEquals(10, RomanNumerals.fromRoman("X"));
        assertEquals(15, RomanNumerals.fromRoman("XV"));
        assertEquals(40, RomanNumerals.fromRoman("XL"));
        assertEquals(100, RomanNumerals.fromRoman("C"));
        assertEquals(-1, RomanNumerals.fromRoman("INVALID"));
    }
}
