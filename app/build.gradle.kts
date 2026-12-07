import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Release signing key, kept out of git. Read from signing/keystore.properties (storeFile is relative
 * to that folder) or, e.g. in CI, from ETUILIJA_KEYSTORE / ETUILIJA_KEYSTORE_PASSWORD /
 * ETUILIJA_KEY_ALIAS / ETUILIJA_KEY_PASSWORD. Without either, release builds fall back to the debug
 * key so a fresh clone still builds; such APKs can't update the published ones.
 */
val signingDir = rootProject.file("signing")
val signingProps = Properties().apply {
    signingDir.resolve("keystore.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
fun signingValue(prop: String, env: String): String? = signingProps.getProperty(prop) ?: System.getenv(env)
val releaseStoreFile = signingValue("storeFile", "ETUILIJA_KEYSTORE")?.let { signingDir.resolve(it) }

android {
    namespace = "fi.jaakkonen.etuilija"
    compileSdk = 35
    buildToolsVersion = "34.0.0"

    defaultConfig {
        applicationId = "fi.jaakkonen.etuilija"
        minSdk = 24
        targetSdk = 35
        versionCode = 12
        versionName = "1.9.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Only the app's own languages: libraries must not mix a third language into the UI.
        // Keep in sync with res/xml/locales_config.xml.
        resourceConfigurations += listOf("en", "fi")
    }

    signingConfigs {
        if (releaseStoreFile?.isFile == true) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = signingValue("storePassword", "ETUILIJA_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "ETUILIJA_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "ETUILIJA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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
    testOptions {
        unitTests {
            isReturnDefaultValues = true
            all {
                it.useJUnitPlatform()
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // QR & Barcode processing (Minimal, zero-bloat pure Java)
    implementation(libs.zxing.core)

    // Optional OCR fallback for screenshots that show the number only as text. The model lives in
    // Google Play services (downloaded on demand), so it adds little to the APK and is skipped on
    // devices without Play services.
    implementation(libs.mlkit.text.recognition)

    testImplementation(libs.junit)
    testImplementation(libs.jqwik)
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.3")

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
