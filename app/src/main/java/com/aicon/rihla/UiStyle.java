package com.aicon.rihla;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;

/**
 * Single place for all theming, the same role UiStyle plays in CaM:
 * every screen calls UiStyle.apply(this) before setContentView.
 * Theme mode, accent colour and AMOLED-black are user-customizable.
 */
public class UiStyle {
    public static final String PREFS = "uistyle";
    public static final String KEY_MODE = "mode";       // system | light | dark | black
    public static final String KEY_ACCENT = "accent";   // orange | teal | blue | green | rose | sand | you
    public static final String KEY_CURRENCY = "currency";

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void applyNightMode(Context c) {
        String mode = prefs(c).getString(KEY_MODE, "system");
        int m = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        if ("light".equals(mode)) m = AppCompatDelegate.MODE_NIGHT_NO;
        else if ("dark".equals(mode) || "black".equals(mode)) m = AppCompatDelegate.MODE_NIGHT_YES;
        AppCompatDelegate.setDefaultNightMode(m);
    }

    public static void apply(Activity a) {
        applyNightMode(a);
        String mode = prefs(a).getString(KEY_MODE, "system");
        if ("black".equals(mode)) a.setTheme(R.style.Theme_Rihla_Black);
        else a.setTheme(R.style.Theme_Rihla);
        String accent = prefs(a).getString(KEY_ACCENT, "orange");
        switch (accent) {
            case "teal": a.getTheme().applyStyle(R.style.ThemeOverlay_Rihla_Teal, true); break;
            case "blue": a.getTheme().applyStyle(R.style.ThemeOverlay_Rihla_Blue, true); break;
            case "green": a.getTheme().applyStyle(R.style.ThemeOverlay_Rihla_Green, true); break;
            case "rose": a.getTheme().applyStyle(R.style.ThemeOverlay_Rihla_Rose, true); break;
            case "sand": a.getTheme().applyStyle(R.style.ThemeOverlay_Rihla_Sand, true); break;
            case "you": DynamicColors.applyToActivityIfAvailable(a); break;
            default: break; // AiCoN orange, the default
        }
    }

    public static String defaultCurrency(Context c) {
        return prefs(c).getString(KEY_CURRENCY, "INR");
    }
}
