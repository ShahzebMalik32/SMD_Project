package com.pennytrack.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class CategoryDialog {
    public interface OnCreated { void on(Models.Category c); }

    public static final String[] ICONS = {"🍔", "🚗", "🛍️", "🎓", "🎬", "💡", "🏠", "💊", "✈️", "💰", "💼", "🎁", "📈", "🧾"};

    public static void show(final Context ctx, final String type, final OnCreated cb) {
        View v = LayoutInflater.from(ctx).inflate(R.layout.dialog_category, null);
        final EditText etName = v.findViewById(R.id.etName);
        final EditText etBudget = v.findViewById(R.id.etBudget);
        final Spinner spIcon = v.findViewById(R.id.spIcon);
        ArrayAdapter<String> ad = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, ICONS);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spIcon.setAdapter(ad);

        final AlertDialog dlg = new MaterialAlertDialogBuilder(ctx).setView(v)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String name = etName.getText().toString().trim();
            if (name.isEmpty()) { etName.setError("Category name is required"); return; }
            Repo repo = Repo.get(ctx);
            if (repo.categoryExists(type, name)) { etName.setError("Category already exists"); return; }
            double budget = 0;
            String b = etBudget.getText().toString().trim();
            if (!b.isEmpty()) {
                budget = Util.parse(b);
                if (budget < 0) { etBudget.setError("Enter a valid budget"); return; }
            }
            Models.Category c = repo.addCategory(type, name, (String) spIcon.getSelectedItem(), budget);
            Toast.makeText(ctx, "Category created", Toast.LENGTH_SHORT).show();
            dlg.dismiss();
            cb.on(c);
        });
    }
}
