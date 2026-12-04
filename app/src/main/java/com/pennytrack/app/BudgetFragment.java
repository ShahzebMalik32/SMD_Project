package com.pennytrack.app;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;

public class BudgetFragment extends Fragment {
    private Bus bus;
    private BudgetAdapter adapter;
    private String month = Util.monthKey();
    private TextView tvMonth, valAlloc, valSpent, valRemain, tvEmpty;
    private ProgressBar pbOverall;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        return i.inflate(R.layout.fragment_budget, c, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        bus = new ViewModelProvider(requireActivity()).get(Bus.class);
        tvMonth = v.findViewById(R.id.tvMonth);
        valAlloc = v.findViewById(R.id.valAlloc);
        valSpent = v.findViewById(R.id.valSpent);
        valRemain = v.findViewById(R.id.valRemain);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        pbOverall = v.findViewById(R.id.pbOverall);

        adapter = new BudgetAdapter(this::options);
        RecyclerView rv = v.findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setNestedScrollingEnabled(false);
        rv.setAdapter(adapter);

        v.findViewById(R.id.btnPrev).setOnClickListener(x -> { month = Util.shiftMonth(month, -1); refresh(); });
        v.findViewById(R.id.btnNext).setOnClickListener(x -> { month = Util.shiftMonth(month, 1); refresh(); });
        tvMonth.setOnClickListener(x -> Util.pickDate(requireContext(), month + "-01", d -> { month = d.substring(0, 7); refresh(); }));
        v.findViewById(R.id.btnAdd).setOnClickListener(x -> showDialog(null));
        bus.tick.observe(getViewLifecycleOwner(), t -> refresh());
    }

    private void refresh() {
        if (!isAdded()) return;
        Repo r = Repo.get(requireContext());
        tvMonth.setText(Util.monthLabel(month));
        double alloc = r.totalBudget(month), spent = r.sum("debit", month);
        valAlloc.setText(Util.money(alloc));
        valSpent.setText(Util.money(spent));
        valRemain.setText(Util.money(alloc - spent));
        valRemain.setTextColor(requireContext().getColor(alloc - spent < 0 ? R.color.red : R.color.text));
        pbOverall.setProgress(alloc > 0 ? (int) Math.min(100, Math.round(spent * 100 / alloc)) : 0);

        List<BudgetAdapter.Row> rows = new ArrayList<>();
        for (Models.Budget b : r.budgets(month)) {
            BudgetAdapter.Row row = new BudgetAdapter.Row();
            row.budget = b;
            row.spent = r.spent(b.categoryId, month, null);
            for (Models.Category c : r.categories("debit")) if (c.id.equals(b.categoryId)) row.icon = c.icon;
            rows.add(row);
        }
        adapter.setData(rows);
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void options(final Models.Budget b) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(b.categoryName + " \u2022 " + Util.monthLabel(b.month))
                .setItems(new String[]{"Edit", "Delete"}, (d, which) -> {
                    if (which == 0) showDialog(b);
                    else new MaterialAlertDialogBuilder(requireContext()).setTitle("Delete budget?")
                            .setMessage("Only this month's budget for " + b.categoryName + " is removed.")
                            .setPositiveButton("Delete", (x, y) -> {
                                Repo.get(requireContext()).deleteBudget(b.id);
                                bus.changed(requireContext());
                            }).setNegativeButton("Cancel", null).show();
                }).show();
    }

    /** edit == null -> add a new budget, otherwise edit the amount of an existing one. */
    private void showDialog(final Models.Budget edit) {
        final Repo repo = Repo.get(requireContext());
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_budget, null);
        final Spinner sp = v.findViewById(R.id.spCategory);
        final EditText etAmount = v.findViewById(R.id.etAmount);
        final TextView tvM = v.findViewById(R.id.tvMonth);
        final String[] m = {edit != null ? edit.month : month};
        tvM.setText(Util.monthLabel(m[0]));

        final List<Models.Category> cats = repo.categories("debit"); // only existing expense categories
        List<String> names = new ArrayList<>();
        int sel = 0;
        for (int i = 0; i < cats.size(); i++) {
            names.add(cats.get(i).icon + "  " + cats.get(i).name);
            if (edit != null && cats.get(i).id.equals(edit.categoryId)) sel = i;
        }
        ArrayAdapter<String> ad = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        sp.setSelection(sel);
        if (edit != null) {
            sp.setEnabled(false);
            tvM.setEnabled(false);
            etAmount.setText(Util.plain(edit.amount));
        } else {
            tvM.setOnClickListener(x -> Util.pickDate(requireContext(), m[0] + "-01", d -> {
                m[0] = d.substring(0, 7);
                tvM.setText(Util.monthLabel(m[0]));
            }));
        }
        ((TextView) v.findViewById(R.id.tvDlgTitle)).setText(edit == null ? "Add budget" : "Edit budget");

        final AlertDialog dlg = new MaterialAlertDialogBuilder(requireContext()).setView(v)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (cats.isEmpty()) { Toast.makeText(requireContext(), "No expense categories yet", Toast.LENGTH_SHORT).show(); return; }
            double amt = Util.parse(etAmount.getText().toString());
            if (!(amt > 0)) { etAmount.setError("Enter a positive amount"); return; }
            Models.Category c = cats.get(sp.getSelectedItemPosition());
            if (edit == null && repo.budgetExists(c.id, m[0])) {
                Toast.makeText(requireContext(), c.name + " already has a budget for " + Util.monthLabel(m[0]) + ". Edit it instead.", Toast.LENGTH_LONG).show();
                return;
            }
            repo.saveBudget(c.id, c.name, m[0], amt);
            dlg.dismiss();
            bus.changed(requireContext());
        });
    }
}
