package com.aicon.rihla;

import android.content.Context;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** On-device JSON storage. No account, no server: the data never leaves the phone. */
public class Store {
    private static Store instance;
    private final File dir, file, tmp, bak;
    private final List<Model.Trip> trips = new ArrayList<>();
    /** True when the main file could not be read and a backup or nothing was used. */
    public boolean loadFailed = false;
    public String lastError = null;

    public static synchronized Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }

    private Store(Context c) {
        dir = c.getFilesDir();
        file = new File(dir, "rihla.json");
        tmp = new File(dir, "rihla.json.tmp");
        bak = new File(dir, "rihla.json.bak");
        load();
    }

    public List<Model.Trip> trips() { return trips; }

    public Model.Trip trip(String id) {
        for (Model.Trip t : trips) if (t.id.equals(id)) return t;
        return null;
    }

    public Model.Trip newTrip(String name, String destination, String currency) {
        Model.Trip t = new Model.Trip();
        t.id = UUID.randomUUID().toString();
        t.name = name;
        t.destination = destination == null ? "" : destination;
        t.currency = currency == null || currency.isEmpty() ? "INR" : currency.toUpperCase();
        t.createdAt = System.currentTimeMillis();
        trips.add(t);
        save();
        return t;
    }

    public void deleteTrip(Model.Trip t) {
        trips.remove(t);
        save();
    }

    public static String uid() { return UUID.randomUUID().toString(); }

    // ---------- balances ----------

    /** net cents per member: positive means others owe them. */
    public static Map<String, Long> netBalances(Model.Trip t) {
        Map<String, Long> net = new HashMap<>();
        for (Model.Member m : t.members) net.put(m.id, 0L);
        for (Model.Expense e : t.expenses) {
            if (net.containsKey(e.payerId)) net.put(e.payerId, net.get(e.payerId) + e.cents);
            for (Model.Split s : e.splits)
                if (net.containsKey(s.memberId)) net.put(s.memberId, net.get(s.memberId) - s.cents);
        }
        for (Model.Settlement s : t.settlements) {
            if (net.containsKey(s.fromId)) net.put(s.fromId, net.get(s.fromId) + s.cents);
            if (net.containsKey(s.toId)) net.put(s.toId, net.get(s.toId) - s.cents);
        }
        return net;
    }

    public static class Transfer {
        public String fromId, toId;
        public long cents;
    }

    /** Greedy debt simplification: fewest transfers to settle everyone. */
    public static List<Transfer> settleUp(Model.Trip t) {
        Map<String, Long> net = netBalances(t);
        List<String> creditors = new ArrayList<>(), debtors = new ArrayList<>();
        // walk the member list, not the map, so the suggestion is the same every time
        for (Model.Member m : t.members) {
            Long v = net.get(m.id);
            if (v == null) continue;
            if (v > 0) creditors.add(m.id);
            else if (v < 0) debtors.add(m.id);
        }
        List<Transfer> out = new ArrayList<>();
        int i = 0, j = 0;
        while (i < debtors.size() && j < creditors.size()) {
            String d = debtors.get(i), c = creditors.get(j);
            long give = Math.min(-net.get(d), net.get(c));
            Transfer tr = new Transfer();
            tr.fromId = d; tr.toId = c; tr.cents = give;
            out.add(tr);
            net.put(d, net.get(d) + give);
            net.put(c, net.get(c) - give);
            if (net.get(d) == 0) i++;
            if (net.get(c) == 0) j++;
        }
        return out;
    }

    // ---------- persistence ----------

    /** Write the file atomically and keep the last good copy as rihla.json.bak. */
    public synchronized boolean save() {
        try {
            JSONObject root = new JSONObject();
            JSONArray arr = new JSONArray();
            for (Model.Trip t : trips) {
                JSONObject o = new JSONObject();
                o.put("id", t.id); o.put("name", t.name); o.put("destination", t.destination);
                o.put("currency", t.currency); o.put("createdAt", t.createdAt);
                o.put("startDate", t.startDate); o.put("endDate", t.endDate);
                o.put("lat", t.lat); o.put("lon", t.lon); o.put("geoName", t.geoName);
                o.put("planId", t.planId); o.put("perHead", t.perHeadCents);
                o.put("party", t.partySize);
                JSONArray pd = new JSONArray();
                for (Model.PlanDay d : t.planDays) {
                    pd.put(new JSONObject().put("day", d.day).put("label", d.label).put("route", d.route)
                            .put("km", d.km).put("drive", d.drive).put("stay", d.stay)
                            .put("prayer", d.prayer).put("food", d.food));
                }
                o.put("planDays", pd);
                JSONArray pi = new JSONArray();
                for (Model.PlanItem it : t.planItems) {
                    pi.put(new JSONObject().put("day", it.day).put("t", it.time).put("kind", it.kind)
                            .put("title", it.title).put("note", it.note).put("map", it.map));
                }
                o.put("planItems", pi);
                JSONArray ms = new JSONArray();
                for (Model.Member m : t.members)
                    ms.put(new JSONObject().put("id", m.id).put("name", m.name).put("paid", m.paid));
                o.put("members", ms);
                JSONArray es = new JSONArray();
                for (Model.Expense e : t.expenses) {
                    JSONObject eo = new JSONObject();
                    eo.put("id", e.id).put("title", e.title).put("cents", e.cents)
                      .put("payerId", e.payerId).put("date", e.date).put("category", e.category);
                    JSONArray ss = new JSONArray();
                    for (Model.Split s : e.splits) ss.put(new JSONObject().put("m", s.memberId).put("c", s.cents));
                    eo.put("splits", ss);
                    es.put(eo);
                }
                o.put("expenses", es);
                JSONArray st = new JSONArray();
                for (Model.Settlement s : t.settlements) {
                    st.put(new JSONObject().put("id", s.id).put("from", s.fromId).put("to", s.toId)
                            .put("cents", s.cents).put("date", s.date));
                }
                o.put("settlements", st);
                arr.put(o);
            }
            root.put("trips", arr);

            FileOutputStream fos = new FileOutputStream(tmp);
            try {
                fos.write(root.toString().getBytes(StandardCharsets.UTF_8));
                fos.getFD().sync();
            } finally {
                fos.close();
            }
            if (file.exists()) file.renameTo(bak);
            if (!tmp.renameTo(file)) {
                // put the previous file back so a failed save never loses data
                if (!file.exists() && bak.exists()) bak.renameTo(file);
                lastError = "could not replace rihla.json";
                return false;
            }
            lastError = null;
            return true;
        } catch (Exception e) {
            lastError = String.valueOf(e.getMessage());
            return false;
        }
    }

    /** Save and tell the user when the write failed. Call from the UI thread only. */
    public static boolean saveChecked(Context c) {
        Store s = get(c);
        boolean ok = s.save();
        if (!ok) {
            try {
                Toast.makeText(c, "Could not save to this device. Free some space and try again.",
                        Toast.LENGTH_LONG).show();
            } catch (Exception ignored) { }
        }
        return ok;
    }

    private void load() {
        trips.clear();
        loadFailed = false;
        if (parseInto(file)) return;
        if (parseInto(bak)) { loadFailed = true; return; }
        if (file.exists() || bak.exists()) {
            loadFailed = true;
            // keep the unreadable file for inspection instead of overwriting it later
            if (file.exists()) file.renameTo(new File(dir, "rihla.json.corrupt-" + System.currentTimeMillis()));
        }
    }

    private boolean parseInto(File f) {
        if (!f.exists() || f.length() == 0) return false;
        List<Model.Trip> parsed = new ArrayList<>();
        try {
            FileInputStream fis = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            fis.close();
            JSONObject root = new JSONObject(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            JSONArray arr = root.optJSONArray("trips");
            if (arr == null) return false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Model.Trip t = new Model.Trip();
                t.id = o.getString("id"); t.name = o.getString("name");
                t.destination = o.optString("destination", "");
                t.currency = o.optString("currency", "INR"); t.createdAt = o.optLong("createdAt");
                t.startDate = o.optLong("startDate"); t.endDate = o.optLong("endDate");
                t.lat = o.optDouble("lat"); t.lon = o.optDouble("lon"); t.geoName = o.optString("geoName", "");
                t.planId = o.optString("planId", ""); t.perHeadCents = o.optLong("perHead");
                t.partySize = o.optInt("party");
                JSONArray pd = o.optJSONArray("planDays");
                if (pd != null) for (int k = 0; k < pd.length(); k++) {
                    JSONObject d = pd.getJSONObject(k);
                    Model.PlanDay day = new Model.PlanDay();
                    day.day = d.optInt("day"); day.label = d.optString("label");
                    day.route = d.optString("route"); day.km = d.optInt("km");
                    day.drive = d.optString("drive"); day.stay = d.optString("stay");
                    day.prayer = d.optString("prayer"); day.food = d.optString("food");
                    t.planDays.add(day);
                }
                JSONArray pi = o.optJSONArray("planItems");
                if (pi != null) for (int k = 0; k < pi.length(); k++) {
                    JSONObject it = pi.getJSONObject(k);
                    Model.PlanItem item = new Model.PlanItem();
                    item.day = it.optInt("day"); item.time = it.optString("t");
                    item.kind = it.optString("kind"); item.title = it.optString("title");
                    item.note = it.optString("note"); item.map = it.optString("map");
                    t.planItems.add(item);
                }
                JSONArray ms = o.optJSONArray("members");
                if (ms != null) for (int k = 0; k < ms.length(); k++) {
                    JSONObject mo = ms.getJSONObject(k);
                    Model.Member mm = new Model.Member(mo.getString("id"), mo.getString("name"));
                    mm.paid = mo.optBoolean("paid", false);
                    t.members.add(mm);
                }
                JSONArray es = o.optJSONArray("expenses");
                if (es != null) for (int k = 0; k < es.length(); k++) {
                    JSONObject eo = es.getJSONObject(k);
                    Model.Expense e = new Model.Expense();
                    e.id = eo.getString("id"); e.title = eo.getString("title");
                    e.cents = eo.getLong("cents"); e.payerId = eo.getString("payerId");
                    e.date = eo.optLong("date"); e.category = eo.optString("category", "Other");
                    JSONArray ss = eo.optJSONArray("splits");
                    if (ss != null) for (int q = 0; q < ss.length(); q++) {
                        JSONObject so = ss.getJSONObject(q);
                        e.splits.add(new Model.Split(so.getString("m"), so.getLong("c")));
                    }
                    t.expenses.add(e);
                }
                JSONArray st = o.optJSONArray("settlements");
                if (st != null) for (int k = 0; k < st.length(); k++) {
                    JSONObject so = st.getJSONObject(k);
                    Model.Settlement s = new Model.Settlement();
                    s.id = so.getString("id"); s.fromId = so.getString("from");
                    s.toId = so.getString("to"); s.cents = so.getLong("cents"); s.date = so.optLong("date");
                    t.settlements.add(s);
                }
                parsed.add(t);
            }
        } catch (Exception e) {
            return false;
        }
        trips.addAll(parsed);
        return true;
    }

    /** Demo data so the app can be explored without entering anything. */
    public void loadDemoTrip() {
        Model.Trip t = newTrip("Goa weekend", "Goa", "INR");
        t.startDate = System.currentTimeMillis() - 2L * 86400000L;
        t.endDate = System.currentTimeMillis() + 86400000L;
        Model.Member salman = new Model.Member(uid(), "Salman");
        Model.Member ameen = new Model.Member(uid(), "Ameen");
        Model.Member farsin = new Model.Member(uid(), "Farsin");
        t.members.add(salman); t.members.add(ameen); t.members.add(farsin);
        addDemo(t, "Train tickets", 135000, salman, "Tickets", t.members);
        addDemo(t, "Beach shack dinner", 240000, ameen, "Food", t.members);
        addDemo(t, "Scooter rent", 90000, farsin, "Transport", t.members);
        save();
    }

    private void addDemo(Model.Trip t, String title, long cents, Model.Member payer, String cat, List<Model.Member> among) {
        Model.Expense e = new Model.Expense();
        e.id = uid(); e.title = title; e.cents = cents; e.payerId = payer.id;
        e.date = System.currentTimeMillis(); e.category = cat;
        long each = cents / among.size();
        long rem = cents - each * among.size();
        for (int i = 0; i < among.size(); i++)
            e.splits.add(new Model.Split(among.get(i).id, each + (i == 0 ? rem : 0)));
        t.expenses.add(e);
    }
}
