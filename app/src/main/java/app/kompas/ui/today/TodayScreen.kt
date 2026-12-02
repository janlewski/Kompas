package app.kompas.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.domain.checkin.CheckInRules
import app.kompas.domain.model.SymptomTag
import app.kompas.domain.model.TILE_MENTAL
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.TILE_PHYSICAL
import app.kompas.domain.model.TILE_SLEEP
import app.kompas.domain.model.TILE_STRESS
import app.kompas.ui.components.NotesExpander
import app.kompas.ui.components.RatingRow
import app.kompas.ui.components.SaveBar
import app.kompas.ui.components.SleepCard
import app.kompas.ui.components.kompasConfirm
import app.kompas.ui.tour.LocalTour
import app.kompas.ui.tour.TourTarget
import app.kompas.ui.tour.tourTarget
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import androidx.compose.ui.geometry.Rect
import app.kompas.ui.nav.LocalShellChrome
import app.kompas.ui.theme.KompasSpacing
import app.kompas.ui.theme.LocalReducedMotion
import app.kompas.ui.theme.rememberReducedMotion
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.launch

sealed interface SaveFeedback {
    data object Saved : SaveFeedback

    data class Failed(val message: String, val retry: Boolean) : SaveFeedback
}

@Composable
fun TodayScreen(
    state: TodayState,
    mask: Int,
    allTilesOff: Boolean = false,
    presets: List<Int>,
    yesterdayMinutes: Int?,
    savedSleepMinutes: Int?,
    savedSleepReused: Boolean,
    now: LocalTime,
    zone: ZoneId,
    sameAsLast: LastRatings?,
    tags: List<SymptomTag>,
    onSave: suspend (TodayDraft) -> SaveFeedback,
    onUndo: suspend () -> Boolean,
    onCreateTag: suspend (String) -> SymptomTag?,
    footer: @Composable () -> Unit = {},
) {
    val draft = state.draft
    val chrome = LocalShellChrome.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val timeout = rememberSnackbarTimeout()
    val view = LocalView.current
    val savedText = stringResource(R.string.saved_snackbar)
    val undoText = stringResource(R.string.action_undo)
    val retryText = stringResource(R.string.action_retry)
    val tagError = stringResource(R.string.error_save_failed)
    val scroll = rememberScrollState()
    val tour = LocalTour.current
    val reducedMotion = rememberReducedMotion()
    val targets = buildList {
        if (mask and TILE_SLEEP != 0) add(TourTarget.Sleep)
        if (ratingsCardVisible(mask)) add(TourTarget.Ratings)
        if (mask and TILE_NOTES != 0) add(TourTarget.Notes)
        add(TourTarget.Save)
        add(TourTarget.Nav)
    }
    LaunchedEffect(tour, targets) { tour?.targets = targets }
    DisposableEffect(tour) { onDispose { tour?.targets = emptyList() } }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val density = LocalDensity.current
    val currentTarget = tour?.current
    LaunchedEffect(currentTarget) {
        if (currentTarget == TourTarget.Sleep || currentTarget == TourTarget.Ratings || currentTarget == TourTarget.Notes) {
            val bounds = snapshotFlow { tour.bounds[currentTarget] }.filterNotNull().first()
            val topMargin = with(density) { (chrome.top + 104.dp).toPx() }
            val bottomMargin = with(density) { (chrome.bottom + 160.dp).toPx() }
            val screenHeight = with(density) { screenHeightDp.dp.toPx() }
            val delta = when {
                bounds.top < topMargin -> bounds.top - topMargin
                bounds.bottom > screenHeight - bottomMargin -> bounds.bottom - (screenHeight - bottomMargin)
                else -> 0f
            }
            val destination = (scroll.value + delta.toInt()).coerceIn(0, scroll.maxValue)
            if (reducedMotion) {
                scroll.scrollTo(destination)
            } else {
                val extraTop = with(density) { 104.dp.toPx() }
                val extraBottom = with(density) { 160.dp.toPx() }
                tour.requesters[currentTarget]?.bringIntoView(Rect(0f, -extraTop, bounds.width, bounds.height + extraBottom))
            }
        }
    }
    var dockedPx by remember { mutableIntStateOf(0) }
    val docked = with(density) { dockedPx.toDp() }
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    val lift = when {
        imeOpen -> 0.dp
        chrome.contentUnderBars -> chrome.bottom
        else -> 0.dp
    }
    val topInset = if (chrome.contentUnderBars) chrome.top + 12.dp else 12.dp
    fun launchSave() {
        if (!state.beginSave(mask)) return
        val snapshot = state.draft
        scope.launch {
            when (val feedback = onSave(snapshot)) {
                SaveFeedback.Saved -> {
                    state.update(snapshot.cleared())
                    state.markUndoPending()
                    state.endSave()
                    view.kompasConfirm()
                    val result = snackbar.showFiveSeconds(savedText, undoText, timeout)
                    state.clearUndoPending()
                    if (result == SnackbarResult.ActionPerformed && onUndo()) {
                        state.update(snapshot)
                    }
                }
                is SaveFeedback.Failed -> {
                    state.endSave()
                    val action = if (feedback.retry) retryText else null
                    val result = snackbar.showFiveSeconds(feedback.message, action, timeout)
                    if (result == SnackbarResult.ActionPerformed && feedback.retry) launchSave()
                }
            }
        }
    }
    CompositionLocalProvider(LocalReducedMotion provides rememberReducedMotion()) {
        Box(modifier = Modifier.fillMaxSize().imePadding().testTag(TodayTags.SCREEN)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = docked)
                    .verticalScroll(scroll)
                    .padding(
                        start = KompasSpacing.space4,
                        end = KompasSpacing.space4,
                        top = topInset,
                        bottom = KompasSpacing.space6,
                    ),
                verticalArrangement = Arrangement.spacedBy(KompasSpacing.space3),
            ) {
                if (allTilesOff) Text(stringResource(R.string.setup_all_off), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (mask and TILE_SLEEP != 0) {
                    Box(Modifier.tourTarget(TourTarget.Sleep)) { SleepCard(
                        mode = sleepCardMode(now, savedSleepMinutes, draft),
                        presets = presets,
                        minutes = draft.sleepMinutes,
                        summaryMinutes = savedSleepMinutes,
                        reused = draft.sleepReused,
                        yesterdayMinutes = yesterdayMinutes,
                        warning = draft.sleepMinutes?.let { CheckInRules.sleepWarning(it) } != null,
                        onPreset = { state.update(state.draft.withPreset(it)) },
                        onOther = { state.update(state.draft.withOther(it)) },
                        onYesterday = {
                            yesterdayMinutes?.let { state.update(state.draft.withYesterday(it)) }
                        },
                        onAdd = { state.update(state.draft.openSleepEditor()) },
                        onEdit = {
                            val saved = savedSleepMinutes ?: return@SleepCard
                            state.update(state.draft.editSaved(saved, reused = savedSleepReused))
                        },
                    ) }
                }
                if (ratingsCardVisible(mask)) {
                    Box(Modifier.tourTarget(TourTarget.Ratings)) { RatingsCard(
                        draft = draft,
                        mask = mask,
                        zone = zone,
                        sameAsLast = sameAsLast,
                        onDraft = state::update,
                    ) }
                }
                if (mask and TILE_NOTES != 0) {
                    Box(Modifier.tourTarget(TourTarget.Notes)) { NotesExpander(
                        expanded = draft.notesOpen,
                        note = draft.note,
                        pain = draft.pain,
                        tags = tags,
                        selectedTagIds = draft.tagIds,
                        onToggle = { state.update(state.draft.toggleNotes()) },
                        onNote = { state.update(state.draft.withNote(it)) },
                        onPain = { state.update(state.draft.withPain(it)) },
                        onTag = { state.update(state.draft.toggleTag(it)) },
                        onAddTag = { name ->
                            scope.launch {
                                val created = onCreateTag(name)
                                if (created == null) {
                                    snackbar.showFiveSeconds(tagError, retryText, timeout)
                                } else {
                                    state.update(state.draft.toggleTag(created.id))
                                }
                            }
                        },
                    ) }
                }
                footer()
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { dockedPx = it.height }
                    .padding(bottom = lift),
            ) {
                FiveSecondSnackbarHost(hostState = snackbar)
                SaveBar(
                    enabled = draft.hasInput(mask) && !state.saving && !state.undoPending,
                    solidStrip = !chrome.contentUnderBars,
                    onSave = ::launchSave,
                    modifier = Modifier.tourTarget(TourTarget.Save),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RatingsCard(
    draft: TodayDraft,
    mask: Int,
    zone: ZoneId,
    sameAsLast: LastRatings?,
    onDraft: (TodayDraft) -> Unit,
) {
    val localeList = LocalConfiguration.current.locales
    val locale = if (localeList.isEmpty) Locale.US else localeList[0]
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(KompasSpacing.space4),
            verticalArrangement = Arrangement.spacedBy(KompasSpacing.space3),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(KompasSpacing.space1),
            ) {
                Text(
                    text = stringResource(R.string.today_how_do_you_feel),
                    modifier = Modifier.align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (sameAsLast != null) {
                    TextButton(
                        onClick = { onDraft(draft.applyLast(sameAsLast, mask)) },
                        modifier = Modifier
                            .heightIn(min = KompasSpacing.minTouchTarget)
                            .testTag(TodayTags.SAME_AS_LAST),
                    ) {
                        Text(text = stringResource(R.string.today_same_as_last))
                    }
                }
            }
            if (draft.bannerVisible(mask)) {
                val copiedAt = Instant.ofEpochMilli(draft.copiedFromEpochMilli ?: 0L)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TodayTags.BANNER)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = stringResource(
                            R.string.today_copied_banner,
                            formatHourMinute(copiedAt, zone, locale),
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (mask and TILE_STRESS != 0) {
                RatingRow(
                    rowKey = "stress",
                    label = stringResource(R.string.label_stress),
                    choiceLabels = stressLabels(),
                    selected = draft.stress,
                    onSelect = { onDraft(draft.toggleRating(RatingField.Stress, it, mask)) },
                )
            }
            if (mask and TILE_PHYSICAL != 0) {
                RatingRow(
                    rowKey = "physical",
                    label = stringResource(R.string.label_physical),
                    choiceLabels = feelingLabels(),
                    selected = draft.physical,
                    onSelect = { onDraft(draft.toggleRating(RatingField.Physical, it, mask)) },
                )
            }
            if (mask and TILE_MENTAL != 0) {
                RatingRow(
                    rowKey = "mental",
                    label = stringResource(R.string.label_mental),
                    choiceLabels = feelingLabels(),
                    selected = draft.mental,
                    onSelect = { onDraft(draft.toggleRating(RatingField.Mental, it, mask)) },
                )
            }
        }
    }
}

@Composable
private fun stressLabels(): List<String> = listOf(
    stringResource(R.string.rating_stress_1),
    stringResource(R.string.rating_stress_2),
    stringResource(R.string.rating_stress_3),
    stringResource(R.string.rating_stress_4),
    stringResource(R.string.rating_stress_5),
)

@Composable
private fun feelingLabels(): List<String> = listOf(
    stringResource(R.string.rating_feel_1),
    stringResource(R.string.rating_feel_2),
    stringResource(R.string.rating_feel_3),
    stringResource(R.string.rating_feel_4),
    stringResource(R.string.rating_feel_5),
)
