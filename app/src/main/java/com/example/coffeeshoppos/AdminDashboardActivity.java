package com.example.coffeeshoppos;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * ADMIN 1: Dashboard
 * The first screen an admin sees after logging in.
 * Shows today's numbers, today's best sellers, and a button to open the cashier POS.
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private TextView tvStatSales, tvStatOrders, tvStatItems, tvStatAverage, tvNoSales;
    private LinearLayout bestSellersContainer;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_dashboard);

        // Keep the layout away from the status bar and navigation bar.
        // CONSUMED = the bottom tab bar won't add extra space a second time.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        // 1. Connect views
        TextView tvToday = findViewById(R.id.tvToday);
        tvStatSales = findViewById(R.id.tvStatSales);
        tvStatOrders = findViewById(R.id.tvStatOrders);
        tvStatItems = findViewById(R.id.tvStatItems);
        tvStatAverage = findViewById(R.id.tvStatAverage);
        tvNoSales = findViewById(R.id.tvNoSales);
        bestSellersContainer = findViewById(R.id.bestSellersContainer);
        bottomNav = findViewById(R.id.bottomNav);
        MaterialButton btnOpenPos = findViewById(R.id.btnOpenPos);
        ImageButton btnLogout = findViewById(R.id.btnLogout);

        // e.g. "Admin · Mon, Nov 30"
        String date = new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date());
        tvToday.setText(AppData.currentUser + "  ·  " + date);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_home);

        // 3. Open POS: the same screen the cashier uses
        btnOpenPos.setOnClickListener(v ->
                startActivity(new Intent(AdminDashboardActivity.this, MenuActivity.class)));

        // 4. Log out: go back to Login and close all admin screens
        btnLogout.setOnClickListener(v -> {
            AppData.cart.clear();
            AppData.currentUser = "";
            AppData.currentRole = "";
            Intent intent = new Intent(AdminDashboardActivity.this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }

    // Runs every time the Dashboard appears again, so the numbers are always fresh
    @Override
    protected void onResume() {
        super.onResume();
        bottomNav.setSelectedItemId(R.id.nav_home); // highlight "Home" again after coming back from a tab
        showTodayNumbers();
    }

    private void showTodayNumbers() {
        // All paid orders since midnight today
        ArrayList<Order> today = AppData.paidOrdersSince(AppData.startOfDay(0));

        double sales = 0;
        int items = 0;
        for (Order order : today) {
            sales += order.total;
            items += order.itemCount();
        }
        double average = today.isEmpty() ? 0 : sales / today.size();

        tvStatSales.setText(AppData.peso(sales));
        tvStatOrders.setText(String.valueOf(today.size()));
        tvStatItems.setText(String.valueOf(items));
        tvStatAverage.setText(AppData.peso(average));

        // Best sellers: top 4 products of today
        bestSellersContainer.removeAllViews();
        ArrayList<CartItem> totals = AppData.productTotals(today);
        tvNoSales.setVisibility(totals.isEmpty() ? View.VISIBLE : View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < totals.size() && i < 4; i++) {
            CartItem total = totals.get(i);
            View row = inflater.inflate(R.layout.item_stat_bar, bestSellersContainer, false);
            TextView tvLabel = row.findViewById(R.id.tvBarLabel);
            TextView tvValue = row.findViewById(R.id.tvBarValue);
            LinearProgressIndicator bar = row.findViewById(R.id.barProgress);

            tvLabel.setText(total.product.name);
            tvValue.setText(total.quantity + " sold");
            // The best seller is a full bar (100); the others are compared to it
            bar.setProgress(total.quantity * 100 / totals.get(0).quantity);

            bestSellersContainer.addView(row);
        }
    }
}