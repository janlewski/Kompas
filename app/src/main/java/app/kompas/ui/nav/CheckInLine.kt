package app.kompas.ui.nav

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal const val JUST_NOW_SECONDS = 60L

internal sealed interface CheckInLine {
    data object None : CheckInLine
    data object JustNow : CheckInLine
    data class At(val label: String) : CheckInLine
}

/** Last check-in line for the Today bar. "Just now" is the first minute after it was recorded. */
internal fun checkInLine(
    recordedAt: Instant?,
    now: Instant,
    zone: ZoneId,
    locale: Locale,
): CheckInLine {
    if (recordedAt == null) return CheckInLine.None
    val elapsed = Duration.between(recordedAt, now)
    if (!elapsed.isNegative && elapsed.seconds < JUST_NOW_SECONDS) return CheckInLine.JustNow
    val recorded = recordedAt.atZone(zone)
    val sameDay = recorded.toLocalDate() == now.atZone(zone).toLocalDate()
    val formatter = if (sameDay) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    } else {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    }.withLocale(locale)
    return CheckInLine.At(formatter.format(recorded))
}
