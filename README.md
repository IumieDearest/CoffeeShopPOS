# ☕ Coffee Shop POS

A simple Point of Sale (POS) Android app for a coffee shop, built with **Android Studio** using **Java** and **XML**.
The cashier can browse the menu, build an order, and see the total, all from a phone.

> Course project — made for learning purposes.

---

## Features

- Browse the coffee shop menu by category
- Add / remove items from the current order
- Automatic computation of the order total
- Simple and clean phone-friendly UI (portrait mode)
<!-- Add more: discounts, receipt screen, order history, etc. -->

## Tech Stack

| Part | Details |
|------|---------|
| Language | Java |
| UI | XML layouts |
| IDE | Android Studio |
| Data storage | Supabase (PostgreSQL) with an in-memory fallback |
| Orientation | Phone only, portrait |

> **Note:** When Supabase is configured (see below), accounts, menu changes and orders are saved online. If `.env` is not filled in, the app falls back to the in-memory sample data, which resets when the app is closed.

## Supabase setup

1. Create a project at [supabase.com](https://supabase.com).
2. Open **SQL Editor** in the Supabase dashboard, paste [`supabase/schema.sql`](supabase/schema.sql) and press **Run**. This creates the `app_users`, `products`, `orders` and `order_items` tables and the starting accounts/drinks.
3. Copy the **Project URL** and the **anon public** key from **Project Settings → API** into a `.env` file in the project root (copy `.env.example` and fill it in):
   ```
   SUPABASE_URL=https://your-project-ref.supabase.co
   SUPABASE_ANON_KEY=your-anon-public-key
   ```
4. Sync Gradle and run the app. The credentials are read from `.env` at build time and exposed as `BuildConfig.SUPABASE_URL` / `BuildConfig.SUPABASE_ANON_KEY` (see `app/build.gradle.kts`).

`.env` is git-ignored, so your keys are never committed. The app talks to Supabase's REST API directly through `SupabaseClient.java` (no extra library), and `SupabaseSync.java` keeps the screens' data in step with the database in the background.

## Screenshots

<!-- Put your images in a "screenshots" folder, then link them like this: -->
<!-- ![Main Screen](screenshots/main.png) -->

## Getting Started

### Requirements
- Android Studio (latest stable version)
- JDK 21 (Android Studio's bundled JDK is suitable)
- Android SDK installed through Android Studio
- An emulator or a physical Android phone

### Run the project
1. Clone the repository:
   ```bash
   git clone https://github.com/IumieDearest/CoffeeShopPOS.git
   ```
2. Open **Android Studio** → **File > Open** → select the `CoffeeShopPOS` folder.
3. Wait for **Gradle sync** to finish.
4. Click **Run ▶** and choose your emulator or phone.

## Project Structure

```
CoffeeShopPOS/
├── app/
│   └── src/main/
│       ├── java/...        # Java classes (activities, models, adapters)
│       └── res/layout/     # XML screen layouts
├── supabase/schema.sql     # Database tables, access rules and seed data
├── .env.example            # Copy to .env and add your Supabase keys
├── screenshots/            # App screenshots for this README
└── README.md
```
<!-- Adjust the folders above to match your actual project. -->

## How to Use

1. Open the app.
2. Tap a menu item to add it to the order.
3. Review the order and total.
<!-- Describe your checkout / clear order step -->

## Author

**Anna Mae Regis** — [@IumieDearest](https://github.com/IumieDearest)

<!-- Optional: add your course name, school, and instructor. -->