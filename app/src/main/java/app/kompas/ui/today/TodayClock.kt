package app.kompas.ui.today

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

const val SNACKBAR_TIMEOUT_MS = 5_000L

/** Next moment the date line or the sleep card can change, plus an optional earlier instant. */
fun nextRefreshAt(now: ZonedDateTime, alsoAt: Instant? = null): ZonedDateTime {
    val zone = now.zone
    val collapse = now.toLocalDate().atTime(SleepEditorUntil).atZone(zone)
    val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
    val extra = alsoAt?.atZone(zone)
    return listOfNotNull(collapse, midnight, extra).filter { it.isAfter(now) }.minOrNull()
        ?: now.plusMinutes(1)
}

/** Localised hour and minute, without the seconds [LocalTime.toString] keeps. */
fun formatHourMinute(time: LocalTime, locale: Locale): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(time)

fun nextSnackbarWait(waitedMs: Long, stepMs: Long, focused: Boolean): Long =
    if (focused) waitedMs else waitedMs + stepMs

fun snackbarReady(waitedMs: Long, timeoutMs: Long = SNACKBAR_TIMEOUT_MS): Boolean = waitedMs >= timeoutMs

fun formatHourMinute(instant: Instant, zone: ZoneId, locale: Locale): String =
    formatHourMinute(instant.atZone(zone).toLocalTime(), locale)
