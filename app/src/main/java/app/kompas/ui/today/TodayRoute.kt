package app.kompas.ui.today

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.domain.checkin.CheckInProblem
import app.kompas.domain.checkin.SaveCheckInResult
import app.kompas.domain.checkin.SaveSleepResult
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.SleepRecord
import app.kompas.domain.model.SleepSource
import app.kompas.domain.model.SymptomTag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TodayRoute(container: AppContainer) {
    val state = rememberTodayState()
    val zone = container.zones.zoneId()
    val now = rememberZonedNow(container.clock, zone)
    val contextState = remember { mutableStateOf<TodayContext?>(null) }
    val slot = remember { UndoSlot() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val date = now.toLocalDate()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(date) {
        try {
            contextState.value = loadContext(container, zone, date, now.toInstant())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A later resume tries again. Health values are not logged.
        }
    }
    DisposableEffect(lifecycle, date) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    try {
                        contextState.value = loadContext(container, zone, date, container.clock.instant())
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Keep the context already on screen.
                    }
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val context = contextState.value
    if (context == null) {
        Box(modifier = Modifier.fillMaxSize().testTag(TodayTags.SCREEN))
        return
    }
    TodayScreen(
        state = state,
        mask = context.mask,
        allTilesOff = context.allTilesOff,
        presets = context.presets,
        yesterdayMinutes = context.yesterdayMinutes,
        savedSleepMinutes = context.savedSleepMinutes,
        savedSleepReused = context.savedSleepReused,
        now = now.toLocalTime(),
        zone = zone,
        sameAsLast = context.sameAsLast,
        tags = context.tags,
        onSave = { draft ->
            saveDraft(container, resources, zone, date, context.mask, draft, slot, contextState)
        },
        onUndo = { undoDraft(container, zone, date, slot, contextState) },
        onCreateTag = { name -> createTag(container, name, contextState) },
    )
}

private data class TodayContext(
    val allTilesOff: Boolean,
    val mask: Int,
    val presets: List<Int>,
    val yesterdayMinutes: Int?,
    val savedSleepMinutes: Int?,
    val savedSleepReused: Boolean,
    val sameAsLast: LastRatings?,
    val tags: List<SymptomTag>,
)

private class UndoSlot {
    var pending: PendingUndo? = null
}

private data class PendingUndo(
    val checkInId: String?,
    val sleepId: String?,
    val previousSleep: SleepRecord?,
    val savedAt: Instant,
)

private suspend fun loadContext(
    container: AppContainer,
    zone: ZoneId,
    date: LocalDate,
    now: Instant,
): TodayContext {
    val settings = container.settings.get()
    val todaySleep = container.sleep.find(date)
    val latest = container.checkIns.latest()
    val same = if (
        settings.sameAsLastEnabled &&
        latest != null &&
        canOfferSameAsLast(latest.experiencedAtUtc, now)
    ) {
        LastRatings(latest.id, latest.experiencedAtUtc, latest.stress, latest.physical, latest.mental)
    } else {
        null
    }
    return TodayContext(
        mask = if (settings.enabledTilesMask == 0) TILE_NOTES else settings.enabledTilesMask,
        allTilesOff = settings.enabledTilesMask == 0,
        presets = settings.sleepPresetMinutes.ifEmpty { listOf(360, 420, 480, 540) },
        yesterdayMinutes = container.sleep.find(date.minusDays(1))?.durationMinutes,
        savedSleepMinutes = todaySleep?.durationMinutes,
        savedSleepReused = todaySleep?.source == SleepSource.REUSED_CONFIRMED,
        sameAsLast = same,
        tags = container.checkIns.tags(),
    )
}

private suspend fun saveDraft(
    container: AppContainer,
    resources: android.content.res.Resources,
    zone: ZoneId,
    date: LocalDate,
    mask: Int,
    draft: TodayDraft,
    slot: UndoSlot,
    contextState: androidx.compose.runtime.MutableState<TodayContext?>,
): SaveFeedback {
    var savedSleep: SleepRecord? = null
    var previous: SleepRecord? = null
    try {
        if (draft.hasSleep(mask)) {
            previous = container.sleep.find(date)
            when (
                val result = container.saveSleep.save(
                    wakeDate = date,
                    minutes = draft.sleepMinutes ?: return failed(resources, R.string.error_range),
                    source = if (draft.sleepReused) SleepSource.REUSED_CONFIRMED else SleepSource.MANUAL,
                    zoneId = zone,
                )
            ) {
                is SaveSleepResult.Invalid -> return failed(resources, R.string.error_range)
                is SaveSleepResult.Saved -> savedSleep = result.record
            }
        }
        val checkInId = if (draft.hasCheckIn(mask)) {
            val reused = draft.reusedFromId?.let { container.checkIns.find(it) }
            when (
                val result = container.saveCheckIn.save(
                    draft.toCheckInDraft(container.clock.instant(), zone, mask, reused),
                )
            ) {
                is SaveCheckInResult.Invalid -> {
                    rollbackSleep(container, savedSleep, previous)
                    return failed(resources, problemString(result.problems.first()))
                }
                is SaveCheckInResult.Saved -> result.checkIn.id
            }
        } else {
            null
        }
        if (checkInId == null && savedSleep == null) return failed(resources, R.string.error_empty)
        slot.pending = PendingUndo(
            checkInId = checkInId,
            sleepId = savedSleep?.id,
            previousSleep = previous,
            savedAt = container.clock.instant(),
        )
        contextState.value = loadContext(container, zone, date, container.clock.instant())
        return SaveFeedback.Saved
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        rollbackSleep(container, savedSleep, previous)
        return failed(resources, R.string.error_save_failed, retry = true)
    }
}

private suspend fun undoDraft(
    container: AppContainer,
    zone: ZoneId,
    date: LocalDate,
    slot: UndoSlot,
    contextState: androidx.compose.runtime.MutableState<TodayContext?>,
): Boolean {
    val pending = slot.pending ?: return false
    return try {
        val checkInUndone = pending.checkInId?.let { id ->
            container.saveCheckIn.undo(id, pending.savedAt, heldOpen = true)
        } ?: true
        val sleepUndone = pending.sleepId?.let { id ->
            container.saveSleep.undo(id, pending.previousSleep, pending.savedAt, heldOpen = true)
        } ?: true
        val undone = checkInUndone && sleepUndone
        if (undone) {
            slot.pending = null
            contextState.value = loadContext(container, zone, date, container.clock.instant())
        }
        undone
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}

private suspend fun rollbackSleep(container: AppContainer, saved: SleepRecord?, previous: SleepRecord?) {
    if (saved == null) return
    container.saveSleep.undo(saved.id, previous, container.clock.instant(), heldOpen = true)
}

private suspend fun createTag(
    container: AppContainer,
    name: String,
    contextState: androidx.compose.runtime.MutableState<TodayContext?>,
): SymptomTag? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    return try {
        val tag = SymptomTag(
            id = container.ids.newId(),
            labelPl = trimmed,
            labelEn = trimmed,
            isBuiltIn = false,
            archivedAtUtc = null,
            sortOrder = (contextState.value?.tags?.size ?: 0) + 1,
        )
        container.checkIns.addTag(tag)
        contextState.value = contextState.value?.copy(tags = contextState.value?.tags.orEmpty() + tag)
        tag
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

private fun failed(
    resources: android.content.res.Resources,
    message: Int,
    retry: Boolean = false,
): SaveFeedback.Failed = SaveFeedback.Failed(resources.getString(message), retry)

private fun problemString(problem: CheckInProblem): Int = when (problem) {
    CheckInProblem.EMPTY -> R.string.error_empty
    CheckInProblem.RATING_OUT_OF_RANGE, CheckInProblem.PAIN_OUT_OF_RANGE -> R.string.error_range
    CheckInProblem.NOTE_TOO_LONG -> R.string.error_note
    CheckInProblem.TIME_IN_FUTURE -> R.string.error_future
    CheckInProblem.TIME_TOO_OLD -> R.string.error_past
}
