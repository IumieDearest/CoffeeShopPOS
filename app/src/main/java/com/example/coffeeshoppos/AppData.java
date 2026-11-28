package com.example.coffeeshoppos;

import java.util.ArrayList;
import java.util.Locale;

/**
 * AppData = the app's "in-memory database".
 *
 * Everything is stored in static variables, so every screen (Activity)
 * can read and change the same lists while the app is open.
 *
 * NOTE: Because it is only in memory, all data resets when the app is closed.
 */
public class AppData {

    // ---------- USERS ----------
    // Each user is {username, password, role}
    public static final String[][] USERS = {
            {"cashier01", "1234", "Cashier"},
            {"admin", "admin123", "Admin"}
    };

    // Who is logged in right now
    public static String currentUser = "";
    public static String currentRole = "";

    // ---------- MENU ----------
    // The fixed list of categories (used by the menu chips and the Manage Menu dropdown)
    public static final String[] CATEGORIES = {"Hot Coffee", "Iced Coffee", "Non-Coffee", "Pastries"};

    public static ArrayList<Product> products = new ArrayList<>();
    public static int nextProductId = 1;

    // ---------- ORDERS ----------
    public static ArrayList<CartItem> cart = new ArrayList<>(); // the order being made right now
    public static ArrayList<Order> orders = new ArrayList<>();  // all paid orders
    public static Order lastOrder = null;                       // the order shown on the Receipt screen
    public static int nextOrderNumber = 1;

    // Adds sample products the first time the app runs (only if the list is still empty)
    public static void loadSampleProducts() {
        if (!products.isEmpty()) {
            return;
        }
        products.add(new Product(nextProductId++, "Americano", "Hot Coffee", 110, true));
        products.add(new Product(nextProductId++, "Caffè Latte", "Hot Coffee", 140, true));
        products.add(new Product(nextProductId++, "Cappuccino", "Hot Coffee", 140, true));
        products.add(new Product(nextProductId++, "Spanish Latte", "Iced Coffee", 150, true));
        products.add(new Product(nextProductId++, "Caramel Macchiato", "Iced Coffee", 160, true));
        products.add(new Product(nextProductId++, "Matcha Latte", "Non-Coffee", 155, true));
        products.add(new Product(nextProductId++, "Hot Chocolate", "Non-Coffee", 130, true));
        products.add(new Product(nextProductId++, "Butter Croissant", "Pastries", 95, true));
        products.add(new Product(nextProductId++, "Chocolate Muffin", "Pastries", 85, true));
    }

    // Adds a product to the cart.
    // If the product is already in the cart, we just add 1 to its quantity.
    public static void addToCart(Product product) {
        for (CartItem item : cart) {
            if (item.product.id == product.id) {
                item.quantity++;
                return;
            }
        }
        cart.add(new CartItem(product, 1));
    }

    // Total number of pieces in the cart (2 lattes + 1 croissant = 3)
    public static int cartItemCount() {
        int count = 0;
        for (CartItem item : cart) {
            count += item.quantity;
        }
        return count;
    }

    // Sum of all line totals in the cart
    public static double cartSubtotal() {
        double subtotal = 0;
        for (CartItem item : cart) {
            subtotal += item.getLineTotal();
        }
        return subtotal;
    }

    // Formats a number as pesos: 1234.5 -> "₱1,234.50"
    public static String peso(double amount) {
        return "₱" + String.format(Locale.US, "%,.2f", amount);
    }

    // Formats the order number with 4 digits: 42 -> "#0042"
    public static String orderNumberText(int number) {
        return "#" + String.format(Locale.US, "%04d", number);
    }

    public static boolean isAdmin() {
        return currentRole.equals("Admin");
    }
}