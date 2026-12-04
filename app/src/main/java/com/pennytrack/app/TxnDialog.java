package com.pennytrack.app;

import android.content.Context;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;

public class TxnDialog {

    /** Tap on a transaction: view / edit / delete. */
    public static void options(final Context ctx, final Models.Txn t, final Runnable changed) {
        new MaterialAlertDialogBuilder(ctx)
                .setTitle(t.categoryName + "  \u2022  " + Util.money(t.amount))
                .setItems(new String[]{"View", "Edit", "Delete"}, (d, which) -> {
                    if (which == 0) view(ctx, t);
                    else if (which == 1) show(ctx, t.type, t, changed);
                    else new MaterialAlertDialogBuilder(ctx).setTitle("Delete transaction?")
                            .setMessage("This cannot be undone.")
                            .setPositiveButton("Delete", (x, y) -> {
                                Repo.get(ctx).deleteTxn(t.id);
                                Toast.makeText(ctx, "Deleted", Toast.LENGTH_SHORT).show();
                                changed.run();
                            }).setNegativeButton("Cancel", null).show();
                }).show();
    }

    private static void view(Context ctx, Models.Txn t) {
        boolean debit = "debit".equals(t.type);
        String msg = "Type: " + (debit ? "Expense (debit)" : "Income (credit)")
                + "\nAmount: " + Util.money(t.amount)
                + "\nAccount: " + t.account
                + "\nCategory: " + t.categoryName
                + "\nDate: " + t.date
                + "\nDescription: " + (t.description == null || t.description.isEmpty() ? "-" : t.description);
        new MaterialAlertDialogBuilder(ctx).setTitle("Transaction").setMessage(msg).setPositiveButton("Close", null).show();
    }

    private static void loadCats(Context ctx, Repo repo, String type, Spinner sp, List<Models.Category> cats, String selectId, int[] last) {
        cats.clear();
        cats.addAll(repo.categories(type));
        List<String> names = new ArrayList<>();
        int sel = 0;
        for (int i = 0; i < cats.size(); i++) {
            names.add(cats.get(i).icon + "  " + cats.get(i).name);
            if (cats.get(i).id.equals(selectId)) sel = i;
        }
        names.add("\uFF0B  Create new category");
        ArrayAdapter<String> ad = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        last[0] = sel;
        sp.setAdapter(ad);
        sp.setSelection(sel);
    }

    public static void add(final Context ctx, final String type, final Runnable changed) {
        show(ctx, type, null, changed);
    }

    /** Add (edit == null) or edit a transaction. type = debit / credit. */
    public static void show(final Context ctx, final String type, final Models.Txn edit, final Runnable changed) {
        final Repo repo = Repo.get(ctx);
        final boolean debit = "debit".equals(type);
        View v = LayoutInflater.from(ctx).inflate(R.layout.dialog_transaction, null);
        final EditText etAmount = v.findViewById(R.id.etAmount);
        final EditText etAccount = v.findViewById(R.id.etAccount);
        final EditText etDesc = v.findViewById(R.id.etDesc);
        final Spinner sp = v.findViewById(R.id.spCategory);
        final TextView tvDate = v.findViewById(R.id.tvDate);
        final TextView tvBudget = v.findViewById(R.id.tvBudgetInfo);
        ((TextView) v.findViewById(R.id.tvDlgTitle)).setText((edit == null ? "Add " : "Edit ") + (debit ? "Expense" : "Income"));

        String acc = edit != null ? edit.account : repo.profile("accountName");
        etAccount.setText(acc.isEmpty() ? "Cash" : acc);
        etAccount.setEnabled(false); // account name comes from registration
        final String[] date = {edit != null ? edit.date : Util.today()};
        tvDate.setText(date[0]);
        if (edit != null) {
            etAmount.setText(Util.plain(edit.amount));
            etDesc.setText(edit.description);
        }

        final List<Models.Category> cats = new ArrayList<>();
        final int[] last = {0};

        final Runnable updateBudget = () -> {
            if (!debit || last[0] >= cats.size()) { tvBudget.setVisibility(View.GONE); return; }
            Models.Category c = cats.get(last[0]);
            String month = date[0].substring(0, 7);
            Double b = repo.budgetFor(c.id, month);
            if (b == null) { tvBudget.setVisibility(View.GONE); return; }
            double sp2 = repo.spent(c.id, month, edit != null ? edit.id : null);
            tvBudget.setText("Monthly budget: " + Util.money(b) + "   \u2022   Spent: " + Util.money(sp2));
            tvBudget.setVisibility(View.VISIBLE);
        };

        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View view, int pos, long id) {
                if (pos == cats.size()) {
                    sp.setSelection(Math.min(last[0], Math.max(cats.size() - 1, 0)));
                    CategoryDialog.show(ctx, type, c -> {
                        loadCats(ctx, repo, type, sp, cats, c.id, last);
                    });
                } else {
                    last[0] = pos;
                    updateBudget.run();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        loadCats(ctx, repo, type, sp, cats, edit != null ? edit.categoryId : null, last);

        tvDate.setOnClickListener(x -> Util.pickDate(ctx, date[0], d -> {
            date[0] = d;
            tvDate.setText(d);
            updateBudget.run();
        }));

        final AlertDialog dlg = new MaterialAlertDialogBuilder(ctx).setView(v)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            double amt = Util.parse(etAmount.getText().toString());
            if (!(amt > 0)) { etAmount.setError("Enter a positive amount"); return; }
            if (last[0] >= cats.size()) { Toast.makeText(ctx, "Select a category", Toast.LENGTH_SHORT).show(); return; }
            final Models.Category cat = cats.get(last[0]);
            final Models.Txn t = edit != null ? edit : new Models.Txn();
            t.type = type;
            t.amount = amt;
            t.account = etAccount.getText().toString();
            t.categoryId = cat.id;
            t.categoryName = cat.name;
            t.description = etDesc.getText().toString().trim();
            t.date = date[0];

            final Runnable doSave = () -> {
                repo.saveTxn(t);
                Toast.makeText(ctx, edit == null ? "Saved" : "Updated", Toast.LENGTH_SHORT).show();
                dlg.dismiss();
                changed.run();
            };

            final String month = t.date.substring(0, 7);
            final Double budget = debit ? repo.budgetFor(cat.id, month) : null;
            if (budget != null) {
                final double prev = repo.spent(cat.id, month, edit != null ? edit.id : null);
                final double after = prev + amt;
                if (after > budget) {
                    new MaterialAlertDialogBuilder(ctx).setTitle("Budget exceeded")
                            .setMessage("Category: " + cat.name
                                    + "\nBudget: " + Util.money(budget)
                                    + "\nPrevious spending: " + Util.money(prev)
                                    + "\nResulting spending: " + Util.money(after))
                            .setPositiveButton("Change Budget", (d, w) -> changeBudget(ctx, repo, cat, month, budget, after, doSave))
                            .setNeutralButton("Proceed Anyway", (d, w) -> doSave.run())
                            .setNegativeButton("Cancel", null)
                            .show();
                    return;
                }
            }
            doSave.run();
        });
    }

    private static void changeBudget(final Context ctx, final Repo repo, final Models.Category cat, final String month,
                                     final double old, double suggested, final Runnable then) {
        final EditText et = new EditText(ctx);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setText(Util.plain(Math.ceil(suggested)));
        et.setTextColor(ctx.getColor(R.color.text));
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        final AlertDialog dlg = new MaterialAlertDialogBuilder(ctx).setTitle("New budget for " + cat.name)
                .setPositiveButton("Update & Save", null).setNegativeButton("Cancel", null).create();
        dlg.setView(et, pad, pad / 2, pad, 0);
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            double nb = Util.parse(et.getText().toString());
            if (!(nb > old)) { et.setError("Enter an amount higher than " + Util.money(old)); return; }
            repo.saveBudget(cat.id, cat.name, month, nb);
            dlg.dismiss();
            then.run();
        });
    }
}
