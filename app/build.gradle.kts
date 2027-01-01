import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release version (R1a, #166): set in gradle.properties. versionCode = major * 10000 +
// minor * 100 + patch, so 0.9.0 is 900 and 1.0.0 is 10000; raise it for every Play upload.
fun versionPart(name: String): Int = providers.gradleProperty("version.$name").get().toInt()
val versionMajor = versionPart("major")
val versionMinor = versionPart("minor")
val versionPatch = versionPart("patch")

// Release signing placeholder (PLAN_01 F2). Values come from the git-ignored keystore.properties
// (template: keystore.properties.example). Without that file the release build stays unsigned.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
    }

android {
    namespace = "com.widgets.widgetsapp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.widgets.widgetsapp"
        minSdk = 31
        targetSdk = 36
        versionCode = versionMajor * 10000 + versionMinor * 100 + versionPatch
        versionName = "$versionMajor.$versionMinor.$versionPatch"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // R8 code and resource shrinking (R1a, #166). Keep rules: src/main/keepRules/*.keep.
            // The mapping file (build/outputs/mapping/release/mapping.txt) goes to Play Console
            // with each upload so crash stack traces can be read.
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // JVM unit tests run against stub android.jar; Timber.DebugTree calls android.util.Log.
        unitTests.isReturnDefaultValues = true
        // T1 (#146): Robolectric reads the merged manifest for the permission allowlist test.
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core-fabric"))
    implementation(project(":core-data"))
    implementation(project(":core-network"))
    implementation(project(":core-design"))
    implementation(project(":feature"))
    implementation(project(":widgets"))
    implementation(libs.timber)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    // Compose UI tests for the widget set-up screens (T1b, #162).
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// #157: a store bundle without `metno.contact` (local.properties or -P) would never show weather,
// so bundleRelease stops. assembleRelease (CI) is not checked: CI has no contact.
val localPropertiesFile = rootProject.file("local.properties")
val metnoContactSet: Provider<Boolean> = providers.gradleProperty("metno.contact")
    .orElse(
        providers.provider {
            Properties().apply {
                if (localPropertiesFile.isFile) localPropertiesFile.inputStream().use { load(it) }
            }.getProperty("metno.contact").orEmpty()
        }
    )
    .map { it.isNotBlank() }
val checkMetnoContact = tasks.register("checkMetnoContact") {
    val contactSet = metnoContactSet
    doLast {
        if (!contactSet.get()) {
            throw GradleException("metno.contact is missing: add it to local.properties (#150)")
        }
    }
}
tasks.matching { it.name == "bundleRelease" }.configureEach { dependsOn(checkMetnoContact) }
