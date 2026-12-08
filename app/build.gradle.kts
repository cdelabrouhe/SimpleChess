import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.echecs.deuxjoueurs"
    // 36 : la bibliothèque Stockfish est compilée avec ce niveau d'API.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.echecs.deuxjoueurs"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")

    // IA : moteur Stockfish embarqué (licence GPLv3, usage personnel). La variante "lite" ne
    // contient que le petit réseau NNUE ; pour la force maximale, remplacer par
    // "fr.axl-lvy:stockfish-multiplatform:0.1.0" (APK nettement plus gros).
    implementation("fr.axl-lvy:stockfish-multiplatform-lite:0.1.0")

    testImplementation("junit:junit:4.13.2")
}
