package app.kompas.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class CheckInLineTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val locale = Locale.US
    private val now = Instant.parse("2026-12-01T15:00:00Z")

    @Test
    fun noCheckInSaysNone() {
        assertEquals(CheckInLine.None, checkInLine(null, now, zone, locale))
    }

    @Test
    fun theFirstMinuteIsJustNow() {
        val recent = now.minusSeconds(JUST_NOW_SECONDS - 1)
        assertEquals(CheckInLine.JustNow, checkInLine(recent, now, zone, locale))
    }

    @Test
    fun aMinuteOldUsesTheClockTimeOnTheSameDay() {
        val recorded = now.minusSeconds(JUST_NOW_SECONDS)
        val line = checkInLine(recorded, now, zone, locale)
        assertTrue(line is CheckInLine.At)
        val label = (line as CheckInLine.At).label
        assertTrue(label.contains(":"))
        assertTrue(!label.contains("2026"))
    }

    @Test
    fun anotherDayIncludesTheDate() {
        val recorded = now.minusSeconds(24 * 60 * 60)
        val line = checkInLine(recorded, now, zone, locale) as CheckInLine.At
        assertTrue(line.label.contains("2026"))
    }

    @Test
    fun aFutureRecordIsShownAsATime() {
        val line = checkInLine(now.plusSeconds(120), now, zone, locale)
        assertTrue(line is CheckInLine.At)
    }
}
