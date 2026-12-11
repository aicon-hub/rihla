package com.aicon.rihla;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class TripsActivity extends AppCompatActivity {
    private RecyclerView recycler;
    private TextView empty;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_trips);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.menu_trips);
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_settings) startActivity(new Intent(this, SettingsActivity.class));
            else if (id == R.id.action_about) startActivity(new Intent(this, AboutActivity.class));
            return true;
        });

        recycler = findViewById(R.id.recycler);
        empty = findViewById(R.id.empty);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        recycler.setAdapter(adapter);

        findViewById(R.id.fab).setOnClickListener(v -> showNewTripDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        adapter.notifyDataSetChanged();
        empty.setVisibility(Store.get(this).trips().isEmpty() ? View.VISIBLE : View.GONE);
    }

    private long startDate, endDate;

    private void showNewTripDialog() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_trip, null);
        TextInputEditText name = v.findViewById(R.id.name);
        TextInputEditText destination = v.findViewById(R.id.destination);
        TextInputEditText currency = v.findViewById(R.id.currency);
        android.widget.Button startBtn = v.findViewById(R.id.start_date);
        android.widget.Button endBtn = v.findViewById(R.id.end_date);
        currency.setText(UiStyle.defaultCurrency(this));
        startDate = 0; endDate = 0;
        startBtn.setOnClickListener(b -> pickDate(startBtn, true));
        endBtn.setOnClickListener(b -> pickDate(endBtn, false));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("New trip")
                .setView(v)
                .setPositiveButton("Create", null)
                .setNegativeButton("Cancel", null)
                .create();
        // validate without closing, so a missing name does not throw away what was typed
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(b -> {
                    String n = name.getText() == null ? "" : name.getText().toString().trim();
                    if (n.isEmpty()) {
                        Toast.makeText(this, "Give the trip a name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (startDate > 0 && endDate > 0 && endDate < startDate) {
                        Toast.makeText(this, "The end date is before the start date", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String dest = destination.getText() == null ? "" : destination.getText().toString().trim();
                    String c = currency.getText() == null ? "INR" : currency.getText().toString().trim();
                    Model.Trip t = Store.get(this).newTrip(n, dest, c);
                    t.startDate = startDate;
                    t.endDate = endDate;
                    Store.saveChecked(this);
                    dialog.dismiss();
                    startActivity(new Intent(this, TripActivity.class).putExtra("trip", t.id));
                }));
        dialog.show();
    }

    private void pickDate(android.widget.Button btn, boolean isStart) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        new android.app.DatePickerDialog(this, (dp, y, m, d) -> {
            java.util.Calendar nc = java.util.Calendar.getInstance();
            nc.set(y, m, d, 12, 0);
            if (isStart) startDate = nc.getTimeInMillis(); else endDate = nc.getTimeInMillis();
            btn.setText(android.text.format.DateFormat.format("d MMM", nc.getTimeInMillis()));
        }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView name, subtitle;
            VH(View v) { super(v); name = v.findViewById(R.id.name); subtitle = v.findViewById(R.id.subtitle); }
        }
        @Override public VH onCreateViewHolder(ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_trip, p, false));
        }
        @Override public void onBindViewHolder(VH h, int pos) {
            List<Model.Trip> trips = Store.get(TripsActivity.this).trips();
            Model.Trip t = trips.get(pos);
            h.name.setText(t.name);
            String where = t.destination.isEmpty() ? "" : t.destination + " · ";
            String when = t.startDate > 0
                    ? android.text.format.DateFormat.format("d MMM", t.startDate)
                        + (t.endDate > 0 ? " - " + android.text.format.DateFormat.format("d MMM", t.endDate) : "") + " · "
                    : "";
            h.subtitle.setText(where + when + t.members.size() + " members · " + t.expenses.size() + " expenses · "
                    + Money.fmt(t.currency, t.totalSpent()));
            h.itemView.setOnClickListener(v ->
                    startActivity(new Intent(TripsActivity.this, TripActivity.class).putExtra("trip", t.id)));
            h.itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(TripsActivity.this)
                        .setTitle("Delete " + t.name + "?")
                        .setMessage("This removes the trip and all its expenses from this device.")
                        .setPositiveButton("Delete", (d, w) -> { Store.get(TripsActivity.this).deleteTrip(t); refresh(); })
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            });
        }
        @Override public int getItemCount() { return Store.get(TripsActivity.this).trips().size(); }
    }
}
