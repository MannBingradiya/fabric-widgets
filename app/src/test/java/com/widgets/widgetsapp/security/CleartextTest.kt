package com.widgets.widgetsapp.security

import java.io.File
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * T1b (#162, PLAN_03 "HTTPS only"): the merged manifest, libraries included, never turns plain
 * HTTP on and sets no network security config that could. It reads the merged manifest the
 * Android Gradle plugin hands to unit tests (Robolectric ignores these attributes). The secret
 * scan of a built APK is `scripts/apk_secret_scan.py`.
 */
class CleartextTest {
    private val application: Element by lazy {
        val config = Properties().apply {
            val stream = CleartextTest::class.java.classLoader
                .getResourceAsStream("com/android/tools/test_config.properties")
            checkNotNull(stream) { "no unit test config" }.use { load(it) }
        }
        val manifest = File(checkNotNull(config.getProperty("android_merged_manifest")))
        assertTrue("merged manifest missing: $manifest", manifest.isFile)
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(manifest)
        doc.getElementsByTagName("application").item(0) as Element
    }

    private fun attribute(name: String) = application.getAttributeNS(ANDROID, name)

    @Test
    fun plainHttpIsNotTurnedOn() {
        assertTrue(attribute("usesCleartextTraffic") != "true")
    }

    @Test
    fun noNetworkSecurityConfigIsSet() {
        assertEquals("", attribute("networkSecurityConfig"))
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
