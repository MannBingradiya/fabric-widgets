package com.widgets.widgetsapp.feature.licences

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenceListTest {
    /** Tests run with the module folder as working directory. */
    private val tiles = File("../core-fabric/src/main/assets/tiles")
    private val fonts = File("../core-design/src/main/res/font")
    private val fontLicences = File("../core-design/licences")

    @Test
    fun everyShippedTileHasANotice() {
        val shipped = tiles.listFiles().orEmpty().map {
            it.name
        }.filter { it.endsWith(".webp") }.toSet()
        assertTrue("no tiles found in ${tiles.absolutePath}", shipped.isNotEmpty())
        val listed = LicenceList.ASSETS.flatMap { it.files }.toSet()
        assertEquals("tiles without a Licences entry, or entries without a tile", shipped, listed)
    }

    @Test
    fun everyShippedFontHasANoticeAndALicenceCopy() {
        val shipped = fonts.listFiles().orEmpty().map { it.name }.toSet()
        assertTrue("no fonts found in ${fonts.absolutePath}", shipped.isNotEmpty())
        assertEquals(shipped, LicenceList.FONTS.flatMap { it.files }.toSet())
        LicenceList.FONTS.forEach {
            assertTrue(it.name, File(fontLicences, "OFL-${it.name.replace(" ", "")}.txt").isFile)
        }
    }

    @Test
    fun metNorwayIsCredited() {
        assertTrue(LicenceList.DATA.any { "MET Norway" in it.name && "CC BY 4.0" in it.licence })
    }

    @Test
    fun theBundledCityListIsCreditedAndInTheLedger() {
        assertTrue(LicenceList.DATA.any { "GeoNames" in it.name && it.licence == "CC BY 4.0" })
        val ledger = File("../docs/licences/LICENCE_LEDGER.md").readText()
        assertTrue(ledger.contains("`core-data/src/main/assets/cities/cities.tsv.gzip`"))
        assertTrue(File("../core-data/src/main/assets/cities/cities.tsv.gzip").isFile)
    }

    @Test
    fun everyEntryNamesAuthorAndLicence() {
        val all = LicenceList.ASSETS + LicenceList.FONTS + LicenceList.LIBRARIES + LicenceList.DATA
        all.forEach {
            assertTrue(it.name, it.author.isNotBlank() && it.licence.isNotBlank())
        }
    }
}
