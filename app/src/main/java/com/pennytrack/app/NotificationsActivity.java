package com.pennytrack.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {
    private final List<Models.Note> items = new ArrayList<>();
    private RecyclerView.Adapter<VH> adapter;
    private TextView tvEmpty;
    private Repo repo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_notifications);
        repo = Repo.get(this);
        tvEmpty = findViewById(R.id.tvEmpty);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnReadAll).setOnClickListener(v -> { repo.markAllRead(); load(); });

        adapter = new RecyclerView.Adapter<VH>() {
            @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_notification, p, false));
            }
            @Override public void onBindViewHolder(@NonNull VH h, int i) {
                final Models.Note n = items.get(i);
                h.title.setText(n.title);
                h.msg.setText(n.message);
                h.time.setText(Util.dateTime(n.time));
                h.dot.setVisibility(n.read ? View.INVISIBLE : View.VISIBLE);
                h.read.setVisibility(n.read ? View.GONE : View.VISIBLE);
                h.read.setOnClickListener(v -> { repo.setRead(n.id, true); load(); });
                h.del.setOnClickListener(v -> { repo.deleteNote(n.id); load(); });
            }
            @Override public int getItemCount() { return items.size(); }
        };
        RecyclerView rv = findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);
    }

    @Override protected void onResume() {
        super.onResume();
        repo.checkNotifications();
        load();
    }

    private void load() {
        items.clear();
        items.addAll(repo.notes());
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, msg, time, read, del;
        View dot;
        VH(View v) {
            super(v);
            title = v.findViewById(R.id.tvTitle);
            msg = v.findViewById(R.id.tvMsg);
            time = v.findViewById(R.id.tvTime);
            read = v.findViewById(R.id.btnRead);
            del = v.findViewById(R.id.btnDelete);
            dot = v.findViewById(R.id.dot);
        }
    }
}
