package tech.syren_dev.mod.vwam.villager;

import java.util.Locale;
import java.util.Map;

public final class RomanNumerals {
    private static final int[] VALUES = {
            1000, 900, 500, 400,
            100, 90, 50, 40,
            10, 9, 5, 4,
            1
    };

    private static final String[] SYMBOLS = {
            "M", "CM", "D", "CD",
            "C", "XC", "L", "XL",
            "X", "IX", "V", "IV",
            "I"
    };

    private static final Map<Character, Integer> ROMAN_VALUE = Map.of(
            'I', 1,
            'V', 5,
            'X', 10,
            'L', 50,
            'C', 100,
            'D', 500,
            'M', 1000
    );

    private RomanNumerals() {
    }

    public static String toRoman(int number) {
        if (number <= 0) {
            return String.valueOf(number);
        }

        StringBuilder sb = new StringBuilder();
        int remaining = number;
        for (int i = 0; i < VALUES.length; i++) {
            while (remaining >= VALUES[i]) {
                sb.append(SYMBOLS[i]);
                remaining -= VALUES[i];
            }
        }
        return sb.toString();
    }

    public static int fromRoman(String roman) {
        if (roman == null || roman.isBlank()) {
            return 0;
        }

        String normalized = roman.trim().toUpperCase(Locale.ROOT);
        int total = 0;

        for (int i = 0; i < normalized.length(); i++) {
            Integer current = ROMAN_VALUE.get(normalized.charAt(i));
            if (current == null) {
                return 0;
            }
            int next = 0;
            if (i + 1 < normalized.length()) {
                Integer n = ROMAN_VALUE.get(normalized.charAt(i + 1));
                if (n == null) {
                    return 0;
                }
                next = n;
            }

            if (current < next) {
                total -= current;
            } else {
                total += current;
            }
        }

        return total;
    }
}
