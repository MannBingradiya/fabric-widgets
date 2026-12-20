plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.widgets.widgetsapp.core.fabric"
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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(libs.timber)
    testImplementation(libs.junit)
}
