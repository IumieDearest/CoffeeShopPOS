package com.example.coffeeshoppos;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

/**
 * SCREEN 1: Login
 * The cashier (or admin) types a username and password.
 * If they match an account in AppData.USERS, we open the Menu screen.
 */
public class LoginActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        // Keeps our layout away from the status bar, navigation bar and keyboard
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        // Put the sample drinks into the menu (only happens the first time)
        AppData.loadSampleProducts();

        // 1. Connect the Java variables to the views in activity_login.xml
        TextInputEditText etUsername = findViewById(R.id.etUsername);
        TextInputEditText etPassword = findViewById(R.id.etPassword);
        TextView tvError = findViewById(R.id.tvError);
        MaterialButton btnLogin = findViewById(R.id.btnLogin);
        TextView tvAdminLogin = findViewById(R.id.tvAdminLogin);

        // 2. "Log in as Admin / Manager" just fills in the admin username for convenience
        tvAdminLogin.setOnClickListener(v -> {
            etUsername.setText("admin");
            etPassword.setText("");
            etPassword.requestFocus();
        });

        // 3. What happens when the Log In button is tapped
        btnLogin.setOnClickListener(v -> {
            String username = etUsername.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            // Check for empty fields first
            if (username.isEmpty() || password.isEmpty()) {
                tvError.setText("Please enter your username and password.");
                tvError.setVisibility(View.VISIBLE);
                return;
            }

            // Look for a matching account. Each user is {username, password, role}
            for (String[] user : AppData.USERS) {
                if (user[0].equals(username) && user[1].equals(password)) {
                    // Found it! Remember who logged in, then go to the Menu screen
                    AppData.currentUser = user[0];
                    AppData.currentRole = user[2];

                    startActivity(new Intent(LoginActivity.this, MenuActivity.class));
                    finish(); // close Login so the Back button won't return here
                    return;
                }
            }

            // No account matched
            tvError.setText("Wrong username or password.");
            tvError.setVisibility(View.VISIBLE);
        });
    }
}