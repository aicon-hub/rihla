package com.aicon.rihla;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class ExpenseActivity extends AppCompatActivity {
    private static final String[] CATS = {"Transport", "Stay", "Food", "Fuel", "Tickets", "Activities", "Shopping", "Other"};
    private Model.Trip trip;
    private long date = System.currentTimeMillis();
    private final List<Row> rows = new ArrayList<>();
    private RadioGroup splitMode;
    private TextView splitHint;
    private String currency = "INR";
    private Model.Expense editing;

    static class Row {
        Model.Member member;
        CheckBox check;
        EditText value;
    }

    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_expense);

        trip = Store.get(this).trip(getIntent().getStringExtra("trip"));
        if (trip == null || trip.members.isEmpty()) { finish(); return; }
        currency = trip.currency;
        String editId = getIntent().getStringExtra("expense");
        if (editId != null) {
            for (Model.Expense ex : trip.expenses) if (ex.id.equals(editId)) { editing = ex; break; }
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        TextInputEditText titleF = findViewById(R.id.title);
        TextInputEditText amount = findViewById(R.id.amount);
        Spinner payer = findViewById(R.id.payer);
        Button dateBtn = findViewById(R.id.date);
        ChipGroup cats = findViewById(R.id.categories);
        splitMode = findViewById(R.id.split_mode);
        splitHint = findViewById(R.id.split_hint);
        LinearLayout splitRows = findViewById(R.id.split_rows);

        String[] names = new String[trip.members.size()];
        for (int i = 0; i < trip.members.size(); i++) names[i] = trip.members.get(i).name;
        payer.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));

        updateDateLabel(dateBtn);
        dateBtn.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(date);
            new DatePickerDialog(this, (dp, y, m, d) -> {
                Calendar nc = Calendar.getInstance();
                nc.set(y, m, d, 12, 0);
                date = nc.getTimeInMillis();
                updateDateLabel(dateBtn);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        for (int i = 0; i < CATS.length; i++) {
            Chip chip = new Chip(this);
            chip.setText(CATS[i]);
            chip.setCheckable(true);
            chip.setId(View.generateViewId());
            cats.addView(chip);
            if (i == 0) cats.check(chip.getId());
        }

        for (Model.Member m : trip.members) {
            View v = LayoutInflater.from(this).inflate(R.layout.item_split_row, splitRows, false);
            Row r = new Row();
            r.member = m;
            r.check = v.findViewById(R.id.check);
            r.value = v.findViewById(R.id.value);
            ((TextView) v.findViewById(R.id.name)).setText(m.name);
            r.check.setChecked(true);
            r.value.setVisibility(View.GONE);
            rows.add(r);
            splitRows.addView(v);
        }

        findViewById(R.id.split_all).setOnClickListener(v -> setAllChecked(true));
        findViewById(R.id.split_none).setOnClickListener(v -> setAllChecked(false));
        findViewById(R.id.split_invert).setOnClickListener(v -> {
            for (Row r : rows) r.check.setChecked(!r.check.isChecked());
            updateSplitMode();
        });

        splitMode.setOnCheckedChangeListener((g, id) -> updateSplitMode());
        updateSplitMode();

        if (editing != null) {
            toolbar.setTitle("Edit expense");
            titleF.setText(editing.title);
            amount.setText(String.format(Locale.US, "%.2f", editing.cents / 100.0));
            date = editing.date;
            updateDateLabel(dateBtn);
            for (int i = 0; i < trip.members.size(); i++)
                if (trip.members.get(i).id.equals(editing.payerId)) payer.setSelection(i);
            for (int i = 0; i < cats.getChildCount(); i++) {
                Chip ch = (Chip) cats.getChildAt(i);
                if (ch.getText().toString().equals(editing.category)) cats.check(ch.getId());
            }
            java.util.Map<String, Long> byMember = new java.util.HashMap<>();
            for (Model.Split sp : editing.splits) byMember.put(sp.memberId, sp.cents);
            for (Row r : rows) {
                Long v = byMember.get(r.member.id);
                r.check.setChecked(v != null);
                r.value.setText(v == null ? "" : String.format(Locale.US, "%.2f", v / 100.0));
            }
            splitMode.check(R.id.mode_exact);
            updateSplitMode();
        }

        findViewById(R.id.save).setOnClickListener(v -> save());
    }

    private void setAllChecked(boolean on) {
        for (Row r : rows) r.check.setChecked(on);
        updateSplitMode();
    }

    private void updateDateLabel(Button b) {
        b.setText(android.text.format.DateFormat.format("EEE, d MMM yyyy", date));
    }

    private void updateSplitMode() {
        int id = splitMode.getCheckedRadioButtonId();
        boolean inputs = id == R.id.mode_exact || id == R.id.mode_shares;
        for (Row r : rows) {
            r.value.setVisibility(inputs && r.check.isChecked() ? View.VISIBLE : View.GONE);
            r.check.setOnCheckedChangeListener((cb, on) ->
                    r.value.setVisibility(inputs && on ? View.VISIBLE : View.GONE));
        }
        if (id == R.id.mode_equal) splitHint.setText("Split equally between the checked members.");
        else if (id == R.id.mode_exact) splitHint.setText("Enter each person's exact share in " + currency + ". Must add up to the total.");
        else splitHint.setText("Enter weights, e.g. 2 for someone who owes double. Shares scale to the total.");
    }

    private void save() {
        TextInputEditText titleF = findViewById(R.id.title);
        TextInputEditText amountF = findViewById(R.id.amount);
        Spinner payer = findViewById(R.id.payer);
        ChipGroup cats = findViewById(R.id.categories);

        String title = titleF.getText() == null ? "" : titleF.getText().toString().trim();
        long cents = Money.parse(amountF.getText() == null ? "" : amountF.getText().toString());
        if (title.isEmpty()) { Toast.makeText(this, "What was it for?", Toast.LENGTH_SHORT).show(); return; }
        if (cents <= 0) { Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show(); return; }

        List<Row> checked = new ArrayList<>();
        for (Row r : rows) if (r.check.isChecked()) checked.add(r);
        if (checked.isEmpty()) { Toast.makeText(this, "Split with at least one person", Toast.LENGTH_SHORT).show(); return; }

        int payerPos = payer.getSelectedItemPosition();
        if (payerPos < 0 || payerPos >= trip.members.size()) {
            Toast.makeText(this, "Pick who paid", Toast.LENGTH_SHORT).show();
            return;
        }

        Model.Expense e = editing != null ? editing : new Model.Expense();
        if (editing == null) e.id = Store.uid();
        e.splits.clear();
        e.title = title;
        e.cents = cents;
        e.payerId = trip.members.get(payerPos).id;
        e.date = date;
        int chipId = cats.getCheckedChipId();
        String cat = "Other";
        for (int i = 0; i < cats.getChildCount(); i++) {
            Chip ch = (Chip) cats.getChildAt(i);
            if (ch.getId() == chipId) cat = ch.getText().toString();
        }
        e.category = cat;

        int mode = splitMode.getCheckedRadioButtonId();
        if (mode == R.id.mode_equal) {
            long each = cents / checked.size();
            long rem = cents - each * checked.size();
            for (int i = 0; i < checked.size(); i++)
                e.splits.add(new Model.Split(checked.get(i).member.id, each + (i == 0 ? rem : 0)));
        } else if (mode == R.id.mode_exact) {
            long sum = 0;
            List<Long> vals = new ArrayList<>();
            for (Row r : checked) {
                long v = Money.parse(r.value.getText().toString());
                if (v < 0) { Toast.makeText(this, "Share for " + r.member.name + " is not valid", Toast.LENGTH_SHORT).show(); return; }
                vals.add(v);
                sum += v;
            }
            if (sum != cents) {
                Toast.makeText(this, "Shares add up to " + Money.fmt(currency, sum) + ", total is " + Money.fmt(currency, cents), Toast.LENGTH_LONG).show();
                return;
            }
            for (int i = 0; i < checked.size(); i++) e.splits.add(new Model.Split(checked.get(i).member.id, vals.get(i)));
        } else {
            double totalShares = 0;
            List<Double> shares = new ArrayList<>();
            for (Row r : checked) {
                double v;
                try { v = Double.parseDouble(r.value.getText().toString().trim()); }
                catch (Exception ex) { Toast.makeText(this, "Share for " + r.member.name + " is not valid", Toast.LENGTH_SHORT).show(); return; }
                if (v <= 0) { Toast.makeText(this, "Shares must be above zero", Toast.LENGTH_SHORT).show(); return; }
                shares.add(v);
                totalShares += v;
            }
            long assigned = 0;
            for (int i = 0; i < checked.size(); i++) {
                long v = (i == checked.size() - 1)
                        ? cents - assigned
                        : Math.round(cents * shares.get(i) / totalShares);
                assigned += v;
                e.splits.add(new Model.Split(checked.get(i).member.id, v));
            }
        }

        if (editing == null) trip.expenses.add(e);
        if (Store.saveChecked(this)) finish();
    }
}
