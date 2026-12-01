package com.example.coffeeshoppos;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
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

/**
 * ADMIN 4: Order History
 * Lists past orders (newest first). Filter by Today / 7 days / All, or search by order number.
 * Tapping an order opens its receipt, where the admin can also void it.
 */
public class OrderHistoryActivity extends AppCompatActivity {

    private LinearLayout ordersContainer;
    private EditText etSearch;
    private TextView tvSummary, tvEmpty;
    private MaterialButtonToggleGroup toggleRange;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!AppData.isAdmin()) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_order_history);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        // 1. Connect views
        ordersContainer = findViewById(R.id.ordersContainer);
        etSearch = findViewById(R.id.etSearch);
        tvSummary = findViewById(R.id.tvSummary);
        tvEmpty = findViewById(R.id.tvEmpty);
        toggleRange = findViewById(R.id.toggleRange);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_orders);

        // 3. Changing the range or typing in the search box refreshes the list
        toggleRange.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                showOrders();
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                showOrders();
            }
        });
    }

    // Refresh when coming back from a receipt (the order may have been voided)
    @Override
    protected void onResume() {
        super.onResume();
        showOrders();
    }

    private void showOrders() {
        ordersContainer.removeAllViews();

        // Which time range is selected?
        long fromTime = 0; // "All" = from the very beginning
        int checked = toggleRange.getCheckedButtonId();
        if (checked == R.id.btnRangeToday) fromTime = AppData.startOfDay(0);
        if (checked == R.id.btnRangeWeek) fromTime = AppData.startOfDay(6);

        String search = etSearch.getText().toString().trim();
        LayoutInflater inflater = LayoutInflater.from(this);
        int shown = 0;
        double paidTotal = 0;

        // Go through the orders BACKWARDS so the newest order is on top
        for (int i = AppData.orders.size() - 1; i >= 0; i--) {
            Order order = AppData.orders.get(i);

            // Skip orders outside the range or not matching the search
            if (order.timestamp < fromTime) continue;
            if (!String.valueOf(order.number).contains(search)
                    && !AppData.orderNumberText(order.number).contains(search)) continue;

            shown++;
            if (!order.voided) paidTotal += order.total;

            View row = inflater.inflate(R.layout.item_order_row, ordersContainer, false);
            TextView tvNumber = row.findViewById(R.id.tvOrderNumber);
            TextView tvStatus = row.findViewById(R.id.tvOrderStatus);
            TextView tvTotal = row.findViewById(R.id.tvOrderTotal);
            TextView tvDetails = row.findViewById(R.id.tvOrderDetails);

            tvNumber.setText(AppData.orderNumberText(order.number));
            tvTotal.setText(AppData.peso(order.total));
            int count = order.itemCount();
            tvDetails.setText(order.dateTime + "\n" + order.orderType + "  ·  " + order.paymentMethod
                    + "  ·  " + count + (count == 1 ? " item" : " items") + "  ·  " + order.cashier);

            // Green "Paid" badge or red "Voided" badge
            if (order.voided) {
                tvStatus.setText("Voided");
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.void_text));
                tvStatus.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.void_bg));
            } else {
                tvStatus.setText("Paid");
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.success_text));
                tvStatus.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.success_bg));
            }

            // Tap: open this order's receipt. We send its position in AppData.orders.
            int orderIndex = i;
            row.setOnClickListener(v -> {
                Intent intent = new Intent(OrderHistoryActivity.this, ReceiptActivity.class);
                intent.putExtra("orderIndex", orderIndex);
                startActivity(intent);
            });

            ordersContainer.addView(row);
        }

        tvEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
        tvSummary.setText(shown + (shown == 1 ? " order" : " orders") + "  ·  " + AppData.peso(paidTotal) + " paid");
    }
}