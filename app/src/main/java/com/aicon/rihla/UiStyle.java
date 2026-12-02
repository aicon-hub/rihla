package com.aicon.rihla;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ProgressBar;
import android.widget.RadioButton;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.widget.CompoundButtonCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Single place for all theming, the same role UiStyle plays in CaM:
 * every screen calls UiStyle.apply(this) before setContentView.
 * Theme mode, accent colour, AMOLED-black, colour-theme palettes and
 * per-role custom colours are all user-customizable.
 */
public class UiStyle {
    public static final String PREFS = "uistyle";
    public static final String KEY_MODE = "mode";       // system | light | dark | black
    public static final String KEY_ACCENT = "accent";   // orange | teal | blue | green | rose | sand | you
    public static final String KEY_CURRENCY = "currency";
    public static final String KEY_PALETTE = "palette"; // "" = default AiCoN, else a PALETTES key
    public static final String KEY_C_PRIMARY = "c_primary";
    public static final String KEY_C_SECONDARY = "c_secondary";
    public static final String KEY_C_BACKGROUND = "c_background";
    public static final String KEY_C_SURFACE = "c_surface";
    private static final String[] CUSTOM_KEYS = {KEY_C_PRIMARY, KEY_C_SECONDARY, KEY_C_BACKGROUND, KEY_C_SURFACE};

    /** His colour-theme palettes, dark to light, 6 shades each. */
    public static class Palette {
        public final String key, name;
        public final int[] shades;
        public final int styleRes;
        Palette(String key, String name, String[] hex, int styleRes) {
            this.key = key; this.name = name; this.styleRes = styleRes;
            this.shades = new int[hex.length];
            for (int i = 0; i < hex.length; i++) this.shades[i] = Color.parseColor("#" + hex[i]);
        }
    }

    public static final Palette[] PALETTES = {
            new Palette("midnight_emerald", "Midnight Emerald", new String[]{"071D16","0E3B2E","174D38","2E7D5B","5EBE97","D6F7E8"}, R.style.ThemeOverlay_Rihla_Palette_MidnightEmerald),
            new Palette("sunset_coral", "Sunset Coral", new String[]{"351016","A52E36","E25454","FF806A","FFB29D","FFE5DE"}, R.style.ThemeOverlay_Rihla_Palette_SunsetCoral),
            new Palette("arctic_ice", "Arctic Ice", new String[]{"0B2A3D","104E6F","1E7EA0","4DB6D6","A9E4F7","E6F8FF"}, R.style.ThemeOverlay_Rihla_Palette_ArcticIce),
            new Palette("royal_sapphire", "Royal Sapphire", new String[]{"091747","0D2C8E","1746A2","3B82F6","7DB2FF","E6F0FF"}, R.style.ThemeOverlay_Rihla_Palette_RoyalSapphire),
            new Palette("champagne_gold", "Champagne Gold", new String[]{"2E1A05","5C3311","A66B2E","D1A450","F2D7A4","FFF5E1"}, R.style.ThemeOverlay_Rihla_Palette_ChampagneGold),
            new Palette("dusty_rose", "Dusty Rose", new String[]{"381A27","6E2D40","98546D","C27C92","E7A9BA","F7E4E9"}, R.style.ThemeOverlay_Rihla_Palette_DustyRose),
            new Palette("cyber_lime", "Cyber Lime", new String[]{"0B1405","1F3D0D","4A7C0E","8FD728","C7F45B","EAFED6"}, R.style.ThemeOverlay_Rihla_Palette_CyberLime),
            new Palette("teal_ocean", "Teal Ocean", new String[]{"062C30","0B6B6E","0FA3A8","2ED4C7","82ECE4","D9FAF6"}, R.style.ThemeOverlay_Rihla_Palette_TealOcean),
            new Palette("amethyst", "Amethyst", new String[]{"24103D","4B1E7A","7038A5","A56DE2","D6B6F5","F3E8FF"}, R.style.ThemeOverlay_Rihla_Palette_Amethyst),
            new Palette("burnt_copper", "Burnt Copper", new String[]{"3B1F0E","6A2E14","A14E22","D2693C","E8A067","FCE9D8"}, R.style.ThemeOverlay_Rihla_Palette_BurntCopper),
    };

    public static Palette paletteFor(String key) {
        for (Palette p : PALETTES) if (p.key.equals(key)) return p;
        return null;
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void clearCustom(SharedPreferences.Editor e) {
        for (String k : CUSTOM_KEYS) e.remove(k);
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
        SharedPreferences p = prefs(a);
        String paletteKey = p.getString(KEY_PALETTE, "");
        Palette palette = paletteFor(paletteKey);
        if (palette != null) {
            a.getTheme().applyStyle(palette.styleRes, true);
        } else {
            String accent = p.getString(KEY_ACCENT, "orange");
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
        if (hasCustom(p) && a instanceof AppCompatActivity) installCustomTint((AppCompatActivity) a, p);
    }

    public static boolean hasCustom(SharedPreferences p) {
        for (String k : CUSTOM_KEYS) if (p.contains(k)) return true;
        return false;
    }

    /** Effective colour for a role: the user's override if set, else the live theme value. */
    public static int resolveColor(Context c, String prefKey, int themeAttr) {
        SharedPreferences p = prefs(c);
        if (p.contains(prefKey)) return p.getInt(prefKey, Color.BLACK);
        TypedValue tv = new TypedValue();
        c.getTheme().resolveAttribute(themeAttr, tv, true);
        if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) return tv.data;
        if (tv.resourceId != 0) return ContextCompat.getColor(c, tv.resourceId);
        return Color.BLACK;
    }

    private static double luminance(int color) {
        double[] ch = {Color.red(color) / 255.0, Color.green(color) / 255.0, Color.blue(color) / 255.0};
        double[] lin = new double[3];
        for (int i = 0; i < 3; i++) lin[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * lin[0] + 0.7152 * lin[1] + 0.0722 * lin[2];
    }

    public static int bestOnColor(int bg) {
        double l = luminance(bg);
        double cw = (1.05) / (l + 0.05);
        double cb = (l + 0.05) / 0.05;
        return cw >= cb ? Color.WHITE : 0xFF101010;
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static void installCustomTint(AppCompatActivity a, SharedPreferences p) {
        final int primary = resolveColor(a, KEY_C_PRIMARY, androidx.appcompat.R.attr.colorPrimary);
        final int secondary = resolveColor(a, KEY_C_SECONDARY, com.google.android.material.R.attr.colorSecondary);
        final int surface = resolveColor(a, KEY_C_SURFACE, com.google.android.material.R.attr.colorSurface);
        final boolean customBg = p.contains(KEY_C_BACKGROUND);
        final boolean customSurface = p.contains(KEY_C_SURFACE);
        if (customBg) {
            int bg = resolveColor(a, KEY_C_BACKGROUND, android.R.attr.colorBackground);
            a.getWindow().setBackgroundDrawable(new ColorDrawable(bg));
        }
        if (customSurface) {
            a.getWindow().setStatusBarColor(surface);
            a.getWindow().setNavigationBarColor(surface);
        }
        final AppCompatDelegate delegate = a.getDelegate();
        a.getLayoutInflater().setFactory2(new LayoutInflater.Factory2() {
            @Override
            public View onCreateView(View parent, String name, Context context, AttributeSet attrs) {
                View v = delegate.createView(parent, name, context, attrs);
                if (v != null) tint(v);
                return v;
            }

            @Override
            public View onCreateView(String name, Context context, AttributeSet attrs) {
                return onCreateView(null, name, context, attrs);
            }

            private void tint(View v) {
                if (v instanceof FloatingActionButton) {
                    FloatingActionButton f = (FloatingActionButton) v;
                    f.setBackgroundTintList(ColorStateList.valueOf(primary));
                    f.setImageTintList(ColorStateList.valueOf(bestOnColor(primary)));
                } else if (v instanceof MaterialButton) {
                    MaterialButton b = (MaterialButton) v;
                    ColorStateList t = b.getBackgroundTintList();
                    if (t != null && Color.alpha(t.getDefaultColor()) > 200) {
                        b.setBackgroundTintList(ColorStateList.valueOf(primary));
                        b.setTextColor(bestOnColor(primary));
                    }
                } else if (v instanceof RadioButton || v instanceof CheckBox) {
                    CompoundButtonCompat.setButtonTintList((CompoundButton) v, controlTint(primary));
                } else if (v instanceof TextInputLayout) {
                    TextInputLayout t = (TextInputLayout) v;
                    t.setBoxStrokeColor(primary);
                    t.setHintTextColor(ColorStateList.valueOf(primary));
                } else if (v instanceof BottomNavigationView) {
                    BottomNavigationView n = (BottomNavigationView) v;
                    ColorStateList c = new ColorStateList(
                            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{-android.R.attr.state_checked}},
                            new int[]{primary, 0xFF8A8A8A});
                    n.setItemIconTintList(c);
                    n.setItemTextColor(c);
                } else if (v instanceof Chip) {
                    Chip ch = (Chip) v;
                    ch.setChipBackgroundColor(new ColorStateList(
                            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{-android.R.attr.state_checked}},
                            new int[]{withAlpha(secondary, 70), Color.TRANSPARENT}));
                } else if (v instanceof ProgressBar) {
                    ((ProgressBar) v).setIndeterminateTintList(ColorStateList.valueOf(primary));
                    ((ProgressBar) v).setProgressTintList(ColorStateList.valueOf(primary));
                } else if (v instanceof MaterialToolbar && customSurface) {
                    ((MaterialToolbar) v).setBackgroundColor(surface);
                }
            }
        });
    }

    private static ColorStateList controlTint(int color) {
        return new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{-android.R.attr.state_checked}},
                new int[]{color, 0xFF9E9E9E});
    }

    public static String defaultCurrency(Context c) {
        return prefs(c).getString(KEY_CURRENCY, "INR");
    }
}
