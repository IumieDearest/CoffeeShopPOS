package com.example.coffeeshoppos;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

/**
 * SCREEN 4: Receipt
 * Shows the order that was just paid (AppData.lastOrder).
 * The cashier can share the receipt as text or start a new order.
 */
public class ReceiptActivity extends AppCompatActivity {

    private LinearLayout itemsContainer, totalsContainer;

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

        Order order = AppData.lastOrder;
        if (order == null) { // safety check: nothing to show
            finish();
            return;
        }

        // 1. Connect views
        TextView tvChangeDue = findViewById(R.id.tvChangeDue);
        TextView tvReceiptInfo = findViewById(R.id.tvReceiptInfo);
        TextView tvDateTime = findViewById(R.id.tvDateTime);
        TextView tvServedBy = findViewById(R.id.tvServedBy);
        itemsContainer = findViewById(R.id.itemsContainer);
        totalsContainer = findViewById(R.id.totalsContainer);
        MaterialButton btnShare = findViewById(R.id.btnShare);
        MaterialButton btnNewOrder = findViewById(R.id.btnNewOrder);

        // 2. Header texts
        tvChangeDue.setText("Change due: " + AppData.peso(order.change));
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
        addRow(totalsContainer, "TOTAL", AppData.peso(order.total), true);
        addRow(totalsContainer, order.paymentMethod, AppData.peso(order.cashReceived), false);
        addRow(totalsContainer, "Change", AppData.peso(order.change), false);

        // 5. Share the receipt as plain text (Messenger, Gmail, Notes, etc.)
        btnShare.setOnClickListener(v -> {
            StringBuilder text = new StringBuilder();
            text.append("BEAN & BREW\n");
            text.append("Order ").append(AppData.orderNumberText(order.number)).append("\n");
            text.append(order.dateTime).append("  ·  ").append(order.orderType).append("\n\n");
            for (CartItem item : order.items) {
                text.append(item.quantity).append(" x ").append(item.product.name)
                        .append("  ").append(AppData.peso(item.getLineTotal())).append("\n");
            }
            if (order.seniorPwd) {
                text.append("\nSenior/PWD discount: −").append(AppData.peso(order.discount));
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

        // 6. Start New Order: close this screen -> we go back to the Menu (the cart is already empty)
        btnNewOrder.setOnClickListener(v -> finish());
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