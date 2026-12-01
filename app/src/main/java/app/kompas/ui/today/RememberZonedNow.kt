package app.kompas.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Local date and time from [clock]. Recomputes at 14:00, at the next midnight, at [alsoAt],
 * and whenever the screen resumes, so the date does not stay on yesterday.
 */
@Composable
fun rememberZonedNow(clock: Clock, zone: ZoneId, alsoAt: Instant? = null): ZonedDateTime {
    var now by remember(clock, zone) { mutableStateOf(ZonedDateTime.ofInstant(clock.instant(), zone)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, clock, zone) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = ZonedDateTime.ofInstant(clock.instant(), zone)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(clock, zone, now, alsoAt) {
        val wait = Duration.between(clock.instant(), nextRefreshAt(now, alsoAt).toInstant()).toMillis()
        delay(wait.coerceAtLeast(MIN_REFRESH_MS))
        now = ZonedDateTime.ofInstant(clock.instant(), zone)
    }
    return now
}

private const val MIN_REFRESH_MS = 250L
