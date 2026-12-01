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
import java.util.Date;
import java.util.Locale;

/**
 * ADMIN 5: Sales Report
 *  - Total sales for Today / last 7 days / last 30 days
 *  - A bar chart of each of the last 7 days
 *  - How much was paid by Cash, E-wallet and Card
 *  - The top 5 products
 * Voided orders are NOT counted.
 */
public class SalesReportActivity extends AppCompatActivity {

    private TextView tvTotalLabel, tvTotalSales, tvNoTop;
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
        tvTotalLabel = findViewById(R.id.tvTotalLabel);
        tvTotalSales = findViewById(R.id.tvTotalSales);
        tvNoTop = findViewById(R.id.tvNoTop);
        chartContainer = findViewById(R.id.chartContainer);
        paymentContainer = findViewById(R.id.paymentContainer);
        topProductsContainer = findViewById(R.id.topProductsContainer);
        toggleRange = findViewById(R.id.toggleRange);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_sales);

        // 3. Changing the range refreshes the numbers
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
        showChart();
    }

    // Total, payment methods and top products for the selected range
    private void showReport() {
        int checked = toggleRange.getCheckedButtonId();
        int daysBack = 6;               // "7 days" = today + the 6 days before
        String rangeName = "Last 7 days";
        if (checked == R.id.btnRangeToday) {
            daysBack = 0;
            rangeName = "Today";
        }
        if (checked == R.id.btnRangeMonth) {
            daysBack = 29;
            rangeName = "Last 30 days";
        }

        ArrayList<Order> orders = AppData.paidOrdersSince(AppData.startOfDay(daysBack));

        // --- Total sales and how much per payment method ---
        double total = 0, cash = 0, ewallet = 0, card = 0;
        for (Order order : orders) {
            total += order.total;
            if (order.paymentMethod.equals("Cash")) cash += order.total;
            if (order.paymentMethod.equals("E-wallet")) ewallet += order.total;
            if (order.paymentMethod.equals("Card")) card += order.total;
        }
        tvTotalLabel.setText(rangeName + "  ·  " + orders.size() + (orders.size() == 1 ? " order" : " orders"));
        tvTotalSales.setText(AppData.peso(total));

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

    // Bar chart: one column for each of the last 7 days (oldest on the left, today on the right)
    private void showChart() {
        chartContainer.removeAllViews();

        // STEP A: add up the sales of each day
        double[] daySales = new double[7];
        String[] dayNames = new String[7];
        double highest = 0;
        for (int i = 0; i < 7; i++) {
            int daysAgo = 6 - i;
            long dayStart = AppData.startOfDay(daysAgo);
            long dayEnd = AppData.startOfDay(daysAgo - 1); // midnight of the next day

            for (Order order : AppData.paidOrdersSince(dayStart)) {
                if (order.timestamp < dayEnd) {
                    daySales[i] += order.total;
                }
            }
            dayNames[i] = new SimpleDateFormat("EEE", Locale.US).format(new Date(dayStart)); // "Mon"
            if (daySales[i] > highest) highest = daySales[i];
        }

        // STEP B: draw a column for each day
        int maxBarHeight = dpToPx(100);
        for (int i = 0; i < 7; i++) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            columnParams.setMargins(dpToPx(3), 0, dpToPx(3), 0);

            // Small number above the bar, e.g. "5.8k"
            TextView tvValue = new TextView(this);
            tvValue.setText(daySales[i] >= 1000
                    ? String.format(Locale.US, "%.1fk", daySales[i] / 1000)
                    : String.format(Locale.US, "%.0f", daySales[i]));
            tvValue.setTextSize(11);
            tvValue.setTextColor(ContextCompat.getColor(this, R.color.muted));
            column.addView(tvValue);

            // The bar itself: its height compares this day to the best day
            View bar = new View(this);
            int barHeight = highest == 0 ? 0 : (int) (daySales[i] / highest * maxBarHeight);
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.max(barHeight, dpToPx(4)));
            barParams.topMargin = dpToPx(4);
            bar.setBackgroundResource(R.drawable.bg_image_box);
            // The best day is caramel, the other days are light brown
            int colorRes = (daySales[i] == highest && highest > 0) ? R.color.caramel : R.color.chart_light;
            bar.getBackground().mutate().setTint(ContextCompat.getColor(this, colorRes));
            column.addView(bar, barParams);

            // Day name under the bar
            TextView tvDay = new TextView(this);
            tvDay.setText(dayNames[i]);
            tvDay.setTextSize(12);
            tvDay.setTypeface(null, Typeface.BOLD);
            tvDay.setTextColor(ContextCompat.getColor(this, R.color.espresso));
            tvDay.setPadding(0, dpToPx(4), 0, 0);
            column.addView(tvDay);

            chartContainer.addView(column, columnParams);
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}