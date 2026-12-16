package com.example.coffeeshoppos;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * SCREEN 4: Receipt
 * This screen is used in 2 ways:
 *   1. Right after paying (from the Cart)   -> shows AppData.lastOrder, button "Start New Order"
 *   2. From the admin's Order History       -> shows the tapped order, button "Back" (+ "Void this order")
 * Order History sends an extra called "orderIndex" (the order's position in AppData.orders).
 */
public class ReceiptActivity extends AppCompatActivity {

    private Order order;
    private boolean fromHistory;
    private TextView tvReceiptTitle, tvChangeDue;
    private MaterialButton btnVoid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_receipt);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // Which order should we show?  -1 (no extra) = the order that was just paid
        int orderIndex = getIntent().getIntExtra("orderIndex", -1);
        fromHistory = orderIndex >= 0;
        order = fromHistory ? AppData.orders.get(orderIndex) : AppData.lastOrder;

        if (order == null) { // safety check: nothing to show
            finish();
            return;
        }

        // 1. Connect views
        View checkCircle = findViewById(R.id.checkCircle);
        tvReceiptTitle = findViewById(R.id.tvReceiptTitle);
        tvChangeDue = findViewById(R.id.tvChangeDue);
        TextView tvReceiptInfo = findViewById(R.id.tvReceiptInfo);
        TextView tvDateTime = findViewById(R.id.tvDateTime);
        TextView tvServedBy = findViewById(R.id.tvServedBy);
        LinearLayout itemsContainer = findViewById(R.id.itemsContainer);
        LinearLayout totalsContainer = findViewById(R.id.totalsContainer);
        MaterialButton btnShare = findViewById(R.id.btnShare);
        MaterialButton btnNewOrder = findViewById(R.id.btnNewOrder);
        btnVoid = findViewById(R.id.btnVoid);

        // 2. Header texts
        if (fromHistory) {
            checkCircle.setVisibility(View.GONE);
            btnNewOrder.setText("Back");
        }
        showStatus();
        tvReceiptInfo.setText("Official Receipt  ·  Order " + AppData.orderNumberText(order.number));
        tvDateTime.setText(order.dateTime + "  ·  " + order.orderType);
        tvServedBy.setText("Served by " + order.cashier + "  ·  Thank you!");

        // 3. One row per item, e.g. "2 × Caffè Latte      ₱280.00"
        for (CartItem item : order.items) {
            addRow(itemsContainer, item.quantity + " × " + item.product.name,
                    AppData.peso(item.getLineTotal()), false);
        }

        // 4. Totals
        addRow(totalsContainer, "Subtotal", AppData.peso(order.subtotal), false);
        if (order.seniorPwd) {
            addRow(totalsContainer, "Less: VAT (exempt)", "−" + AppData.peso(order.vat), false);
            addRow(totalsContainer, "Senior/PWD discount 20%", "−" + AppData.peso(order.discount), false);
        } else {
            addRow(totalsContainer, "VAT 12% (included)", AppData.peso(order.vat), false);
        }
        // Promo code line (only when a promo was used on this order)
        if (order.promoCode != null && order.promoDiscount > 0) {
            addRow(totalsContainer, "Promo " + order.promoCode, "−" + AppData.peso(order.promoDiscount), false);
        }
        addRow(totalsContainer, "TOTAL", AppData.peso(order.total), true);
        addRow(totalsContainer, order.paymentMethod, AppData.peso(order.cashReceived), false);
        addRow(totalsContainer, "Change", AppData.peso(order.change), false);

        // 5. Share the receipt as plain text (Messenger, Gmail, Notes, etc.)
        btnShare.setOnClickListener(v -> {
            StringBuilder text = new StringBuilder();
            text.append("BEAN & BREW\n");
            text.append("Order ").append(AppData.orderNumberText(order.number));
            if (order.voided) text.append("  (VOIDED)");
            text.append("\n").append(order.dateTime).append("  ·  ").append(order.orderType).append("\n\n");
            for (CartItem item : order.items) {
                text.append(item.quantity).append(" x ").append(item.product.name)
                        .append("  ").append(AppData.peso(item.getLineTotal())).append("\n");
            }
            if (order.seniorPwd) {
                text.append("\nSenior/PWD discount: −").append(AppData.peso(order.discount));
            }
            if (order.promoCode != null && order.promoDiscount > 0) {
                text.append("\nPromo ").append(order.promoCode).append(": −").append(AppData.peso(order.promoDiscount));
            }
            text.append("\nTOTAL: ").append(AppData.peso(order.total));
            text.append("\n").append(order.paymentMethod).append(": ").append(AppData.peso(order.cashReceived));
            text.append("\nChange: ").append(AppData.peso(order.change));
            text.append("\n\nThank you!");

            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, text.toString());
            startActivity(Intent.createChooser(share, "Share receipt"));
        });

        // 6. "Start New Order" / "Back": close this screen
        //    (after paying, the Menu is underneath; from history, Order History is underneath)
        btnNewOrder.setOnClickListener(v -> finish());

        // 7. Void (admin only): marks the order as cancelled so it's no longer counted in sales
        btnVoid.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle("Void order " + AppData.orderNumberText(order.number) + "?")
                .setMessage("It will stay in the history but won't be counted in sales.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Void", (dialog, which) -> {
                    order.voided = true;
                    SupabaseSync.pushVoidedOrder(order);
                    showStatus();
                    Toast.makeText(this, "Order voided", Toast.LENGTH_SHORT).show();
                })
                .show());
    }

    // Title + the line under it, and whether the Void button is shown
    private void showStatus() {
        if (!fromHistory) {
            tvReceiptTitle.setText("Payment Successful");
            tvChangeDue.setText("Change due: " + AppData.peso(order.change));
            return;
        }

        tvReceiptTitle.setText("Order " + AppData.orderNumberText(order.number));
        if (order.voided) {
            tvChangeDue.setText("VOIDED");
            tvChangeDue.setTextColor(ContextCompat.getColor(this, R.color.danger));
            btnVoid.setVisibility(View.GONE);
        } else {
            tvChangeDue.setText("Paid  ·  " + order.paymentMethod);
            btnVoid.setVisibility(AppData.isAdmin() ? View.VISIBLE : View.GONE);
        }
    }

    // Adds one "label ........ value" row using item_receipt_row.xml
    private void addRow(LinearLayout container, String label, String value, boolean bold) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_receipt_row, container, false);
        TextView tvLabel = row.findViewById(R.id.tvRowLabel);
        TextView tvValue = row.findViewById(R.id.tvRowValue);
        tvLabel.setText(label);
        tvValue.setText(value);
        if (bold) {
            tvLabel.setTypeface(null, Typeface.BOLD);
            tvValue.setTypeface(null, Typeface.BOLD);
            tvLabel.setTextSize(18);
            tvValue.setTextSize(18);
        }
        container.addView(row);
    }
}