package com.example.coffeeshoppos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * SupabaseSync = keeps AppData in step with the Supabase database.
 *
 * Every call does its network work on a background thread, so a screen can
 * call these methods directly without freezing. Read methods
 * (pull users / products / orders) come back through a Callback on the main
 * thread; write methods just log an error if the phone is offline.
 *
 * If Supabase is not configured in .env, all methods quietly do nothing and
 * the app keeps working with the in-memory lists, exactly like before.
 */
public final class SupabaseSync {

    private static final String TAG = "SupabaseSync";

    // One shared thread, so requests reach Supabase in the order they were made.
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** error == null means everything went well. */
    public interface Callback {
        void onFinished(String error);
    }

    private interface Task {
        void run() throws Exception;
    }

    private SupabaseSync() {
    }

    // ============================================================
    //  READING (Supabase -> AppData)
    // ============================================================

    /**
     * Loads users, products and orders from Supabase and puts them into AppData.
     *
     * The very first time, the database is empty: the sample accounts and drinks
     * that AppData.loadSampleData() created on the phone are uploaded instead.
     *
     * Call this once at login. Do not clear the cart here: AppData.cart holds
     * the order the cashier is building right now.
     */
    public static void pullAll(Callback callback) {
        if (!SupabaseClient.isConfigured()) {
            notify(callback, "Supabase is not configured (check .env)");
            return;
        }

        POOL.execute(() -> {
            String error = null;
            try {
                ArrayList<String[]> users = SupabaseClient.fetchUsers();
                ArrayList<Product> products = SupabaseClient.fetchProducts();
                ArrayList<Order> orders = SupabaseClient.fetchOrders();

                // Promo codes are loaded separately: if the "promos" table is missing
                // (schema.sql not re-run yet), we just keep the promos already on the phone.
                ArrayList<String[]> loadedPromos = null;
                try {
                    loadedPromos = SupabaseClient.fetchPromos();
                } catch (Exception e) {
                    Log.w(TAG, "Could not load promo codes: " + e.getMessage());
                }
                final ArrayList<String[]> freshPromos = loadedPromos;

                // First run against an empty database: upload the local sample data.
                if (users.isEmpty()) {
                    for (String[] user : AppData.users) {
                        SupabaseClient.upsertUser(user[0], user[1], user[2]);
                    }
                    users = new ArrayList<>(AppData.users);
                }
                if (products.isEmpty()) {
                    for (Product product : AppData.products) {
                        SupabaseClient.upsertProduct(product);
                    }
                    products = new ArrayList<>(AppData.products);
                }

                final ArrayList<String[]> freshUsers = users;
                final ArrayList<Product> freshProducts = products;
                final ArrayList<Order> freshOrders = orders;

                // Apply on the main thread, because the screens read these lists there.
                MAIN.post(() -> {
                    AppData.users = freshUsers;
                    AppData.products = freshProducts;
                    AppData.orders = freshOrders;
                    if (freshPromos != null) {
                        AppData.promos = freshPromos;
                    }

                    // Continue numbering after the highest id/number already in the database.
                    int maxProductId = 0;
                    for (Product product : freshProducts) {
                        maxProductId = Math.max(maxProductId, product.id);
                    }
                    AppData.nextProductId = maxProductId + 1;

                    int maxOrderNumber = 0;
                    for (Order order : freshOrders) {
                        maxOrderNumber = Math.max(maxOrderNumber, order.number);
                    }
                    AppData.nextOrderNumber = maxOrderNumber + 1;

                    notify(callback, null);
                });
            } catch (Exception e) {
                error = e.getMessage();
                Log.e(TAG, "Could not pull data from Supabase: " + error, e);
                notify(callback, error);
            }
        });
    }

    // ============================================================
    //  WRITING (AppData -> Supabase)
    // ============================================================

    /** Saves a new staff account (or an edited password/role). */
    public static void pushUser(String username, String password, String role) {
        run("save staff account", () -> SupabaseClient.upsertUser(username, password, role));
    }

    /** Removes a staff account from the database. */
    public static void removeUser(String username) {
        run("remove staff account", () -> SupabaseClient.deleteUser(username));
    }

    /** Saves a new or edited product. */
    public static void pushProduct(Product product) {
        run("save product", () -> SupabaseClient.upsertProduct(product));
    }

    /**
     * Saves a product AND its new gallery photo.
     * 1) shrinks the photo, 2) uploads it to Supabase Storage, 3) saves the product
     * with the photo's web link, so every phone can show it.
     * If the upload fails, the product is still saved (without the new photo).
     */
    public static void pushProductWithPhoto(Context context, Product product, String photoUri) {
        Context appContext = context.getApplicationContext();
        run("save product " + product.name + " with photo", () -> {
            try {
                byte[] jpeg = makeSmallJpeg(appContext, photoUri);
                String fileName = "product-" + product.id + "-" + System.currentTimeMillis() + ".jpg";
                product.imageUri = SupabaseClient.uploadPhoto(jpeg, fileName); // now a https:// link
            } catch (Exception e) {
                Log.e(TAG, "Photo upload failed: " + e.getMessage(), e);
            }
            SupabaseClient.upsertProduct(product);
        });
    }

    // Reads the picked photo and returns it as a smaller JPEG (max about 800 pixels, quality 80)
    // so the upload is quick and does not use up the free storage.
    private static byte[] makeSmallJpeg(Context context, String photoUri) throws Exception {
        // STEP 1: read only the width and height
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(Uri.parse(photoUri))) {
            BitmapFactory.decodeStream(in, null, options);
        }

        // STEP 2: choose how much to shrink it, then load it for real
        int shrink = 1;
        while (options.outWidth / (shrink * 2) >= 800 && options.outHeight / (shrink * 2) >= 800) {
            shrink *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = shrink;
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(Uri.parse(photoUri))) {
            bitmap = BitmapFactory.decodeStream(in, null, options);
        }
        if (bitmap == null) {
            throw new Exception("Could not read the photo");
        }

        // STEP 3: save it as a JPEG
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out);
        return out.toByteArray();
    }

    /** Removes a product from the database. */
    public static void removeProduct(int productId) {
        run("remove product", () -> SupabaseClient.deleteProduct(productId));
    }

    /** Saves a promo code and its discount % to Supabase. */
    public static void pushPromo(String code, String discount) {
        run("save promo " + code, () -> SupabaseClient.upsertPromo(code, discount));
    }

    /** Removes a promo code from Supabase. */
    public static void removePromo(String code) {
        run("remove promo " + code, () -> SupabaseClient.deletePromo(code));
    }

    /** Saves a paid order and its lines. */
    public static void pushOrder(Order order) {
        run("save order #" + order.number, () -> SupabaseClient.saveOrder(order));
    }

    /** Saves an order again after it was voided (the "voided" flag is updated). */
    public static void pushVoidedOrder(Order order) {
        run("void order #" + order.number, () -> SupabaseClient.saveOrder(order));
    }

    // ============================================================
    //  HELPERS
    // ============================================================

    private static void run(String what, Task task) {
        if (!SupabaseClient.isConfigured()) {
            return; // no Supabase: keep working in memory only
        }
        POOL.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                Log.e(TAG, "Could not " + what + ": " + e.getMessage(), e);
            }
        });
    }

    private static void notify(Callback callback, String error) {
        if (callback != null) {
            MAIN.post(() -> callback.onFinished(error));
        }
    }
}