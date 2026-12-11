plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
android {
    namespace 'com.example.pugpet'
    compileSdk 34

    defaultConfig {
        applicationId "com.example.pugpet"
        minSdk 24
        targetSdk 34
        versionCode 1
        versionName "1.0"
    }
}
