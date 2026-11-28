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

    // Constructor: lets us create a product in one line
    public Product(int id, String name, String category, double price, boolean available) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.available = available;
    }
}