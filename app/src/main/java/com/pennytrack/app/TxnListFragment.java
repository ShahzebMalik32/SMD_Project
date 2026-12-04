package com.pennytrack.app;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Used for both the Debit (expenses) and Credit (income) screens. */
public class TxnListFragment extends Fragment {
    private String type;
    private boolean debit;
    private Bus bus;
    private TxnAdapter adapter;
    private EditText etSearch;
    private Spinner spCategory, spSort;
    private Button btnMonth, btnDate;
    private TextView tvTotal, tvEmpty, valA, valB, valC;
    private final List<Models.Category> cats = new ArrayList<>();
    private String fMonth, fDate;

    public static TxnListFragment newInstance(String type) {
        TxnListFragment f = new TxnListFragment();
        Bundle b = new Bundle();
        b.putString("type", type);
        f.setArguments(b);
        return f;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        return i.inflate(R.layout.fragment_txn_list, c, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        type = getArguments() != null ? getArguments().getString("type", "debit") : "debit";
        debit = "debit".equals(type);
        bus = new ViewModelProvider(requireActivity()).get(Bus.class);

        ((TextView) v.findViewById(R.id.tvTitle)).setText(debit ? "Expenses" : "Income");
        ((TextView) v.findViewById(R.id.tvSubtitle)).setText(debit ? "Know where your money goes." : "Track money coming in.");
        ((TextView) v.findViewById(R.id.lblA)).setText(debit ? "Spent this month" : "Income this month");
        ((TextView) v.findViewById(R.id.lblB)).setText("Budget");
        ((TextView) v.findViewById(R.id.lblC)).setText("Remaining");
        v.findViewById(R.id.boxB).setVisibility(debit ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.boxC).setVisibility(debit ? View.VISIBLE : View.GONE);
        valA = v.findViewById(R.id.valA);
        valB = v.findViewById(R.id.valB);
        valC = v.findViewById(R.id.valC);
        tvTotal = v.findViewById(R.id.tvFilteredTotal);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        etSearch = v.findViewById(R.id.etSearch);
        spCategory = v.findViewById(R.id.spCategory);
        spSort = v.findViewById(R.id.spSort);
        btnMonth = v.findViewById(R.id.btnMonth);
        btnDate = v.findViewById(R.id.btnDate);

        Button add = v.findViewById(R.id.btnAdd);
        add.setText(debit ? "+ Add expense" : "+ Add income");
        add.setOnClickListener(x -> TxnDialog.add(requireContext(), type, () -> bus.changed(requireContext())));

        adapter = new TxnAdapter(t -> TxnDialog.options(requireContext(), t, () -> bus.changed(requireContext())));
        RecyclerView rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setNestedScrollingEnabled(false);
        rv.setAdapter(adapter);

        ArrayAdapter<String> sa = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item,
                new String[]{"Newest first", "Oldest first", "Amount: high to low", "Amount: low to high"});
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSort.setAdapter(sa);

        AdapterView.OnItemSelectedListener l = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View view, int pos, long id) { applyFilters(); }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        };
        spCategory.setOnItemSelectedListener(l);
        spSort.setOnItemSelectedListener(l);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { applyFilters(); }
        });

        btnMonth.setOnClickListener(x -> Util.pickDate(requireContext(), null, d -> {
            fMonth = d.substring(0, 7);
            fDate = null;
            syncButtons();
            applyFilters();
        }));
        btnDate.setOnClickListener(x -> Util.pickDate(requireContext(), fDate, d -> {
            fDate = d;
            fMonth = null;
            syncButtons();
            applyFilters();
        }));
        v.findViewById(R.id.btnClear).setOnClickListener(x -> {
            fMonth = null;
            fDate = null;
            etSearch.setText("");
            spCategory.setSelection(0);
            syncButtons();
            applyFilters();
        });
        syncButtons();
        bus.tick.observe(getViewLifecycleOwner(), t -> refresh());
    }

    private void syncButtons() {
        btnMonth.setText(fMonth == null ? "Month" : Util.monthLabel(fMonth));
        btnDate.setText(fDate == null ? "Date" : fDate);
    }

    /** Reload summary + category filter list, then re-apply filters. */
    private void refresh() {
        if (!isAdded()) return;
        Repo r = Repo.get(requireContext());
        String m = Util.monthKey();
        double spent = r.sum(type, m);
        valA.setText(Util.money(spent));
        if (debit) {
            double budget = r.totalBudget(m);
            valB.setText(Util.money(budget));
            valC.setText(budget <= 0 ? "-" : Util.money(budget - spent));
            valC.setTextColor(requireContext().getColor(budget > 0 && budget < spent ? R.color.red : R.color.text));
        }
        int sel = spCategory.getSelectedItemPosition();
        String selId = sel > 0 && sel - 1 < cats.size() ? cats.get(sel - 1).id : null;
        cats.clear();
        cats.addAll(r.categories(type));
        List<String> names = new ArrayList<>();
        names.add("All categories");
        int newSel = 0;
        for (int i = 0; i < cats.size(); i++) {
            names.add(cats.get(i).icon + " " + cats.get(i).name);
            if (cats.get(i).id.equals(selId)) newSel = i + 1;
        }
        ArrayAdapter<String> ad = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategory.setAdapter(ad);
        spCategory.setSelection(newSel);
        applyFilters();
    }

    private void applyFilters() {
        if (!isAdded() || adapter == null) return;
        Repo r = Repo.get(requireContext());
        String q = etSearch.getText().toString().trim().toLowerCase();
        int cs = spCategory.getSelectedItemPosition();
        String catId = cs > 0 && cs - 1 < cats.size() ? cats.get(cs - 1).id : null;

        List<Models.Txn> out = new ArrayList<>();
        double total = 0;
        for (Models.Txn t : r.txns(type, 0)) {
            if (catId != null && !catId.equals(t.categoryId)) continue;
            if (fDate != null && !fDate.equals(t.date)) continue;
            if (fMonth != null && !t.date.startsWith(fMonth)) continue;
            if (!q.isEmpty()) {
                String d = t.description == null ? "" : t.description.toLowerCase();
                if (!d.contains(q) && !t.categoryName.toLowerCase().contains(q)) continue;
            }
            out.add(t);
            total += t.amount;
        }
        final int sort = spSort.getSelectedItemPosition();
        if (sort == 1) Collections.reverse(out);
        else if (sort >= 2) Collections.sort(out, new Comparator<Models.Txn>() {
            @Override public int compare(Models.Txn a, Models.Txn b) {
                return sort == 2 ? Double.compare(b.amount, a.amount) : Double.compare(a.amount, b.amount);
            }
        });
        adapter.setData(out);
        tvTotal.setText("Filtered total: " + Util.money(total) + "  (" + out.size() + ")");
        tvEmpty.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
