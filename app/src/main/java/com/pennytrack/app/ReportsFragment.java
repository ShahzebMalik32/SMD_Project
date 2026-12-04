package com.pennytrack.app;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.BarLineChartBase;
import com.github.mikephil.charting.charts.Chart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ReportsFragment extends Fragment {
    private static final int MINT = 0xFF7FE0B2, RED = 0xFFF2897F, MUTED = 0xFF8E8E96, GRID = 0xFF2D2D33, WHITE = 0xFFF2F2F3, GRAY = 0xFF5A5A63;
    private static final int[] PALETTE = {0xFF7FE0B2, 0xFFF2897F, 0xFFF5C26B, 0xFF8AB4F8, 0xFFC58AF9, 0xFF78D9EC, 0xFFFDA974, 0xFFB5E48C};

    private String month = Util.monthKey();
    private TextView tvMonth, valIncome, valExpense, valNet;
    private BarChart chartIE, chartBva;
    private PieChart chartPie;
    private LineChart chartLine;
    private TextView eIE, ePie, eLine, eBva;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        return i.inflate(R.layout.fragment_reports, c, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        tvMonth = v.findViewById(R.id.tvMonth);
        valIncome = v.findViewById(R.id.valIncome);
        valExpense = v.findViewById(R.id.valExpense);
        valNet = v.findViewById(R.id.valNet);
        chartIE = v.findViewById(R.id.chartIE);
        chartPie = v.findViewById(R.id.chartPie);
        chartLine = v.findViewById(R.id.chartLine);
        chartBva = v.findViewById(R.id.chartBva);
        eIE = v.findViewById(R.id.eIE);
        ePie = v.findViewById(R.id.ePie);
        eLine = v.findViewById(R.id.eLine);
        eBva = v.findViewById(R.id.eBva);

        v.findViewById(R.id.btnPrev).setOnClickListener(x -> { month = Util.shiftMonth(month, -1); refresh(); });
        v.findViewById(R.id.btnNext).setOnClickListener(x -> { month = Util.shiftMonth(month, 1); refresh(); });
        tvMonth.setOnClickListener(x -> Util.pickDate(requireContext(), month + "-01", d -> { month = d.substring(0, 7); refresh(); }));
        new ViewModelProvider(requireActivity()).get(Bus.class).tick.observe(getViewLifecycleOwner(), t -> refresh());
    }

    private void toggle(Chart<?> chart, TextView empty, boolean hasData) {
        chart.setVisibility(hasData ? View.VISIBLE : View.GONE);
        empty.setVisibility(hasData ? View.GONE : View.VISIBLE);
    }

    private void base(Chart<?> c) {
        c.getDescription().setEnabled(false);
        c.getLegend().setTextColor(MUTED);
        c.setNoDataText("");
    }

    private void axes(BarLineChartBase<?> c, final String[] labels) {
        base(c);
        XAxis x = c.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setTextColor(MUTED);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setValueFormatter(new ValueFormatter() {
            @Override public String getFormattedValue(float v) {
                int i = (int) Math.floor(v + 0.001f);
                return i >= 0 && i < labels.length ? labels[i] : "";
            }
        });
        c.getAxisRight().setEnabled(false);
        YAxis l = c.getAxisLeft();
        l.setTextColor(MUTED);
        l.setGridColor(GRID);
        l.setAxisMinimum(0f);
        l.setValueFormatter(new ValueFormatter() {
            @Override public String getFormattedValue(float v) { return Util.compact(v); }
        });
    }

    private final ValueFormatter compactFmt = new ValueFormatter() {
        @Override public String getFormattedValue(float v) { return v == 0 ? "" : Util.compact(v); }
    };

    private void refresh() {
        if (!isAdded()) return;
        Repo r = Repo.get(requireContext());
        tvMonth.setText(Util.monthLabel(month));
        double inc = r.sum("credit", month), exp = r.sum("debit", month), net = inc - exp;
        valIncome.setText(Util.money(inc));
        valExpense.setText(Util.money(exp));
        valNet.setText(Util.money(net));
        valNet.setTextColor(requireContext().getColor(net < 0 ? R.color.red : R.color.mint));

        // 1) Income vs Expenses
        toggle(chartIE, eIE, inc > 0 || exp > 0);
        if (inc > 0 || exp > 0) {
            List<BarEntry> e = new ArrayList<>();
            e.add(new BarEntry(0, (float) inc));
            e.add(new BarEntry(1, (float) exp));
            BarDataSet ds = new BarDataSet(e, "");
            ds.setColors(MINT, RED);
            ds.setValueTextColor(WHITE);
            ds.setValueTextSize(11f);
            ds.setValueFormatter(compactFmt);
            BarData d = new BarData(ds);
            d.setBarWidth(0.5f);
            axes(chartIE, new String[]{"Income", "Expenses"});
            chartIE.getLegend().setEnabled(false);
            chartIE.setData(d);
            chartIE.setFitBars(true);
            chartIE.invalidate();
        }

        // 2) Expense distribution (donut)
        Map<String, Double> byCat = r.expenseByCategory(month);
        toggle(chartPie, ePie, !byCat.isEmpty());
        if (!byCat.isEmpty()) {
            List<PieEntry> pe = new ArrayList<>();
            for (Map.Entry<String, Double> en : byCat.entrySet())
                pe.add(new PieEntry(en.getValue().floatValue(), en.getKey() + " \u2022 " + Util.money(en.getValue())));
            PieDataSet ds = new PieDataSet(pe, "");
            ds.setColors(PALETTE);
            ds.setSliceSpace(2f);
            PieData pd = new PieData(ds);
            pd.setValueFormatter(new PercentFormatter(chartPie));
            pd.setValueTextSize(11f);
            pd.setValueTextColor(Color.BLACK);
            base(chartPie);
            chartPie.setUsePercentValues(true);
            chartPie.setDrawEntryLabels(false);
            chartPie.setDrawHoleEnabled(true);
            chartPie.setHoleColor(Color.TRANSPARENT);
            chartPie.setHoleRadius(58f);
            chartPie.setCenterText("Total\n" + Util.money(exp));
            chartPie.setCenterTextColor(WHITE);
            chartPie.getLegend().setWordWrapEnabled(true);
            chartPie.setData(pd);
            chartPie.invalidate();
        }

        // 3) Monthly spending trend, last six months ending at the selected month
        List<Entry> le = new ArrayList<>();
        final String[] ml = new String[6];
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            String m = Util.shiftMonth(month, i - 5);
            double s = r.sum("debit", m);
            if (s > 0) any = true;
            ml[i] = Util.shortMonth(m);
            le.add(new Entry(i, (float) s));
        }
        toggle(chartLine, eLine, any);
        if (any) {
            LineDataSet ds = new LineDataSet(le, "Expenses");
            ds.setColor(MINT);
            ds.setCircleColor(MINT);
            ds.setLineWidth(2f);
            ds.setValueTextColor(WHITE);
            ds.setValueTextSize(10f);
            ds.setValueFormatter(compactFmt);
            axes(chartLine, ml);
            chartLine.getLegend().setEnabled(false);
            chartLine.setData(new LineData(ds));
            chartLine.invalidate();
        }

        // 4) Budget vs actual
        List<Models.Budget> bs = r.budgets(month);
        toggle(chartBva, eBva, !bs.isEmpty());
        if (!bs.isEmpty()) {
            List<BarEntry> be = new ArrayList<>(), ae = new ArrayList<>();
            String[] names = new String[bs.size()];
            for (int i = 0; i < bs.size(); i++) {
                Models.Budget b = bs.get(i);
                names[i] = b.categoryName;
                be.add(new BarEntry(i, (float) b.amount));
                ae.add(new BarEntry(i, (float) r.spent(b.categoryId, month, null)));
            }
            BarDataSet bds = new BarDataSet(be, "Budget");
            bds.setColor(GRAY);
            BarDataSet ads = new BarDataSet(ae, "Actual");
            ads.setColor(MINT);
            for (BarDataSet s : new BarDataSet[]{bds, ads}) {
                s.setValueTextColor(WHITE);
                s.setValueTextSize(9f);
                s.setValueFormatter(compactFmt);
            }
            BarData d = new BarData(bds, ads);
            d.setBarWidth(0.35f);
            axes(chartBva, names);
            chartBva.setData(d);
            XAxis x = chartBva.getXAxis();
            x.setAxisMinimum(0f);
            x.setAxisMaximum(d.getGroupWidth(0.2f, 0.05f) * names.length);
            x.setCenterAxisLabels(true);
            chartBva.groupBars(0f, 0.2f, 0.05f);
            chartBva.invalidate();
        }
    }
}
