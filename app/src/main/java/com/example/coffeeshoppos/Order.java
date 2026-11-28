package com.example.coffeeshoppos;

import java.util.ArrayList;

/**
 * Order = a finished (paid) transaction.
 * It is created when the cashier taps "Charge" and is shown on the Receipt screen.
 * All orders are also kept in AppData.orders (useful later for Order History / Sales).
 */
public class Order {

    public int number;              // order number, e.g. 42 -> shown as "#0042"
    public String cashier;          // username of who took the order
    public String dateTime;         // when it was paid, e.g. "Nov 15, 2026  10:30 PM"
    public String orderType;        // "Dine-in" or "Take-out"
    public String paymentMethod;    // "Cash", "E-wallet" or "Card"
    public ArrayList<CartItem> items = new ArrayList<>();

    public boolean seniorPwd;       // true if the Senior/PWD discount was applied
    public double subtotal;         // sum of all line totals (VAT already included in menu prices)
    public double vat;              // VAT amount (12%) - or the VAT removed for Senior/PWD
    public double discount;         // Senior/PWD discount amount (0 if none)
    public double total;            // amount the customer pays
    public double cashReceived;     // money given by the customer
    public double change;           // cashReceived - total
}