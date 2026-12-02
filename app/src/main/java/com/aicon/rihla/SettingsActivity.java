package com.aicon.rihla;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class SettingsActivity extends AppCompatActivity {
    private static final String[] ACCENTS = {"orange", "teal", "blue", "green", "rose", "sand"};
    private static final int[] ACCENT_COLORS = {
            R.color.brand_orange, R.color.accent_teal, R.color.accent_blue,
            R.color.accent_green, R.color.accent_rose, R.color.accent_sand};

    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        LinearLayout c = findViewById(R.id.settings_container);

        c.addView(heading("Theme"));
        RadioGroup modes = new RadioGroup(this);
        String[][] opts = {{"system", "Follow system"}, {"light", "Light"}, {"dark", "Dark"}, {"black", "AMOLED black"}};
        String current = UiStyle.prefs(this).getString(UiStyle.KEY_MODE, "system");
        for (String[] o : opts) {
            RadioButton rb = new RadioButton(this);
            rb.setText(o[1]);
            rb.setTag(o[0]);
            rb.setPadding(8, 16, 8, 16);
            if (o[0].equals(current)) rb.setChecked(true);
            modes.addView(rb);
        }
        modes.setOnCheckedChangeListener((g, id) -> {
            View checked = g.findViewById(id);
            if (checked != null) {
                UiStyle.prefs(this).edit().putString(UiStyle.KEY_MODE, (String) checked.getTag()).apply();
                recreate();
            }
        });
        c.addView(modes);

        c.addView(heading("Accent colour"));
        LinearLayout swatches = new LinearLayout(this);
        swatches.setOrientation(LinearLayout.HORIZONTAL);
        String accent = UiStyle.prefs(this).getString(UiStyle.KEY_ACCENT, "orange");
        boolean paletteActive = !UiStyle.prefs(this).getString(UiStyle.KEY_PALETTE, "").isEmpty();
        for (int i = 0; i < ACCENTS.length; i++) {
            final String name = ACCENTS[i];
            View dot = new View(this);
            int size = dp(44);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            dot.setLayoutParams(lp);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(ContextCompat.getColor(this, ACCENT_COLORS[i]));
            if (name.equals(accent) && !paletteActive) g.setStroke(dp(3), 0xFFFFFFFF);
            dot.setBackground(g);
            dot.setOnClickListener(v -> {
                SharedPreferences.Editor e = UiStyle.prefs(this).edit().putString(UiStyle.KEY_ACCENT, name);
                e.putString(UiStyle.KEY_PALETTE, "");
                UiStyle.clearCustom(e);
                e.apply();
                recreate();
            });
            swatches.addView(dot);
        }
        c.addView(swatches);

        RadioButton you = new RadioButton(this);
        you.setText("Material You (match my wallpaper)");
        you.setPadding(8, 16, 8, 16);
        you.setChecked("you".equals(accent) && !paletteActive);
        you.setOnClickListener(v -> {
            SharedPreferences.Editor e = UiStyle.prefs(this).edit().putString(UiStyle.KEY_ACCENT, "you");
            e.putString(UiStyle.KEY_PALETTE, "");
            UiStyle.clearCustom(e);
            e.apply();
            recreate();
        });
        c.addView(you);

        addPaletteSection(c);

        c.addView(heading("Defaults"));
        TextInputLayout curLayout = new TextInputLayout(this);
        curLayout.setHint("Default currency for new trips");
        TextInputEditText cur = new TextInputEditText(curLayout.getContext());
        cur.setText(UiStyle.defaultCurrency(this));
        curLayout.addView(cur);
        c.addView(curLayout);
        cur.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && cur.getText() != null && !cur.getText().toString().trim().isEmpty())
                UiStyle.prefs(this).edit().putString(UiStyle.KEY_CURRENCY, cur.getText().toString().trim().toUpperCase()).apply();
        });

        c.addView(heading("Try it out"));
        TextView demo = new TextView(this);
        demo.setText("Load a demo trip with sample expenses");
        demo.setTextSize(15f);
        demo.setPadding(8, 20, 8, 20);
        demo.setOnClickListener(v -> {
            Store.get(this).loadDemoTrip();
            finish();
        });
        c.addView(demo);
    }

    private void addPaletteSection(LinearLayout c) {
        c.addView(heading("Colour themes"));
        String current = UiStyle.prefs(this).getString(UiStyle.KEY_PALETTE, "");
        addPaletteRow(c, "Default (AiCoN orange)", new int[]{0xFFFF6B2C, 0xFFFFA25E}, current.isEmpty(), v -> pickPalette(""));
        for (UiStyle.Palette pal : UiStyle.PALETTES) {
            addPaletteRow(c, pal.name, pal.shades, pal.key.equals(current), v -> pickPalette(pal.key));
        }
        UiStyle.Palette active = UiStyle.paletteFor(current);
        if (active != null) {
            c.addView(heading("Customize " + active.name));
            addCustomRow(c, "Accent", UiStyle.KEY_C_PRIMARY, androidx.appcompat.R.attr.colorPrimary);
            addCustomRow(c, "Secondary", UiStyle.KEY_C_SECONDARY, com.google.android.material.R.attr.colorSecondary);
            addCustomRow(c, "Background", UiStyle.KEY_C_BACKGROUND, android.R.attr.colorBackground);
            addCustomRow(c, "Surface", UiStyle.KEY_C_SURFACE, com.google.android.material.R.attr.colorSurface);
            TextView reset = new TextView(this);
            reset.setText("Reset to " + active.name + " defaults");
            reset.setTextSize(15f);
            reset.setPadding(8, 20, 8, 20);
            reset.setOnClickListener(v -> {
                SharedPreferences.Editor e = UiStyle.prefs(this).edit();
                UiStyle.clearCustom(e);
                e.apply();
                recreate();
            });
            c.addView(reset);
        }
    }

    private void pickPalette(String key) {
        SharedPreferences.Editor e = UiStyle.prefs(this).edit().putString(UiStyle.KEY_PALETTE, key);
        UiStyle.clearCustom(e);
        e.apply();
        recreate();
    }

    private void addPaletteRow(LinearLayout c, String name, int[] shades, boolean selected, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(8, 14, 8, 14);
        TextView label = new TextView(this);
        label.setText((selected ? "\u2713 " : "") + name);
        label.setTextSize(15f);
        if (selected) label.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(label, lp);
        for (int shade : shades) {
            View box = new View(this);
            int s = dp(18);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(s, s);
            bp.setMargins(dp(2), 0, dp(2), 0);
            box.setLayoutParams(bp);
            GradientDrawable g = new GradientDrawable();
            g.setColor(shade);
            g.setCornerRadius(dp(4));
            box.setBackground(g);
            row.addView(box);
        }
        row.setOnClickListener(click);
        c.addView(row);
    }

    private void addCustomRow(LinearLayout c, String label, String prefKey, int themeAttr) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(8, 14, 8, 14);
        int color = UiStyle.resolveColor(this, prefKey, themeAttr);
        boolean overridden = UiStyle.prefs(this).contains(prefKey);
        View box = new View(this);
        int s = dp(28);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(s, s);
        bp.setMargins(dp(6), 0, dp(12), 0);
        box.setLayoutParams(bp);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(6));
        g.setStroke(dp(1), 0x66FFFFFF);
        box.setBackground(g);
        row.addView(box);
        TextView t = new TextView(this);
        t.setText(label + "  " + hexOf(color) + (overridden ? "" : " (palette)"));
        t.setTextSize(15f);
        row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> showColorEditor(label, prefKey, themeAttr));
        c.addView(row);
    }

    private void showColorEditor(String label, String prefKey, int themeAttr) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        int pad = dp(20);
        input.setPadding(pad, pad, pad, pad);
        input.setText(hexOf(UiStyle.resolveColor(this, prefKey, themeAttr)));
        input.setSelection(input.getText().length());
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(label + " colour")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String hex = input.getText().toString().trim();
                    if (!hex.startsWith("#")) hex = "#" + hex;
                    try {
                        int color = android.graphics.Color.parseColor(hex);
                        if (hex.length() != 7) throw new IllegalArgumentException("need #RRGGBB");
                        UiStyle.prefs(this).edit().putInt(prefKey, color).apply();
                        recreate();
                    } catch (IllegalArgumentException ex) {
                        android.widget.Toast.makeText(this, "Use a hex colour like #2E7D5B", android.widget.Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static String hexOf(int color) {
        return String.format("#%06X", 0xFFFFFF & color);
    }

    private TextView heading(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(18f);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(0, 28, 0, 8);
        return t;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
