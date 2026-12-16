package com.aicon.rihla;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

/**
 * The trip itinerary, straight from the bundled plan: day by day, every stop, drive leg,
 * prayer time and map link. Everything is stored on the phone, so it reads with no signal.
 */
public class PlanActivity extends AppCompatActivity {
    private Model.Trip trip;
    private LinearLayout container;
    private int filter = 0;

    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_plan);

        trip = Store.get(this).trip(getIntent().getStringExtra("trip"));
        if (trip == null) { finish(); return; }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Itinerary");
        toolbar.setSubtitle(trip.name);
        toolbar.setNavigationOnClickListener(v -> finish());

        container = findViewById(R.id.plan_container);
        ChipGroup chips = findViewById(R.id.day_chips);
        chips.setSingleSelection(true);

        addChip(chips, "All days", 0, true);
        for (Model.PlanDay d : trip.planDays) addChip(chips, "Day " + d.day, d.day, false);
        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            Chip c = group.findViewById(ids.get(0));
            filter = c == null ? 0 : (int) c.getTag();
            render();
        });
        render();
    }

    private void addChip(ChipGroup group, String text, int value, boolean checked) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setCheckable(true);
        chip.setTag(value);
        chip.setChecked(checked);
        group.addView(chip);
    }

    private void render() {
        container.removeAllViews();
        if (trip.planItems.isEmpty() && trip.planDays.isEmpty()) {
            container.addView(body("No itinerary for this trip. The Thrikkakara trip ships with its plan; a trip you make yourself does not.", 15f, false));
            return;
        }
        if (trip.partySize > 0) {
            container.addView(body(trip.partySize + " travellers  ·  " + trip.planDays.size() + " days", 13f, true));
        }
        for (Model.PlanDay d : trip.planDays) {
            if (filter != 0 && d.day != filter) continue;
            addDayHeader(d);
            for (Model.PlanItem it : trip.planItems) {
                if (it.day != d.day) continue;
                addItem(it);
            }
        }
        container.addView(body("Prayer times are calculated. At each stop follow the local masjid jamaat.", 12f, false));
    }

    private void addDayHeader(Model.PlanDay d) {
        TextView head = body("Day " + d.day + "  ·  " + d.label, 18f, true);
        head.setPadding(0, dp(26), 0, dp(4));
        container.addView(head);
        container.addView(body(d.route, 13f, false));
        String meta = d.km + " km  ·  " + d.drive + " driving  ·  Night: " + d.stay;
        container.addView(body(meta, 13f, false));
        if (!d.prayer.isEmpty()) container.addView(body(d.prayer, 13f, false));
        if (!d.food.isEmpty()) container.addView(body(d.food, 12f, false));
    }

    private void addItem(Model.PlanItem it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, dp(10));

        TextView time = body(it.time, 14f, true);
        time.setTextColor(primary());
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(46), LinearLayout.LayoutParams.WRAP_CONTENT);
        row.addView(time, tp);

        View bar = new View(this);
        bar.setBackgroundColor(barColor(it.kind));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(3), LinearLayout.LayoutParams.MATCH_PARENT);
        bp.setMargins(0, dp(2), dp(10), dp(2));
        row.addView(bar, bp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView kind = body(it.kind.toUpperCase(java.util.Locale.US), 10f, true);
        kind.setTextColor(barColor(it.kind));
        col.addView(kind);
        col.addView(body(it.title, 15f, true));
        if (!it.note.isEmpty()) col.addView(body(it.note, 13f, false));
        if (!it.map.isEmpty()) {
            TextView map = body("Open in Maps", 12f, true);
            map.setTextColor(primary());
            map.setPadding(0, dp(6), 0, 0);
            map.setOnClickListener(v -> openMap(it.map));
            col.addView(map);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(row);
    }

    private void openMap(String query) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query))));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query))));
            } catch (Exception ignored) {
                android.widget.Toast.makeText(this, "No maps app on this phone", android.widget.Toast.LENGTH_SHORT).show();
            }
        }
    }

    private TextView body(String text, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private int primary() {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true);
        return tv.data != 0 ? tv.data : ContextCompat.getColor(this, R.color.brand_orange);
    }

    private int barColor(String kind) {
        int c = ContextCompat.getColor(this, R.color.accent_teal);
        switch (kind) {
            case "ziyarah": return ContextCompat.getColor(this, R.color.accent_teal);
            case "prayer": return ContextCompat.getColor(this, R.color.accent_blue);
            case "stay": return primary();
            case "start": return primary();
            case "drive": return ContextCompat.getColor(this, R.color.accent_sand);
            case "break": return ContextCompat.getColor(this, R.color.accent_green);
            default: return c;
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
