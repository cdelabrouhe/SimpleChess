import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Adresse du relais du mode en ligne (voir server/README.md et gradle.properties).
val relayUrl = providers.gradleProperty("simplechess.relayUrl").getOrElse("")
val relayUrlDebug = providers.gradleProperty("simplechess.relayUrl.debug").getOrElse(relayUrl)

android {
    namespace = "com.simplechess"
    // 36 : la bibliothèque Stockfish est compilée avec ce niveau d'API.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.simplechess"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            buildConfigField("String", "RELAY_URL", "\"$relayUrlDebug\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "RELAY_URL", "\"$relayUrl\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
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

    // Mode en ligne : connexion WebSocket au relais (licence Apache 2.0, compatible GPLv3).
    // Les versions suivantes exigent un compileSdk plus récent que 36.
    implementation("com.squareup.okhttp3:okhttp:5.4.0")

    testImplementation("junit:junit:4.13.2")
    // Le org.json d'android.jar n'est qu'une coquille vide dans les tests JVM.
    testImplementation("org.json:json:20251224")
}
