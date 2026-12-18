// Debug-only sandbox for spikes S1–S8 (PLAN_01 F4). `:app` uses it as debugImplementation only,
// so no spike code reaches a release build. Skipped in coverage (config/coverage.properties
// exclude.modules); detekt, ktlint and lint still apply. Delete after v0.5 rebuilds the real code.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.widgets.widgetsapp.spike"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 31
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
    implementation(project(":core-fabric"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.timber)
    testImplementation(libs.junit)
}
