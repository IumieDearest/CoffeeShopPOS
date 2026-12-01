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

/**
 * ADMIN 6: Staff Accounts
 * The admin can add new cashier/admin accounts and remove old ones.
 * Accounts are stored in AppData.users as {username, password, role}.
 */
public class StaffActivity extends AppCompatActivity {

    private LinearLayout staffContainer;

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
            Toast.makeText(this, username + " added as " + role, Toast.LENGTH_SHORT).show();

            // Clear the form and refresh the list
            etNewUsername.setText("");
            etNewPassword.setText("");
            toggleRole.check(R.id.btnRoleCashier);
            showStaff();
        });

        showStaff();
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
                        showStaff();
                    })
                    .show());

            staffContainer.addView(row);
        }
    }
}