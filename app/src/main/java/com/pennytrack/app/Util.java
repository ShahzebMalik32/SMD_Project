package com.pennytrack.app;

import android.app.DatePickerDialog;
import android.content.Context;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class Util {
    public interface OnPick { void on(String date); }

    private static SimpleDateFormat f(String p) { return new SimpleDateFormat(p, Locale.US); }

    public static String money(double v) {
        return "Rs. " + NumberFormat.getNumberInstance(Locale.US).format(Math.round(v));
    }
    public static String compact(double v) {
        if (v >= 1000000) return String.format(Locale.US, "%.1fM", v / 1000000);
        if (v >= 1000) return String.format(Locale.US, "%.1fk", v / 1000);
        return String.valueOf(Math.round(v));
    }
    public static String today() { return f("yyyy-MM-dd").format(new Date()); }
    public static String monthKey() { return today().substring(0, 7); }

    public static String monthLabel(String key) {
        try { return f("MMMM yyyy").format(f("yyyy-MM").parse(key)); } catch (Exception e) { return key; }
    }
    public static String shortMonth(String key) {
        try { return f("MMM").format(f("yyyy-MM").parse(key)); } catch (Exception e) { return key; }
    }
    public static String shiftMonth(String key, int delta) {
        Calendar c = Calendar.getInstance();
        try { c.setTime(f("yyyy-MM").parse(key)); } catch (Exception ignored) { }
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, delta);
        return f("yyyy-MM").format(c.getTime());
    }
    public static String dateTime(long t) { return f("dd MMM, hh:mm a").format(new Date(t)); }

    public static void pickDate(Context ctx, String current, final OnPick cb) {
        Calendar c = Calendar.getInstance();
        try { if (current != null) c.setTime(f("yyyy-MM-dd").parse(current)); } catch (Exception ignored) { }
        new DatePickerDialog(ctx, (view, y, m, d) ->
                cb.on(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    /** Returns -1 when the text is not a valid finite number. */
    public static double parse(String s) {
        try {
            double d = Double.parseDouble(s.trim().replace(",", ""));
            return (Double.isNaN(d) || Double.isInfinite(d)) ? -1 : d;
        } catch (Exception e) { return -1; }
    }
    public static String plain(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
