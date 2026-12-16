package com.example.coffeeshoppos;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * SupabaseClient = the app's connection to the Supabase database.
 *
 * The app talks to Supabase's REST API (PostgREST) directly with plain
 * HttpURLConnection, so no extra library is needed. The project URL and the
 * public "anon" key come from the .env file through BuildConfig
 * (see app/build.gradle.kts).
 *
 * IMPORTANT: every method here does network work, so call them from a
 * background thread - never from the main/UI thread. SupabaseSync already
 * does that for you; prefer using SupabaseSync from the screens.
 *
 * Table names match supabase/schema.sql:
 *   app_users, products, orders, order_items, promos
 */
public final class SupabaseClient {

    private static final int TIMEOUT_MS = 15000;

    private SupabaseClient() {
        // only static helpers
    }

    /** true when .env has been filled in with a real project URL + anon key */
    public static boolean isConfigured() {
        String url = BuildConfig.SUPABASE_URL;
        String key = BuildConfig.SUPABASE_ANON_KEY;
        return url.startsWith("https://")
                && !url.contains("YOUR-PROJECT")
                && !key.isEmpty()
                && !key.contains("YOUR-ANON");
    }

    // ============================================================
    //  READING FROM SUPABASE
    // ============================================================

    /** Loads all staff accounts as {username, password, role} rows. */
    public static ArrayList<String[]> fetchUsers() throws IOException {
        JSONArray rows = requestArray("GET",
                "app_users?select=username,password,role&order=username.asc", null, null);

        ArrayList<String[]> users = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            users.add(new String[]{
                    row.optString("username"),
                    row.optString("password"),
                    row.optString("role", "Cashier")
            });
        }
        return users;
    }

    /** Loads the whole menu. */
    public static ArrayList<Product> fetchProducts() throws IOException {
        JSONArray rows = requestArray("GET",
                "products?select=id,name,category,price,available,image_name,image_uri&order=id.asc", null, null);

        ArrayList<Product> products = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;

            Product product = new Product(
                    row.optInt("id"),
                    row.optString("name"),
                    row.optString("category"),
                    row.optDouble("price"),
                    row.optBoolean("available", true),
                    row.optString("image_name", ""));
            product.imageUri = row.isNull("image_uri") ? null : row.optString("image_uri");
            products.add(product);
        }
        return products;
    }

    /** Loads all promo codes as {code, discount_percent} rows. */
    public static ArrayList<String[]> fetchPromos() throws IOException {
        JSONArray rows = requestArray("GET",
                "promos?select=code,discount_percent&order=code.asc", null, null);

        ArrayList<String[]> promos = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            promos.add(new String[]{
                    row.optString("code"),
                    String.valueOf(row.optInt("discount_percent"))
            });
        }
        return promos;
    }

    /**
     * Loads all orders together with their lines.
     * "order_items(...)" makes PostgREST return the lines nested inside each order.
     */
    public static ArrayList<Order> fetchOrders() throws IOException {
        JSONArray rows = requestArray("GET",
                "orders?select=number,cashier,ordered_at_ms,date_time,order_type,payment_method,"
                        + "senior_pwd,subtotal,vat,discount,promo_code,promo_discount,total,cash_received,change_due,voided,"
                        + "order_items(product_id,product_name,unit_price,quantity)"
                        + "&order=number.asc", null, null);

        ArrayList<Order> orders = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;

            Order order = new Order();
            order.number = row.optInt("number");
            order.cashier = row.optString("cashier", "");
            order.timestamp = row.optLong("ordered_at_ms");
            order.dateTime = row.optString("date_time");
            order.orderType = row.optString("order_type");
            order.paymentMethod = row.optString("payment_method");
            order.seniorPwd = row.optBoolean("senior_pwd", false);
            order.subtotal = row.optDouble("subtotal");
            order.vat = row.optDouble("vat");
            order.discount = row.optDouble("discount");
            order.promoCode = row.isNull("promo_code") ? null : row.optString("promo_code");
            order.promoDiscount = row.optDouble("promo_discount", 0);
            order.total = row.optDouble("total");
            order.cashReceived = row.optDouble("cash_received");
            order.change = row.optDouble("change_due");
            order.voided = row.optBoolean("voided", false);

            JSONArray items = row.optJSONArray("order_items");
            if (items != null) {
                for (int j = 0; j < items.length(); j++) {
                    JSONObject line = items.optJSONObject(j);
                    if (line == null) continue;

                    // The product is rebuilt from the values saved on the receipt line,
                    // so a deleted product still shows the right name and price.
                    Product product = new Product(
                            line.optInt("product_id"),
                            line.optString("product_name"),
                            "",
                            line.optDouble("unit_price"),
                            true,
                            "");
                    order.items.add(new CartItem(product, line.optInt("quantity")));
                }
            }
            orders.add(order);
        }
        return orders;
    }

    // ============================================================
    //  WRITING TO SUPABASE
    // ============================================================

    /** Adds a new account, or updates the password/role of an existing one. */
    public static void upsertUser(String username, String password, String role) throws IOException {
        try {
            JSONObject row = new JSONObject();
            row.put("username", username);
            row.put("password", password);
            row.put("role", role);
            request("POST", "app_users?on_conflict=username", row.toString(), MERGE_DUPLICATES);
        } catch (JSONException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    public static void deleteUser(String username) throws IOException {
        request("DELETE", "app_users?username=eq." + encode(username), null, null);
    }

    /** Adds a product, or updates it if a product with the same id exists. */
    public static void upsertProduct(Product product) throws IOException {
        try {
            JSONObject row = new JSONObject();
            row.put("id", product.id);
            row.put("name", product.name);
            row.put("category", product.category);
            row.put("price", product.price);
            row.put("available", product.available);
            row.put("image_name", product.imageName == null ? "" : product.imageName);
            // Only a web link (https://...) is saved. A link like content://... only works on the
            // phone that picked the photo, so it is left out (the old value in the database stays).
            if (product.imageUri != null && product.imageUri.startsWith("http")) {
                row.put("image_uri", product.imageUri);
            }
            request("POST", "products?on_conflict=id", row.toString(), MERGE_DUPLICATES);
        } catch (JSONException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    /**
     * Uploads one photo (already a small JPEG) to the Storage bucket "product-photos"
     * and returns the public web link that anyone can open.
     */
    public static String uploadPhoto(byte[] jpegBytes, String fileName) throws IOException {
        String base = BuildConfig.SUPABASE_URL.trim();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(
                base + "/storage/v1/object/product-photos/" + encode(fileName)).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY);
        connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.SUPABASE_ANON_KEY);
        connection.setRequestProperty("Content-Type", "image/jpeg");
        connection.setRequestProperty("x-upsert", "true"); // replace if the same name exists
        connection.setDoOutput(true);
        try (OutputStream out = connection.getOutputStream()) {
            out.write(jpegBytes);
        }

        int status = connection.getResponseCode();
        String text = readAll(status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream());
        connection.disconnect();
        if (status < 200 || status >= 300) {
            throw new IOException("Photo upload failed (" + status + "): " + text);
        }

        // The bucket is public, so the photo can be opened with this link
        return base + "/storage/v1/object/public/product-photos/" + encode(fileName);
    }

    public static void deleteProduct(int id) throws IOException {
        request("DELETE", "products?id=eq." + id, null, null);
    }

    /** Adds a promo code and discount %, or updates it if the code already exists. */
    public static void upsertPromo(String code, String discount) throws IOException {
        try {
            JSONObject row = new JSONObject();
            row.put("code", code);
            row.put("discount_percent", Integer.parseInt(discount));
            request("POST", "promos?on_conflict=code", row.toString(), MERGE_DUPLICATES);
        } catch (JSONException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    /** Removes a promo code from the promos table (orders that used it are NOT touched). */
    public static void deletePromo(String code) throws IOException {
        request("DELETE", "promos?code=eq." + encode(code), null, null);
    }

    /**
     * Saves one paid order and its lines.
     * The order row is upserted (so re-saving a voided order works), and the
     * lines are replaced, which also makes a retry safe.
     */
    public static void saveOrder(Order order) throws IOException {
        try {
            JSONObject row = new JSONObject();
            row.put("number", order.number);
            row.put("cashier", order.cashier == null ? JSONObject.NULL : order.cashier);
            row.put("ordered_at_ms", order.timestamp);
            row.put("date_time", order.dateTime);
            row.put("order_type", order.orderType);
            row.put("payment_method", order.paymentMethod);
            row.put("senior_pwd", order.seniorPwd);
            row.put("subtotal", order.subtotal);
            row.put("vat", order.vat);
            row.put("discount", order.discount);
            row.put("promo_code", order.promoCode == null ? JSONObject.NULL : order.promoCode);
            row.put("promo_discount", order.promoDiscount);
            row.put("total", order.total);
            row.put("cash_received", order.cashReceived);
            row.put("change_due", order.change);
            row.put("voided", order.voided);
            request("POST", "orders?on_conflict=number", row.toString(), MERGE_DUPLICATES);

            // Replace the lines for this order
            request("DELETE", "order_items?order_number=eq." + order.number, null, null);

            JSONArray lines = new JSONArray();
            for (CartItem item : order.items) {
                JSONObject line = new JSONObject();
                line.put("order_number", order.number);
                line.put("product_id", item.product.id);
                line.put("product_name", item.product.name);
                line.put("unit_price", item.product.price);
                line.put("quantity", item.quantity);
                lines.put(line);
            }
            if (lines.length() > 0) {
                request("POST", "order_items", lines.toString(), MINIMAL_RETURN);
            }
        } catch (JSONException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    // ============================================================
    //  LOW-LEVEL HTTP HELPERS
    // ============================================================

    private static final String MERGE_DUPLICATES = "resolution=merge-duplicates,return=minimal";
    private static final String MINIMAL_RETURN = "return=minimal";

    private static JSONArray requestArray(String method, String pathAndQuery,
                                          String body, String prefer) throws IOException {
        String text = request(method, pathAndQuery, body, prefer);
        try {
            return text.isEmpty() ? new JSONArray() : new JSONArray(text);
        } catch (JSONException e) {
            throw new IOException("Unexpected response from Supabase: " + text, e);
        }
    }

    /** Sends one request to PostgREST. Returns the response body ("" if empty). */
    private static String request(String method, String pathAndQuery,
                                  String body, String prefer) throws IOException {
        String base = BuildConfig.SUPABASE_URL.trim();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(base + "/rest/v1/" + pathAndQuery).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY);
        connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.SUPABASE_ANON_KEY);
        connection.setRequestProperty("Accept", "application/json");
        if (prefer != null) {
            connection.setRequestProperty("Prefer", prefer);
        }

        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }

        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream()
                : connection.getErrorStream();
        String text = readAll(stream);
        connection.disconnect();

        if (status < 200 || status >= 300) {
            throw new IOException("Supabase request failed (" + status + "): " + text);
        }
        return text;
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String encode(String value) throws IOException {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IOException(e.getMessage(), e);
        }
    }
}