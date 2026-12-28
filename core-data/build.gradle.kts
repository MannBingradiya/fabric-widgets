import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.widgets.widgetsapp.core.data"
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

    testOptions {
        // Robolectric runs the DAO and repository tests on the JVM (approved, v0.5 D1).
        unitTests.isIncludeAndroidResources = true
        // Robolectric loads classes through its own class loader; JaCoCo must include
        // classes without a location, or those tests add no coverage.
        unitTests.all { test ->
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

room {
    // Exported schema JSON is committed (DATABASE_DESIGN); migration tests need it.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // api (#152): weather types reach feature and widgets through core-data.
    api(project(":core-network"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.datastore.preferences)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.timber)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
