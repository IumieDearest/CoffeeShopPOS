package com.example.coffeeshoppos;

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

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

/**
 * ADMIN 6: Staff Accounts + Promo Codes
 * The admin can add new cashier/admin accounts and remove old ones.
 * Accounts are stored in AppData.users as {username, password, role}.
 * The same screen also manages the promo codes cashiers can use at checkout.
 * Promos are stored in AppData.promos as {code, discount_percent}.
 */
public class StaffActivity extends AppCompatActivity {

    private LinearLayout staffContainer;
    private LinearLayout promoContainer;
    private TextView tvNoPromos;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!AppData.isAdmin()) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_staff);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        // 1. Connect views
        staffContainer = findViewById(R.id.staffContainer);
        TextInputLayout tilNewUsername = findViewById(R.id.tilNewUsername);
        TextInputLayout tilNewPassword = findViewById(R.id.tilNewPassword);
        TextInputEditText etNewUsername = findViewById(R.id.etNewUsername);
        TextInputEditText etNewPassword = findViewById(R.id.etNewPassword);
        MaterialButtonToggleGroup toggleRole = findViewById(R.id.toggleRole);
        MaterialButton btnAddStaff = findViewById(R.id.btnAddStaff);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        // Promo views
        promoContainer = findViewById(R.id.promoContainer);
        tvNoPromos = findViewById(R.id.tvNoPromos);
        TextInputLayout tilPromoCode = findViewById(R.id.tilPromoCode);
        TextInputLayout tilPromoPercent = findViewById(R.id.tilPromoPercent);
        TextInputEditText etPromoCode = findViewById(R.id.etPromoCode);
        TextInputEditText etPromoPercent = findViewById(R.id.etPromoPercent);
        MaterialButton btnAddPromo = findViewById(R.id.btnAddPromo);

        // 2. Bottom tabs
        AdminNav.setup(this, bottomNav, R.id.nav_staff);

        // 3. Add Staff button
        btnAddStaff.setOnClickListener(v -> {
            String username = etNewUsername.getText().toString().trim();
            String password = etNewPassword.getText().toString().trim();
            String role = toggleRole.getCheckedButtonId() == R.id.btnRoleAdmin ? "Admin" : "Cashier";

            tilNewUsername.setError(null);
            tilNewPassword.setError(null);

            // Validation
            if (username.isEmpty()) {
                tilNewUsername.setError("Please enter a username");
                return;
            }
            if (username.contains(" ")) {
                tilNewUsername.setError("No spaces allowed");
                return;
            }
            for (String[] user : AppData.users) {
                if (user[0].equalsIgnoreCase(username)) {
                    tilNewUsername.setError("This username is already taken");
                    return;
                }
            }
            if (password.length() < 4) {
                tilNewPassword.setError("Use at least 4 characters");
                return;
            }

            // Save the new account: {username, password, role}
            AppData.users.add(new String[]{username, password, role});
            SupabaseSync.pushUser(username, password, role); // also save it in the database
            Toast.makeText(this, username + " added as " + role, Toast.LENGTH_SHORT).show();

            // Clear the form and refresh the list
            etNewUsername.setText("");
            etNewPassword.setText("");
            toggleRole.check(R.id.btnRoleCashier);
            showStaff();
        });

        // 4. Add Promo button
        btnAddPromo.setOnClickListener(v -> {
            String code = etPromoCode.getText().toString().trim().toUpperCase(Locale.US);
            String percentText = etPromoPercent.getText().toString().trim();

            tilPromoCode.setError(null);
            tilPromoPercent.setError(null);

            // Validation
            if (code.isEmpty()) {
                tilPromoCode.setError("Please enter a code");
                return;
            }
            if (code.contains(" ")) {
                tilPromoCode.setError("No spaces allowed");
                return;
            }
            for (String[] promo : AppData.promos) {
                if (promo[0].equalsIgnoreCase(code)) {
                    tilPromoCode.setError("This code already exists");
                    return;
                }
            }
            if (percentText.isEmpty()) {
                tilPromoPercent.setError("Enter a discount from 1 to 100");
                return;
            }
            int percent = Integer.parseInt(percentText); // safe: the box only accepts digits
            if (percent < 1 || percent > 100) {
                tilPromoPercent.setError("Enter a discount from 1 to 100");
                return;
            }

            // Save the promo: {code, discount_percent}
            AppData.promos.add(new String[]{code, String.valueOf(percent)});
            SupabaseSync.pushPromo(code, String.valueOf(percent));
            Toast.makeText(this, code + " added (" + percent + "% off)", Toast.LENGTH_SHORT).show();

            // Clear the form and refresh the list
            etPromoCode.setText("");
            etPromoPercent.setText("");
            showPromos();
        });

        showStaff();
        showPromos();
    }

    // Builds one row per promo code using item_promo_row.xml
    private void showPromos() {
        promoContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (String[] promo : AppData.promos) {
            String code = promo[0];
            String percent = promo[1];

            View row = inflater.inflate(R.layout.item_promo_row, promoContainer, false);
            TextView tvPercent = row.findViewById(R.id.tvPromoPercent);
            TextView tvCode = row.findViewById(R.id.tvPromoCode);
            TextView tvDiscount = row.findViewById(R.id.tvPromoDiscount);
            MaterialButton btnRemove = row.findViewById(R.id.btnRemovePromo);

            tvPercent.setText(percent + "%");
            tvPercent.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.success));
            tvCode.setText(code);
            tvDiscount.setText(percent + "% off the order");

            // Ask first, then remove it from the list and from Supabase
            btnRemove.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Remove " + code + "?")
                    .setMessage("Cashiers won't be able to use this code anymore.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove", (dialog, which) -> {
                        AppData.promos.remove(promo);
                        SupabaseSync.removePromo(code);
                        showPromos();
                    })
                    .show());

            promoContainer.addView(row);
        }

        // Show a friendly message when there are no promos
        tvNoPromos.setVisibility(AppData.promos.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // Builds one row per account using item_staff_row.xml
    private void showStaff() {
        staffContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (String[] user : AppData.users) {
            String username = user[0];
            String role = user[2];

            View row = inflater.inflate(R.layout.item_staff_row, staffContainer, false);
            TextView tvInitial = row.findViewById(R.id.tvInitial);
            TextView tvUsername = row.findViewById(R.id.tvStaffUsername);
            TextView tvRole = row.findViewById(R.id.tvStaffRole);
            MaterialButton btnRemove = row.findViewById(R.id.btnRemoveStaff);
            TextView tvYou = row.findViewById(R.id.tvYou);

            tvInitial.setText(username.substring(0, 1).toUpperCase());
            tvInitial.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.latte));
            tvUsername.setText(username);
            tvRole.setText(role);

            // Dark badge for Admin, light badge for Cashier
            if (role.equals("Admin")) {
                tvRole.setTextColor(ContextCompat.getColor(this, R.color.white));
                tvRole.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.espresso));
            } else {
                tvRole.setTextColor(ContextCompat.getColor(this, R.color.neutral_text));
                tvRole.getBackground().mutate().setTint(ContextCompat.getColor(this, R.color.neutral_bg));
            }

            // You can't remove your own account (you would lock yourself out)
            if (username.equals(AppData.currentUser)) {
                btnRemove.setVisibility(View.GONE);
                tvYou.setVisibility(View.VISIBLE);
            }

            btnRemove.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Remove " + username + "?")
                    .setMessage("They won't be able to log in anymore.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove", (dialog, which) -> {
                        AppData.users.remove(user);
                        SupabaseSync.removeUser(username); // also remove it from the database
                        showStaff();
                    })
                    .show());

            staffContainer.addView(row);
        }
    }
}