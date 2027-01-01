plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "dev.liferpg.pilot"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.liferpg.block.python.focus"
        minSdk = 26
        targetSdk = 34
        versionCode = 37
        versionName = "0.4.10"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
