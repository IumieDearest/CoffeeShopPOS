package com.example.coffeeshoppos;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * ADMIN 2: Manage Menu (Admin only)
 * Shows every product with its photo. The admin can:
 *  - search / filter by category
 *  - turn a product ON or OFF (OFF = hidden from the cashier's menu)
 *  - tap a product to edit it, or tap "Add Product" to create a new one
 */
public class ManageMenuActivity extends AppCompatActivity {

    private LinearLayout productListContainer;
    private EditText etSearch;
    private TextView tvProductCount;
    private String selectedCategory = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Safety check: only admins may open this screen
        if (!AppData.isAdmin()) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_manage_menu);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        // 1. Connect views
        productListContainer = findViewById(R.id.productListContainer);
        etSearch = findViewById(R.id.etSearch);
        tvProductCount = findViewById(R.id.tvProductCount);
        ChipGroup chipGroup = findViewById(R.id.chipGroupCategories);
        ExtendedFloatingActionButton btnAddProduct = findViewById(R.id.btnAddProduct);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_menu);

        // 3. Category chips and search box refresh the list
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                Chip chip = findViewById(checkedIds.get(0));
                selectedCategory = chip.getText().toString();
                showProducts();
            }
        });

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

        // 4. "Add Product" opens an empty form (productId = -1 means "new product")
        btnAddProduct.setOnClickListener(v -> {
            Intent intent = new Intent(ManageMenuActivity.this, ProductFormActivity.class);
            intent.putExtra("productId", -1);
            startActivity(intent);
        });
    }

    // Refresh the list every time we come back (e.g. after saving in the form)
    @Override
    protected void onResume() {
        super.onResume();
        showProducts();
    }

    // Builds one row per product using item_manage_product.xml
    private void showProducts() {
        productListContainer.removeAllViews();
        tvProductCount.setText("Admin  ·  " + AppData.products.size() + " products");

        String search = etSearch.getText().toString().trim().toLowerCase();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (Product product : AppData.products) {
            // Skip products that don't match the chip or the search text
            boolean categoryOk = selectedCategory.equals("All") || product.category.equals(selectedCategory);
            boolean searchOk = product.name.toLowerCase().contains(search);
            if (!categoryOk || !searchOk) {
                continue;
            }

            View row = inflater.inflate(R.layout.item_manage_product, productListContainer, false);
            ImageView ivThumb = row.findViewById(R.id.ivThumb);
            TextView tvName = row.findViewById(R.id.tvManageName);
            TextView tvDetails = row.findViewById(R.id.tvManageDetails);
            MaterialSwitch switchAvailable = row.findViewById(R.id.switchAvailable);

            // Photo (or cup icon) on the category's background color
            ivThumb.getBackground().mutate().setTint(ContextCompat.getColor(this, AppData.categoryColor(product.category)));
            AppData.showProductImage(ivThumb, product.imageUri, product.imageName, 16);

            tvName.setText(product.name);
            tvDetails.setText(product.category + "  ·  " + AppData.peso(product.price)
                    + (product.available ? "" : "  ·  Hidden"));

            // The switch changes "available" right away
            switchAvailable.setChecked(product.available);
            switchAvailable.setOnCheckedChangeListener((buttonView, isChecked) -> {
                product.available = isChecked;
                SupabaseSync.pushProduct(product); // save the change in the database
                tvDetails.setText(product.category + "  ·  " + AppData.peso(product.price)
                        + (isChecked ? "" : "  ·  Hidden"));
            });

            // Tapping the row opens the form with this product's details
            row.setOnClickListener(v -> {
                Intent intent = new Intent(ManageMenuActivity.this, ProductFormActivity.class);
                intent.putExtra("productId", product.id);
                startActivity(intent);
            });

            productListContainer.addView(row);
        }
    }
}