package com.aicon.rihla;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;
import java.util.Map;

public class TripActivity extends AppCompatActivity {
    private Model.Trip trip;
    private RecyclerView recyclerExpenses, recyclerMembers;
    private LinearLayout balancesContainer;
    private View balancesView, destinationView;
    private TextView empty;
    private int tab = R.id.nav_expenses;
    private org.osmdroid.views.MapView map;
    private boolean destLoaded = false;

    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_trip);

        trip = Store.get(this).trip(getIntent().getStringExtra("trip"));
        if (trip == null) { finish(); return; }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(trip.name);
        String sub = trip.destination.isEmpty() ? "" : trip.destination;
        if (trip.startDate > 0) {
            sub += (sub.isEmpty() ? "" : " · ") + DateFormat.format("d MMM", trip.startDate)
                    + (trip.endDate > 0 ? " - " + DateFormat.format("d MMM", trip.endDate) : "");
        }
        if (trip.partySize > 0) sub += (sub.isEmpty() ? "" : " · ") + trip.partySize + " travellers";
        if (!sub.isEmpty()) toolbar.setSubtitle(sub);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_trip);
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_itinerary) startActivity(new Intent(this, PlanActivity.class).putExtra("trip", trip.id));
            else if (id == R.id.action_edit_trip) showEditTripDialog();
            else if (id == R.id.action_delete_trip) confirmDeleteTrip();
            return true;
        });

        recyclerExpenses = findViewById(R.id.recycler_expenses);
        recyclerMembers = findViewById(R.id.recycler_members);
        balancesView = findViewById(R.id.balances_view);
        balancesContainer = findViewById(R.id.balances_container);
        empty = findViewById(R.id.empty);
        destinationView = findViewById(R.id.destination_view);
        map = findViewById(R.id.map);

        org.osmdroid.config.Configuration.getInstance().setUserAgentValue("Rihla/0.2 (com.aicon.rihla)");
        org.osmdroid.config.Configuration.getInstance().setOsmdroidBasePath(new java.io.File(getFilesDir(), "osmdroid"));
        org.osmdroid.config.Configuration.getInstance().setOsmdroidTileCache(new java.io.File(getFilesDir(), "osmdroid/tiles"));
        map.setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);

        recyclerExpenses.setLayoutManager(new LinearLayoutManager(this));
        recyclerMembers.setLayoutManager(new LinearLayoutManager(this));
        recyclerExpenses.setAdapter(new ExpenseAdapter());
        recyclerMembers.setAdapter(new MemberAdapter());

        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            tab = item.getItemId();
            showTab();
            return true;
        });

        TextView mapHint = findViewById(R.id.map_hint);
        mapHint.setOnClickListener(v -> {
            if (trip.destination.isEmpty()) return;
            destLoaded = false;
            buildDestination();
        });

        findViewById(R.id.fab).setOnClickListener(v -> {
            if (tab == R.id.nav_expenses) {
                if (trip.members.isEmpty()) { Toast.makeText(this, "Add members first", Toast.LENGTH_SHORT).show(); tab = R.id.nav_members; showTab(); return; }
                startActivity(new Intent(this, ExpenseActivity.class).putExtra("trip", trip.id));
            } else if (tab == R.id.nav_members) {
                new AlertDialog.Builder(this)
                        .setItems(new String[]{"Add one person", "Add several (paste a list)"}, (d, which) -> {
                            if (which == 0) showAddMemberDialog(); else showBulkAddDialog();
                        }).show();
            } else if (tab == R.id.nav_destination) {
                showEditTripDialog();
            } else {
                showSettleDialog(null, null, 0);
            }
        });
        showTab();
    }

    @Override
    protected void onResume() {
        super.onResume();
        map.onResume();
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        map.onPause();
    }

    private void refresh() {
        recyclerExpenses.getAdapter().notifyDataSetChanged();
        recyclerMembers.getAdapter().notifyDataSetChanged();
        if (tab == R.id.nav_balances) buildBalances();
        showTab();
    }

    private void showTab() {
        recyclerExpenses.setVisibility(tab == R.id.nav_expenses ? View.VISIBLE : View.GONE);
        balancesView.setVisibility(tab == R.id.nav_balances ? View.VISIBLE : View.GONE);
        destinationView.setVisibility(tab == R.id.nav_destination ? View.VISIBLE : View.GONE);
        recyclerMembers.setVisibility(tab == R.id.nav_members ? View.VISIBLE : View.GONE);
        if (tab == R.id.nav_destination) { empty.setVisibility(View.GONE); buildDestination(); return; }
        if (tab == R.id.nav_expenses) {
            empty.setText("No expenses yet.\nTap + to add one.");
            empty.setVisibility(trip.expenses.isEmpty() ? View.VISIBLE : View.GONE);
        } else if (tab == R.id.nav_members) {
            empty.setText("No members yet.\nTap + to add people on this trip.");
            empty.setVisibility(trip.members.isEmpty() ? View.VISIBLE : View.GONE);
        } else {
            empty.setVisibility(View.GONE);
            buildBalances();
        }
    }

    // ---------- balances tab ----------

    private void buildBalances() {
        balancesContainer.removeAllViews();
        Map<String, Long> net = Store.netBalances(trip);

        // trip spend summary
        balancesContainer.addView(section("Trip summary"));
        long total = trip.totalSpent();
        long first = 0, last = 0;
        for (Model.Expense e : trip.expenses) {
            if (first == 0 || e.date < first) first = e.date;
            if (e.date > last) last = e.date;
        }
        long spanStart = trip.startDate > 0 ? trip.startDate : first;
        long spanEnd = trip.endDate > 0 ? trip.endDate : last;
        int days = (spanStart > 0 && spanEnd >= spanStart)
                ? (int) ((spanEnd - spanStart) / 86400000L) + 1 : 0;
        String totalLine = "Total spent: " + Money.fmt(trip.currency, total);
        if (days > 0) totalLine += "  ·  " + days + (days == 1 ? " day" : " days")
                + "  ·  " + Money.fmt(trip.currency, total / days) + "/day";
        balancesContainer.addView(note(totalLine));
        if (total > 0) {
            java.util.Map<String, Long> byCat = new java.util.LinkedHashMap<>();
            for (Model.Expense e : trip.expenses)
                byCat.put(e.category, byCat.getOrDefault(e.category, 0L) + e.cents);
            java.util.List<java.util.Map.Entry<String, Long>> cats = new java.util.ArrayList<>(byCat.entrySet());
            cats.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
            for (java.util.Map.Entry<String, Long> en : cats)
                balancesContainer.addView(row(en.getKey(), Money.fmt(trip.currency, en.getValue()), 0));
        }

        balancesContainer.addView(section("Collection"));
        int paidCount = 0;
        for (Model.Member m : trip.members) if (m.paid) paidCount++;
        int expected = Math.max(trip.partySize, trip.members.size());
        String collLine = paidCount + " of " + expected + " paid in";
        if (trip.partySize > 0 && trip.members.size() < trip.partySize)
            collLine += "  ·  " + trip.members.size() + " added of " + trip.partySize + " on the trip";
        if (trip.perHeadCents > 0) {
            collLine += "  ·  " + Money.fmt(trip.currency, trip.perHeadCents * paidCount)
                    + " of " + Money.fmt(trip.currency, trip.perHeadCents * trip.members.size());
        } else {
            collLine += "  ·  tap to set the amount per head";
        }
        TextView coll = note(collLine);
        coll.setOnClickListener(v -> showCollectionDialog());
        balancesContainer.addView(coll);

        TextView head = section("Balances");
        balancesContainer.addView(head);
        boolean any = false;
        for (Model.Member m : trip.members) {
            long n = net.getOrDefault(m.id, 0L);
            if (n != 0) any = true;
            balancesContainer.addView(row(m.name, n == 0 ? "settled" :
                    (n > 0 ? "gets back " + Money.fmt(trip.currency, n) : "owes " + Money.fmt(trip.currency, -n)), n));
        }
        if (trip.members.isEmpty()) balancesContainer.addView(note("Add members to see balances."));

        TextView head2 = section("Settle up");
        balancesContainer.addView(head2);
        List<Store.Transfer> transfers = Store.settleUp(trip);
        if (transfers.isEmpty()) {
            balancesContainer.addView(note(any ? "Everyone is settled." : "Nothing to settle yet."));
        } else {
            for (Store.Transfer tr : transfers) {
                String label = trip.memberName(tr.fromId) + " pays " + trip.memberName(tr.toId)
                        + "  " + Money.fmt(trip.currency, tr.cents);
                View row = row(label, null, 0);
                row.setOnClickListener(v -> showSettleDialog(tr.fromId, tr.toId, tr.cents));
                balancesContainer.addView(row);
            }
            balancesContainer.addView(note("Tap a line to record that payment."));
        }

        if (!trip.settlements.isEmpty()) {
            balancesContainer.addView(section("Recorded payments"));
            for (Model.Settlement s : trip.settlements) {
                String label = trip.memberName(s.fromId) + " paid " + trip.memberName(s.toId)
                        + "  " + Money.fmt(trip.currency, s.cents);
                View row = row(label, null, 0);
                row.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(this).setTitle("Remove this payment?")
                            .setPositiveButton("Remove", (d, w) -> { trip.settlements.remove(s); Store.saveChecked(this); refresh(); })
                            .setNegativeButton("Cancel", null).show();
                    return true;
                });
                balancesContainer.addView(row);
            }
        }
    }

    // ---------- editing ----------

    private void confirmDeleteTrip() {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + trip.name + "?")
                .setMessage("This removes the trip and all its expenses from this device.")
                .setPositiveButton("Delete", (d, w) -> {
                    Store.get(this).deleteTrip(trip);
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEditTripDialog() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_trip, null);
        TextInputEditText name = v.findViewById(R.id.name);
        TextInputEditText destination = v.findViewById(R.id.destination);
        TextInputEditText currency = v.findViewById(R.id.currency);
        android.widget.Button startBtn = v.findViewById(R.id.start_date);
        android.widget.Button endBtn = v.findViewById(R.id.end_date);
        name.setText(trip.name);
        destination.setText(trip.destination);
        currency.setText(trip.currency);
        final long[] sd = {trip.startDate};
        final long[] ed = {trip.endDate};
        if (sd[0] > 0) startBtn.setText(DateFormat.format("d MMM", sd[0]));
        if (ed[0] > 0) endBtn.setText(DateFormat.format("d MMM", ed[0]));
        startBtn.setOnClickListener(b -> pickEditDate(startBtn, sd));
        endBtn.setOnClickListener(b -> pickEditDate(endBtn, ed));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit trip")
                .setView(v)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(b -> {
                    String n = textOf(name);
                    if (n.isEmpty()) {
                        Toast.makeText(this, "Give the trip a name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (sd[0] > 0 && ed[0] > 0 && ed[0] < sd[0]) {
                        Toast.makeText(this, "The end date is before the start date", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String dest = textOf(destination);
                    boolean destChanged = !dest.equals(trip.destination);
                    String cur = textOf(currency);
                    trip.name = n;
                    trip.destination = dest;
                    if (!cur.isEmpty()) trip.currency = cur.toUpperCase();
                    trip.startDate = sd[0];
                    trip.endDate = ed[0];
                    if (destChanged) {
                        trip.lat = 0; trip.lon = 0; trip.geoName = "";
                        destLoaded = false;
                        new java.io.File(getFilesDir(), "destinfo_" + trip.id + ".json").delete();
                        new java.io.File(getFilesDir(), "destcover_" + trip.id).delete();
                    }
                    Store.saveChecked(this);
                    dialog.dismiss();
                    recreate();
                }));
        dialog.show();
    }

    private void pickEditDate(android.widget.Button btn, long[] holder) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        if (holder[0] > 0) c.setTimeInMillis(holder[0]);
        new android.app.DatePickerDialog(this, (dp, y, m, d) -> {
            java.util.Calendar nc = java.util.Calendar.getInstance();
            nc.set(y, m, d, 12, 0);
            holder[0] = nc.getTimeInMillis();
            btn.setText(DateFormat.format("d MMM", holder[0]));
        }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH),
                c.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private static String textOf(android.widget.EditText f) {
        return f.getText() == null ? "" : f.getText().toString().trim();
    }

    /** Decode a cover without loading a huge bitmap into memory. */
    private android.graphics.Bitmap decodeSampled(java.io.File f) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / sample > 1440 || o.outHeight / sample > 1440) sample *= 2;
        android.graphics.BitmapFactory.Options d = new android.graphics.BitmapFactory.Options();
        d.inSampleSize = sample;
        return android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), d);
    }

    private TextView section(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(18f);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(4, 32, 4, 12);
        return t;
    }

    private TextView note(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13f);
        t.setTextColor(secondaryColor());
        t.setPadding(4, 4, 4, 16);
        return t;
    }

    private View row(String label, String value, long net) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setPadding(4, 14, 4, 14);
        TextView a = new TextView(this);
        a.setText(label);
        a.setTextSize(15f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l.addView(a, lp);
        if (value != null) {
            TextView b = new TextView(this);
            b.setText(value);
            b.setTextSize(14f);
            b.setTypeface(null, android.graphics.Typeface.BOLD);
            b.setTextColor(net > 0 ? ContextCompat.getColor(this, R.color.pos_green)
                    : net < 0 ? ContextCompat.getColor(this, R.color.neg_red) : secondaryColor());
            l.addView(b);
        }
        return l;
    }

    private int secondaryColor() {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(com.google.android.material.R.attr.colorOnSurfaceVariant, tv, true);
        return tv.data;
    }

    // ---------- destination tab ----------

    private void buildDestination() {
        if (destLoaded) return;
        destLoaded = true;
        TextView hint = findViewById(R.id.map_hint);
        if (trip.destination.isEmpty()) {
            hint.setText("No destination set for this trip.");
            hint.setVisibility(View.VISIBLE);
            return;
        }
        if (trip.lat != 0 || trip.lon != 0) {
            showOnMap(trip.lat, trip.lon, trip.geoName.isEmpty() ? trip.destination : trip.geoName);
        } else {
            hint.setText("Finding " + trip.destination + "...");
            hint.setVisibility(View.VISIBLE);
            Geo.geocode(this, trip, (lat, lon, name) -> runOnUiThread(() -> {
                hint.setVisibility(View.GONE);
                if (name == null) {
                    hint.setText("Could not find " + trip.destination + " on the map. Check spelling, or try once you are online.");
                    hint.setVisibility(View.VISIBLE);
                } else {
                    showOnMap(lat, lon, name);
                }
            }));
        }
        Geo.destinationInfo(this, trip, info -> runOnUiThread(() -> {
            TextView title = findViewById(R.id.dest_title);
            TextView body = findViewById(R.id.dest_info);
            android.widget.ImageView cover = findViewById(R.id.cover);
            if (info.title.isEmpty() && info.extract.isEmpty()) {
                title.setText(trip.destination);
                body.setText("No info cached yet. Connect to the internet once and Rihla keeps the destination info offline.");
            } else {
                title.setText(info.title);
                body.setText(info.extract);
            }
            if (info.image != null && info.image.exists()) {
                cover.setImageBitmap(decodeSampled(info.image));
                cover.setVisibility(View.VISIBLE);
            }
        }));
    }

    private void showOnMap(double lat, double lon, String label) {
        org.osmdroid.util.GeoPoint p = new org.osmdroid.util.GeoPoint(lat, lon);
        map.getController().setZoom(11.0);
        map.getController().setCenter(p);
        org.osmdroid.views.overlay.Marker m = new org.osmdroid.views.overlay.Marker(map);
        m.setPosition(p);
        m.setAnchor(org.osmdroid.views.overlay.Marker.ANCHOR_CENTER, org.osmdroid.views.overlay.Marker.ANCHOR_BOTTOM);
        m.setTitle(label);
        map.getOverlays().clear();
        map.getOverlays().add(m);
        map.invalidate();
    }

    // ---------- dialogs ----------

    private void showAddMemberDialog() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_member, null);
        TextInputEditText name = v.findViewById(R.id.name);
        new AlertDialog.Builder(this)
                .setTitle("Add member")
                .setView(v)
                .setPositiveButton("Add", (d, w) -> {
                    String n = name.getText() == null ? "" : name.getText().toString().trim();
                    if (n.isEmpty()) return;
                    trip.members.add(new Model.Member(Store.uid(), n));
                    Store.saveChecked(this);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showBulkAddDialog() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_bulk, null);
        TextInputEditText names = v.findViewById(R.id.names);
        final AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Add travellers")
                .setView(v)
                .setPositiveButton("Add", null)
                .setNegativeButton("Cancel", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            String raw = names.getText() == null ? "" : names.getText().toString();
            int added = 0;
            for (String line : raw.split("[\\n,;]")) {
                String n = line.trim();
                if (n.isEmpty()) continue;
                trip.members.add(new Model.Member(Store.uid(), n));
                added++;
            }
            if (added == 0) {
                Toast.makeText(this, "Paste one name per line", Toast.LENGTH_SHORT).show();
                return;
            }
            Store.saveChecked(this);
            d.dismiss();
            refresh();
        }));
        d.show();
    }

    private void showCollectionDialog() {
        if (trip.members.isEmpty()) {
            Toast.makeText(this, "Add the travellers first", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[trip.members.size()];
        final boolean[] checked = new boolean[trip.members.size()];
        for (int i = 0; i < trip.members.size(); i++) {
            names[i] = trip.members.get(i).name;
            checked[i] = trip.members.get(i).paid;
        }
        new AlertDialog.Builder(this)
                .setTitle("Who has paid in?")
                .setMultiChoiceItems(names, checked, (d, which, on) -> checked[which] = on)
                .setPositiveButton("Save", (d, w) -> {
                    for (int i = 0; i < trip.members.size(); i++) trip.members.get(i).paid = checked[i];
                    Store.saveChecked(this);
                    refresh();
                })
                .setNeutralButton("Amount per head", (d, w) -> showPerHeadDialog())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPerHeadDialog() {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        int pad = dp(20);
        input.setPadding(pad, pad, pad, pad);
        if (trip.perHeadCents > 0)
            input.setText(String.format(java.util.Locale.US, "%.0f", trip.perHeadCents / 100.0));
        new AlertDialog.Builder(this)
                .setTitle("Amount per head (" + trip.currency + ")")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    long c = Money.parse(input.getText().toString());
                    if (c < 0) {
                        Toast.makeText(this, "Enter an amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    trip.perHeadCents = c;
                    Store.saveChecked(this);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private void showSettleDialog(String preFrom, String preTo, long preCents) {
        if (trip.members.size() < 2) { Toast.makeText(this, "Need at least 2 members", Toast.LENGTH_SHORT).show(); return; }
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_settle, null);
        Spinner from = v.findViewById(R.id.from);
        Spinner to = v.findViewById(R.id.to);
        TextInputEditText amount = v.findViewById(R.id.amount);
        String[] names = new String[trip.members.size()];
        for (int i = 0; i < trip.members.size(); i++) names[i] = trip.members.get(i).name;
        ArrayAdapter<String> aa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names);
        from.setAdapter(aa); to.setAdapter(aa);
        if (preFrom != null) from.setSelection(indexOf(preFrom));
        if (preTo != null) to.setSelection(indexOf(preTo));
        else if (trip.members.size() > 1) to.setSelection(1);
        if (preCents > 0) amount.setText(String.format(java.util.Locale.US, "%.2f", preCents / 100.0));
        new AlertDialog.Builder(this)
                .setTitle("Record a payment")
                .setView(v)
                .setPositiveButton("Save", (d, w) -> {
                    long cents = Money.parse(amount.getText() == null ? "" : amount.getText().toString());
                    if (cents <= 0) { Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show(); return; }
                    int fi = from.getSelectedItemPosition(), ti = to.getSelectedItemPosition();
                    if (fi == ti) { Toast.makeText(this, "Pick two different people", Toast.LENGTH_SHORT).show(); return; }
                    Model.Settlement s = new Model.Settlement();
                    s.id = Store.uid();
                    s.fromId = trip.members.get(fi).id;
                    s.toId = trip.members.get(ti).id;
                    s.cents = cents;
                    s.date = System.currentTimeMillis();
                    trip.settlements.add(s);
                    Store.saveChecked(this);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int indexOf(String memberId) {
        for (int i = 0; i < trip.members.size(); i++) if (trip.members.get(i).id.equals(memberId)) return i;
        return 0;
    }

    // ---------- adapters ----------

    class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView title, subtitle, amount;
            VH(View v) { super(v); title = v.findViewById(R.id.title); subtitle = v.findViewById(R.id.subtitle); amount = v.findViewById(R.id.amount); }
        }
        @Override public VH onCreateViewHolder(ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_expense, p, false));
        }
        @Override public void onBindViewHolder(VH h, int pos) {
            Model.Expense e = trip.expenses.get(trip.expenses.size() - 1 - pos); // newest first
            h.title.setText(e.title);
            String date = DateFormat.format("d MMM", e.date).toString();
            h.subtitle.setText(trip.memberName(e.payerId) + " paid · " + e.category + " · " + date
                    + " · split " + e.splits.size() + " ways");
            h.amount.setText(Money.fmt(trip.currency, e.cents));
            h.itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(TripActivity.this)
                        .setItems(new String[]{"Edit expense", "Delete expense"}, (d, which) -> {
                            if (which == 0) {
                                startActivity(new Intent(TripActivity.this, ExpenseActivity.class)
                                        .putExtra("trip", trip.id).putExtra("expense", e.id));
                            } else {
                                new AlertDialog.Builder(TripActivity.this)
                                        .setTitle("Delete " + e.title + "?")
                                        .setPositiveButton("Delete", (dd, w) -> {
                                            trip.expenses.remove(e);
                                            Store.saveChecked(TripActivity.this);
                                            refresh();
                                        })
                                        .setNegativeButton("Cancel", null).show();
                            }
                        })
                        .show();
                return true;
            });
        }
        @Override public int getItemCount() { return trip.expenses.size(); }
    }

    class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView name, net;
            VH(View v) { super(v); name = v.findViewById(R.id.name); net = v.findViewById(R.id.net); }
        }
        @Override public VH onCreateViewHolder(ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_member, p, false));
        }
        @Override public void onBindViewHolder(VH h, int pos) {
            Model.Member m = trip.members.get(pos);
            h.name.setText(m.name);
            long n = Store.netBalances(trip).getOrDefault(m.id, 0L);
            h.net.setText(n == 0 ? "settled" : (n > 0 ? "+" + Money.fmt(trip.currency, n) : "-" + Money.fmt(trip.currency, -n)));
            h.net.setTextColor(n > 0 ? ContextCompat.getColor(TripActivity.this, R.color.pos_green)
                    : n < 0 ? ContextCompat.getColor(TripActivity.this, R.color.neg_red) : secondaryColor());
            h.itemView.setOnLongClickListener(v -> {
                boolean used = false;
                for (Model.Expense e : trip.expenses) {
                    if (e.payerId.equals(m.id)) { used = true; break; }
                    for (Model.Split s : e.splits) if (s.memberId.equals(m.id)) { used = true; break; }
                }
                if (used) {
                    Toast.makeText(TripActivity.this, m.name + " has expenses; delete those first", Toast.LENGTH_SHORT).show();
                } else {
                    new AlertDialog.Builder(TripActivity.this).setTitle("Remove " + m.name + "?")
                            .setPositiveButton("Remove", (d, w) -> { trip.members.remove(m); Store.saveChecked(TripActivity.this); refresh(); })
                            .setNegativeButton("Cancel", null).show();
                }
                return true;
            });
        }
        @Override public int getItemCount() { return trip.members.size(); }
    }
}
