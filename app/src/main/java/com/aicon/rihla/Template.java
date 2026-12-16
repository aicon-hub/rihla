package com.aicon.rihla;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * Bundled itineraries. The trip ships inside the APK as JSON in assets, so it opens with no
 * typing and works with no signal: every stop, drive leg, prayer time and map link is local.
 */
public class Template {
    public static final String THRIKKAKARA = "thrikkakara-ziyarah-2026";
    private static final String PREFS = "templates";
    /** The party: 21 students, one usthad, the driver. */
    public static final int PARTY = 23;

    /** First launch only: put the Thrikkakara trip in, once, and never re-add it if he deletes it. */
    public static void seedOnce(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (p.getBoolean("seeded_" + THRIKKAKARA, false)) return;
        if (has(c, THRIKKAKARA)) {
            p.edit().putBoolean("seeded_" + THRIKKAKARA, true).apply();
            return;
        }
        Model.Trip t = importAsset(c, "thrikkakara_2026.json");
        if (t != null) p.edit().putBoolean("seeded_" + THRIKKAKARA, true).apply();
    }

    /**
     * Keep an already-seeded trip in step with the bundled plan: party size and any wording
     * that was corrected after his device first created it.
     */
    public static void syncSeeded(Context c) {
        Model.Trip fresh = readAsset(c, "thrikkakara_2026.json");
        boolean changed = false;
        for (Model.Trip t : Store.get(c).trips()) {
            if (!THRIKKAKARA.equals(t.planId)) continue;
            if (fresh != null && (t.partySize != fresh.partySize
                    || t.planItems.size() != fresh.planItems.size()
                    || t.planDays.size() != fresh.planDays.size())) {
                t.partySize = fresh.partySize;
                t.planDays = fresh.planDays;
                t.planItems = fresh.planItems;
                changed = true;
            }
            if (t.partySize != PARTY) { t.partySize = PARTY; changed = true; }
            for (Model.PlanDay d : t.planDays) {
                String f = fix(d.food), st = fix(d.stay), r = fix(d.route);
                if (!f.equals(d.food) || !st.equals(d.stay) || !r.equals(d.route)) {
                    d.food = f; d.stay = st; d.route = r; changed = true;
                }
            }
            for (Model.PlanItem it : t.planItems) {
                String n = fix(it.note), ti = fix(it.title);
                if (!n.equals(it.note) || !ti.equals(it.title)) {
                    it.note = n; it.title = ti; changed = true;
                }
            }
        }
        if (changed) Store.get(c).save();
    }

    /** 26 was the booklet's number; the party is 23. */
    private static String fix(String s) {
        if (s == null) return "";
        return s.replace("26 ", "23 ").replace("26\u0d2a", "23\u0d2a").replace("26-", "23-");
    }

    public static boolean has(Context c, String planId) {
        for (Model.Trip t : Store.get(c).trips()) if (planId.equals(t.planId)) return true;
        return false;
    }

    /** Add the bundled trip again from Settings. */
    public static Model.Trip addThrikkakara(Context c) {
        return importAsset(c, "thrikkakara_2026.json");
    }

    public static Model.Trip importAsset(Context c, String asset) {
        Model.Trip t = readAsset(c, asset);
        if (t == null) return null;
        Store s = Store.get(c);
        s.trips().add(t);
        s.save();
        return t;
    }

    /** Parse the bundled plan without touching the store. */
    public static Model.Trip readAsset(Context c, String asset) {
        try {
            InputStream in = c.getAssets().open(asset);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));

            Model.Trip t = new Model.Trip();
            t.id = Store.uid();
            t.name = o.getString("name");
            t.destination = o.optString("destination", "");
            t.currency = o.optString("currency", "INR");
            t.createdAt = System.currentTimeMillis();
            t.planId = o.getString("id");
            t.partySize = o.optInt("party");
            t.startDate = parseDate(o.optString("start", ""));
            t.endDate = parseDate(o.optString("end", ""));

            JSONArray days = o.optJSONArray("days");
            if (days != null) for (int i = 0; i < days.length(); i++) {
                JSONObject d = days.getJSONObject(i);
                Model.PlanDay day = new Model.PlanDay();
                day.day = d.optInt("day");
                day.label = d.optString("label");
                day.route = d.optString("route");
                day.km = d.optInt("km");
                day.drive = d.optString("drive");
                day.stay = d.optString("stay");
                day.prayer = d.optString("prayer");
                day.food = d.optString("food");
                t.planDays.add(day);
                JSONArray items = d.optJSONArray("items");
                if (items != null) for (int k = 0; k < items.length(); k++) {
                    JSONObject it = items.getJSONObject(k);
                    Model.PlanItem item = new Model.PlanItem();
                    item.day = day.day;
                    item.time = it.optString("t");
                    item.kind = it.optString("kind");
                    item.title = it.optString("title");
                    item.note = it.optString("note");
                    item.map = it.optString("map");
                    t.planItems.add(item);
                }
            }
            return t;
        } catch (Exception e) {
            return null;
        }
    }

    private static long parseDate(String iso) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTime(f.parse(iso));
            c.set(java.util.Calendar.HOUR_OF_DAY, 12);
            c.set(java.util.Calendar.MINUTE, 0);
            return c.getTimeInMillis();
        } catch (Exception e) {
            return 0;
        }
    }
}
