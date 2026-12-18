plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.starnote.quicksearch"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.starnote.quicksearch"
        minSdk = 26
        targetSdk = 32
        versionCode = 1
        versionName = "0.1.0"
    }
}
