package com.pennytrack.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class TxnAdapter extends RecyclerView.Adapter<TxnAdapter.VH> {
    public interface Click { void on(Models.Txn t); }

    private final List<Models.Txn> items = new ArrayList<>();
    private final Click click;

    public TxnAdapter(Click click) { this.click = click; }

    public void setData(List<Models.Txn> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int viewType) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_transaction, p, false));
    }

    @Override public void onBindViewHolder(@NonNull VH h, int i) {
        Models.Txn t = items.get(i);
        boolean debit = "debit".equals(t.type);
        int color = h.itemView.getContext().getColor(debit ? R.color.red : R.color.mint);
        h.icon.setText(debit ? "\u2191" : "\u2193");
        h.icon.setTextColor(color);
        h.title.setText(t.description == null || t.description.isEmpty() ? t.categoryName : t.description);
        h.sub.setText(t.categoryName + "  \u2022  " + t.date);
        h.amount.setText((debit ? "-" : "+") + Util.money(t.amount));
        h.amount.setTextColor(color);
        h.itemView.setOnClickListener(v -> click.on(t));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView icon, title, sub, amount;
        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.tvIcon);
            title = v.findViewById(R.id.tvTitle);
            sub = v.findViewById(R.id.tvSub);
            amount = v.findViewById(R.id.tvAmount);
        }
    }
}
