package com.pennytrack.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.Calendar;
import java.util.List;

public class HomeFragment extends Fragment {
    private TextView tvGreeting, tvBalance, tvIncome, tvExpense, tvRemaining, tvEmpty;
    private TxnAdapter adapter;
    private Bus bus;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        return i.inflate(R.layout.fragment_home, c, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        tvGreeting = v.findViewById(R.id.tvGreeting);
        tvBalance = v.findViewById(R.id.tvBalance);
        tvIncome = v.findViewById(R.id.tvIncome);
        tvExpense = v.findViewById(R.id.tvExpense);
        tvRemaining = v.findViewById(R.id.tvRemaining);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        bus = new ViewModelProvider(requireActivity()).get(Bus.class);

        adapter = new TxnAdapter(t -> TxnDialog.options(requireContext(), t, () -> bus.changed(requireContext())));
        RecyclerView rv = v.findViewById(R.id.rvRecent);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setNestedScrollingEnabled(false);
        rv.setAdapter(adapter);

        v.findViewById(R.id.btnAddIncome).setOnClickListener(x -> ((MainActivity) requireActivity()).goTo(2));
        v.findViewById(R.id.btnAddExpense).setOnClickListener(x -> ((MainActivity) requireActivity()).goTo(1));
        bus.tick.observe(getViewLifecycleOwner(), t -> refresh());
    }

    private void refresh() {
        if (!isAdded()) return;
        Repo r = Repo.get(requireContext());
        String m = Util.monthKey();
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String hello = h < 12 ? "Good morning" : h < 17 ? "Good afternoon" : "Good evening";
        String name = r.profile("name");
        tvGreeting.setText(hello + (name.isEmpty() ? "" : ", " + name));

        double inc = r.sum("credit", m), exp = r.sum("debit", m);
        tvBalance.setText(Util.money(r.sum("credit", null) - r.sum("debit", null)));
        tvIncome.setText(Util.money(inc));
        tvExpense.setText(Util.money(exp));
        double budget = r.totalBudget(m);
        double left = budget - exp;
        tvRemaining.setText(budget <= 0 ? "No budget set" : Util.money(left));
        tvRemaining.setTextColor(requireContext().getColor(budget > 0 && left < 0 ? R.color.red : R.color.text));

        List<Models.Txn> recent = r.txns(null, 10);
        adapter.setData(recent);
        tvEmpty.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
