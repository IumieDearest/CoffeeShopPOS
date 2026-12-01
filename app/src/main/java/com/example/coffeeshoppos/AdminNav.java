package com.example.coffeeshoppos;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * AdminNav = the bottom tab bar on the admin screens (Home, Menu, Orders, Sales, Staff).
 *
 * All 5 admin screens call AdminNav.setup(...) so we don't repeat this code 5 times.
 *
 * How the screens are stacked:
 *   - The Dashboard (Home) always stays open underneath.
 *   - Tapping another tab opens that screen on top of the Dashboard.
 *   - Tapping Home (or the phone's Back button) closes the current tab and shows the Dashboard again.
 */
public class AdminNav {

    public static void setup(Activity activity, BottomNavigationView nav, int currentTabId) {
        // Highlight the tab of the screen we are on
        nav.setSelectedItemId(currentTabId);

        nav.setOnItemSelectedListener(item -> {
            int tabId = item.getItemId();

            // Already on this tab: do nothing
            if (tabId == currentTabId) {
                return true;
            }

            // Home: just close this screen, the Dashboard is underneath
            if (tabId == R.id.nav_home) {
                activity.finish();
                return true;
            }

            // Find which screen belongs to the tapped tab
            Class<?> target = AdminDashboardActivity.class;
            if (tabId == R.id.nav_menu) target = ManageMenuActivity.class;
            if (tabId == R.id.nav_orders) target = OrderHistoryActivity.class;
            if (tabId == R.id.nav_sales) target = SalesReportActivity.class;
            if (tabId == R.id.nav_staff) target = StaffActivity.class;

            Intent intent = new Intent(activity, target);
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION); // switch tabs without a sliding animation
            activity.startActivity(intent);

            // If we are not on the Dashboard, close this tab so tabs don't pile up
            if (currentTabId != R.id.nav_home) {
                activity.finish();
            }
            return true;
        });
    }
}