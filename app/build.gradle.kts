import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Reads the project-root .env file so the Supabase URL and anon key end up in
// BuildConfig. Falls back to real environment variables when .env is absent.
val env = Properties().apply {
    val file = rootProject.file(".env")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun envValue(key: String): String {
    var value = (env.getProperty(key) ?: System.getenv(key) ?: "").trim()
    // .env files often wrap values in quotes: SUPABASE_URL="https://..."
    if (value.length >= 2 &&
        ((value.startsWith("\"") && value.endsWith("\"")) ||
            (value.startsWith("'") && value.endsWith("'")))) {
        value = value.substring(1, value.length - 1).trim()
    }
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

android {
    namespace = "com.example.coffeeshoppos"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.coffeeshoppos"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"${envValue("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${envValue("SUPABASE_ANON_KEY")}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}