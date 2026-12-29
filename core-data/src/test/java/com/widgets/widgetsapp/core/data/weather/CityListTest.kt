package com.widgets.widgetsapp.core.data.weather

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** #156: the bundled city list and the fallback after the phone's geocoder. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CityListTest {
    private fun line(vararg fields: Any) = fields.joinToString("\t")

    private val rows = listOf(
        line("Surat", "Surat", "IN", "Gujarat", 21.20, 72.83, 4591246),
        line("Saint-Étienne", "Saint-Etienne", "FR", "Auvergne-Rhone-Alpes", 45.43, 4.39, 172565),
        line("Springfield", "Springfield", "US", "Missouri", 37.22, -93.30, 169176),
        line("Springfield", "Springfield", "US", "Illinois", 39.80, -89.64, 116565),
        "broken row",
        line("Bad", "Bad", "XX", "", "north", 1.0, 1)
    )

    private fun gz(text: String): ByteArray = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(text.toByteArray()) }
    }.toByteArray()

    private fun list(vararg lines: String, header: String = BundledCityGeocoder.FORMAT) =
        BundledCityGeocoder({
            ByteArrayInputStream(gz((listOf(header) + lines).joinToString("\n")))
        })

    private val geocoder = list(*rows.toTypedArray())

    private fun find(text: String, with: BundledCityGeocoder = geocoder) =
        runBlocking { with.find(text) }

    @Test
    fun namesMatchIgnoringCaseAccentsAndPunctuation() {
        assertEquals(21.2, find("  surat ")!!.lat, 1e-9)
        assertEquals(4.39, find("saint etienne")!!.lon, 1e-9)
        assertEquals(45.43, find("SAINT-ÉTIENNE")!!.lat, 1e-9)
        assertNull(find("Sura"))
        assertNull(find(""))
        assertNull(find(" , IN"))
        assertNull(find("Bad")) // unreadable coordinates are skipped
    }

    @Test
    fun theLargestPlaceWinsAndQualifiersNarrow() {
        assertEquals(37.22, find("Springfield")!!.lat, 1e-9)
        assertEquals(39.8, find("Springfield, Illinois")!!.lat, 1e-9)
        assertEquals(39.8, find("springfield, illinois, us")!!.lat, 1e-9)
        assertEquals(21.2, find("Surat, IN")!!.lat, 1e-9)
        assertEquals(21.2, find("Surat, India")!!.lat, 1e-9)
        assertEquals(21.2, find("Surat, gujarat")!!.lat, 1e-9)
        assertNull(find("Surat, France"))
        assertNull(find("Springfield, Ohio"))
    }

    @Test
    fun countryNamesComeFromTheLocale() {
        assertEquals(true, "india" in BundledCityGeocoder.countryNames("IN"))
        assertEquals("cote d ivoire", BundledCityGeocoder.fold("Côte d’Ivoire"))
    }

    @Test
    fun aBrokenOrMissingListIsUnavailable() {
        assertThrows(GeocoderUnavailable::class.java) { find("Surat", list(header = "other")) }
        assertThrows(GeocoderUnavailable::class.java) {
            find("Surat", BundledCityGeocoder({ ByteArrayInputStream(ByteArray(0)) }))
        }
        val missing = BundledCityGeocoder({ throw IOException("no asset") })
        assertThrows(GeocoderUnavailable::class.java) { find("Surat", missing) }
        assertNull(find("Surat", list()))
    }

    @Test
    fun rowsHideTheirPlace() {
        assertEquals("CityRow(hidden)", BundledCityGeocoder.row(rows[0]).toString())
        assertNull(BundledCityGeocoder.row(line("a", "b", "c", "d", 1.0, "east", 1)))
    }

    @Test
    fun theShippedListFindsCities() {
        val app = RuntimeEnvironment.getApplication()
        val shipped = BundledCityGeocoder({ app.assets.open(BundledCityGeocoder.ASSET) })
        val surat = assertNotNullPlace(find("Surat", shipped))
        assertEquals(21.2, surat.lat, 0.05)
        assertEquals(72.8, surat.lon, 0.05)
        assertNotNullPlace(find("São Paulo, Brazil", shipped))
        assertNull(find("Nowhereville Xq", shipped))
    }

    @Test
    fun theFallbackUsesTheListWhenThePhoneFailsOrFindsNothing() = runBlocking {
        val here = LatLon(1.0, 2.0)
        val list = CityGeocoder { here }
        assertEquals(here, FallbackCityGeocoder({ throw GeocoderUnavailable("x") }, list).find("a"))
        assertEquals(here, FallbackCityGeocoder({ null }, list).find("a"))
        val phone = LatLon(3.0, 4.0)
        assertEquals(phone, FallbackCityGeocoder({ phone }, { error("not asked") }).find("a"))
        assertNull(FallbackCityGeocoder({ throw GeocoderUnavailable("x") }, { null }).find("a"))
    }

    private fun assertNotNullPlace(place: LatLon?): LatLon {
        assertNotNull(place)
        return place!!
    }
}
