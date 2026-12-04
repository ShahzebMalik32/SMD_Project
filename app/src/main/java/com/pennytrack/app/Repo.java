package com.pennytrack.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Per-user SQLite database. Every write is mirrored to Firebase Realtime Database
 * (users/{uid}/{table}/{id}); pull() restores everything on a new device.
 */
public class Repo extends SQLiteOpenHelper {
    private static final String[] TABLES = {"profile", "categories", "transactions", "budgets", "notifications"};
    private static Repo inst;
    private final String uid;

    public static synchronized Repo get(Context c) {
        String uid = null;
        try {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                uid = FirebaseAuth.getInstance().getUid();
            }
        } catch (Exception ignored) {}
        if (uid == null) uid = "guest";
        if (inst == null || !inst.uid.equals(uid)) {
            if (inst != null) inst.close();
            inst = new Repo(c.getApplicationContext(), uid);
        }
        return inst;
    }

    private Repo(Context c, String uid) {
        super(c, "pennytrack_" + uid + ".db", null, 1);
        this.uid = uid;
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE profile(id TEXT PRIMARY KEY,name TEXT,gender TEXT,age INTEGER,accountName TEXT,email TEXT)");
        db.execSQL("CREATE TABLE categories(id TEXT PRIMARY KEY,type TEXT,name TEXT,icon TEXT,budget REAL)");
        db.execSQL("CREATE TABLE transactions(id TEXT PRIMARY KEY,type TEXT,amount REAL,account TEXT,categoryId TEXT,categoryName TEXT,description TEXT,date TEXT)");
        db.execSQL("CREATE TABLE budgets(id TEXT PRIMARY KEY,categoryId TEXT,categoryName TEXT,month TEXT,amount REAL)");
        db.execSQL("CREATE TABLE notifications(id TEXT PRIMARY KEY,title TEXT,message TEXT,time INTEGER,isRead INTEGER)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) { }

    // ---------- generic write + sync ----------
    private DatabaseReference root() {
        if ("guest".equals(uid)) return null;
        try {
            return FirebaseDatabase.getInstance().getReference("users").child(uid);
        } catch (Exception e) {
            return null;
        }
    }

    private void put(String table, ContentValues cv) {
        getWritableDatabase().insertWithOnConflict(table, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        if ("guest".equals(uid)) return;
        try {
            DatabaseReference r = root();
            if (r != null) {
                Map<String, Object> m = new HashMap<>();
                for (String k : cv.keySet()) m.put(k, cv.get(k));
                r.child(table).child(cv.getAsString("id")).setValue(m);
            }
        } catch (Exception ignored) { }
    }

    private void remove(String table, String id) {
        getWritableDatabase().delete(table, "id=?", new String[]{id});
        if ("guest".equals(uid)) return;
        try {
            DatabaseReference r = root();
            if (r != null) r.child(table).child(id).removeValue();
        } catch (Exception ignored) { }
    }

    private Cursor raw(String sql, String... args) { return getReadableDatabase().rawQuery(sql, args); }

    private double scalar(String sql, String... args) {
        Cursor c = raw(sql, args);
        double v = c.moveToFirst() ? c.getDouble(0) : 0;
        c.close();
        return v;
    }

    public boolean hasProfile() {
        return scalar("SELECT COUNT(*) FROM profile WHERE id='me'") > 0;
    }

    /** Downloads the user's cloud data into SQLite, then runs done on the main thread. */
    public void pull(final Runnable done) {
        if ("guest".equals(uid)) {
            seedIfEmpty();
            if (done != null) done.run();
            return;
        }
        try {
            DatabaseReference r = root();
            if (r == null) {
                seedIfEmpty();
                if (done != null) done.run();
                return;
            }
            r.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override public void onDataChange(DataSnapshot s) {
                    SQLiteDatabase db = getWritableDatabase();
                    db.beginTransaction();
                    try {
                        for (String t : TABLES) {
                            DataSnapshot ts = s.child(t);
                            if (!ts.exists()) continue;
                            db.delete(t, null, null);
                            for (DataSnapshot r : ts.getChildren()) {
                                ContentValues cv = new ContentValues();
                                for (DataSnapshot f : r.getChildren()) {
                                    Object v = f.getValue();
                                    if (v != null) cv.put(f.getKey(), String.valueOf(v));
                                }
                                if (cv.containsKey("id")) db.insertWithOnConflict(t, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                            }
                        }
                        db.setTransactionSuccessful();
                    } finally { db.endTransaction(); }
                    seedIfEmpty();
                    if (done != null) done.run();
                }
                @Override public void onCancelled(DatabaseError e) {
                    seedIfEmpty();
                    if (done != null) done.run();
                }
            });
        } catch (Exception e) { seedIfEmpty(); if (done != null) done.run(); }
    }

    // ---------- profile ----------
    public void saveProfile(String name, String gender, int age, String account, String email) {
        ContentValues cv = new ContentValues();
        cv.put("id", "me"); cv.put("name", name); cv.put("gender", gender);
        cv.put("age", age); cv.put("accountName", account); cv.put("email", email);
        put("profile", cv);
    }
    /** key is one of name, gender, age, accountName, email. */
    public String profile(String key) {
        Cursor c = raw("SELECT " + key + " FROM profile WHERE id='me'");
        String v = c.moveToFirst() && c.getString(0) != null ? c.getString(0) : "";
        c.close();
        return v;
    }

    // ---------- categories ----------
    public void seedIfEmpty() {
        if (scalar("SELECT COUNT(*) FROM categories") > 0) return;
        String[][] d = {{"Food", "🍔"}, {"Transport", "🚗"}, {"Shopping", "🛍️"}, {"Education", "🎓"}, {"Entertainment", "🎬"}, {"Bills", "💡"}};
        for (String[] x : d) addCategory("debit", x[0], x[1], 0);
        String[][] i = {{"Salary", "💼"}, {"Freelance", "💰"}, {"Gift", "🎁"}};
        for (String[] x : i) addCategory("credit", x[0], x[1], 0);
    }

    public List<Models.Category> categories(String type) {
        List<Models.Category> l = new ArrayList<>();
        Cursor c = raw("SELECT id,type,name,icon,budget FROM categories WHERE type=? ORDER BY name COLLATE NOCASE", type);
        while (c.moveToNext()) l.add(readCat(c));
        c.close();
        return l;
    }
    private Models.Category readCat(Cursor c) {
        Models.Category k = new Models.Category();
        k.id = c.getString(0); k.type = c.getString(1); k.name = c.getString(2); k.icon = c.getString(3); k.budget = c.getDouble(4);
        return k;
    }
    public boolean categoryExists(String type, String name) {
        return scalar("SELECT COUNT(*) FROM categories WHERE type=? AND LOWER(name)=LOWER(?)", type, name) > 0;
    }
    public Models.Category addCategory(String type, String name, String icon, double budget) {
        Models.Category k = new Models.Category();
        k.id = UUID.randomUUID().toString(); k.type = type; k.name = name; k.icon = icon; k.budget = budget;
        ContentValues cv = new ContentValues();
        cv.put("id", k.id); cv.put("type", type); cv.put("name", name); cv.put("icon", icon); cv.put("budget", budget);
        put("categories", cv);
        if ("debit".equals(type) && budget > 0) saveBudget(k.id, k.name, Util.monthKey(), budget);
        return k;
    }

    // ---------- transactions ----------
    private static final String TX_COLS = "id,type,amount,account,categoryId,categoryName,description,date";

    private Models.Txn readTxn(Cursor c) {
        Models.Txn t = new Models.Txn();
        t.id = c.getString(0); t.type = c.getString(1); t.amount = c.getDouble(2); t.account = c.getString(3);
        t.categoryId = c.getString(4); t.categoryName = c.getString(5); t.description = c.getString(6); t.date = c.getString(7);
        return t;
    }
    public List<Models.Txn> txns(String type, int limit) {
        List<Models.Txn> l = new ArrayList<>();
        String sql = "SELECT " + TX_COLS + " FROM transactions" + (type != null ? " WHERE type=?" : "")
                + " ORDER BY date DESC, rowid DESC" + (limit > 0 ? " LIMIT " + limit : "");
        Cursor c = type != null ? raw(sql, type) : raw(sql);
        while (c.moveToNext()) l.add(readTxn(c));
        c.close();
        return l;
    }
    public void saveTxn(Models.Txn t) {
        if (t.id == null) t.id = UUID.randomUUID().toString();
        ContentValues cv = new ContentValues();
        cv.put("id", t.id); cv.put("type", t.type); cv.put("amount", t.amount); cv.put("account", t.account);
        cv.put("categoryId", t.categoryId); cv.put("categoryName", t.categoryName);
        cv.put("description", t.description == null ? "" : t.description); cv.put("date", t.date);
        put("transactions", cv);
    }
    public void deleteTxn(String id) { remove("transactions", id); }

    /** month = yyyy-MM, or null for all time. type = debit/credit. */
    public double sum(String type, String month) {
        return month == null
                ? scalar("SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type=?", type)
                : scalar("SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type=? AND date LIKE ?", type, month + "%");
    }
    public double spent(String categoryId, String month, String excludeId) {
        return scalar("SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type='debit' AND categoryId=? AND date LIKE ? AND id<>?",
                categoryId, month + "%", excludeId == null ? "" : excludeId);
    }
    public Map<String, Double> expenseByCategory(String month) {
        Map<String, Double> m = new LinkedHashMap<>();
        Cursor c = raw("SELECT categoryName,SUM(amount) FROM transactions WHERE type='debit' AND date LIKE ? GROUP BY categoryId ORDER BY 2 DESC", month + "%");
        while (c.moveToNext()) m.put(c.getString(0), c.getDouble(1));
        c.close();
        return m;
    }

    // ---------- budgets ----------
    public List<Models.Budget> budgets(String month) {
        List<Models.Budget> l = new ArrayList<>();
        Cursor c = raw("SELECT id,categoryId,categoryName,month,amount FROM budgets WHERE month=? ORDER BY categoryName COLLATE NOCASE", month);
        while (c.moveToNext()) {
            Models.Budget b = new Models.Budget();
            b.id = c.getString(0); b.categoryId = c.getString(1); b.categoryName = c.getString(2); b.month = c.getString(3); b.amount = c.getDouble(4);
            l.add(b);
        }
        c.close();
        return l;
    }
    public Double budgetFor(String categoryId, String month) {
        Cursor c = raw("SELECT amount FROM budgets WHERE id=?", categoryId + "_" + month);
        Double v = c.moveToFirst() ? c.getDouble(0) : null;
        c.close();
        return v;
    }
    public boolean budgetExists(String categoryId, String month) { return budgetFor(categoryId, month) != null; }
    public double totalBudget(String month) { return scalar("SELECT COALESCE(SUM(amount),0) FROM budgets WHERE month=?", month); }
    /** One budget per category per month: the id is categoryId_month, so saving again edits it. */
    public void saveBudget(String categoryId, String categoryName, String month, double amount) {
        ContentValues cv = new ContentValues();
        cv.put("id", categoryId + "_" + month); cv.put("categoryId", categoryId); cv.put("categoryName", categoryName);
        cv.put("month", month); cv.put("amount", amount);
        put("budgets", cv);
    }
    public void deleteBudget(String id) { remove("budgets", id); }

    // ---------- notifications ----------
    public List<Models.Note> notes() {
        List<Models.Note> l = new ArrayList<>();
        Cursor c = raw("SELECT id,title,message,time,isRead FROM notifications ORDER BY time DESC");
        while (c.moveToNext()) {
            Models.Note n = new Models.Note();
            n.id = c.getString(0); n.title = c.getString(1); n.message = c.getString(2); n.time = c.getLong(3); n.read = c.getInt(4) == 1;
            l.add(n);
        }
        c.close();
        return l;
    }
    public int unreadCount() { return (int) scalar("SELECT COUNT(*) FROM notifications WHERE isRead=0"); }
    public void setRead(String id, boolean r) {
        Cursor c = raw("SELECT title,message,time FROM notifications WHERE id=?", id);
        if (c.moveToFirst()) {
            ContentValues cv = new ContentValues();
            cv.put("id", id); cv.put("title", c.getString(0)); cv.put("message", c.getString(1));
            cv.put("time", c.getLong(2)); cv.put("isRead", r ? 1 : 0);
            put("notifications", cv);
        }
        c.close();
    }
    public void markAllRead() { for (Models.Note n : notes()) if (!n.read) setRead(n.id, true); }
    public void deleteNote(String id) { remove("notifications", id); }

    private void addNote(String key, String title, String msg) {
        if (scalar("SELECT COUNT(*) FROM notifications WHERE id=?", key) > 0) return;
        ContentValues cv = new ContentValues();
        cv.put("id", key); cv.put("title", title); cv.put("message", msg);
        cv.put("time", System.currentTimeMillis()); cv.put("isRead", 0);
        put("notifications", cv);
    }

    /** Budget alerts (80% / exceeded), monthly budget reminder, and spending insights. Each fires once. */
    public void checkNotifications() {
        if (scalar("SELECT COUNT(*) FROM categories") == 0) return;
        String m = Util.monthKey(), pm = Util.shiftMonth(m, -1);
        List<Models.Budget> bs = budgets(m);
        if (bs.isEmpty()) {
            addNote("remind_" + m, "Set your monthly budgets",
                    "You haven't set any budgets for " + Util.monthLabel(m) + ". Add one in the Budget tab.");
        }
        for (Models.Budget b : bs) {
            if (b.amount <= 0) continue;
            double sp = spent(b.categoryId, m, null);
            String detail = "You've spent " + Util.money(sp) + " of " + Util.money(b.amount) + " in " + Util.monthLabel(m) + ".";
            if (sp > b.amount) addNote("over_" + b.id, "Budget exceeded: " + b.categoryName, detail);
            else if (sp >= 0.8 * b.amount) addNote("w80_" + b.id, "80% of budget used: " + b.categoryName, detail);
        }
        for (Models.Category c : categories("debit")) {
            double cur = spent(c.id, m, null), prev = spent(c.id, pm, null);
            if (prev > 0 && cur >= prev * 1.25) {
                addNote("ins_" + c.id + "_" + m, "Spending increase: " + c.name,
                        String.format(Locale.US, "%s spending is up %.0f%% vs last month (%s \u2192 %s).",
                                c.name, (cur - prev) * 100 / prev, Util.money(prev), Util.money(cur)));
            }
        }
    }
}
