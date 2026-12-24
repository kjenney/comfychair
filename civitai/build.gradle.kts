// The Civitai tab, as its own module: screen, route, nav bar descriptor, strings and icons live here, so
// upstream (legal-hkr/comfychair) never touches this directory and pulls merge cleanly around it. The app's
// side is two marked hook blocks (MainNavigationBar, MainNavHost) plus the build wiring below. See README.md.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "sh.hnet.comfychair.civitai"
    compileSdk {
        // The app's: Compose 1.13 (BOM 2026.11.01) needs at least 37.1
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 33
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.runtime)
    implementation(libs.navigation.compose)

    // The feed's HTTP and the view model the screen binds to; both already in the shared catalog
    implementation(libs.okhttp)
    implementation(libs.lifecycle.viewmodel.compose)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}