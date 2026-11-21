package com.aicon.rihla;

import java.util.Currency;
import java.util.Locale;

public class Money {
    public static String fmt(String currencyCode, long cents) {
        String sym = symbol(currencyCode);
        return sym + String.format(Locale.US, "%,.2f", cents / 100.0);
    }

    public static String symbol(String code) {
        try {
            return Currency.getInstance(code.toUpperCase(Locale.US)).getSymbol();
        } catch (Exception e) {
            return (code == null || code.isEmpty() ? "" : code + " ");
        }
    }

    public static long parse(String s) {
        if (s == null) return -1;
        s = s.trim().replace(",", "");
        if (s.isEmpty()) return -1;
        try {
            double d = Double.parseDouble(s);
            if (d < 0) return -1;
            return Math.round(d * 100.0);
        } catch (Exception e) {
            return -1;
        }
    }
}
