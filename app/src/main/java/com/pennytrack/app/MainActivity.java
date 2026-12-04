package com.pennytrack.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {
    private static final String[] TITLES = {"Home", "Debit", "Credit", "Budget", "Reports"};
    private ViewPager2 pager;
    private TextView tvBadge;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean isLoggedIn = false;
        try {
            isLoggedIn = FirebaseAuth.getInstance().getCurrentUser() != null;
        } catch (Exception e) {
            isLoggedIn = Repo.get(this).hasProfile();
        }
        if (!isLoggedIn) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        pager = findViewById(R.id.pager);
        tvBadge = findViewById(R.id.tvBadge);
        TabLayout tabs = findViewById(R.id.tabs);
        pager.setOffscreenPageLimit(4);
        pager.setAdapter(new FragmentStateAdapter((FragmentActivity) this) {
            @NonNull @Override public Fragment createFragment(int pos) {
                switch (pos) {
                    case 0: return new HomeFragment();
                    case 1: return TxnListFragment.newInstance("debit");
                    case 2: return TxnListFragment.newInstance("credit");
                    case 3: return new BudgetFragment();
                    default: return new ReportsFragment();
                }
            }
            @Override public int getItemCount() { return 5; }
        });
        new TabLayoutMediator(tabs, pager, (tab, pos) -> tab.setText(TITLES[pos])).attach();

        findViewById(R.id.flBell).setOnClickListener(v -> startActivity(new Intent(this, NotificationsActivity.class)));
        findViewById(R.id.ivLogout).setOnClickListener(v -> {
            try { FirebaseAuth.getInstance().signOut(); } catch (Exception ignored) {}
            startActivity(new Intent(this, LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
        new ViewModelProvider(this).get(Bus.class).tick.observe(this, t -> updateBadge());
    }

    @Override protected void onResume() {
        super.onResume();
        if (tvBadge != null) updateBadge();
    }

    private void updateBadge() {
        int n = Repo.get(this).unreadCount();
        tvBadge.setText(n > 9 ? "9+" : String.valueOf(n));
        tvBadge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
    }

    public void goTo(int index) { pager.setCurrentItem(index); }
}
