package com.example.coffeeshoppos;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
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
 *   7 days  -> white total card, one week (Sun to Sat) at a time, < and > move between weeks
 *   30 days -> light-blue total card, 3 quick-stat tiles, one bar per day that made a sale
 *              (swipe sideways to see the other days)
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
    private HorizontalScrollView chartScroll;
    private LinearLayout layoutWeekNav;
    private TextView tvWeekRange;
    private ImageButton btnPrevWeek, btnNextWeek;

    // Which week the "7 days" view shows: 0 = this week, -1 = last week, -2 = two weeks ago ...
    private int weekOffset = 0;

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
        chartScroll = findViewById(R.id.chartScroll);
        layoutWeekNav = findViewById(R.id.layoutWeekNav);
        tvWeekRange = findViewById(R.id.tvWeekRange);
        btnPrevWeek = findViewById(R.id.btnPrevWeek);
        btnNextWeek = findViewById(R.id.btnNextWeek);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_sales);

        // 3. < and > move between weeks (the 7 days view only)
        btnPrevWeek.setOnClickListener(v -> {
            weekOffset--;
            showReport();
        });
        btnNextWeek.setOnClickListener(v -> {
            weekOffset++;
            showReport();
        });

        // 4. Changing the range redraws the whole screen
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
        weekOffset = Math.min(0, Math.max(weekOffset, -maxWeeksBack())); // keep inside the weeks that exist
        // --- Which range is selected? ---
        int checked = toggleRange.getCheckedButtonId();
        boolean isToday = checked == R.id.btnRangeToday;
        boolean isMonth = checked == R.id.btnRangeMonth;

        int days = 7;
        String rangeName = weekTitle();
        String compareName = "the previous week";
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

        // The "7 days" view is one calendar week (Sun to Sat); the others end now.
        boolean isWeek = !isToday && !isMonth;
        long periodStart = isWeek ? startOfWeek(weekOffset) : AppData.startOfDay(days - 1);
        long periodEnd = isWeek ? startOfWeek(weekOffset + 1) : Long.MAX_VALUE;
        ArrayList<Order> orders = ordersBetween(periodStart, periodEnd);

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
        long previousStart = isWeek ? startOfWeek(weekOffset - 1) : AppData.startOfDay(days * 2 - 1);
        long previousEnd = periodStart;
        double previousTotal = 0;
        for (Order order : ordersBetween(previousStart, previousEnd)) {
            previousTotal += order.total;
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
        layoutWeekNav.setVisibility(isWeek ? View.VISIBLE : View.GONE);
        if (isWeek) {
            updateWeekNav();
        }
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
        drawBars(labels, null, values, false);
    }

    // 7 DAYS: one bar for each day of the chosen week, always Sun to Sat
    private void showWeekChart() {
        long weekStart = startOfWeek(weekOffset);
        String[] labels = new String[7];
        String[] dates = new String[7];
        double[] values = new double[7];
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(weekStart);
        for (int i = 0; i < 7; i++) {
            long dayStart = day.getTimeInMillis();
            day.add(Calendar.DAY_OF_MONTH, 1);
            labels[i] = new SimpleDateFormat("EEE", Locale.US).format(new Date(dayStart)); // "Sun"
            dates[i] = new SimpleDateFormat("MMM d", Locale.US).format(new Date(dayStart)); // "Dec 13"
            for (Order order : ordersBetween(dayStart, day.getTimeInMillis())) {
                values[i] += order.total;
            }
        }

        tvChartTitle.setText(weekTitle());
        tvChartNote.setText("Each bar is one day. The best day is highlighted.");
        drawBars(labels, dates, values, false);
    }

    // 30 DAYS: one bar for every day (of the last 30) that made a sale, oldest on the left.
    // Each bar shows its day and date. Swipe sideways to see the others.
    private void showMonthChart() {
        double[] daily = dailyTotals(30);
        ArrayList<String> labelList = new ArrayList<>();
        ArrayList<String> dateList = new ArrayList<>();
        ArrayList<Double> valueList = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            if (daily[i] <= 0) continue; // skip days without a sale
            Date dayStart = new Date(AppData.startOfDay(29 - i));
            labelList.add(new SimpleDateFormat("EEE", Locale.US).format(dayStart));
            dateList.add(new SimpleDateFormat("MMM d", Locale.US).format(dayStart));
            valueList.add(daily[i]);
        }

        double[] values = new double[valueList.size()];
        for (int i = 0; i < values.length; i++) values[i] = valueList.get(i);

        tvChartTitle.setText("Last 30 days");
        tvChartNote.setText(values.length == 0
                ? "No sales in the last 30 days."
                : "Each bar is a day with sales. Swipe to see the other days.");
        drawBars(labelList.toArray(new String[0]), dateList.toArray(new String[0]), values, true);
    }

    // Sales of each day for the last "days" days. [0] = oldest day, [days - 1] = today.
    private double[] dailyTotals(int days) {
        double[] result = new double[days];
        for (int i = 0; i < days; i++) {
            int daysAgo = days - 1 - i;
            long dayStart = AppData.startOfDay(daysAgo);
            long dayEnd = AppData.startOfDay(daysAgo - 1); // midnight of the next day

            for (Order order : ordersBetween(dayStart, dayEnd)) {
                result[i] += order.total;
            }
        }
        return result;
    }

    // ---------- WEEKS (Sunday to Saturday) ----------

    // Midnight of the Sunday that starts the week "offset" weeks from this one (0 = this week).
    private long startOfWeek(int offset) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(AppData.startOfDay(0));
        calendar.add(Calendar.DAY_OF_MONTH, -(calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY));
        calendar.add(Calendar.WEEK_OF_YEAR, offset);
        return calendar.getTimeInMillis();
    }

    // How many weeks back the oldest paid order is (so < stops where the data stops)
    private int maxWeeksBack() {
        long oldest = Long.MAX_VALUE;
        for (Order order : AppData.paidOrdersSince(0)) {
            oldest = Math.min(oldest, order.timestamp);
        }
        int weeks = 0;
        while (oldest != Long.MAX_VALUE && startOfWeek(-weeks) > oldest) {
            weeks++;
        }
        return weeks;
    }

    // "This week", "Last week" or "Dec 6 – Dec 12"
    private String weekTitle() {
        if (weekOffset == 0) return "This week";
        if (weekOffset == -1) return "Last week";
        return weekRange();
    }

    // "Dec 13 – Dec 19" (Sunday to Saturday)
    private String weekRange() {
        SimpleDateFormat format = new SimpleDateFormat("MMM d", Locale.US);
        Calendar saturday = Calendar.getInstance();
        saturday.setTimeInMillis(startOfWeek(weekOffset));
        saturday.add(Calendar.DAY_OF_MONTH, 6);
        return format.format(new Date(startOfWeek(weekOffset))) + " – " + format.format(saturday.getTime());
    }

    // Shows the date range and greys out < or > when there is no week further that way
    private void updateWeekNav() {
        tvWeekRange.setText(weekRange());
        boolean canGoBack = weekOffset > -maxWeeksBack();
        boolean canGoForward = weekOffset < 0;
        btnPrevWeek.setEnabled(canGoBack);
        btnPrevWeek.setAlpha(canGoBack ? 1f : 0.3f);
        btnNextWeek.setEnabled(canGoForward);
        btnNextWeek.setAlpha(canGoForward ? 1f : 0.3f);
    }

    // Paid orders from "from" (included) up to "to" (not included)
    private ArrayList<Order> ordersBetween(long from, long to) {
        ArrayList<Order> result = new ArrayList<>();
        for (Order order : AppData.paidOrdersSince(from)) {
            if (order.timestamp < to) {
                result.add(order);
            }
        }
        return result;
    }

    // Draws one column for each value: a small number on top, the bar, and the label underneath.
    // The label has the day name (or time) and, when "dates" is given, the date under it.
    // scrollable = true  -> every column has a fixed width and the chart can be swiped sideways,
    //                       starting at the newest day on the right.
    // scrollable = false -> the columns share the width of the card.
    // The highest bar is caramel, the others are light blue.
    private void drawBars(String[] labels, String[] dates, double[] values, boolean scrollable) {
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
            LinearLayout.LayoutParams columnParams = scrollable
                    ? new LinearLayout.LayoutParams(dpToPx(56), LinearLayout.LayoutParams.MATCH_PARENT)
                    : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            columnParams.setMargins(dpToPx(scrollable ? 4 : 2), 0, dpToPx(scrollable ? 4 : 2), 0);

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

            // Label under the bar: day name, e.g. "Tue"
            TextView tvLabel = new TextView(this);
            tvLabel.setText(labels[i]);
            tvLabel.setTextSize(12);
            tvLabel.setTypeface(null, Typeface.BOLD);
            tvLabel.setTextColor(ContextCompat.getColor(this, R.color.espresso));
            tvLabel.setPadding(0, dpToPx(4), 0, 0);
            column.addView(tvLabel);

            // ...and the date under it, e.g. "Dec 15"
            if (dates != null) {
                TextView tvDate = new TextView(this);
                tvDate.setText(dates[i]);
                tvDate.setTextSize(10);
                tvDate.setMaxLines(1);
                tvDate.setTextColor(ContextCompat.getColor(this, R.color.muted));
                column.addView(tvDate);
            }

            chartContainer.addView(column, columnParams);
        }

        // Swipeable chart starts on the newest day; the others start at the left
        chartScroll.post(() -> {
            if (scrollable) {
                chartScroll.fullScroll(View.FOCUS_RIGHT);
            } else {
                chartScroll.scrollTo(0, 0);
            }
        });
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