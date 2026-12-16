package com.example.coffeeshoppos;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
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
    // Each user is {username, password, role}. It is an ArrayList so the admin can add/remove staff.
    public static ArrayList<String[]> users = new ArrayList<>();

    // Who is logged in right now
    public static String currentUser = "";
    public static String currentRole = "";

    // ---------- MENU ----------
    // The fixed list of categories (used by the menu chips and the product form dropdown)
    public static final String[] CATEGORIES = {"Hot Coffee", "Iced Coffee", "Non-Coffee", "Pastries"};

    public static ArrayList<Product> products = new ArrayList<>();
    public static int nextProductId = 1;

    // ---------- ORDERS ----------
    public static ArrayList<CartItem> cart = new ArrayList<>(); // the order being made right now
    public static ArrayList<Order> orders = new ArrayList<>();  // all paid orders
    public static Order lastOrder = null;                       // the order shown on the Receipt screen
    public static int nextOrderNumber = 1;

    // ---------- PROMOS (admin-managed discount codes) ----------
    // Each promo is {code, discount_percent}. Admins add/edit/delete these in StaffActivity.
    public static ArrayList<String[]> promos = new ArrayList<>();

    // Adds the starting users and products the first time the app runs (only if the lists are empty)
    public static void loadSampleData() {
        if (users.isEmpty()) {
            users.add(new String[]{"admin", "admin123", "Admin"});
            users.add(new String[]{"cashier01", "1234", "Cashier"});
        }

        if (products.isEmpty()) {
            // The last value is the picture name in res/drawable (e.g. "caffe_latte" -> caffe_latte.jpg).
            // If that picture doesn't exist yet, the coffee cup icon is shown instead.
            products.add(new Product(nextProductId++, "Americano", "Hot Coffee", 110, true, "americano"));
            products.add(new Product(nextProductId++, "Caffè Latte", "Hot Coffee", 140, true, "caffe_latte"));
            products.add(new Product(nextProductId++, "Cappuccino", "Hot Coffee", 140, true, "cappuccino"));
            products.add(new Product(nextProductId++, "Spanish Latte", "Iced Coffee", 150, true, "spanish_latte"));
            products.add(new Product(nextProductId++, "Caramel Macchiato", "Iced Coffee", 160, true, "caramel_macchiato"));
            products.add(new Product(nextProductId++, "Matcha Latte", "Non-Coffee", 155, true, "matcha_latte"));
            products.add(new Product(nextProductId++, "Hot Chocolate", "Non-Coffee", 130, true, "hot_chocolate"));
            products.add(new Product(nextProductId++, "Butter Croissant", "Pastries", 95, true, "butter_croissant"));
            products.add(new Product(nextProductId++, "Chocolate Muffin", "Pastries", 85, true, "chocolate_muffin"));
        }

        // Add sample promos if the list is empty
        if (promos.isEmpty()) {
            promos.add(new String[]{"WELCOME10", "10"});
            promos.add(new String[]{"SUMMER20", "20"});
        }
    }

    // ---------- CART HELPERS ----------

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

    // ---------- REPORT HELPERS (used by the admin screens) ----------

    // Returns midnight (00:00) of a day, in milliseconds.
    // daysAgo = 0 -> today at 00:00, daysAgo = 6 -> 6 days ago at 00:00
    public static long startOfDay(int daysAgo) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        calendar.add(Calendar.DAY_OF_MONTH, -daysAgo);
        return calendar.getTimeInMillis();
    }

    // Returns all PAID (not voided) orders made at or after the given time
    public static ArrayList<Order> paidOrdersSince(long fromTime) {
        ArrayList<Order> result = new ArrayList<>();
        for (Order order : orders) {
            if (!order.voided && order.timestamp >= fromTime) {
                result.add(order);
            }
        }
        return result;
    }

    // Adds up how many of each product were sold in a list of orders, best seller first.
    // We reuse CartItem because it already holds "a product + a quantity".
    public static ArrayList<CartItem> productTotals(ArrayList<Order> orderList) {
        ArrayList<CartItem> totals = new ArrayList<>();
        for (Order order : orderList) {
            for (CartItem item : order.items) {
                // Is this product already in the totals list? Then add to its quantity.
                boolean found = false;
                for (CartItem total : totals) {
                    if (total.product.id == item.product.id) {
                        total.quantity += item.quantity;
                        found = true;
                        break;
                    }
                }
                // First time we see this product: add a new row
                if (!found) {
                    totals.add(new CartItem(item.product, item.quantity));
                }
            }
        }
        // Sort from the highest quantity to the lowest
        totals.sort((a, b) -> b.quantity - a.quantity);
        return totals;
    }

    // ---------- PHOTO HELPER ----------

    // Shows a product's photo in an ImageView.
    // Order of checking: 1) gallery photo  2) picture in res/drawable  3) coffee cup icon
    // iconPaddingDp = space around the cup icon (bigger box -> bigger padding)
    public static void showProductImage(ImageView imageView, String imageUri, String imageName, int iconPaddingDp) {
        Context context = imageView.getContext();
        imageView.setClipToOutline(true); // keeps the photo inside the rounded corners

        // Look for a picture with this name in res/drawable (0 means "not found")
        int drawableId = 0;
        if (imageName != null && !imageName.isEmpty()) {
            drawableId = context.getResources().getIdentifier(imageName, "drawable", context.getPackageName());
        }

        // Try to load a photo: 1) from the web (Supabase), 2) from the gallery, otherwise 3) from res/drawable
        Bitmap photo = null;
        imageView.setTag(null); // forget any photo this box was waiting for before (lists reuse boxes)
        if (imageUri != null && imageUri.startsWith("http")) {
            // A web link: it can't be loaded on the main thread, so use the saved copy if we
            // have one, otherwise download it in the background (the cup icon shows meanwhile)
            photo = photoCache.get(imageUri);
            if (photo == null) {
                imageView.setTag(imageUri);
                downloadPhoto(imageView, imageUri);
            }
        } else if (imageUri != null) {
            photo = loadSmallPhoto(context, imageUri, 0);
        } else if (drawableId != 0) {
            photo = loadSmallPhoto(context, null, drawableId);
        }

        if (photo != null) {
            // Show the photo, filling the box
            imageView.setImageBitmap(photo);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setPadding(0, 0, 0, 0);
            ImageViewCompat.setImageTintList(imageView, null);
        } else {
            // 3) No photo: show the coffee cup icon in dark brown
            int padding = Math.round(iconPaddingDp * context.getResources().getDisplayMetrics().density);
            imageView.setImageResource(R.drawable.ic_cup);
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            imageView.setPadding(padding, padding, padding, padding);
            ImageViewCompat.setImageTintList(imageView,
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.espresso)));
        }
    }

    // Downloads a photo from a web link on a background thread, then shows it in the ImageView.
    private static void downloadPhoto(ImageView imageView, String url) {
        new Thread(() -> {
            try {
                // Download the bytes
                HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream in = connection.getInputStream()) {
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        bytes.write(buffer, 0, read);
                    }
                }
                connection.disconnect();

                // Turn them into a small picture (same shrinking idea as loadSmallPhoto)
                byte[] data = bytes.toByteArray();
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, options);
                int shrink = 1;
                while (options.outWidth / (shrink * 2) >= 600 && options.outHeight / (shrink * 2) >= 600) {
                    shrink *= 2;
                }
                options.inJustDecodeBounds = false;
                options.inSampleSize = shrink;
                Bitmap photo = BitmapFactory.decodeByteArray(data, 0, data.length, options);
                if (photo == null) return;

                // Back on the main thread: remember it and show it
                new Handler(Looper.getMainLooper()).post(() -> {
                    photoCache.put(url, photo);
                    if (url.equals(imageView.getTag())) { // only if this box still wants this photo
                        imageView.setImageBitmap(photo);
                        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        imageView.setPadding(0, 0, 0, 0);
                        ImageViewCompat.setImageTintList(imageView, null);
                    }
                });
            } catch (Exception e) {
                // no internet or the photo is gone: the cup icon just stays
            }
        }).start();
    }

    // Photos we already loaded, so we don't load the same photo again every time a list refreshes.
    // Key = the gallery link or the drawable name, Value = the small picture.
    private static HashMap<String, Bitmap> photoCache = new HashMap<>();

    // Loads a SMALLER copy of a photo (about 600 pixels wide).
    // Why? Phone photos can be 4000+ pixels wide. Showing them at full size uses a lot of memory
    // and can crash the app with "Canvas: trying to draw too large bitmap".
    // Give it EITHER a gallery link (imageUri) OR a drawable id. Returns null if it can't be loaded.
    private static Bitmap loadSmallPhoto(Context context, String imageUri, int drawableId) {
        String key = imageUri != null ? imageUri : "drawable:" + drawableId;
        if (photoCache.containsKey(key)) {
            return photoCache.get(key); // already loaded before
        }

        try {
            // STEP 1: only read the photo's width and height (fast, uses almost no memory)
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            options.inScaled = false; // don't let Android enlarge drawables for the screen density
            decode(context, imageUri, drawableId, options);

            // STEP 2: pick how much to shrink it (1 = full size, 2 = half, 4 = a quarter...)
            int shrink = 1;
            while (options.outWidth / (shrink * 2) >= 600 && options.outHeight / (shrink * 2) >= 600) {
                shrink *= 2;
            }

            // STEP 3: load the photo for real, at the smaller size
            options.inJustDecodeBounds = false;
            options.inSampleSize = shrink;
            Bitmap photo = decode(context, imageUri, drawableId, options);
            if (photo != null) {
                photoCache.put(key, photo);
            }
            return photo;
        } catch (Exception e) {
            return null; // e.g. the gallery photo was deleted -> show the cup icon instead
        }
    }

    // Reads the picture from the gallery link or from res/drawable using the given options
    private static Bitmap decode(Context context, String imageUri, int drawableId,
                                 BitmapFactory.Options options) throws Exception {
        if (imageUri == null) {
            return BitmapFactory.decodeResource(context.getResources(), drawableId, options);
        }
        try (InputStream stream = context.getContentResolver().openInputStream(Uri.parse(imageUri))) {
            return BitmapFactory.decodeStream(stream, null, options);
        }
    }

    // Each category gets its own light background color (shown behind photos and icons)
    public static int categoryColor(String category) {
        if (category.equals("Iced Coffee")) return R.color.latte_light;
        if (category.equals("Non-Coffee")) return R.color.matcha;
        if (category.equals("Pastries")) return R.color.pastry;
        return R.color.latte; // Hot Coffee and anything else
    }

    // ---------- TEXT HELPERS ----------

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