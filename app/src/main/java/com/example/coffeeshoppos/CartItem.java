package com.example.coffeeshoppos;

/**
 * CartItem = one line in the current order.
 * Example: "Caffè Latte  x2  = ₱280.00"
 */
public class CartItem {

    public Product product; // which product was ordered
    public int quantity;    // how many of it

    public CartItem(Product product, int quantity) {
        this.product = product;
        this.quantity = quantity;
    }

    // Line total = price of one item multiplied by how many were ordered
    public double getLineTotal() {
        return product.price * quantity;
    }
}