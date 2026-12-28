import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// BKK FUTÁR API key, read from bkk.apiKey in local.properties (not under version control). Without it the key is
// empty and has to be entered in the app's settings.
val bkkKey: String = Properties().run {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    getProperty("bkk.apiKey", "").trim()
}

// Release signing configuration, read from keystore.properties (not under version control). Without it release
// builds are signed with the debug key.
val signing: Properties? = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }

android {
    namespace = "app.ontime"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.vasste88.ontime" // the code keeps the package app.ontime
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.1"
        buildConfigField("String", "BKK_KEY", "\"$bkkKey\"")
        // Address of an updated line list (assets/lines.json); empty disables the check
        buildConfigField("String", "LINES_URL", "\"${providers.gradleProperty("ontime.linesUrl").getOrElse("").trim()}\"")
    }

    // Two versions from the same source:
    // - play: for Google Play, with foreground location only
    // - full: distributed as an APK, with optional background location (src/full) and its own application ID
    flavorDimensions += "version"
    productFlavors {
        create("play") {
            dimension = "version"
            isDefault = true
            buildConfigField("boolean", "BACKGROUND_LOCATION", "false")
        }
        create("full") {
            dimension = "version"
            applicationIdSuffix = ".full"
            versionNameSuffix = "-full"
            buildConfigField("boolean", "BACKGROUND_LOCATION", "true")
        }
    }

    signingConfigs {
        if (signing != null) create("release") {
            storeFile = rootProject.file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Non-debuggable builds run Compose considerably faster
            signingConfig = signingConfigs.getByName(if (signing != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    bundle {
        // The language is chosen in the app, so Google Play has to deliver both
        language { enableSplit = false }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Drag-and-drop reordering of cards
    implementation("sh.calvin.reorderable:reorderable:2.4.3")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
}
