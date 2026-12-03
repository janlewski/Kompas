package app.kompas.domain.reminders

import app.kompas.domain.medication.WeekMask
import app.kompas.core.time.DstResolution
import app.kompas.domain.model.DoseOccurrence
import app.kompas.domain.model.DoseOccurrenceState
import app.kompas.domain.model.MedicationQuietBehavior
import app.kompas.domain.model.AlarmKind
import app.kompas.domain.model.CheckInQuietBehavior
import app.kompas.domain.model.CheckInReminder
import app.kompas.domain.model.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class ReminderScheduleTest {
    private val monday = LocalDate.of(2026, 1, 5)
    private val zone = ZoneOffset.UTC

    @Test
    fun morningQuietHoursBelongToTheDayTheWindowStarted() {
        val window = QuietHours(
            enabled = true,
            startLocal = LocalTime.of(22, 0),
            endLocal = LocalTime.of(7, 0),
            daysOfWeekMask = WeekMask.bit(DayOfWeek.MONDAY),
        )
        assertTrue(QuietHoursPolicy.applies(window, monday, LocalTime.of(23, 0)))
        assertTrue(QuietHoursPolicy.applies(window, monday.plusDays(1), LocalTime.of(6, 0)))
        assertFalse(QuietHoursPolicy.applies(window, monday.plusDays(1), LocalTime.of(23, 0)))

        val tuesdayOnly = window.copy(daysOfWeekMask = WeekMask.bit(DayOfWeek.TUESDAY))
        assertFalse(QuietHoursPolicy.applies(tuesdayOnly, monday.plusDays(1), LocalTime.of(6, 0)))
        assertTrue(QuietHoursPolicy.applies(tuesdayOnly, monday.plusDays(1), LocalTime.of(23, 0)))
        assertTrue(QuietHoursPolicy.applies(tuesdayOnly, monday.plusDays(2), LocalTime.of(6, 0)))
    }

    @Test
    fun aDeferredEveningReminderStillFiresTheNextDay() {
        val quiet = QuietHours(
            enabled = true,
            startLocal = LocalTime.of(22, 0),
            endLocal = LocalTime.of(7, 0),
            checkInBehavior = CheckInQuietBehavior.DEFER_TO_END,
        )
        val reminder = CheckInReminder("r", LocalTime.of(23, 0), WeekMask.ALL_DAYS, true, null, Instant.EPOCH)
        val first = ReminderPlanner.plan(
            now = monday.atStartOfDay(zone).toInstant(),
            zone = zone,
            reminders = listOf(reminder),
            quietHours = quiet,
            occurrences = emptyList(),
            snoozes = emptyList(),
            alreadyFiredKeys = emptySet(),
            remindersPaused = false,
        )
        val mondayAlarm = first.first { alarm -> alarm.items.any { it.localDate == monday } }
        assertEquals(monday.plusDays(1).atTime(7, 0).atZone(zone).toInstant(), mondayAlarm.triggerAtUtc)
        val fired = ReminderPlanner.firedKey(
            mondayAlarm.items.first { it.kind == AlarmKind.CHECK_IN && it.localDate == monday },
            mondayAlarm.triggerAtUtc,
            zone,
        )
        assertEquals(ReminderPlanner.checkInKey("r", monday), fired)
        val next = ReminderPlanner.plan(
            now = monday.plusDays(1).atTime(8, 0).atZone(zone).toInstant(),
            zone = zone,
            reminders = listOf(reminder),
            quietHours = quiet,
            occurrences = emptyList(),
            snoozes = emptyList(),
            alreadyFiredKeys = setOf(fired),
            remindersPaused = false,
        )
        assertTrue(next.any { alarm -> alarm.items.any { it.localDate == monday.plusDays(1) } })
    }
    @Test
    fun medicationKeepsItsTimeOnBothSidesOfMidnight() {
        val quiet = QuietHours(enabled = true, startLocal = LocalTime.of(22, 0), endLocal = LocalTime.of(7, 0), daysOfWeekMask = WeekMask.bit(DayOfWeek.MONDAY), medicationBehavior = MedicationQuietBehavior.DELIVER_SILENTLY)
        val occurrences = listOf(monday.atTime(23, 0), monday.plusDays(1).atTime(6, 0)).mapIndexed { index, dateTime ->
            DoseOccurrence("dose$index", "med", "version", dateTime.toLocalDate(), dateTime.toLocalTime(), zone, dateTime.toInstant(zone), DstResolution.NORMAL, null, null, DoseOccurrenceState.PLANNED)
        }
        val planned = ReminderPlanner.plan(monday.atStartOfDay(zone).toInstant(), zone, emptyList(), quiet, occurrences, emptyList(), emptySet(), false)
        assertEquals(occurrences.map { it.scheduledAtUtc }, planned.map { it.triggerAtUtc })
        assertTrue(planned.all { it.items.single().silent })
        val normal = ReminderPlanner.plan(monday.atStartOfDay(zone).toInstant(), zone, emptyList(), quiet.copy(medicationBehavior = MedicationQuietBehavior.DELIVER_NORMALLY), occurrences, emptyList(), emptySet(), false)
        assertEquals(occurrences.map { it.scheduledAtUtc }, normal.map { it.triggerAtUtc })
        assertTrue(normal.none { it.items.single().silent })
    }

}
