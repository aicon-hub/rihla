package com.aicon.rihla;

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
            if (name.equals(accent)) g.setStroke(dp(3), 0xFFFFFFFF);
            dot.setBackground(g);
            dot.setOnClickListener(v -> {
                UiStyle.prefs(this).edit().putString(UiStyle.KEY_ACCENT, name).apply();
                recreate();
            });
            swatches.addView(dot);
        }
        c.addView(swatches);

        RadioButton you = new RadioButton(this);
        you.setText("Material You (match my wallpaper)");
        you.setPadding(8, 16, 8, 16);
        you.setChecked("you".equals(accent));
        you.setOnClickListener(v -> {
            UiStyle.prefs(this).edit().putString(UiStyle.KEY_ACCENT, "you").apply();
            recreate();
        });
        c.addView(you);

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
