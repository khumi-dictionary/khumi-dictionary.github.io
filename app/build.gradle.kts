plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The shared (community) dictionary needs Firebase. When app/google-services.json
// is present the app connects to Firestore; without it the app still builds and
// runs in offline mode, saving words only on the phone.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "org.khumi.dictionary"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.khumi.dictionary"
        minSdk = 26
        targetSdk = 35
        versionCode = 132
        versionName = "1.3.2"
    }

    // One fixed signing key, so every new APK installs over the old one (Android refuses
    // updates signed with a different key). The key file is locked with a password that
    // is kept as the GitHub secret KEYSTORE_PASSWORD; without it builds fall back to a
    // throw-away debug key.
    val keystorePassword: String? = System.getenv("KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (keystorePassword != null) {
            create("khumi") {
                storeFile = file("khumi-release.jks")
                storePassword = keystorePassword
                keyAlias = "khumi"
                keyPassword = keystorePassword
            }
        }
    }

    // Comic Stories: the website's text and pictures (docs/comics) go into the app too.
    sourceSets { getByName("main") { assets.srcDir("../docs/comics") } }

    buildTypes {
        debug {
            if (keystorePassword != null) signingConfig = signingConfigs.getByName("khumi")
        }
        release {
            isMinifyEnabled = false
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
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")

    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    implementation(platform("com.google.firebase:firebase-bom:33.14.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")
}
