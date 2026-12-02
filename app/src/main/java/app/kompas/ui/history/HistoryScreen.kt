package app.kompas.ui.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.domain.checkin.SaveCheckInResult
import app.kompas.domain.checkin.SaveSleepResult
import app.kompas.domain.model.DoseEvent
import app.kompas.domain.model.DoseOutcomeKind
import app.kompas.domain.model.DoseSource
import app.kompas.domain.model.DoseStatus
import app.kompas.domain.model.SleepSource
import app.kompas.domain.model.SymptomTag
import app.kompas.domain.model.TILE_MENTAL
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.TILE_PHYSICAL
import app.kompas.domain.model.TILE_SLEEP
import app.kompas.domain.model.TILE_STRESS
import app.kompas.ui.components.TextPill
import app.kompas.ui.today.SaveFeedback
import app.kompas.ui.today.TodayDraft
import app.kompas.ui.today.TodayScreen
import app.kompas.ui.today.TodayState
import app.kompas.ui.today.displayLabel
import app.kompas.ui.today.toCheckInDraft
import app.kompas.ui.tour.LocalTour
import app.kompas.ui.theme.KompasFullShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class HistoryFilter { ALL, CHECKINS, SLEEP, MEDICATION }

private data class HistoryContext(
    val events: List<DoseEvent>,
    val names: Map<String, String>,
    val tags: List<SymptomTag>,
)

private data class Page(
    val days: List<HistoryDay>,
    val before: LocalDate,
)

private suspend fun loadPage(
    container: AppContainer,
    context: HistoryContext,
    before: LocalDate,
    now: Instant,
): Page? {
    var cursor = before
    val standalone =
        historyDays(emptyList(), emptyList(), emptyList(), context.events.filter { it.occurrenceId == null }, now)
    while (true) {
        val next =
            listOfNotNull(
                container.checkIns.latestDateBefore(cursor),
                container.sleep.latestDateBefore(cursor),
                container.medications.latestDateBefore(cursor),
                standalone.firstOrNull { it.date < cursor }?.date,
            ).maxOrNull() ?: return null
        val start = next.minusDays(29)
        val checkIns = container.checkIns.between(start, next)
        val sleep = container.sleep.between(start, next)
        val occurrences = container.medications.occurrences(start, next)
        val scheduledEvents = occurrences.map { it.id }.chunked(400).flatMap { container.medications.eventsFor(it) }
        val days =
            historyDays(checkIns, sleep, occurrences, context.events + scheduledEvents, now).filter {
                it.date in
                    start..next
            }
        if (days.isNotEmpty()) return Page(days, start)
        cursor = start
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryRoute(container: AppContainer) {
    var generation by remember { mutableIntStateOf(0) }
    var context by remember { mutableStateOf<HistoryContext?>(null) }
    var days by remember { mutableStateOf(emptyList<HistoryDay>()) }
    var before by remember { mutableStateOf<LocalDate?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failure by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var selected by remember { mutableStateOf<HistoryEntry.Dose?>(null) }
    var editing by remember { mutableStateOf<HistoryEntry?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var actionBusy by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val now = container.clock.instant()
    val today = now.atZone(container.zones.zoneId()).toLocalDate()
    val listState = rememberLazyListState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) generation++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(generation) {
        loading = true
        failure = false
        before = null
        context = null
        days = emptyList()
        try {
            context =
                HistoryContext(
                    container.medications.standaloneEvents(),
                    container.medications.medications().associate {
                        it.id to
                            it.name
                    },
                    container.checkIns.historyTags(),
                )
            before = today.plusDays(1)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            context = null
            before = null
            failure = true
        } finally {
            loading = false
        }
    }
    val visible =
        remember(days, filter) {
            days.mapNotNull { day ->
                val rows =
                    day.entries.filter {
                        when (filter) {
                            HistoryFilter.ALL -> true
                            HistoryFilter.CHECKINS -> it is HistoryEntry.Check
                            HistoryFilter.SLEEP -> it is HistoryEntry.Sleep
                            HistoryFilter.MEDICATION -> it is HistoryEntry.Dose
                        }
                    }
                if (rows.isEmpty()) null else day.copy(entries = rows)
            }
        }
    val nearEnd by remember(listState, visible.size) {
        derivedStateOf {
            (
                listState.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: 0
            ) >= visible.size
        }
    }
    LaunchedEffect(before, nearEnd, context) {
        val cursor = before ?: return@LaunchedEffect
        val current = context ?: return@LaunchedEffect
        if (!nearEnd) return@LaunchedEffect
        loading = true
        try {
            val page = loadPage(container, current, cursor, now)
            if (page == null) {
                before = null
            } else {
                days = days + page.days
                before = page.before
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure = true
            before = null
        } finally {
            loading = false
        }
    }
    if (editing != null) {
        HistoryEdit(container, editing!!, context?.tags.orEmpty(), onBack = { editing = null }, onSaved = {
            editing = null
            generation++
        })
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HistoryFilter.entries.forEach { value ->
                val label =
                    when (value) {
                        HistoryFilter.ALL -> R.string.filter_all
                        HistoryFilter.CHECKINS -> R.string.filter_checkins
                        HistoryFilter.SLEEP -> R.string.filter_sleep
                        HistoryFilter.MEDICATION -> R.string.filter_medication
                    }
                FilterChip(
                    selected = filter == value,
                    onClick = { filter = value },
                    label = { Text(stringResource(label)) },
                )
            }
        }
        Box(Modifier.fillMaxSize().testTag("history-days-${visible.size}")) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().testTag("history-list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (visible.isEmpty() &&
                    before == null &&
                    !loading &&
                    !failure
                ) {
                    item { Text(stringResource(R.string.history_empty)) }
                }
                if (failure) {
                    item {
                        Text(stringResource(R.string.history_load_failed))
                        TextButton(onClick = { generation++ }) { Text(stringResource(R.string.action_retry)) }
                    }
                }
                items(visible, key = { it.date.toString() }) { day ->
                    HistoryDayCard(day, today, context, onSelect = {
                        actionError = false
                        if (it is HistoryEntry.Dose) selected = it else editing = it
                    })
                }
                if (loading || before != null) item { CircularProgressIndicator(Modifier.padding(12.dp)) }
            }
        }
    }
    val androidContext = LocalContext.current
    selected?.let { row ->
        val old = row.outcome.event
        val zone = old?.zoneId ?: row.occurrence?.zoneId ?: container.zones.zoneId()
        val initialStatus = when (row.outcome.kind) {
            DoseOutcomeKind.TAKEN -> DoseStatus.TAKEN
            DoseOutcomeKind.SKIPPED -> DoseStatus.SKIPPED
            DoseOutcomeKind.UNKNOWN -> DoseStatus.UNKNOWN
            DoseOutcomeKind.NO_RECORD -> null
        }
        var choice by remember(row.key) { mutableStateOf(initialStatus) }
        var pickingTime by remember(row.key) { mutableStateOf(false) }
        val locales = LocalConfiguration.current.locales
        val locale = if (locales.isEmpty) Locale.US else locales[0]
        val date = row.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        val time = row.occurrence?.localTime ?: row.sortAt.atZone(zone).toLocalTime()
        val initialTime = old?.actualAtUtc?.atZone(zone)?.toLocalTime() ?: time
        val timePicker = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = android.text.format.DateFormat.is24HourFormat(androidContext),
        )
        val timeText = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        val statusText = when (row.outcome.kind) {
            DoseOutcomeKind.TAKEN -> old?.actualAtUtc?.let {
                stringResource(R.string.history_taken_at, it.atZone(zone).toLocalTime().format(
                    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale),
                ))
            } ?: stringResource(R.string.outcome_taken)
            DoseOutcomeKind.SKIPPED -> stringResource(R.string.outcome_skipped)
            DoseOutcomeKind.UNKNOWN -> stringResource(R.string.outcome_unknown)
            DoseOutcomeKind.NO_RECORD -> stringResource(R.string.outcome_none)
        }
        fun record(status: DoseStatus, at: Instant?) {
            if (actionBusy) return
            actionBusy = true
            scope.launch {
                try {
                    container.recordDose.record(
                        container.ids.newId(), row.medicationId, row.occurrence?.id, status, at, zone,
                        old?.actualDoseAmount, old?.actualDoseUnit, null, DoseSource.APP, old?.id,
                    )
                    selected = null
                    generation++
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    actionError = true
                } finally {
                    actionBusy = false
                }
            }
        }
        HistorySheet(
            visible = !confirming && !pickingTime,
            title = context?.names?.get(row.medicationId).orEmpty(),
            onDismiss = { if (!actionBusy) selected = null },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.history_dose_datetime, date, timeText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.history_current_status, statusText),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(stringResource(R.string.history_choose_status), style = MaterialTheme.typography.titleSmall)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        DoseStatus.TAKEN to R.string.outcome_taken,
                        DoseStatus.SKIPPED to R.string.outcome_skipped,
                        DoseStatus.UNKNOWN to R.string.outcome_unknown,
                    ).forEach { (status, label) ->
                        val checked = choice == status
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .testTag("history-dose-status-${status.name}")
                                    .selectable(selected = checked, enabled = !actionBusy, role = Role.RadioButton) { choice = status }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = checked, onClick = null, enabled = !actionBusy)
                                Text(stringResource(label), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                if (actionError) Text(stringResource(R.string.history_action_failed))
                HistoryPrimaryAction(
                    text = stringResource(R.string.action_save),
                    enabled = !actionBusy && choice != null && (choice != initialStatus || choice == DoseStatus.TAKEN),
                    modifier = Modifier.fillMaxWidth().testTag("history-dose-save"),
                    onClick = {
                        val status = choice ?: return@HistoryPrimaryAction
                        if (status == DoseStatus.TAKEN) {
                            pickingTime = true
                        } else {
                            record(status, null)
                        }
                    },
                )
                if (old != null) {
                    TextPill(
                        text = stringResource(R.string.history_delete_record),
                        enabled = !actionBusy,
                        modifier = Modifier.fillMaxWidth().testTag("history-dose-delete"),
                        onClick = { confirming = true },
                    )
                }
                TextPill(
                    text = stringResource(R.string.action_cancel),
                    enabled = !actionBusy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { selected = null },
                )
            }
        }
        HistorySheet(
            visible = pickingTime && !confirming,
            title = stringResource(R.string.history_time_taken),
            onDismiss = { if (!actionBusy) pickingTime = false },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimePicker(state = timePicker, modifier = Modifier.align(Alignment.CenterHorizontally))
                if (actionError) Text(stringResource(R.string.history_action_failed))
                HistoryPrimaryAction(
                    text = stringResource(R.string.action_save),
                    enabled = !actionBusy,
                    modifier = Modifier.fillMaxWidth().testTag("history-time-save"),
                    onClick = {
                        record(DoseStatus.TAKEN, row.date.atTime(timePicker.hour, timePicker.minute).atZone(zone).toInstant())
                    },
                )
                TextPill(
                    text = stringResource(R.string.action_back),
                    enabled = !actionBusy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { pickingTime = false },
                )
            }
        }
        HistorySheet(
            visible = confirming,
            title = stringResource(R.string.history_delete_dose_title),
            onDismiss = { if (!actionBusy) confirming = false },
        ) {
            Text(
                stringResource(if (row.occurrence == null) R.string.history_delete_permanent else R.string.history_delete_scheduled),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionError) Text(stringResource(R.string.history_action_failed))
            HistoryPrimaryAction(
                text = stringResource(R.string.action_delete),
                enabled = !actionBusy,
                modifier = Modifier.fillMaxWidth().testTag("history-confirm-delete"),
                onClick = {
                    actionBusy = true
                    scope.launch {
                        try {
                            val ids = if (row.occurrence != null) {
                                container.medications.eventsFor(listOf(row.occurrence.id)).map { it.id }
                            } else {
                                standaloneChain(row, context?.events.orEmpty()).map { it.id }
                            }
                            container.medications.deleteOutcomeEvents(ids)
                            confirming = false
                            selected = null
                            generation++
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            actionError = true
                        } finally {
                            actionBusy = false
                        }
                    }
                },
            )
            TextPill(
                text = stringResource(R.string.action_cancel),
                enabled = !actionBusy,
                modifier = Modifier.fillMaxWidth(),
                onClick = { confirming = false },
            )
        }
    }
}

@Composable
private fun HistoryPrimaryAction(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = KompasFullShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceContainerHighest,
            disabledContentColor = colors.outline,
        ),
    ) { Text(text) }
}

private fun standaloneChain(
    row: HistoryEntry.Dose,
    events: List<DoseEvent>,
): List<DoseEvent> {
    val root = row.key.removePrefix("event:")
    val found = mutableSetOf(root)
    var changed: Boolean
    do {
        changed = false
        events.filter { it.occurrenceId == null && it.supersedesEventId in found }.forEach {
            if (found.add(it.id)) {
                changed = true
            }
        }
    } while (changed)
    return events.filter { it.id in found && it.occurrenceId == null }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryDayCard(
    day: HistoryDay,
    today: LocalDate,
    context: HistoryContext?,
    onSelect: (HistoryEntry) -> Unit,
) {
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) Locale.US else locales[0]
    val dateLabel =
        when (day.date) {
            today -> stringResource(R.string.history_today)
            today.minusDays(1) -> stringResource(R.string.history_yesterday)
            else -> day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        }
    val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            dateLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column {
                day.entries.forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .testTag("history-row-${entry.key}")
                            .clickable {
                                onSelect(entry)
                            }.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val time =
                            when (entry) {
                                is HistoryEntry.Check ->
                                    entry.value.experiencedAtUtc
                                        .atZone(
                                            entry.value.zoneId,
                                        ).toLocalTime()
                                        .format(timeFormat)
                                is HistoryEntry.Sleep -> ""
                                is HistoryEntry.Dose ->
                                    entry.occurrence?.localTime?.format(timeFormat)
                                        ?: entry.sortAt
                                            .atZone(
                                                entry.outcome.event?.zoneId ?: java.time.ZoneOffset.UTC,
                                            ).toLocalTime()
                                            .format(timeFormat)
                            }
                        Text(
                            time,
                            Modifier.widthIn(min = 40.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            when (entry) {
                                is HistoryEntry.Check -> {
                                    val c = entry.value
                                    val stress =
                                        listOf(
                                            R.string.rating_stress_1,
                                            R.string.rating_stress_2,
                                            R.string.rating_stress_3,
                                            R.string.rating_stress_4,
                                            R.string.rating_stress_5,
                                        )
                                    val feeling =
                                        listOf(
                                            R.string.rating_feel_1,
                                            R.string.rating_feel_2,
                                            R.string.rating_feel_3,
                                            R.string.rating_feel_4,
                                            R.string.rating_feel_5,
                                        )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        c.stress?.let {
                                            HistoryTag(
                                                stringResource(
                                                    R.string.history_tag,
                                                    stringResource(R.string.label_stress),
                                                    stringResource(
                                                        stress[
                                                            it -
                                                                1,
                                                        ],
                                                    ),
                                                ),
                                            )
                                        }
                                        c.physical?.let {
                                            HistoryTag(
                                                stringResource(
                                                    R.string.history_tag,
                                                    stringResource(R.string.history_short_physical),
                                                    stringResource(
                                                        feeling[
                                                            it -
                                                                1,
                                                        ],
                                                    ),
                                                ),
                                            )
                                        }
                                        c.mental?.let {
                                            HistoryTag(
                                                stringResource(
                                                    R.string.history_tag,
                                                    stringResource(R.string.history_short_mental),
                                                    stringResource(
                                                        feeling[
                                                            it -
                                                                1,
                                                        ],
                                                    ),
                                                ),
                                            )
                                        }
                                        c.painIntensity?.let {
                                            HistoryTag(
                                                stringResource(R.string.notes_pain_value, it),
                                            )
                                        }
                                        context?.tags?.filter { it.id in c.tagIds }?.forEach {
                                            HistoryTag(
                                                it.displayLabel(),
                                            )
                                        }
                                    }
                                    c.note?.let {
                                        Text(
                                            it,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                                is HistoryEntry.Sleep ->
                                    Text(
                                        stringResource(
                                            R.string.history_tag,
                                            stringResource(R.string.filter_sleep),
                                            stringResource(
                                                R.string.sleep_duration_hm,
                                                entry.value.durationMinutes / 60,
                                                entry.value.durationMinutes % 60,
                                            ),
                                        ),
                                    )
                                is HistoryEntry.Dose -> {
                                    Text(
                                        context?.names?.get(entry.medicationId).orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    val status =
                                        when (entry.outcome.kind) {
                                            DoseOutcomeKind.TAKEN -> {
                                                val at = entry.outcome.event?.actualAtUtc
                                                if (at == null) {
                                                    stringResource(R.string.outcome_taken)
                                                } else {
                                                    stringResource(
                                                        R.string.history_taken_at,
                                                        at
                                                            .atZone(entry.outcome.event.zoneId)
                                                            .toLocalTime()
                                                            .format(timeFormat),
                                                    )
                                                }
                                            }
                                            DoseOutcomeKind.SKIPPED -> stringResource(R.string.outcome_skipped)
                                            DoseOutcomeKind.UNKNOWN -> stringResource(R.string.outcome_unknown)
                                            DoseOutcomeKind.NO_RECORD -> stringResource(R.string.outcome_none)
                                        }
                                    HistoryTag(status, entry.outcome.kind == DoseOutcomeKind.TAKEN)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTag(
    label: String,
    primary: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (primary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun HistoryEdit(
    container: AppContainer,
    entry: HistoryEntry,
    tags: List<SymptomTag>,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    var confirmingDelete by rememberSaveable(entry.key) { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = !confirmingDelete && !deleting, onBack = onBack)
    val resources = LocalResources.current
    var currentTags by remember(entry.key) {
        val selected = (entry as? HistoryEntry.Check)?.value?.tagIds.orEmpty()
        mutableStateOf(tags.filter { it.archivedAtUtc == null || it.id in selected })
    }
    val check = (entry as? HistoryEntry.Check)?.value
    val sleep = (entry as? HistoryEntry.Sleep)?.value
    val initial =
        remember(entry.key) {
            TodayDraft(
                stress = check?.stress,
                physical = check?.physical,
                mental = check?.mental,
                note = check?.note.orEmpty(),
                pain = check?.painIntensity,
                tagIds = check?.tagIds.orEmpty(),
                notesOpen = check?.note != null || check?.painIntensity != null || !check?.tagIds.isNullOrEmpty(),
                sleepMinutes = sleep?.durationMinutes,
                sleepReused = sleep?.source == SleepSource.REUSED_CONFIRMED,
                sleepEditorOpen = sleep != null,
            )
        }
    val state = rememberSaveable(entry.key, saver = TodayState.Saver) { TodayState(initial) }
    val mask = if (sleep != null) TILE_SLEEP else TILE_STRESS or TILE_PHYSICAL or TILE_MENTAL or TILE_NOTES
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(LocalTour provides null) {
                TodayScreen(
                    state,
                    mask,
                    presets = listOf(360, 420, 480, 540),
                    yesterdayMinutes = null,
                    savedSleepMinutes = null,
                    savedSleepReused = false,
                    now =
                        container.clock
                            .instant()
                            .atZone(container.zones.zoneId())
                            .toLocalTime(),
                    zone = check?.zoneId ?: sleep?.zoneId ?: container.zones.zoneId(),
                    sameAsLast = null,
                    tags = currentTags,
                    onSave = { draft ->
                        try {
                            val result =
                                if (check != null) {
                                    container.saveCheckIn.edit(
                                        check,
                                        draft.toCheckInDraft(check.experiencedAtUtc, check.zoneId, mask, null),
                                    ) is SaveCheckInResult.Saved
                                } else if (sleep != null && draft.sleepMinutes != null) {
                                    container.saveSleep.save(
                                        sleep.wakeDate,
                                        draft.sleepMinutes,
                                        if (draft.sleepReused) SleepSource.REUSED_CONFIRMED else SleepSource.MANUAL,
                                        sleep.zoneId,
                                    ) is SaveSleepResult.Saved
                                } else {
                                    false
                                }
                            if (result) {
                                onSaved()
                                SaveFeedback.Saved
                            } else {
                                SaveFeedback.Failed(resources.getString(R.string.error_range), false)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            SaveFeedback.Failed(resources.getString(R.string.history_action_failed), true)
                        }
                    },
                    onUndo = { false },
                    onCreateTag = { name ->
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            null
                        } else {
                            try {
                                val tag =
                                    SymptomTag(
                                        container.ids.newId(),
                                        trimmed,
                                        trimmed,
                                        false,
                                        null,
                                        currentTags.size + 1,
                                    )
                                container.checkIns.addTag(tag)
                                currentTags = currentTags + tag
                                tag
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                        }
                    },
                    footer = {
                        TextButton(
                            enabled = !state.saving && !state.undoPending && !deleting,
                            onClick = { deleteError = false; confirmingDelete = true },
                            modifier = Modifier.fillMaxWidth().testTag("history-delete-entry"),
                        ) { Text(stringResource(R.string.history_delete_entry)) }
                    },
                )
            }
        }
    }
    HistorySheet(
        visible = confirmingDelete,
        title = stringResource(if (check != null) R.string.history_delete_checkin_title else R.string.history_delete_sleep_title),
        onDismiss = { if (!deleting) confirmingDelete = false },
    ) {
        Text(
            stringResource(R.string.history_delete_permanent),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (deleteError) Text(stringResource(R.string.history_action_failed))
        HistoryPrimaryAction(
            text = stringResource(R.string.action_delete),
            enabled = !deleting,
            modifier = Modifier.fillMaxWidth().testTag("history-confirm-delete"),
            onClick = {
                deleting = true
                scope.launch {
                    try {
                        if (check != null) container.checkIns.delete(check.id)
                        if (sleep != null) container.sleep.delete(sleep.id)
                        confirmingDelete = false
                        onSaved()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        deleteError = true
                    } finally {
                        deleting = false
                    }
                }
            },
        )
        TextPill(
            text = stringResource(R.string.action_cancel),
            enabled = !deleting,
            modifier = Modifier.fillMaxWidth(),
            onClick = { confirmingDelete = false },
        )
    }
}
