package com.example.coffeeshoppos;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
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
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * SCREEN 5: Manage Menu (Admin only)
 * The top form adds a new product or updates an existing one.
 * The list below shows all products with Edit and Delete buttons.
 */
public class ManageMenuActivity extends AppCompatActivity {

    private LinearLayout productListContainer;
    private TextView tvFormTitle;
    private TextInputLayout tilName, tilPrice;
    private TextInputEditText etName, etPrice;
    private Spinner spinnerCategory;
    private CheckBox cbAvailable;
    private MaterialButton btnSave;

    // null = we are ADDING a new product. Not null = we are EDITING this product.
    private Product editingProduct = null;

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
            return insets;
        });

        // 1. Connect views
        productListContainer = findViewById(R.id.productListContainer);
        tvFormTitle = findViewById(R.id.tvFormTitle);
        tilName = findViewById(R.id.tilName);
        tilPrice = findViewById(R.id.tilPrice);
        etName = findViewById(R.id.etName);
        etPrice = findViewById(R.id.etPrice);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        cbAvailable = findViewById(R.id.cbAvailable);
        btnSave = findViewById(R.id.btnSave);
        MaterialButton btnCancel = findViewById(R.id.btnCancel);
        ImageButton btnBack = findViewById(R.id.btnBack);

        // 2. Fill the category dropdown with AppData.CATEGORIES
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, AppData.CATEGORIES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(adapter);

        // 3. Buttons
        btnBack.setOnClickListener(v -> finish());
        btnCancel.setOnClickListener(v -> clearForm());
        btnSave.setOnClickListener(v -> saveProduct());

        // 4. Show the product list
        showProducts();
    }

    // Validates the form, then adds a new product or updates the one being edited
    private void saveProduct() {
        String name = etName.getText().toString().trim();
        String priceText = etPrice.getText().toString().trim();
        String category = spinnerCategory.getSelectedItem().toString();
        boolean available = cbAvailable.isChecked();

        // Clear old error messages
        tilName.setError(null);
        tilPrice.setError(null);

        // Validation
        if (name.isEmpty()) {
            tilName.setError("Please enter a product name");
            return;
        }
        double price;
        try {
            price = Double.parseDouble(priceText);
        } catch (NumberFormatException e) {
            tilPrice.setError("Please enter a valid price");
            return;
        }
        if (price <= 0) {
            tilPrice.setError("Price must be more than 0");
            return;
        }

        if (editingProduct == null) {
            // ADD a new product with the next available id
            AppData.products.add(new Product(AppData.nextProductId, name, category, price, available));
            AppData.nextProductId++;
            Toast.makeText(this, name + " added", Toast.LENGTH_SHORT).show();
        } else {
            // UPDATE the product we are editing
            editingProduct.name = name;
            editingProduct.category = category;
            editingProduct.price = price;
            editingProduct.available = available;
            Toast.makeText(this, name + " updated", Toast.LENGTH_SHORT).show();
        }

        clearForm();
        showProducts();
    }

    // Empties the form and switches it back to "Add Product" mode
    private void clearForm() {
        editingProduct = null;
        etName.setText("");
        etPrice.setText("");
        spinnerCategory.setSelection(0);
        cbAvailable.setChecked(true);
        tilName.setError(null);
        tilPrice.setError(null);
        tvFormTitle.setText("Add Product");
        btnSave.setText("Save");
    }

    // Builds one row per product using item_manage_product.xml
    private void showProducts() {
        productListContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (Product product : AppData.products) {
            View row = inflater.inflate(R.layout.item_manage_product, productListContainer, false);

            TextView tvName = row.findViewById(R.id.tvManageName);
            TextView tvDetails = row.findViewById(R.id.tvManageDetails);
            TextView tvStatus = row.findViewById(R.id.tvStatus);
            MaterialButton btnEdit = row.findViewById(R.id.btnEdit);
            MaterialButton btnDelete = row.findViewById(R.id.btnDelete);

            tvName.setText(product.name);
            tvDetails.setText(product.category + "  ·  " + AppData.peso(product.price));

            // Green badge = Available, gray badge = Hidden
            if (product.available) {
                tvStatus.setText("Available");
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.success_text));
                tvStatus.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.success_bg));
            } else {
                tvStatus.setText("Hidden");
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.neutral_text));
                tvStatus.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.neutral_bg));
            }

            // EDIT: copy this product's details into the form
            btnEdit.setOnClickListener(v -> {
                editingProduct = product;
                etName.setText(product.name);
                etPrice.setText(String.valueOf(product.price));
                cbAvailable.setChecked(product.available);
                for (int i = 0; i < AppData.CATEGORIES.length; i++) {
                    if (AppData.CATEGORIES[i].equals(product.category)) {
                        spinnerCategory.setSelection(i);
                    }
                }
                tvFormTitle.setText("Edit Product");
                btnSave.setText("Update");
                etName.requestFocus();
            });

            // DELETE: ask first, then remove the product (and remove it from the cart too)
            btnDelete.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Delete " + product.name + "?")
                    .setMessage("This removes the product from the menu.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {
                        AppData.products.remove(product);
                        AppData.cart.removeIf(item -> item.product.id == product.id);
                        if (editingProduct == product) {
                            clearForm();
                        }
                        showProducts();
                    })
                    .show());

            productListContainer.addView(row);
        }
    }
}