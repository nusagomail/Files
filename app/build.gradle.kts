plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// Versi aplikasi dari CI (nomor run GitHub Actions); di lokal 1.
val nomorBuild = (System.getenv("NOMOR_BUILD") ?: "1").toInt()

android {
    namespace = "id.nusago.storage"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "id.nusago.storage"
        minSdk = 30 // Android 11: izin "akses semua file"
        targetSdk = 36
        versionCode = nomorBuild
        versionName = "1.0.$nomorBuild"
    }

    // Kunci tanda tangan tetap dari secret GitHub (lihat docs/infrastruktur.md).
    val kunci = System.getenv("KUNCI_FILE")
    signingConfigs {
        if (kunci != null) {
            create("rilis") {
                storeFile = file(kunci)
                storePassword = System.getenv("KUNCI_SANDI")
                keyAlias = System.getenv("KUNCI_ALIAS")
                keyPassword = System.getenv("KUNCI_SANDI")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (kunci != null) signingConfigs.getByName("rilis") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    // Pemutar video dan audio di dalam aplikasi (tanpa internet: hanya file di HP).
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
    // Screenshot layar tanpa emulator (Robolectric + Roborazzi): ./gradlew recordRoborazziDebug
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.82.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.82.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
