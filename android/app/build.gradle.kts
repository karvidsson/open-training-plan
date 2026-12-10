import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// One place for the version; scripts/release.sh rewrites it.
val versionProps = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }

android {
    namespace = "app.opentraining"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.opentraining"
        minSdk = 26
        targetSdk = 36
        versionCode = versionProps.getProperty("versionCode").toInt()
        versionName = versionProps.getProperty("versionName")
    }

    // direct: GitHub Releases builds that can update themselves (src/direct).
    // play: Play Store builds; no updater code and no INTERNET permission (src/play).
    flavorDimensions += "dist"
    productFlavors {
        create("direct") { dimension = "dist" }
        create("play") { dimension = "dist" }
    }

    // Release signing comes from the environment; the keystore is never in this repo.
    // OT_KEYSTORE=/path/to/keystore OT_KEYSTORE_PASSWORD=... [OT_KEY_ALIAS=...]
    val store = System.getenv("OT_KEYSTORE")
    if (store != null) {
        signingConfigs.create("release") {
            storeFile = file(store)
            storePassword = System.getenv("OT_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("OT_KEY_ALIAS") ?: "opentraining"
            keyPassword = System.getenv("OT_KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (store != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    // The protocol files (prompts, examples, catalogue, schema) ship inside the app
    // straight from ../../spec, so the app and the published spec never drift apart.
    sourceSets["main"].assets.srcDirs("src/main/assets", "../../spec")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric runs the Room migration tests on the JVM; they need the exported schemas.
        unitTests.isIncludeAndroidResources = true
    }
    // Debug builds only: the release APK does not carry them.
    sourceSets["debug"].assets.srcDirs("$projectDir/schemas")
    // Unit tests read the same catalogue from the classpath (Catalogue.default).
    sourceSets["test"].resources.srcDirs("../../spec")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    val room = "2.7.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    // Renders the exercise illustrations (spec/illustrations/*.svg). No network, no other dependencies.
    implementation("com.caverock:androidsvg-aar:1.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.room:room-testing:$room")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
}
