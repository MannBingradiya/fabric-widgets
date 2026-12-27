import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.widgets.widgetsapp.widgets"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 31
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // Robolectric runs the widget lifecycle tests on the JVM (as in core-data and core-fabric).
        unitTests.isIncludeAndroidResources = true
        // T1: -Pgolden.record rewrites the face golden references (WidgetGoldenTest).
        val recordGoldens = providers.gradleProperty("golden.record").isPresent
        unitTests.all { test ->
            test.systemProperty("golden.record", recordGoldens.toString())
            test.extensions.configure<JacocoTaskExtension> {
                isIncludeNoLocationClasses = true
                excludes = listOf("jdk.internal.*")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(project(":core-fabric"))
    implementation(project(":core-data"))
    implementation(project(":core-design"))
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.timber)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(testFixtures(project(":core-fabric")))
    // In-memory FabricDatabase for the lifecycle tests (core-data keeps Room internal).
    testImplementation(libs.androidx.room.runtime)
}
