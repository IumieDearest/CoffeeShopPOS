package com.example.coffeeshoppos;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;

/**
 * SCREEN 2: Menu / New Order
 * Shows the products as cards in 2 columns. The cashier can:
 *  - filter by category (chips) or search by name
 *  - tap "+" to add a product to the cart
 *  - tap the bottom bar to open the Cart screen
 */
public class MenuActivity extends AppCompatActivity {

    // Views we need in more than one method
    private LinearLayout productContainer;
    private EditText etSearch;
    private TextView tvEmpty;
    private TextView tvCashierInfo;
    private MaterialButton btnViewOrder;

    // The category chip that is currently selected
    private String selectedCategory = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_menu);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // 1. Connect views
        productContainer = findViewById(R.id.productContainer);
        etSearch = findViewById(R.id.etSearch);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvCashierInfo = findViewById(R.id.tvCashierInfo);
        btnViewOrder = findViewById(R.id.btnViewOrder);
        ChipGroup chipGroup = findViewById(R.id.chipGroupCategories);
        ImageButton btnMore = findViewById(R.id.btnMore);

        // 2. When a category chip is tapped, remember its text and reload the cards
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                Chip chip = findViewById(checkedIds.get(0));
                selectedCategory = chip.getText().toString();
                showProducts();
            }
        });

        // 3. Reload the cards every time the search text changes
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                showProducts();
            }
        });

        // 4. The ☰ button opens a small popup menu
        btnMore.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(MenuActivity.this, btnMore);
            if (AppData.isAdmin()) {
                popup.getMenu().add("Back to Dashboard"); // only admins came from the Dashboard
            }
            popup.getMenu().add("Log out");

            popup.setOnMenuItemClickListener(item -> {
                String choice = item.getTitle().toString();
                if (choice.equals("Back to Dashboard")) {
                    finish(); // the Dashboard is still open underneath
                } else if (choice.equals("Log out")) {
                    AppData.cart.clear();        // drop the unfinished order
                    AppData.currentUser = "";
                    AppData.currentRole = "";
                    // Go to Login and close every other screen (so Back can't return here)
                    Intent intent = new Intent(MenuActivity.this, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                }
                return true;
            });
            popup.show();
        });

        // 5. The bottom bar opens the Cart screen
        btnViewOrder.setOnClickListener(v ->
                startActivity(new Intent(MenuActivity.this, CartActivity.class)));
    }

    // onResume runs every time this screen appears again
    // (e.g. coming back from the Cart, Receipt or Manage Menu screen), so we refresh everything here.
    @Override
    protected void onResume() {
        super.onResume();
        tvCashierInfo.setText(AppData.currentRole + ": " + AppData.currentUser
                + "  ·  Order " + AppData.orderNumberText(AppData.nextOrderNumber));
        showProducts();
        updateOrderButton();
    }

    // Builds the product cards, 2 per row, based on the selected category and the search text
    private void showProducts() {
        productContainer.removeAllViews(); // clear the old cards first

        // STEP A: collect the products that should be shown
        String search = etSearch.getText().toString().trim().toLowerCase();
        ArrayList<Product> visible = new ArrayList<>();
        for (Product p : AppData.products) {
            boolean categoryOk = selectedCategory.equals("All") || p.category.equals(selectedCategory);
            boolean searchOk = p.name.toLowerCase().contains(search);
            if (p.available && categoryOk && searchOk) {
                visible.add(p);
            }
        }

        // Show "No products found" if the list is empty
        tvEmpty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);

        // STEP B: create the cards. i goes 0, 2, 4... and each row holds products i and i+1
        int gap = dpToPx(12);
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < visible.size(); i += 2) {
            // A horizontal row
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = gap;
            row.setLayoutParams(rowParams);

            for (int col = 0; col < 2; col++) {
                // Each card takes half of the row (weight = 1)
                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                if (col == 0) {
                    cardParams.rightMargin = gap / 2;
                } else {
                    cardParams.leftMargin = gap / 2;
                }

                // If there is an odd number of products, the last row gets an empty space on the right
                if (i + col >= visible.size()) {
                    Space empty = new Space(this);
                    row.addView(empty, cardParams);
                    continue;
                }

                Product product = visible.get(i + col);

                // Create one card from item_product_card.xml
                View card = inflater.inflate(R.layout.item_product_card, row, false);
                TextView tvName = card.findViewById(R.id.tvProductName);
                TextView tvPrice = card.findViewById(R.id.tvProductPrice);
                ImageView ivPhoto = card.findViewById(R.id.ivProductPhoto);
                MaterialButton btnAdd = card.findViewById(R.id.btnAdd);

                tvName.setText(product.name);
                tvPrice.setText(AppData.peso(product.price));
                btnAdd.setContentDescription("Add " + product.name);

                // Category background color + the product's photo (or the cup icon if it has none)
                ivPhoto.getBackground().mutate().setTint(ContextCompat.getColor(this, AppData.categoryColor(product.category)));
                AppData.showProductImage(ivPhoto, product.imageUri, product.imageName, 32);

                // "+" adds the product to the cart
                btnAdd.setOnClickListener(v -> {
                    AppData.addToCart(product);
                    updateOrderButton();
                    Toast.makeText(this, product.name + " added", Toast.LENGTH_SHORT).show();
                });

                row.addView(card, cardParams);
            }
            productContainer.addView(row);
        }
    }

    // Updates the bottom bar text, e.g. "4 items  ·  View Order  ·  ₱525.00"
    // and hides it when the cart is empty.
    private void updateOrderButton() {
        int count = AppData.cartItemCount();
        if (count == 0) {
            btnViewOrder.setVisibility(View.GONE);
        } else {
            String itemsText = count == 1 ? "1 item" : count + " items";
            btnViewOrder.setText(itemsText + "  ·  View Order  ·  " + AppData.peso(AppData.cartSubtotal()));
            btnViewOrder.setVisibility(View.VISIBLE);
        }
    }

    // Converts "dp" (the unit used in XML) to real screen pixels
    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}