package com.pennytrack.app;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.VH> {
    public interface Click { void on(Models.Budget b); }

    public static class Row {
        public Models.Budget budget;
        public double spent;
        public String icon = "";
    }

    private final List<Row> items = new ArrayList<>();
    private final Click click;

    public BudgetAdapter(Click click) { this.click = click; }

    public void setData(List<Row> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int viewType) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_budget, p, false));
    }

    @Override public void onBindViewHolder(@NonNull VH h, int i) {
        Row r = items.get(i);
        double amt = r.budget.amount, left = amt - r.spent;
        int pct = amt > 0 ? (int) Math.round(r.spent * 100 / amt) : 0;
        int color = h.itemView.getContext().getColor(pct > 100 ? R.color.red : pct >= 80 ? R.color.amber : R.color.mint);
        h.name.setText(r.icon + "  " + r.budget.categoryName);
        h.amounts.setText(Util.money(r.spent) + " / " + Util.money(amt));
        h.pb.setProgress(Math.min(pct, 100));
        h.pb.setProgressTintList(ColorStateList.valueOf(color));
        if (left >= 0) h.remaining.setText(Util.money(left) + " remaining  \u2022  " + pct + "%");
        else h.remaining.setText("Over by " + Util.money(-left) + "  \u2022  " + pct + "%");
        h.remaining.setTextColor(color);
        if (pct > 100) { h.warn.setText("\u26A0 Budget exceeded"); h.warn.setVisibility(View.VISIBLE); }
        else if (pct >= 80) { h.warn.setText("\u26A0 Approaching limit (" + pct + "% used)"); h.warn.setVisibility(View.VISIBLE); }
        else h.warn.setVisibility(View.GONE);
        h.warn.setTextColor(color);
        h.itemView.setOnClickListener(v -> click.on(r.budget));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView name, amounts, remaining, warn;
        ProgressBar pb;
        VH(View v) {
            super(v);
            name = v.findViewById(R.id.tvName);
            amounts = v.findViewById(R.id.tvAmounts);
            remaining = v.findViewById(R.id.tvRemaining);
            warn = v.findViewById(R.id.tvWarn);
            pb = v.findViewById(R.id.pb);
        }
    }
}
