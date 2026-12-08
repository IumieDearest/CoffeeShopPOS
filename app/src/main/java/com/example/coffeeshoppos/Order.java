package com.example.coffeeshoppos;

import java.util.ArrayList;

/**
 * Order = a finished (paid) transaction.
 * It is created when the cashier taps "Charge" and is shown on the Receipt screen.
 * All orders are kept in AppData.orders, which the admin uses for
 * the Dashboard, Order History and Sales Report.
 */
public class Order {

    public int number;              // order number, e.g. 42 -> shown as "#0042"
    public String cashier;          // username of who took the order
    public long timestamp;          // when it was paid, in milliseconds (used to filter Today / 7 days)
    public String dateTime;         // the same time as readable text, e.g. "Nov 15, 2026  10:30 PM"
    public String orderType;        // "Dine-in" or "Take-out"
    public String paymentMethod;    // "Cash", "E-wallet" or "Card"
    public ArrayList<CartItem> items = new ArrayList<>();

    public boolean seniorPwd;       // true if the Senior/PWD discount was applied
    public double subtotal;         // sum of all line totals (VAT already included in menu prices)
    public double vat;              // VAT amount (12%) - or the VAT removed for Senior/PWD
    public double discount;         // Senior/PWD discount amount (0 if none)
    public String promoCode;        // promo code used on this order, e.g. "SUMMER20" (null if none)
    public double promoDiscount;    // peso amount taken off by the promo code (0 if none)
    public double total;            // amount the customer pays
    public double cashReceived;     // money given by the customer
    public double change;           // cashReceived - total
    public String ewalletReference;  // E-wallet transaction reference (optional)
    public String cardLast4;         // Card last 4 digits for receipt reference (optional)

    public boolean voided = false;  // true if the admin cancelled this order (not counted in sales)

    // Total number of pieces in this order (2 lattes + 1 croissant = 3)
    public int itemCount() {
        int count = 0;
        for (CartItem item : items) {
            count += item.quantity;
        }
        return count;
    }
}