plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Numero di versione: su GitHub Actions cresce a ogni compilazione, così ogni APK nuovo si installa sopra il vecchio
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

// Chiave di firma fissa (dai secret di GitHub): con la stessa chiave Android permette di aggiornare l'app
val keystorePath: String? = System.getenv("ISESU_KEYSTORE")

android {
    namespace = "it.zimu96.ess"
    compileSdk = 35

    defaultConfig {
        applicationId = "it.zimu96.ess"
        minSdk = 29
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
    }

    signingConfigs {
        create("fissa") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ISESU_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ISESU_KEY_ALIAS") ?: "isesu"
                keyPassword = System.getenv("ISESU_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePath != null) {
                signingConfig = signingConfigs.getByName("fissa")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
}
