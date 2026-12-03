package app.kompas.ui.reminders

import android.app.NotificationManager
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.domain.medication.WeekMask
import app.kompas.domain.model.*
import app.kompas.platform.notify.Channels
import app.kompas.ui.notify.NotificationPermissionPrompt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.UUID

@Composable
fun RemindersScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf(emptyList<CheckInReminder>()) }
    var quiet by remember { mutableStateOf(QuietHours()) }
    var settings by remember { mutableStateOf(AppSettings()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<CheckInReminder?>(null) }
    var editingQuiet by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CheckInReminder?>(null) }
    var generation by remember { mutableIntStateOf(0) }
    var testSent by remember { mutableStateOf<Int?>(null) }
    var showMedicationSettings by remember { mutableStateOf(false) }
    var showTests by remember { mutableStateOf(false) }
    LaunchedEffect(generation) {
        try {
            rows = container.reminders.all().sortedBy { it.localTime }
            quiet = container.reminders.quietHours()
            settings = container.settings.get()
            loaded = true
        } catch (e: CancellationException) { throw e } catch (_: Exception) { failure = true }
    }
    fun save(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
                container.scheduler.reconcile("reminders")
                generation++
                failure = false
            } catch (e: CancellationException) { throw e } catch (_: Exception) { failure = true } finally { busy = false }
        }
    }
    if (editor != null) {
        val row = editor!!
        BackHandler { editor = null }
        ReminderEditor(row, rows, busy, isNew = rows.none { it.id == row.id }, onCancel = { editor = null }, onSave = { updated ->
            save { container.reminders.save(updated); editor = null }
        })
        if (failure) Text(stringResource(R.string.error_save_failed))
        return
    }
    if (editingQuiet) {
        BackHandler { editingQuiet = false }
        QuietEditor(quiet, busy, onCancel = { editingQuiet = false }, onSave = { updated ->
            save { container.reminders.saveQuietHours(updated); editingQuiet = false }
        })
        if (failure) Text(stringResource(R.string.error_save_failed))
        return
    }
    deleting?.let { row ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.reminders_delete_title)) },
            text = { Text(stringResource(R.string.reminders_delete_body, row.localTime.format(timeFormat))) },
            confirmButton = { TextButton(enabled = !busy, onClick = { save { container.reminders.delete(row.id); deleting = null } }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } })
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumeCount by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumeCount++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (failure) Text(stringResource(R.string.error_db), color = MaterialTheme.colorScheme.error)
        if (!loaded) { Text(stringResource(R.string.loading)); return@Column }
        Text(stringResource(R.string.reminders_checkins_heading), style = MaterialTheme.typography.titleLarge)
        if (rows.isEmpty()) Text(stringResource(R.string.reminders_empty))
        rows.forEach { row ->
            ElevatedCard(Modifier.fillMaxWidth().testTag("reminder-${row.id}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.localTime.format(timeFormat), style = MaterialTheme.typography.titleLarge)
                    Text(daysText(row.daysOfWeekMask), style = MaterialTheme.typography.bodyMedium)
                    row.label?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(if (row.enabled) R.string.reminders_active else R.string.reminders_paused), modifier = Modifier.weight(1f))
                        val switchLabel = stringResource(R.string.reminders_switch_label, row.localTime.format(timeFormat), daysText(row.daysOfWeekMask))
                        Switch(modifier = Modifier.semantics { contentDescription = switchLabel }, checked = row.enabled, enabled = !busy, onCheckedChange = { enabled -> save { container.reminders.save(row.copy(enabled = enabled)) } })
                    }
                    FlowActions {
                        val editLabel = stringResource(R.string.reminders_edit_action, row.localTime.format(timeFormat), daysText(row.daysOfWeekMask))
                        val deleteLabel = stringResource(R.string.reminders_delete_action, row.localTime.format(timeFormat), daysText(row.daysOfWeekMask))
                        TextButton(modifier = Modifier.semantics { contentDescription = editLabel }, onClick = { editor = row }, enabled = !busy) { Text(stringResource(R.string.action_edit)) }
                        TextButton(modifier = Modifier.semantics { contentDescription = deleteLabel }, onClick = { deleting = row }, enabled = !busy) { Text(stringResource(R.string.action_delete)) }
                    }
                }
            }
        }
        if (hasOverlap(rows)) Text(stringResource(R.string.overlap_warning))
        Button(onClick = { editor = CheckInReminder(UUID.randomUUID().toString(), LocalTime.of(9, 0), WeekMask.ALL_DAYS, true, null, container.clock.instant()) }, enabled = !busy) { Text(stringResource(R.string.add_reminder)) }
        HorizontalDivider()
        Text(stringResource(R.string.quiet_hours), style = MaterialTheme.typography.titleLarge)
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (quiet.enabled) R.string.reminders_quiet_on else R.string.reminders_quiet_off), style = MaterialTheme.typography.titleSmall)
                if (quiet.enabled) {
                    Text(stringResource(R.string.reminders_window, quiet.startLocal.format(timeFormat), quiet.endLocal.format(timeFormat), daysText(quiet.daysOfWeekMask)))
                    Text(stringResource(if (quiet.checkInBehavior == CheckInQuietBehavior.SUPPRESS) R.string.reminders_summary_suppress else R.string.reminders_summary_defer))
                    Text(stringResource(if (quiet.medicationBehavior == MedicationQuietBehavior.DELIVER_SILENTLY) R.string.reminders_summary_silent else R.string.reminders_summary_normal))
                } else {
                    Text(stringResource(R.string.reminders_quiet_off_detail))
                }
                OutlinedButton(onClick = { editingQuiet = true }, enabled = !busy) { Text(stringResource(R.string.reminders_edit_quiet)) }
            }
        }
        HorizontalDivider()
        Text(stringResource(R.string.reminders_med_settings_heading), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.reminders_med_settings_summary, settings.medSnoozeMinutes), style = MaterialTheme.typography.bodyMedium)
        val medExpansion = stringResource(if (showMedicationSettings) R.string.reminders_expanded else R.string.reminders_collapsed)
        TextButton(modifier = Modifier.semantics { stateDescription = medExpansion }, onClick = { showMedicationSettings = !showMedicationSettings }) {
            Text(stringResource(if (showMedicationSettings) R.string.reminders_hide_med_settings else R.string.reminders_show_med_settings))
        }
        if (showMedicationSettings) {
            Text(stringResource(R.string.show_names_body))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.show_names), modifier = Modifier.weight(1f))
                val namesLabel = stringResource(R.string.show_names)
                Switch(settings.showMedNamesInNotifications, modifier = Modifier.semantics { contentDescription = namesLabel }, enabled = !busy, onCheckedChange = { checked -> save { container.settings.save(container.settings.get().copy(showMedNamesInNotifications = checked)) } })
            }
            var snooze by remember(settings.medSnoozeMinutes) { mutableStateOf(settings.medSnoozeMinutes.toString()) }
            OutlinedTextField(value = snooze, onValueChange = { snooze = it.filter(Char::isDigit).take(2) }, label = { Text(stringResource(R.string.snooze_minutes)) }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            Text(stringResource(R.string.reminders_snooze_range), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(enabled = !busy && snooze.toIntOrNull() in 5..60 && snooze.toIntOrNull() != settings.medSnoozeMinutes, onClick = { save { container.settings.save(container.settings.get().copy(medSnoozeMinutes = snooze.toInt())) } }) { Text(stringResource(R.string.reminders_save_snooze)) }
        }
        HorizontalDivider()
        Text(stringResource(R.string.reminders_test_heading), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.reminders_test_intro), style = MaterialTheme.typography.bodyMedium)
        val testExpansion = stringResource(if (showTests) R.string.reminders_expanded else R.string.reminders_collapsed)
        TextButton(modifier = Modifier.semantics { stateDescription = testExpansion }, onClick = { showTests = !showTests }) { Text(stringResource(if (showTests) R.string.reminders_hide_tests else R.string.reminders_show_tests)) }
        if (showTests) {
            NotificationPermissionPrompt(container)
            val manager = context.getSystemService(NotificationManager::class.java)
            val notificationsAllowed = remember(resumeCount, showTests) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
            if (!notificationsAllowed) Text(stringResource(R.string.reminders_notifications_blocked), color = MaterialTheme.colorScheme.error)
            val channels = listOf(Channels.CHECKIN to R.string.channel_checkin, Channels.MEDICATION to R.string.channel_medication, Channels.STATUS to R.string.channel_status) +
                if (manager.getNotificationChannel(Channels.IMPORTANT) != null) listOf(Channels.IMPORTANT to R.string.channel_medication_important) else emptyList()
            if (manager.getNotificationChannel(Channels.IMPORTANT) == null) Text(stringResource(R.string.reminders_important_later), style = MaterialTheme.typography.bodySmall)
            testSent?.let { Text(stringResource(R.string.reminders_test_sent_channel, stringResource(it))) }
            channels.forEach { (id, name) ->
                if (manager.getNotificationChannel(id)?.importance == NotificationManager.IMPORTANCE_NONE) {
                    Text(stringResource(R.string.reminders_channel_blocked, stringResource(name)), color = MaterialTheme.colorScheme.error)
                }
                OutlinedButton(onClick = { container.notifications.postTest(id); testSent = name }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.reminders_test_channel, stringResource(name))) }
            }
        }
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private fun hasOverlap(rows: List<CheckInReminder>) = rows.any { a -> rows.any { b -> a.id != b.id && a.enabled && b.enabled && a.localTime == b.localTime && WeekMask.overlaps(a.daysOfWeekMask, b.daysOfWeekMask) } }

@Composable
private fun daysText(mask: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return DayOfWeek.entries.filter { WeekMask.contains(mask, it) }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowActions(content: @Composable FlowRowScope.() -> Unit) { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Days(mask: Int, onChange: (Int) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Text(stringResource(R.string.reminders_days))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            FilterChip(selected = WeekMask.contains(mask, day), onClick = { onChange(mask xor WeekMask.bit(day)) }, label = { Text(day.getDisplayName(TextStyle.FULL, locale)) })
        }
    }
}

@Composable
private fun TimeChoice(label: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = { TimePickerDialog(context, { _, h, m -> onChange(LocalTime.of(h, m)) }, time.hour, time.minute, true).show() }) {
        Text(stringResource(R.string.reminders_time_choice, label, time.format(timeFormat)))
    }
}

@Composable
private fun ReminderEditor(row: CheckInReminder, rows: List<CheckInReminder>, busy: Boolean, isNew: Boolean, onCancel: () -> Unit, onSave: (CheckInReminder) -> Unit) {
    var time by remember(row.id) { mutableStateOf(row.localTime) }
    var days by remember(row.id) { mutableIntStateOf(row.daysOfWeekMask) }
    var label by remember(row.id) { mutableStateOf(row.label.orEmpty()) }
    val candidate = row.copy(localTime = time, daysOfWeekMask = days, label = label.trim().ifBlank { null })
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(if (isNew) R.string.reminders_add_title else R.string.reminders_update_title), style = MaterialTheme.typography.titleLarge)
        TimeChoice(stringResource(R.string.reminders_time), time) { time = it }
        Days(days) { days = it }
        if (days == 0) Text(stringResource(R.string.reminders_choose_day), color = MaterialTheme.colorScheme.error)
        OutlinedTextField(label, { label = it.take(100) }, label = { Text(stringResource(R.string.reminders_label)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (hasOverlap(rows.filter { it.id != row.id } + candidate)) Text(stringResource(R.string.overlap_warning))
        FlowActions {
            Button(enabled = days != 0 && !busy, onClick = { onSave(candidate) }) { Text(stringResource(R.string.action_save)) }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}

@Composable
private fun QuietEditor(initial: QuietHours, busy: Boolean, onCancel: () -> Unit, onSave: (QuietHours) -> Unit) {
    var quiet by remember { mutableStateOf(initial) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.quiet_hours), style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.reminders_enabled), modifier = Modifier.weight(1f))
            val quietLabel = stringResource(R.string.quiet_hours)
            Switch(quiet.enabled, modifier = Modifier.semantics { contentDescription = quietLabel }, onCheckedChange = { quiet = quiet.copy(enabled = it) })
        }
        TimeChoice(stringResource(R.string.quiet_start), quiet.startLocal) { quiet = quiet.copy(startLocal = it) }
        TimeChoice(stringResource(R.string.quiet_end), quiet.endLocal) { quiet = quiet.copy(endLocal = it) }
        Text(stringResource(R.string.reminders_overnight))
        Days(quiet.daysOfWeekMask) { quiet = quiet.copy(daysOfWeekMask = it) }
        if (quiet.daysOfWeekMask == 0 || quiet.startLocal == quiet.endLocal) Text(stringResource(R.string.reminders_quiet_invalid), color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.reminders_checkin_behavior), style = MaterialTheme.typography.titleMedium)
        CheckInQuietBehavior.entries.forEach { behavior ->
            val title = if (behavior == CheckInQuietBehavior.SUPPRESS) R.string.quiet_suppress else R.string.quiet_defer
            FilterChip(selected = quiet.checkInBehavior == behavior, onClick = { quiet = quiet.copy(checkInBehavior = behavior) }, label = { Text(stringResource(title)) })
        }
        Text(stringResource(R.string.reminders_med_behavior), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.reminders_med_unshifted))
        MedicationQuietBehavior.entries.forEach { behavior ->
            val title = if (behavior == MedicationQuietBehavior.DELIVER_NORMALLY) R.string.reminders_med_normal else R.string.reminders_med_silent
            FilterChip(selected = quiet.medicationBehavior == behavior, onClick = { quiet = quiet.copy(medicationBehavior = behavior) }, label = { Text(stringResource(title)) })
        }
        FlowActions {
            Button(enabled = !busy && quiet.daysOfWeekMask != 0 && quiet.startLocal != quiet.endLocal, onClick = { onSave(quiet) }) { Text(stringResource(R.string.action_save)) }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}
