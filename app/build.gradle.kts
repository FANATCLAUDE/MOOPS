plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
android {
    namespace = "com.example.pugpet"   // ваш package
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.pugpet"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
}

