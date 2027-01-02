plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "p.corte"
    compileSdk = 35
    defaultConfig {
        applicationId = "p.corte"
        minSdk = 29
        targetSdk = 34
        versionCode = 10
        versionName = "0.10"
    }
    signingConfigs {
        create("corte") {
            storeFile = rootProject.file("firma.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "corte"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs.getByName("corte") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { implementation("androidx.core:core-ktx:1.13.1") }
