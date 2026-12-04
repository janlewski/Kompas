package app.kompas.ui.medications

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.ui.notify.NotificationPermissionPrompt
import app.kompas.domain.medication.*
import app.kompas.domain.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private data class MedRow(val medication: Medication, val versions: List<ScheduleVersion>)
private data class DoseRow(val occurrence: DoseOccurrence, val outcome: DoseOutcome, val name: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedsScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf(emptyList<MedRow>()) }
    var doses by remember { mutableStateOf(emptyList<DoseRow>()) }
    var generation by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<MedRow?>(null) }
    var adding by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<DoseRow?>(null) }
    var prn by remember { mutableStateOf<MedRow?>(null) }
    var confirmStop by remember { mutableStateOf<MedRow?>(null) }
    var confirmArchive by remember { mutableStateOf<MedRow?>(null) }
    var failure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val today = LocalDate.now(container.zones.zoneId())
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) generation++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(generation) {
        try {
            val meds = container.medications.medications().map { MedRow(it, container.medications.versions(it.id)) }
            val occurrences = container.medications.occurrences(today, today)
                .filter { it.state == DoseOccurrenceState.PLANNED }.sortedBy { it.localTime }
            val events = occurrences.map { it.id }.chunked(400).flatMap { container.medications.eventsFor(it) }.groupBy { it.occurrenceId }
            rows = meds
            doses = occurrences.map { o -> DoseRow(o, DoseOutcomeResolver.resolve(events[o.id].orEmpty()), meds.find { it.medication.id == o.medicationId }?.medication?.name.orEmpty()) }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { failure = true }
    }
    fun action(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { block(); generation++; failure = false } catch (e: CancellationException) { throw e } catch (_: Exception) { failure = true } finally { busy = false }
        }
    }
    if (adding || editing != null) {
        BackHandler { adding = false; editing = null }
        MedicationEditor(container, editing, busy, onCancel = { adding = false; editing = null }, onSave = { med, version ->
            action {
                if (med == null) container.saveSchedule.create(version.first.name, version.first.strengthText, version.first.form, version.second)
                else container.saveSchedule.replaceVersion(med.medication.id, version.second, version.first)
                container.scheduler.reconcile("med")
                adding = false; editing = null
            }
        })
        if (failure) Text(stringResource(R.string.error_save_failed))
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (failure) Text(stringResource(R.string.error_db), color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.meds_today), style = MaterialTheme.typography.titleLarge)
        if (doses.isEmpty()) Text(stringResource(R.string.meds_no_doses))
        doses.forEach { row ->
            ElevatedCard(Modifier.fillMaxWidth().testTag("med-dose-${row.occurrence.id}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.name, style = MaterialTheme.typography.titleSmall)
                    Text(listOfNotNull(listOfNotNull(row.occurrence.plannedDoseAmount, row.occurrence.plannedDoseUnit).joinToString(" ").ifBlank { null }, row.occurrence.localTime.format(DateTimeFormatter.ofPattern("HH:mm"))).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    if (row.outcome.kind == DoseOutcomeKind.NO_RECORD) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { selected = row }) { Text(stringResource(R.string.action_taken)) }
                            FilledTonalButton(onClick = { action { record(container, row, DoseStatus.SKIPPED, null) } }) { Text(stringResource(R.string.action_skip)) }
                            TextButton(onClick = { selected = row }) { Text(stringResource(R.string.meds_more)) }
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { selected = row }, label = { Text(outcomeText(row.outcome)) })
                            TextButton(onClick = { selected = row }) { Text(stringResource(R.string.action_correct)) }
                        }
                    }
                }
            }
        }
        val active = rows.filter { it.medication.archivedAtUtc == null }
        val prns = active.filter { OccurrenceGenerator.versionOn(it.versions, today)?.kind == ScheduleKind.PRN }
        if (prns.isNotEmpty()) {
            Text(stringResource(R.string.meds_as_needed), style = MaterialTheme.typography.titleLarge)
            prns.forEach { row ->
                ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                    Text(row.medication.name, style = MaterialTheme.typography.titleSmall)
                    FilledTonalButton(onClick = { prn = row }) { Text(stringResource(R.string.log_dose)) }
                } }
            }
        }
        Text(stringResource(R.string.meds_list), style = MaterialTheme.typography.titleLarge)
        if (rows.isEmpty()) Text(stringResource(R.string.meds_empty))
        active.forEach { row ->
            val current = OccurrenceGenerator.versionOn(row.versions, today) ?: row.versions.maxByOrNull { it.versionNo }
            ElevatedCard(Modifier.fillMaxWidth().testTag("medication-${row.medication.id}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(row.medication.name, style = MaterialTheme.typography.titleMedium)
                    current?.let { Text(versionSummary(it), style = MaterialTheme.typography.bodySmall) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { editing = row }) { Text(stringResource(R.string.action_edit)) }
                        if (current?.kind != ScheduleKind.STOPPED) TextButton(onClick = { confirmStop = row }) { Text(stringResource(R.string.stop_medication)) }
                        if (current?.kind == ScheduleKind.STOPPED && row.versions.map { it.effectiveFromDate }.filter { it.isAfter(today) }.none { OccurrenceGenerator.versionOn(row.versions, it)?.kind != ScheduleKind.STOPPED }) TextButton(onClick = { confirmArchive = row }) { Text(stringResource(R.string.archive_medication)) }
                    }
                    Text(stringResource(R.string.version_history), style = MaterialTheme.typography.titleSmall)
                    row.versions.sortedByDescending { it.versionNo }.forEach { Text("${it.effectiveFromDate} · ${versionSummary(it)}", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        val archived = rows.filter { it.medication.archivedAtUtc != null }
        if (archived.isNotEmpty()) {
            Text(stringResource(R.string.archived), style = MaterialTheme.typography.titleLarge)
            archived.forEach { row ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(row.medication.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.version_history), style = MaterialTheme.typography.titleSmall)
                        row.versions.sortedByDescending { it.versionNo }.forEach { Text("${it.effectiveFromDate} · ${versionSummary(it)}", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_medication)) }
        Text(stringResource(R.string.med_disclaimer), style = MaterialTheme.typography.bodySmall)
        NotificationPermissionPrompt(container)
    }
    selected?.let { row -> DoseDialog(row.name, row.outcome, onDismiss = { selected = null }) { status, time ->
        action { record(container, row, status, time); selected = null }
    } }
    prn?.let { row -> DoseDialog(row.medication.name, null, onDismiss = { prn = null }) { status, time ->
        action {
            val zone = container.zones.zoneId()
            container.recordDose.record(container.ids.newId(), row.medication.id, null, status, time?.atDate(today)?.atZone(zone)?.toInstant(), zone, null, null, null, DoseSource.APP, null)
            prn = null
        }
    } }
    confirmStop?.let { row -> ConfirmDialog(R.string.stop_medication, R.string.meds_stop_confirm, onDismiss = { confirmStop = null }) {
        action { container.saveSchedule.stop(row.medication.id, today, container.zones.zoneId()); container.scheduler.reconcile("med"); confirmStop = null }
    } }
    confirmArchive?.let { row -> ConfirmDialog(R.string.archive_medication, R.string.meds_archive_confirm, onDismiss = { confirmArchive = null }) {
        action { container.medications.archive(row.medication.id, container.clock.instant()); confirmArchive = null }
    } }
}

private suspend fun record(container: AppContainer, row: DoseRow, status: DoseStatus, time: LocalTime?) {
    val zone = container.zones.zoneId()
    container.recordDose.record(container.ids.newId(), row.occurrence.medicationId, row.occurrence.id, status, time?.atDate(LocalDate.now(zone))?.atZone(zone)?.toInstant(), zone, null, null, null, DoseSource.APP, row.outcome.event?.id)
    container.scheduler.reconcile("med")
}

@Composable
private fun outcomeText(outcome: DoseOutcome): String = when (outcome.kind) {
    DoseOutcomeKind.TAKEN -> outcome.event?.actualAtUtc?.let { stringResource(R.string.history_taken_at, it.atZone(itZone(outcome)).toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))) } ?: stringResource(R.string.outcome_taken)
    DoseOutcomeKind.SKIPPED -> stringResource(R.string.outcome_skipped)
    DoseOutcomeKind.UNKNOWN -> stringResource(R.string.outcome_unknown)
    DoseOutcomeKind.NO_RECORD -> stringResource(R.string.outcome_none)
}
private fun itZone(outcome: DoseOutcome) = outcome.event?.zoneId ?: ZoneId.systemDefault()

@Composable
private fun versionSummary(version: ScheduleVersion): String {
    val kind = stringResource(when (version.kind) { ScheduleKind.SCHEDULED -> R.string.kind_scheduled; ScheduleKind.PRN -> R.string.kind_prn; ScheduleKind.STOPPED -> R.string.meds_stopped })
    val locale = LocalConfiguration.current.locales[0]
    val days = DayOfWeek.entries.filter { WeekMask.contains(version.daysOfWeekMask, it) }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    return listOfNotNull(kind, listOfNotNull(version.doseAmount, version.doseUnit).joinToString(" ").ifBlank { null }, version.times.sorted().joinToString(", ") { it.format(DateTimeFormatter.ofPattern("HH:mm")) }.ifBlank { null }, days.takeIf { version.kind == ScheduleKind.SCHEDULED }).joinToString(" · ")
}

@Composable
private fun ConfirmDialog(title: Int, message: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(title)) }, text = { Text(stringResource(message)) }, confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(title)) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } })
}

@Composable
private fun DoseDialog(name: String, outcome: DoseOutcome?, onDismiss: () -> Unit, onSave: (DoseStatus, LocalTime?) -> Unit) {
    val context = LocalContext.current
    var time by remember { mutableStateOf(LocalTime.now().withSecond(0).withNano(0)) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(name) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            outcome?.let { Text(outcomeText(it)) }
            OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> time = LocalTime.of(h, m) }, time.hour, time.minute, true).show() }) { Text(stringResource(R.string.meds_taken_time, time.format(DateTimeFormatter.ofPattern("HH:mm")))) }
            Button(onClick = { onSave(DoseStatus.TAKEN, time) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_taken)) }
            FilledTonalButton(onClick = { onSave(DoseStatus.SKIPPED, null) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_skipped)) }
            TextButton(onClick = { onSave(DoseStatus.UNKNOWN, null) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.outcome_unknown)) }
        }
    }, confirmButton = {}, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationEditor(
    container: AppContainer,
    row: MedRow?,
    busy: Boolean,
    onCancel: () -> Unit,
    onSave: (MedRow?, Pair<Medication, ScheduleVersion>) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now(container.zones.zoneId())
    val initial = remember(row) { row?.versions?.maxByOrNull { it.versionNo } }
    var name by remember(row) { mutableStateOf(row?.medication?.name.orEmpty()) }
    var strength by remember(row) { mutableStateOf(row?.medication?.strengthText.orEmpty()) }
    var form by remember(row) { mutableStateOf(row?.medication?.form.orEmpty()) }
    var kind by remember(row) { mutableStateOf(if (initial?.kind == ScheduleKind.PRN) ScheduleKind.PRN else ScheduleKind.SCHEDULED) }
    var amount by remember(row) { mutableStateOf(initial?.doseAmount.orEmpty()) }
    var unit by remember(row) { mutableStateOf(initial?.doseUnit.orEmpty()) }
    var times by remember(row) { mutableStateOf(initial?.times?.takeIf { it.isNotEmpty() } ?: listOf(LocalTime.of(8, 0))) }
    var days by remember(row) { mutableIntStateOf(initial?.daysOfWeekMask ?: WeekMask.ALL_DAYS) }
    var date by remember(row) { mutableStateOf(today) }
    var importance by remember(row) { mutableStateOf(initial?.importance ?: MedImportance.STANDARD) }
    var instructions by remember(row) { mutableStateOf(initial?.instructions.orEmpty()) }
    var errors by remember { mutableStateOf(emptyList<ScheduleProblem>()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(if (row == null) R.string.add_medication else R.string.meds_edit), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.field_name)) }, modifier = Modifier.fillMaxWidth(), isError = ScheduleProblem.NAME in errors)
        if (ScheduleProblem.NAME in errors) Text(stringResource(R.string.error_name), color = MaterialTheme.colorScheme.error)
        OutlinedTextField(strength, { strength = it }, label = { Text(stringResource(R.string.field_strength)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(form, { form = it }, label = { Text(stringResource(R.string.field_form)) }, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = kind == ScheduleKind.SCHEDULED, onClick = { kind = ScheduleKind.SCHEDULED }, label = { Text(stringResource(R.string.kind_scheduled)) })
            FilterChip(selected = kind == ScheduleKind.PRN, onClick = { kind = ScheduleKind.PRN }, label = { Text(stringResource(R.string.kind_prn)) })
        }
        if (kind == ScheduleKind.SCHEDULED) {
            OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.field_dose)) }, modifier = Modifier.fillMaxWidth(), isError = ScheduleProblem.DOSE_AMOUNT in errors)
            if (ScheduleProblem.DOSE_AMOUNT in errors) Text(stringResource(R.string.error_dose), color = MaterialTheme.colorScheme.error)
            OutlinedTextField(unit, { unit = it }, label = { Text(stringResource(R.string.field_unit)) }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.field_time), style = MaterialTheme.typography.titleSmall)
            times.forEachIndexed { index, time ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> times = times.toMutableList().also { it[index] = LocalTime.of(h, m) } }, time.hour, time.minute, true).show() }) { Text(time.format(DateTimeFormatter.ofPattern("HH:mm"))) }
                    TextButton(onClick = { times = times.filterIndexed { i, _ -> i != index } }) { Text(stringResource(R.string.meds_remove_time, time.format(DateTimeFormatter.ofPattern("HH:mm")))) }
                }
            }
            OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> times = times + LocalTime.of(h, m) }, 8, 0, true).show() }, enabled = times.size < 12) { Text(stringResource(R.string.meds_add_time)) }
            if (ScheduleProblem.TIMES in errors) Text(stringResource(R.string.error_times), color = MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.meds_days), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(selected = WeekMask.contains(days, day), onClick = { days = days xor WeekMask.bit(day) }, label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) })
                }
            }
            if (ScheduleProblem.DAYS in errors) Text(stringResource(R.string.error_days), color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(onClick = { DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) }, date.year, date.monthValue - 1, date.dayOfMonth).apply { datePicker.minDate = today.atStartOfDay(container.zones.zoneId()).toInstant().toEpochMilli() }.show() }) { Text(stringResource(R.string.meds_effective_date, date.toString())) }
        if (kind == ScheduleKind.SCHEDULED) {
            Text(stringResource(R.string.meds_importance), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MedImportance.entries.forEach { value -> FilterChip(selected = importance == value, onClick = { importance = value }, label = { Text(stringResource(if (value == MedImportance.STANDARD) R.string.importance_standard else R.string.importance_important)) }) }
            }
        }
        OutlinedTextField(instructions, { instructions = it }, label = { Text(stringResource(R.string.field_instructions)) }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.med_disclaimer), style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            errors = ScheduleRules.validate(name, amount.ifBlank { null }.takeIf { kind == ScheduleKind.SCHEDULED }, times, days, initial?.fixedZoneId?.id, kind == ScheduleKind.SCHEDULED)
            if (errors.isEmpty()) {
                val med = (row?.medication ?: Medication(container.ids.newId(), "", null, null, container.clock.instant(), null)).copy(name = name.trim(), strengthText = strength.trim().ifBlank { null }, form = form.trim().ifBlank { null })
                val version = ScheduleVersion(container.ids.newId(), med.id, 1, date, kind, amount.trim().ifBlank { null }, unit.trim().ifBlank { null }, days, initial?.zonePolicy ?: ZonePolicy.FOLLOW_DEVICE, initial?.fixedZoneId, importance, instructions.trim().ifBlank { null }, container.clock.instant(), if (kind == ScheduleKind.SCHEDULED) times else emptyList())
                onSave(row, med to version)
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_save)) }
        TextButton(onClick = onCancel, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_cancel)) }
    }
}
