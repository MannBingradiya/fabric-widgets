import groovy.json.JsonSlurper
import java.util.Base64

// Debug-only sandbox for spikes S1–S8 (PLAN_01 F4). `:app` uses it as debugImplementation only,
// so no spike code reaches a release build. Skipped in coverage (config/coverage.properties
// exclude.modules); detekt, ktlint and lint still apply. Delete after v0.5 rebuilds the real code.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Spike S6: extracts the prototype's embedded texture tiles (`const A={...}` in the prototype HTML)
 * into generated assets `spike_tiles/<name>.jpg`, so no image is committed twice.
 */
abstract class ExtractPrototypeTiles : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val prototype: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun extract() {
        val out = outputDir.get().asFile.resolve("spike_tiles").apply {
            deleteRecursively()
            mkdirs()
        }
        val line = prototype.get().asFile.useLines { lines ->
            lines.first { it.startsWith("const A=") }
        }
        val json = JsonSlurper().parseText(
            line.removePrefix("const A=").trimEnd().removeSuffix(";")
        ) as Map<*, *>
        fun write(name: String, uri: Any?) = out.resolve(
            "$name.jpg"
        ).writeBytes(Base64.getDecoder().decode((uri as String).substringAfter("base64,")))
        write("lm", json["lm"])
        write("sk", json["sk"])
        (json["wts"] as Map<*, *>).forEach { (k, v) -> write("wts_$k", v) }
        (json["dts"] as Map<*, *>).forEach { (k, v) -> write("dts_$k", v) }
        logger.lifecycle("extractPrototypeTiles: ${out.listFiles()?.size ?: 0} tiles")
    }
}

val extractPrototypeTiles = tasks.register<ExtractPrototypeTiles>("extractPrototypeTiles") {
    prototype.set(
        rootProject.layout.projectDirectory.file(
            "docs/knowledge/Prototype/Fabric Studio – Linen & Denim Widgets.html"
        )
    )
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            extractPrototypeTiles,
            ExtractPrototypeTiles::outputDir
        )
    }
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
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.timber)
    testImplementation(libs.junit)
}
