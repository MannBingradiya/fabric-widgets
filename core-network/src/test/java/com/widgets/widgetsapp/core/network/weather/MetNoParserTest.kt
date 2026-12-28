package com.widgets.widgetsapp.core.network.weather

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetNoParserTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun currentIsTheFirstEntry() {
        val r = checkNotNull(MetNoParser.parse(MetNoFixture.body(), utc))
        assertEquals(20.0, r.temperatureC, 0.0)
        assertEquals("clearsky_day", r.symbol)
    }

    @Test
    fun daysAreLocalCalendarDaysWithHighLowAndNoonSymbol() {
        val r = checkNotNull(MetNoParser.parse(MetNoFixture.body(), utc))
        assertEquals(MetNoParser.DAYS, r.days.size)
        // Day 1 in UTC: 18:00 to 23:00 only (hours 0..5): 20..25.
        assertEquals(LocalDate.of(2026, 3, 17), r.days[0].date)
        assertEquals(25.0, r.days[0].highC, 0.0)
        assertEquals(20.0, r.days[0].lowC, 0.0)
        // Day 2: hours 6..29 cover every value 20..31.
        assertEquals(31.0, r.days[1].highC, 0.0)
        assertEquals(20.0, r.days[1].lowC, 0.0)
        // Noon UTC on day 2 is hour 18: even, so clear sky.
        assertEquals("clearsky_day", r.days[1].symbol)
    }

    @Test
    fun withNowCurrentIsTheLatestPastEntryAndPastDaysGo() {
        // START 2026-03-17T18:00Z; 30 h later is 2026-03-19T00:00Z, so the 17th and 18th go.
        val now = MetNoFixture.START.plusSeconds(30L * 3600 + 1800)
        val r = checkNotNull(MetNoParser.parse(MetNoFixture.body(), utc, now))
        assertEquals(20.0 + 30 % 12, r.temperatureC, 0.0)
        assertEquals(java.time.LocalDate.of(2026, 3, 19), r.days.first().date)
        // Before the first entry: the first entry stays current.
        val early = MetNoFixture.START.minusSeconds(3600)
        assertEquals(
            20.0,
            checkNotNull(MetNoParser.parse(MetNoFixture.body(), utc, early)).temperatureC,
            0.0
        )
    }

    @Test
    fun theZoneMovesTheDayBoundary() {
        val kolkata = ZoneId.of("Asia/Kolkata") // UTC+5:30: 18:00Z is 23:30 local
        val r = checkNotNull(MetNoParser.parse(MetNoFixture.body(), kolkata))
        assertEquals(LocalDate.of(2026, 3, 17), r.days[0].date)
        assertEquals(20.0, r.days[0].highC, 0.0) // only the 23:30 entry
    }

    @Test
    fun aMissingSymbolFallsBackToTheLongerPeriodOrUnknown() {
        val sixHours = """{"properties":{"timeseries":[{"time":"2026-03-17T18:00:00Z","data":""" +
            """{"instant":{"details":{"air_temperature":-1.5}},""" +
            """"next_6_hours":{"summary":{"symbol_code":"snow"}}}}]}}"""
        assertEquals("snow", MetNoParser.parse(sixHours, utc)?.symbol)
        val none = """{"properties":{"timeseries":[{"time":"2026-03-17T18:00:00Z","data":""" +
            """{"instant":{"details":{"air_temperature":4}}}}]}}"""
        val r = checkNotNull(MetNoParser.parse(none, utc))
        assertEquals(MetNoParser.UNKNOWN, r.symbol)
        assertEquals(MetNoParser.UNKNOWN, r.days.single().symbol)
    }

    @Test
    fun brokenBodiesGiveNull() {
        assertNull(MetNoParser.parse("not json", utc))
        assertNull(MetNoParser.parse("""{"properties":{}}""", utc))
        assertNull(MetNoParser.parse("""{"properties":{"timeseries":[]}}""", utc))
        val badEntries = """{"properties":{"timeseries":[{"time":"x","data":{}},{"data":{}}]}}"""
        assertNull(MetNoParser.parse(badEntries, utc))
    }
}
