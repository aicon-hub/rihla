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
    private View balancesView;
    private TextView empty;
    private int tab = R.id.nav_expenses;

    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_trip);

        trip = Store.get(this).trip(getIntent().getStringExtra("trip"));
        if (trip == null) { finish(); return; }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(trip.name);
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerExpenses = findViewById(R.id.recycler_expenses);
        recyclerMembers = findViewById(R.id.recycler_members);
        balancesView = findViewById(R.id.balances_view);
        balancesContainer = findViewById(R.id.balances_container);
        empty = findViewById(R.id.empty);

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

        findViewById(R.id.fab).setOnClickListener(v -> {
            if (tab == R.id.nav_expenses) {
                if (trip.members.isEmpty()) { Toast.makeText(this, "Add members first", Toast.LENGTH_SHORT).show(); tab = R.id.nav_members; showTab(); return; }
                startActivity(new Intent(this, ExpenseActivity.class).putExtra("trip", trip.id));
            } else if (tab == R.id.nav_members) {
                showAddMemberDialog();
            } else {
                showSettleDialog(null, null, 0);
            }
        });
        showTab();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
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
        recyclerMembers.setVisibility(tab == R.id.nav_members ? View.VISIBLE : View.GONE);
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
                            .setPositiveButton("Remove", (d, w) -> { trip.settlements.remove(s); Store.get(this).save(); refresh(); })
                            .setNegativeButton("Cancel", null).show();
                    return true;
                });
                balancesContainer.addView(row);
            }
        }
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
                    Store.get(this).save();
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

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
                    Store.get(this).save();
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
                        .setTitle("Delete " + e.title + "?")
                        .setPositiveButton("Delete", (d, w) -> { trip.expenses.remove(e); Store.get(TripActivity.this).save(); refresh(); })
                        .setNegativeButton("Cancel", null).show();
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
                            .setPositiveButton("Remove", (d, w) -> { trip.members.remove(m); Store.get(TripActivity.this).save(); refresh(); })
                            .setNegativeButton("Cancel", null).show();
                }
                return true;
            });
        }
        @Override public int getItemCount() { return trip.members.size(); }
    }
}
