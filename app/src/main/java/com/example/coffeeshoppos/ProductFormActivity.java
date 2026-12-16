package com.example.coffeeshoppos;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * ADMIN 3: Add / Edit Product
 * Opened from Manage Menu with an extra called "productId":
 *   -1        = ADD a new product (empty form)
 *   any other = EDIT the product with that id
 */
public class ProductFormActivity extends AppCompatActivity {

    private ImageView ivPhoto;
    private TextInputLayout tilName, tilPrice;
    private TextInputEditText etName, etPrice;
    private Spinner spinnerCategory;
    private MaterialSwitch switchAvailable;

    private Product editingProduct = null; // null = adding a new product
    private String chosenPhotoUri = null;  // photo picked from the gallery on this screen (null = none picked)

    // Opens Android's photo picker. When the admin picks a photo, the code inside runs.
    // (This has to be created here, before the screen starts.)
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {                      // null = the admin closed the picker
                    chosenPhotoUri = uri.toString();
                    showPhoto();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!AppData.isAdmin()) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_product_form);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // 1. Connect views
        ivPhoto = findViewById(R.id.ivPhoto);
        tilName = findViewById(R.id.tilName);
        tilPrice = findViewById(R.id.tilPrice);
        etName = findViewById(R.id.etName);
        etPrice = findViewById(R.id.etPrice);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        switchAvailable = findViewById(R.id.switchAvailable);
        TextView tvFormTitle = findViewById(R.id.tvFormTitle);
        MaterialButton btnChangePhoto = findViewById(R.id.btnChangePhoto);
        MaterialButton btnSave = findViewById(R.id.btnSave);
        MaterialButton btnDelete = findViewById(R.id.btnDelete);
        ImageButton btnBack = findViewById(R.id.btnBack);

        // 2. Fill the category dropdown
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, AppData.CATEGORIES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(adapter);

        // 3. ADD or EDIT? Look for the product with the id we were given
        int productId = getIntent().getIntExtra("productId", -1);
        for (Product p : AppData.products) {
            if (p.id == productId) {
                editingProduct = p;
            }
        }

        if (editingProduct != null) {
            // EDIT: copy the product's details into the form
            tvFormTitle.setText("Edit Product");
            btnSave.setText("Save Changes");
            btnDelete.setVisibility(View.VISIBLE);
            etName.setText(editingProduct.name);
            etPrice.setText(String.valueOf(editingProduct.price));
            switchAvailable.setChecked(editingProduct.available);
            for (int i = 0; i < AppData.CATEGORIES.length; i++) {
                if (AppData.CATEGORIES[i].equals(editingProduct.category)) {
                    spinnerCategory.setSelection(i);
                }
            }
        }
        showPhoto();

        // 4. Buttons
        btnBack.setOnClickListener(v -> finish());

        // Open the phone's photo picker (images only)
        btnChangePhoto.setOnClickListener(v -> pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));

        btnSave.setOnClickListener(v -> saveProduct());

        btnDelete.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle("Delete " + editingProduct.name + "?")
                .setMessage("This removes the product from the menu.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    AppData.products.remove(editingProduct);
                    AppData.cart.removeIf(item -> item.product.id == editingProduct.id);
                    SupabaseSync.removeProduct(editingProduct.id);
                    Toast.makeText(this, "Product deleted", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show());
    }

    // Shows the right photo in the big box:
    // a newly picked photo first, otherwise the product's current photo, otherwise the cup icon
    private void showPhoto() {
        String uri = chosenPhotoUri;
        String name = "";
        String category = AppData.CATEGORIES[0];
        if (editingProduct != null) {
            if (uri == null) uri = editingProduct.imageUri;
            name = editingProduct.imageName;
            category = editingProduct.category;
        }
        ivPhoto.getBackground().mutate().setTint(ContextCompat.getColor(this, AppData.categoryColor(category)));
        AppData.showProductImage(ivPhoto, uri, name, 70);
    }

    // Checks the form, then adds a new product or updates the existing one
    private void saveProduct() {
        String name = etName.getText().toString().trim();
        String priceText = etPrice.getText().toString().trim();
        String category = spinnerCategory.getSelectedItem().toString();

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
            // ADD: new product. "" = no picture in res/drawable (it may have a gallery photo instead)
            Product product = new Product(AppData.nextProductId, name, category, price,
                    switchAvailable.isChecked(), "");
            product.imageUri = chosenPhotoUri;
            AppData.products.add(product);
            AppData.nextProductId++;
            if (chosenPhotoUri != null) {
                SupabaseSync.pushProductWithPhoto(getApplicationContext(), product, chosenPhotoUri); // uploads the photo too
            } else {
                SupabaseSync.pushProduct(product);
            }
            Toast.makeText(this, name + " added", Toast.LENGTH_SHORT).show();
        } else {
            // EDIT: update the existing product
            editingProduct.name = name;
            editingProduct.category = category;
            editingProduct.price = price;
            editingProduct.available = switchAvailable.isChecked();
            if (chosenPhotoUri != null) {
                editingProduct.imageUri = chosenPhotoUri; // only replace the photo if a new one was picked
            }
            Toast.makeText(this, name + " saved", Toast.LENGTH_SHORT).show();
            if (chosenPhotoUri != null) {
                SupabaseSync.pushProductWithPhoto(getApplicationContext(), editingProduct, chosenPhotoUri); // uploads the new photo too
            } else {
                SupabaseSync.pushProduct(editingProduct);
            }
        }

        finish(); // back to the Manage Menu list
    }
}