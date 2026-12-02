package app.kompas.ui.today

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shows a snackbar for 5 seconds. A screen reader extends that through
 * [androidx.compose.ui.platform.AccessibilityManager.calculateRecommendedTimeoutMillis],
 * capped at [CheckInRules][app.kompas.domain.checkin.CheckInRules.UNDO_HELD_LIMIT],
 * so Undo stays reachable while the timeout is running.
 */
suspend fun SnackbarHostState.showFiveSeconds(message: String, actionLabel: String?, timeoutMs: Long): SnackbarResult =
    coroutineScope {
        val timer = launch {
            delay(timeoutMs.coerceIn(SNACKBAR_TIMEOUT_MS, HELD_UNDO_MS))
            currentSnackbarData?.dismiss()
        }
        try {
            showSnackbar(message = message, actionLabel = actionLabel, duration = SnackbarDuration.Indefinite)
        } finally {
            timer.cancel()
        }
    }

@Composable
fun rememberSnackbarTimeout(): Long {
    val manager = LocalAccessibilityManager.current
    val recommended = manager?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = SNACKBAR_TIMEOUT_MS,
        containsIcons = false,
        containsText = true,
        containsControls = true,
    ) ?: SNACKBAR_TIMEOUT_MS
    return recommended.coerceIn(SNACKBAR_TIMEOUT_MS, HELD_UNDO_MS)
}

@Composable
fun FiveSecondSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .testTag(TodayTags.SNACKBAR)
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = data.visuals.message,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                data.visuals.actionLabel?.let { action ->
                    TextButton(
                        onClick = data::performAction,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(text = action, color = MaterialTheme.colorScheme.inversePrimary)
                    }
                }
            }
        }
    }
}

private const val HELD_UNDO_MS = 120_000L
