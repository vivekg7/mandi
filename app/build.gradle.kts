import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing credentials, kept out of the repo. Absent on a fresh clone, in which
// case the release build simply comes out unsigned rather than failing.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.crylo.mandi"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.crylo.mandi"
        // Android 12 (API 31): dynamic colour and the splash screen API are platform
        // features from here on, so neither needs a compatibility shim.
        minSdk = 31
        targetSdk = 37
        versionCode = 2
        versionName = "1.1"
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                // minSdk 31 is well past v1's API 24 cutoff, so the JAR signature is
                // dead weight. v3 is what allows the signing key to be rotated later
                // without orphaning existing installs.
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    // Builds the locale config (android:localeConfig) from the values-xx folders, so the
    // system's per-app language setting on Android 13+ lists exactly the translations that
    // ship, and a new language needs no XML list kept by hand. The untranslated folder's
    // language is in src/main/res/resources.properties.
    androidResources { generateLocaleConfig = true }

    // Play would otherwise split the bundle by language and install only the phone's system
    // languages, so on a phone set to English the Hindi strings wouldn't be on the device and
    // the in-app picker would change nothing. It costs about 100 KB per install, nearly all of
    // it AndroidX's own translations; fetching languages on demand would need Play Core.
    bundle { language { enableSplit = false } }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

// LanguagesTest and DigitsTest read the string resources straight from src/main/res, which
// Gradle doesn't otherwise count as a unit-test input: a new language folder would get a
// cached pass from before it existed.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/res").withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // Only the JsonElement tree API is used (no compiler plugin, no reflection), so
    // parsing stays in plain Kotlin that the JVM unit tests exercise directly.
    implementation(libs.kotlinx.serialization.json)
    // The home-screen widget. Its default GlanceTheme already uses the wallpaper colours on
    // Android 12+, so glance-material3 (only needed to map a fixed Compose scheme) is left out.
    implementation(libs.androidx.glance.appwidget)
    // Price alerts and the widget's refresh: a periodic check that survives reboots and waits for a network,
    // without the app keeping a service of its own.
    implementation(libs.androidx.work.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
