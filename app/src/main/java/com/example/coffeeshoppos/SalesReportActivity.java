package com.example.coffeeshoppos;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * ADMIN 5: Sales Report
 * The screen looks different for each range:
 *   Today   -> dark total card, 3 quick-stat tiles, "sales by time of day" chart
 *   7 days  -> white total card, bar chart of each of the last 7 days
 *   30 days -> light-blue total card, 3 quick-stat tiles, chart of five 6-day blocks
 * All ranges also show a comparison with the period before, the payment methods
 * and the top 5 products. Voided orders are NOT counted.
 */
public class SalesReportActivity extends AppCompatActivity {

    private TextView tvTotalLabel, tvTotalSales, tvCompare, tvNoTop;
    private TextView tvChartTitle, tvChartNote;
    private TextView tvTile1Label, tvTile1Value, tvTile2Label, tvTile2Value, tvTile3Label, tvTile3Value;
    private LinearLayout cardTotal, layoutTiles;
    private LinearLayout chartContainer, paymentContainer, topProductsContainer;
    private MaterialButtonToggleGroup toggleRange;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!AppData.isAdmin()) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_sales_report);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        // 1. Connect views
        cardTotal = findViewById(R.id.cardTotal);
        tvTotalLabel = findViewById(R.id.tvTotalLabel);
        tvTotalSales = findViewById(R.id.tvTotalSales);
        tvCompare = findViewById(R.id.tvCompare);
        layoutTiles = findViewById(R.id.layoutTiles);
        tvTile1Label = findViewById(R.id.tvTile1Label);
        tvTile1Value = findViewById(R.id.tvTile1Value);
        tvTile2Label = findViewById(R.id.tvTile2Label);
        tvTile2Value = findViewById(R.id.tvTile2Value);
        tvTile3Label = findViewById(R.id.tvTile3Label);
        tvTile3Value = findViewById(R.id.tvTile3Value);
        tvChartTitle = findViewById(R.id.tvChartTitle);
        tvChartNote = findViewById(R.id.tvChartNote);
        tvNoTop = findViewById(R.id.tvNoTop);
        chartContainer = findViewById(R.id.chartContainer);
        paymentContainer = findViewById(R.id.paymentContainer);
        topProductsContainer = findViewById(R.id.topProductsContainer);
        toggleRange = findViewById(R.id.toggleRange);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_sales);

        // 3. Changing the range redraws the whole screen
        toggleRange.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                showReport();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        showReport();
    }

    // Fills the whole screen for the selected range (Today / 7 days / 30 days)
    private void showReport() {
        // --- Which range is selected? ---
        int checked = toggleRange.getCheckedButtonId();
        boolean isToday = checked == R.id.btnRangeToday;
        boolean isMonth = checked == R.id.btnRangeMonth;

        int days = 7;                              // "7 days" = today + the 6 days before
        String rangeName = "Last 7 days";
        String compareName = "the previous 7 days";
        if (isToday) {
            days = 1;
            rangeName = "Today";
            compareName = "yesterday";
        }
        if (isMonth) {
            days = 30;
            rangeName = "Last 30 days";
            compareName = "the previous 30 days";
        }

        ArrayList<Order> orders = AppData.paidOrdersSince(AppData.startOfDay(days - 1));

        // --- Total sales, items sold and how much per payment method ---
        double total = 0, cash = 0, ewallet = 0, card = 0;
        int itemsSold = 0;
        for (Order order : orders) {
            total += order.total;
            itemsSold += order.itemCount();
            if (order.paymentMethod.equals("Cash")) cash += order.total;
            if (order.paymentMethod.equals("E-wallet")) ewallet += order.total;
            if (order.paymentMethod.equals("Card")) card += order.total;
        }
        tvTotalLabel.setText(rangeName + "  ·  " + orders.size() + (orders.size() == 1 ? " order" : " orders"));
        tvTotalSales.setText(AppData.peso(total));

        // --- The period right before this one (for the "▲ 12%" line) ---
        // Example: for "Today" this is yesterday, for "30 days" it is the 30 days before those.
        long previousStart = AppData.startOfDay(days * 2 - 1);
        long previousEnd = AppData.startOfDay(days - 1);
        double previousTotal = 0;
        for (Order order : AppData.paidOrdersSince(previousStart)) {
            if (order.timestamp < previousEnd) {
                previousTotal += order.total;
            }
        }

        // --- Colors of the total card: Today = dark, 7 days = white, 30 days = light blue ---
        int cardColor = R.color.white;
        int labelColor = R.color.muted;
        int valueColor = R.color.espresso;
        if (isToday) {
            cardColor = R.color.espresso;
            labelColor = R.color.latte;
            valueColor = R.color.white;
        }
        if (isMonth) {
            cardColor = R.color.latte;
        }
        cardTotal.getBackground().mutate().setTint(ContextCompat.getColor(this, cardColor));
        tvTotalLabel.setTextColor(ContextCompat.getColor(this, labelColor));
        tvTotalSales.setTextColor(ContextCompat.getColor(this, valueColor));
        showComparison(total, previousTotal, compareName, isToday);

        // --- Quick-stat tiles: only for Today and 30 days ---
        layoutTiles.setVisibility(isToday || isMonth ? View.VISIBLE : View.GONE);
        if (isToday) {
            double average = orders.isEmpty() ? 0 : total / orders.size();
            tvTile1Label.setText("Orders");
            tvTile1Value.setText(String.valueOf(orders.size()));
            tvTile2Label.setText("Avg. order");
            tvTile2Value.setText(wholePeso(average));
            tvTile3Label.setText("Items sold");
            tvTile3Value.setText(String.valueOf(itemsSold));
        }
        if (isMonth) {
            double[] dailyTotals = dailyTotals(30);
            int bestIndex = 0;
            for (int i = 0; i < 30; i++) {
                if (dailyTotals[i] > dailyTotals[bestIndex]) bestIndex = i;
            }
            // dailyTotals[0] is 29 days ago, so the best day was (29 - bestIndex) days ago
            String bestDate = new SimpleDateFormat("MMM d", Locale.US)
                    .format(new Date(AppData.startOfDay(29 - bestIndex)));

            tvTile1Label.setText("Daily average");
            tvTile1Value.setText(wholePeso(total / 30));
            tvTile2Label.setText(total == 0 ? "Best day" : "Best · " + bestDate);
            tvTile2Value.setText(wholePeso(dailyTotals[bestIndex]));
            tvTile3Label.setText("Orders");
            tvTile3Value.setText(String.valueOf(orders.size()));
        }

        // --- The chart ---
        if (isToday) {
            showTodayChart(orders);
        } else if (isMonth) {
            showMonthChart();
        } else {
            showWeekChart();
        }

        // --- Payment methods ---
        paymentContainer.removeAllViews();
        addBarRow(paymentContainer, "Cash", cash, total);
        addBarRow(paymentContainer, "E-wallet", ewallet, total);
        addBarRow(paymentContainer, "Card", card, total);

        // --- Top 5 products ---
        topProductsContainer.removeAllViews();
        ArrayList<CartItem> totals = AppData.productTotals(orders);
        tvNoTop.setVisibility(totals.isEmpty() ? View.VISIBLE : View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < totals.size() && i < 5; i++) {
            CartItem item = totals.get(i);
            View row = inflater.inflate(R.layout.item_stat_bar, topProductsContainer, false);
            ((TextView) row.findViewById(R.id.tvBarLabel)).setText((i + 1) + ".  " + item.product.name);
            ((TextView) row.findViewById(R.id.tvBarValue)).setText(item.quantity + " sold");
            LinearProgressIndicator bar = row.findViewById(R.id.barProgress);
            bar.setProgress(item.quantity * 100 / totals.get(0).quantity); // compared to the #1 product
            topProductsContainer.addView(row);
        }
    }

    // The small line under the total: "▲ 12% vs yesterday" (green), "▼ 8% ..." (red) or "Same as ..."
    // onDark = true when the card is dark (Today), so lighter colors are used to stay readable.
    private void showComparison(double total, double previousTotal, String compareName, boolean onDark) {
        int upColor = onDark ? R.color.success_bg : R.color.success;
        int downColor = onDark ? R.color.danger_border : R.color.danger;
        int neutralColor = onDark ? R.color.latte : R.color.muted;

        if (previousTotal == 0) {
            tvCompare.setText("Nothing to compare with " + compareName);
            tvCompare.setTextColor(ContextCompat.getColor(this, neutralColor));
            return;
        }

        long percent = Math.round((total - previousTotal) * 100 / previousTotal);
        if (percent > 0) {
            tvCompare.setText("▲ " + percent + "% vs " + compareName);
            tvCompare.setTextColor(ContextCompat.getColor(this, upColor));
        } else if (percent < 0) {
            tvCompare.setText("▼ " + Math.abs(percent) + "% vs " + compareName);
            tvCompare.setTextColor(ContextCompat.getColor(this, downColor));
        } else {
            tvCompare.setText("Same as " + compareName);
            tvCompare.setTextColor(ContextCompat.getColor(this, neutralColor));
        }
    }

    // ---------- CHARTS ----------

    // TODAY: one bar for every 2 hours, from 6 AM to 10 PM
    private void showTodayChart(ArrayList<Order> todaysOrders) {
        String[] labels = {"6a", "8a", "10a", "12p", "2p", "4p", "6p", "8p"};
        String[] longNames = {"6–8 AM", "8–10 AM", "10 AM–12 PM", "12–2 PM", "2–4 PM", "4–6 PM", "6–8 PM", "8–10 PM"};
        double[] values = new double[8];

        // Put every order into its 2-hour block (orders before 6 AM / after 10 PM go in the first / last block)
        Calendar calendar = Calendar.getInstance();
        for (Order order : todaysOrders) {
            calendar.setTimeInMillis(order.timestamp);
            int block = (calendar.get(Calendar.HOUR_OF_DAY) - 6) / 2;
            block = Math.max(0, Math.min(7, block));
            values[block] += order.total;
        }

        // Find the busiest block
        int busiest = 0;
        for (int i = 0; i < 8; i++) {
            if (values[i] > values[busiest]) busiest = i;
        }

        tvChartTitle.setText("Sales by time of day");
        tvChartNote.setText(values[busiest] == 0 ? "No sales yet today." : "Busiest time: " + longNames[busiest]);
        drawBars(labels, values);
    }

    // 7 DAYS: one bar for each of the last 7 days (oldest on the left, today on the right)
    private void showWeekChart() {
        double[] values = dailyTotals(7);
        String[] labels = new String[7];
        for (int i = 0; i < 7; i++) {
            long dayStart = AppData.startOfDay(6 - i);
            labels[i] = new SimpleDateFormat("EEE", Locale.US).format(new Date(dayStart)); // "Mon"
        }

        tvChartTitle.setText("Last 7 days");
        tvChartNote.setText("Each bar is one day. The best day is highlighted.");
        drawBars(labels, values);
    }

    // 30 DAYS: five bars, each one adds up 6 days (oldest on the left)
    private void showMonthChart() {
        double[] daily = dailyTotals(30);
        double[] values = new double[5];
        String[] labels = new String[5];
        for (int block = 0; block < 5; block++) {
            for (int d = 0; d < 6; d++) {
                values[block] += daily[block * 6 + d];
            }
            // Label = the date the block starts on, e.g. "Nov 9"
            long blockStart = AppData.startOfDay(29 - block * 6);
            labels[block] = new SimpleDateFormat("MMM d", Locale.US).format(new Date(blockStart));
        }

        tvChartTitle.setText("Last 30 days");
        tvChartNote.setText("Each bar adds up 6 days, starting on the date shown.");
        drawBars(labels, values);
    }

    // Sales of each day for the last "days" days. [0] = oldest day, [days - 1] = today.
    private double[] dailyTotals(int days) {
        double[] result = new double[days];
        for (int i = 0; i < days; i++) {
            int daysAgo = days - 1 - i;
            long dayStart = AppData.startOfDay(daysAgo);
            long dayEnd = AppData.startOfDay(daysAgo - 1); // midnight of the next day

            for (Order order : AppData.paidOrdersSince(dayStart)) {
                if (order.timestamp < dayEnd) {
                    result[i] += order.total;
                }
            }
        }
        return result;
    }

    // Draws one column for each value: a small number on top, the bar, and the label underneath.
    // The highest bar is caramel, the others are light blue.
    private void drawBars(String[] labels, double[] values) {
        chartContainer.removeAllViews();

        double highest = 0;
        for (double value : values) {
            if (value > highest) highest = value;
        }

        int maxBarHeight = dpToPx(100);
        for (int i = 0; i < values.length; i++) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            columnParams.setMargins(dpToPx(3), 0, dpToPx(3), 0);

            // Small number above the bar, e.g. "5.8k"
            TextView tvValue = new TextView(this);
            tvValue.setText(values[i] >= 1000
                    ? String.format(Locale.US, "%.1fk", values[i] / 1000)
                    : String.format(Locale.US, "%.0f", values[i]));
            tvValue.setTextSize(11);
            tvValue.setTextColor(ContextCompat.getColor(this, R.color.muted));
            column.addView(tvValue);

            // The bar itself: its height compares this column to the best one
            View bar = new View(this);
            int barHeight = highest == 0 ? 0 : (int) (values[i] / highest * maxBarHeight);
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.max(barHeight, dpToPx(4)));
            barParams.topMargin = dpToPx(4);
            bar.setBackgroundResource(R.drawable.bg_image_box);
            int colorRes = (values[i] == highest && highest > 0) ? R.color.caramel : R.color.chart_light;
            bar.getBackground().mutate().setTint(ContextCompat.getColor(this, colorRes));
            column.addView(bar, barParams);

            // Label under the bar
            TextView tvLabel = new TextView(this);
            tvLabel.setText(labels[i]);
            tvLabel.setTextSize(12);
            tvLabel.setTypeface(null, Typeface.BOLD);
            tvLabel.setTextColor(ContextCompat.getColor(this, R.color.espresso));
            tvLabel.setPadding(0, dpToPx(4), 0, 0);
            column.addView(tvLabel);

            chartContainer.addView(column, columnParams);
        }
    }

    // One payment-method row: "Cash ..... 58%  ₱28,374.00" with a bar
    private void addBarRow(LinearLayout container, String label, double amount, double total) {
        int percent = total == 0 ? 0 : (int) Math.round(amount * 100 / total);
        View row = LayoutInflater.from(this).inflate(R.layout.item_stat_bar, container, false);
        ((TextView) row.findViewById(R.id.tvBarLabel)).setText(label);
        ((TextView) row.findViewById(R.id.tvBarValue)).setText(percent + "%   " + AppData.peso(amount));
        LinearProgressIndicator bar = row.findViewById(R.id.barProgress);
        bar.setProgress(percent);
        container.addView(row);
    }

    // Peso without centavos so it fits in a small tile: 12345.6 -> "₱12,346"
    private String wholePeso(double amount) {
        return "₱" + String.format(Locale.US, "%,.0f", amount);
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}