package com.example.coffeeshoppos;

/**
 * Product = one item on the coffee shop menu (a drink or a pastry).
 * This is a simple "model" class: it only holds data, no screen logic.
 */
public class Product {

    public int id;            // unique number so we can tell products apart
    public String name;       // e.g. "Caffè Latte"
    public String category;   // e.g. "Hot Coffee" (must match one of AppData.CATEGORIES)
    public double price;      // price in pesos, e.g. 140.00
    public boolean available; // false = hidden from the cashier's menu

    // PHOTO (two possible sources):
    // imageName = name of a picture inside res/drawable, e.g. "caffe_latte" for caffe_latte.jpg
    // imageUri  = a photo the admin picked from the phone's gallery (null if none)
    // If both are empty, the app shows the coffee cup icon instead.
    public String imageName;
    public String imageUri = null;

    // Constructor: lets us create a product in one line
    public Product(int id, String name, String category, double price, boolean available, String imageName) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.available = available;
        this.imageName = imageName;
    }
}