import java.util.Properties
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

// #150: MET Norway requires an identifying User-Agent contact (a non-personal email, a working
// website or a store app name). It comes from `metno.contact` in local.properties or a -P flag,
// never from the source. Empty means weather requests stay off.
val metnoContact: String = providers.gradleProperty("metno.contact").orNull
    ?: rootProject.file("local.properties").takeIf { it.isFile }?.let { file ->
        Properties().apply { file.inputStream().use(::load) }.getProperty("metno.contact")
    }
    ?: ""

android {
    namespace = "com.widgets.widgetsapp.core.network"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 31
        buildConfigField("String", "METNO_CONTACT", "\"${metnoContact.replace("\"", "")}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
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

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.timber)
    testImplementation(libs.junit)
}
