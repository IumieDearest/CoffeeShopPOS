package com.example.coffeeshoppos;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * SCREEN 3: Cart & Payment
 * Shows the current order, lets the cashier change quantities,
 * apply the Senior/PWD discount, choose the payment method and charge the customer.
 */
public class CartActivity extends AppCompatActivity {

    // Views used in more than one method
    private LinearLayout cartContainer;
    private TextView tvEmptyCart, tvSubtotal, tvVatLabel, tvVat, tvDiscount, tvTotal, tvChangePreview;
    private LinearLayout rowDiscount, layoutCash;
    private CheckBox cbSeniorPwd;
    private MaterialButtonToggleGroup toggleOrderType, togglePayment;
    private TextInputLayout tilCash;
    private TextInputEditText etCash;
    private TextInputLayout tilEwallet;
    private TextInputEditText etEwallet;
    private TextInputLayout tilCard;
    private TextInputEditText etCard;
    private MaterialButton btnCharge;

    // Promo code views
    private TextInputLayout tilPromo;
    private TextInputEditText etPromo;
    private MaterialButton btnApplyPromo;
    private TextView tvPromoStatus, tvPromoLabel, tvPromoDiscount;
    private LinearLayout rowPromo;

    // Wrappers around the E-wallet / Card boxes (we show or hide these)
    private LinearLayout layoutEwallet, layoutCard;

    // The latest computed amounts (updated by updateTotals())
    private double subtotal, vat, discount, promoDiscount, total;

    // The promo code that is applied right now (null = no promo)
    private String appliedPromoCode = null;
    private int appliedPromoPercent = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_cart);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // 1. Connect views
        cartContainer = findViewById(R.id.cartContainer);
        tvEmptyCart = findViewById(R.id.tvEmptyCart);
        tvSubtotal = findViewById(R.id.tvSubtotal);
        tvVatLabel = findViewById(R.id.tvVatLabel);
        tvVat = findViewById(R.id.tvVat);
        rowDiscount = findViewById(R.id.rowDiscount);
        tvDiscount = findViewById(R.id.tvDiscount);
        tvTotal = findViewById(R.id.tvTotal);
        cbSeniorPwd = findViewById(R.id.cbSeniorPwd);
        toggleOrderType = findViewById(R.id.toggleOrderType);
        togglePayment = findViewById(R.id.togglePayment);
        layoutCash = findViewById(R.id.layoutCash);
        layoutEwallet = findViewById(R.id.layoutEwallet);
        layoutCard = findViewById(R.id.layoutCard);
        tilEwallet = findViewById(R.id.tilEwallet);
        etEwallet = findViewById(R.id.etEwallet);
        tilCard = findViewById(R.id.tilCard);
        etCard = findViewById(R.id.etCard);
        tilCash = findViewById(R.id.tilCash);
        etCash = findViewById(R.id.etCash);
        tvChangePreview = findViewById(R.id.tvChangePreview);
        btnCharge = findViewById(R.id.btnCharge);
        tilPromo = findViewById(R.id.tilPromo);
        etPromo = findViewById(R.id.etPromo);
        btnApplyPromo = findViewById(R.id.btnApplyPromo);
        tvPromoStatus = findViewById(R.id.tvPromoStatus);
        rowPromo = findViewById(R.id.rowPromo);
        tvPromoLabel = findViewById(R.id.tvPromoLabel);
        tvPromoDiscount = findViewById(R.id.tvPromoDiscount);
        ImageButton btnBack = findViewById(R.id.btnBack);

        // 2. Listeners
        btnBack.setOnClickListener(v -> finish()); // go back to the Menu

        cbSeniorPwd.setOnCheckedChangeListener((buttonView, isChecked) -> updateTotals());

        // Only show the "Cash received" box when the payment method is Cash
        togglePayment.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                // Show/hide payment detail fields based on selection
                // (we show/hide the wrapper layouts, because the boxes sit inside them)
                layoutCash.setVisibility(checkedId == R.id.btnCash ? View.VISIBLE : View.GONE);
                layoutEwallet.setVisibility(checkedId == R.id.btnEwallet ? View.VISIBLE : View.GONE);
                layoutCard.setVisibility(checkedId == R.id.btnCard ? View.VISIBLE : View.GONE);
            }
        });

        // Update the change preview while the cashier types the cash amount
        etCash.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                tilCash.setError(null);
                updateTotals();
            }
        });

        // The same button is "Apply" first, then becomes "Remove" once a promo is applied
        btnApplyPromo.setOnClickListener(v -> togglePromo());

        btnCharge.setOnClickListener(v -> chargeOrder());

        // 3. Show the cart for the first time
        showCart();
    }

    // Builds one row per cart item using item_cart_line.xml
    private void showCart() {
        cartContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (CartItem item : AppData.cart) {
            View line = inflater.inflate(R.layout.item_cart_line, cartContainer, false);

            TextView tvName = line.findViewById(R.id.tvLineName);
            TextView tvNote = line.findViewById(R.id.tvLineNote);
            TextView tvQty = line.findViewById(R.id.tvLineQty);
            TextView tvLineTotal = line.findViewById(R.id.tvLineTotal);
            MaterialButton btnMinus = line.findViewById(R.id.btnMinus);
            MaterialButton btnPlus = line.findViewById(R.id.btnPlus);

            tvName.setText(item.product.name);
            tvNote.setText(item.product.category + "  ·  " + AppData.peso(item.product.price) + " each");
            tvQty.setText(String.valueOf(item.quantity));
            tvLineTotal.setText(AppData.peso(item.getLineTotal()));

            // "−" lowers the quantity. At 0 the item is removed from the cart.
            btnMinus.setOnClickListener(v -> {
                item.quantity--;
                if (item.quantity <= 0) {
                    AppData.cart.remove(item);
                }
                showCart(); // rebuild the list with the new numbers
            });

            // "+" raises the quantity
            btnPlus.setOnClickListener(v -> {
                item.quantity++;
                showCart();
            });

            cartContainer.addView(line);
        }

        // Empty cart: show a message and disable the Charge button
        boolean empty = AppData.cart.isEmpty();
        tvEmptyCart.setVisibility(empty ? View.VISIBLE : View.GONE);
        cartContainer.setVisibility(empty ? View.GONE : View.VISIBLE);
        btnCharge.setEnabled(!empty);

        updateTotals();
    }

    // Applies the typed promo code, or removes the one that is already applied.
    // Valid codes are the ones the admin saved in AppData.promos as {code, percent}.
    private void togglePromo() {
        // Already applied? Then this tap means "Remove"
        if (appliedPromoCode != null) {
            appliedPromoCode = null;
            appliedPromoPercent = 0;
            etPromo.setText("");
            etPromo.setEnabled(true);
            btnApplyPromo.setText("Apply");
            tvPromoStatus.setVisibility(View.GONE);
            updateTotals();
            return;
        }

        // Otherwise read the typed code (codes are not case-sensitive)
        String typed = etPromo.getText().toString().trim().toUpperCase(Locale.US);
        tilPromo.setError(null);
        if (typed.isEmpty()) {
            tilPromo.setError("Enter a promo code");
            return;
        }

        // Look for the code in the admin's promo list
        for (String[] promo : AppData.promos) {
            if (promo[0].equalsIgnoreCase(typed)) {
                appliedPromoCode = promo[0];
                appliedPromoPercent = Integer.parseInt(promo[1]);

                etPromo.setText(appliedPromoCode);
                etPromo.setEnabled(false); // lock the box while the promo is on
                btnApplyPromo.setText("Remove");
                tvPromoStatus.setText(appliedPromoCode + " applied: " + appliedPromoPercent + "% off");
                tvPromoStatus.setTextColor(ContextCompat.getColor(this, R.color.success));
                tvPromoStatus.setVisibility(View.VISIBLE);
                updateTotals();
                return;
            }
        }

        // Not found
        tilPromo.setError("This promo code is not valid");
    }

    // Computes subtotal, VAT, discounts and total, then shows them on screen.
    //
    // Menu prices already INCLUDE 12% VAT, so:
    //   Normal customer:   amount due = subtotal, and VAT = (what is paid) * 12 / 112 (just for display)
    //   Senior / PWD:      remove the VAT first (subtotal / 1.12), then take 20% off that amount
    // A promo code is taken off LAST, as a percentage of the amount that is still due.
    private void updateTotals() {
        subtotal = AppData.cartSubtotal();

        // STEP 1: Senior/PWD discount (if ticked) -> "amountDue"
        double amountDue;
        if (cbSeniorPwd.isChecked()) {
            double vatExemptAmount = subtotal / 1.12;      // price without VAT
            vat = subtotal - vatExemptAmount;              // VAT that is removed
            discount = vatExemptAmount * 0.20;             // 20% Senior/PWD discount
            amountDue = vatExemptAmount - discount;

            tvVatLabel.setText("Less: VAT 12% (exempt)");
            tvVat.setText("−" + AppData.peso(vat));
            tvDiscount.setText("−" + AppData.peso(discount));
            rowDiscount.setVisibility(View.VISIBLE);
        } else {
            discount = 0;
            amountDue = subtotal;
            rowDiscount.setVisibility(View.GONE);
        }

        // STEP 2: promo code (if applied), rounded to centavos
        promoDiscount = Math.round(amountDue * appliedPromoPercent) / 100.0;
        total = amountDue - promoDiscount;

        if (appliedPromoCode != null) {
            tvPromoLabel.setText("Promo " + appliedPromoCode + " (" + appliedPromoPercent + "%)");
            tvPromoDiscount.setText("−" + AppData.peso(promoDiscount));
            rowPromo.setVisibility(View.VISIBLE);
        } else {
            rowPromo.setVisibility(View.GONE);
        }

        // STEP 3: VAT line for a normal customer (it is inside the price the customer pays)
        if (!cbSeniorPwd.isChecked()) {
            vat = total * 12 / 112;
            tvVatLabel.setText("VAT 12% (included)");
            tvVat.setText(AppData.peso(vat));
        }

        tvSubtotal.setText(AppData.peso(subtotal));
        tvTotal.setText(AppData.peso(total));
        btnCharge.setText("Charge " + AppData.peso(total));

        // Change preview for cash payments
        double cash = readCash();
        if (cash <= 0) {
            tvChangePreview.setText("");
        } else if (cash < total) {
            tvChangePreview.setText("Not enough cash");
        } else {
            tvChangePreview.setText("Change: " + AppData.peso(cash - total));
        }
    }

    // Reads the number in the "Cash received" box. Returns 0 if it is empty or not a number.
    private double readCash() {
        String text = etCash.getText().toString().trim();
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // Saves the order, clears the cart and opens the Receipt screen
    private void chargeOrder() {
        if (AppData.cart.isEmpty()) {
            return;
        }

        // Read which buttons are selected in the two toggle groups
        MaterialButton typeButton = findViewById(toggleOrderType.getCheckedButtonId());
        MaterialButton payButton = findViewById(togglePayment.getCheckedButtonId());
        String orderType = typeButton.getText().toString();
        String paymentMethod = payButton.getText().toString();

        // Cash must cover the total. Other methods are assumed to be paid exactly.
        double cash = total;
        if (paymentMethod.equals("Cash")) {
            cash = readCash();
            if (cash < total) {
                tilCash.setError("Cash must be at least " + AppData.peso(total));
                return;
            }
        }

        // Create the Order object and fill in all its details
        Order order = new Order();
        order.number = AppData.nextOrderNumber;
        order.cashier = AppData.currentUser;
        order.timestamp = System.currentTimeMillis(); // the exact time now (used by the admin reports)
        order.dateTime = new SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.US).format(new Date(order.timestamp));
        order.orderType = orderType;
        order.paymentMethod = paymentMethod;
        order.items = new ArrayList<>(AppData.cart); // copy the cart items into the order
        order.seniorPwd = cbSeniorPwd.isChecked();
        order.subtotal = subtotal;
        order.vat = vat;
        order.discount = discount;            // Senior/PWD discount (0 if none)
        order.promoCode = appliedPromoCode;   // null if no promo was used
        order.promoDiscount = promoDiscount;  // 0 if no promo was used
        order.total = total;                  // same number the cashier saw on the Charge button
        order.cashReceived = cash;

        // Read optional payment details based on method
        if (togglePayment.getCheckedButtonId() == R.id.btnCash) {
            // Cash: cashReceived already read above
        } else if (togglePayment.getCheckedButtonId() == R.id.btnEwallet) {
            order.ewalletReference = etEwallet.getText().toString().trim();
        } else if (togglePayment.getCheckedButtonId() == R.id.btnCard) {
            order.cardLast4 = etCard.getText().toString().trim();
        }

        order.change = cash - order.total;

        // Save it and get ready for the next customer
        AppData.orders.add(order);
        SupabaseSync.pushOrder(order);
        AppData.lastOrder = order;
        AppData.nextOrderNumber++;
        AppData.cart.clear();

        startActivity(new Intent(CartActivity.this, ReceiptActivity.class));
        finish(); // close the Cart so Back from the Receipt goes to the Menu
    }
}