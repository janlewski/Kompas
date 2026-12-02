package app.kompas.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kompas.AppContainer
import app.kompas.BuildConfig
import app.kompas.R
import app.kompas.core.result.AppResult
import app.kompas.core.result.AppError
import app.kompas.core.result.BackupProblem
import app.kompas.domain.analytics.Baseline
import app.kompas.domain.analytics.DayAggregator
import app.kompas.domain.analytics.SleepSpearman
import app.kompas.domain.analytics.SpearmanResult
import app.kompas.domain.analytics.TileKind
import app.kompas.domain.analytics.WeeklySummary
import app.kompas.domain.analytics.WeekRelation
import app.kompas.domain.medication.DoseOutcomeResolver
import app.kompas.domain.medication.OccurrenceGenerator
import app.kompas.domain.medication.ScheduleRules
import app.kompas.domain.medication.WeekMask
import app.kompas.domain.model.AgeBand
import app.kompas.domain.model.AppLanguage
import app.kompas.domain.model.CheckInQuietBehavior
import app.kompas.domain.model.CheckInReminder
import app.kompas.domain.model.MedImportance
import app.kompas.domain.model.MedicationQuietBehavior
import app.kompas.domain.model.ScheduleKind
import app.kompas.domain.model.ScheduleVersion
import app.kompas.domain.model.ThemePref
import app.kompas.domain.model.ZonePolicy
import app.kompas.export.BackupService
import app.kompas.export.OpenedBackup
import app.kompas.export.writeExport
import app.kompas.platform.notify.Channels
import app.kompas.ui.keyloss.DatabaseProblemScreen
import app.kompas.ui.nav.AppNavHost
import app.kompas.ui.nav.CheckInLine
import app.kompas.ui.nav.JUST_NOW_SECONDS
import app.kompas.ui.nav.checkInLine
import app.kompas.ui.notify.NotificationPermissionPrompt
import app.kompas.ui.setup.SetupScreen
import app.kompas.ui.today.TodayRoute
import app.kompas.ui.today.rememberZonedNow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.util.Locale
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.util.UUID

@Composable
fun KompasApp(container: AppContainer, setupPermissionRequest: (((Boolean) -> Unit) -> Unit)? = null) {
    val db by container.dbState.collectAsStateWithLifecycle()
    val restoreGeneration by container.restoreGeneration.collectAsStateWithLifecycle()
    val onboarded by container.prefs.setupCompleted.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(container) { container.prefs.migrateSetup() }
    when (val state = db) {
        null -> Text(stringResource(R.string.loading), modifier = Modifier.padding(24.dp))
        is AppResult.Err -> {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            DatabaseProblemScreen(
                error = state.error,
                statusRows = container.statusRows(),
                onRetry = { container.retryOpen() },
                onStartOver = { scope.launch { container.deleteAll() } },
                onOpenFix = { intent -> context.startActivity(intent) },
                restoreContent = {
                    if (state.error is AppError.KeyLost) {
                        val notice by container.restoreNotice.collectAsStateWithLifecycle()
                        notice?.let { Text(stringResource(it)) }
                        RestoreControls(container, backupService(container, context))
                    }
                },
            )
        }
        is AppResult.Ok -> when (onboarded) {
            null -> Text(stringResource(R.string.loading), modifier = Modifier.padding(24.dp))
            false -> SetupScreen(container, setupPermissionRequest)
            true -> key(restoreGeneration) { Shell(container) }
        }
    }
}

@Composable
private fun Shell(container: AppContainer) {
    val zone = container.zones.zoneId()
    val localeList = LocalConfiguration.current.locales
    val locale = if (localeList.isEmpty) Locale.US else localeList[0]
    var recordedAt by remember { mutableStateOf<Instant?>(null) }
    var checkInsLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(container) {
        container.checkIns.observeLatestRecordedAt().collect { recorded ->
            recordedAt = recorded
            checkInsLoaded = true
        }
    }
    val now = rememberZonedNow(
        clock = container.clock,
        zone = zone,
        alsoAt = recordedAt?.plusSeconds(JUST_NOW_SECONDS),
    )
    val dateLine = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(now.toLocalDate())
    val checkInText = if (!checkInsLoaded) {
        ""
    } else {
        when (val line = checkInLine(recordedAt, now.toInstant(), zone, locale)) {
            CheckInLine.None -> stringResource(R.string.today_last_checkin_none)
            CheckInLine.JustNow -> stringResource(R.string.today_last_checkin_now)
            is CheckInLine.At -> stringResource(R.string.today_last_checkin, line.label)
        }
    }
    val setupDenied by container.prefs.setupDenied.collectAsStateWithLifecycle(initialValue = false)
    val tourOffered by container.prefs.tourOffered.collectAsStateWithLifecycle(initialValue = null)
    val restoreNotice by container.restoreNotice.collectAsStateWithLifecycle()
    var restorePaused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(container) { restorePaused = container.settings.get().remindersPausedAfterRestore }
    AppNavHost(
        tourOffered = tourOffered,
        onTourOffered = { container.prefs.setTourOffered() },
        setupDenied = setupDenied,
        restoreNotice = restoreNotice,
        onRestoreNoticeShown = { container.restoreNotice.value = null },
        onSetupDeniedShown = { container.prefs.clearSetupDenied() },
        dateLine = dateLine,
        checkInLine = checkInText,
        today = {
            Column(Modifier.fillMaxSize()) {
                if (restorePaused) {
                    Text(stringResource(R.string.restore_banner), modifier = Modifier.padding(horizontal = 16.dp))
                    TextButton(onClick = {
                        scope.launch {
                            container.settings.setRemindersPaused(false)
                            container.scheduler.reconcile("restore-review")
                            restorePaused = false
                        }
                    }) { Text(stringResource(R.string.reenable_reminders)) }
                }
                Box(Modifier.weight(1f)) { TodayRoute(container) }
            }
        },
        history = { HistoryScreen(container) },
        trends = { TrendsScreen(container) },
        meds = { MedsScreen(container) },
        reminders = { RemindersScreen(container) },
        status = { StatusScreen(container) },
        backup = { BackupScreen(container) },
        settings = { replay -> SettingsScreen(container, replay) },
        help = { HelpScreen() },
    )
}

@Composable
private fun HistoryScreen(container: AppContainer) {
    val resources = LocalResources.current
    var lines by remember { mutableStateOf(listOf<String>()) }
    val empty = stringResource(R.string.history_empty)
    val sleepLabel = stringResource(R.string.tile_sleep)
    val checkLabel = stringResource(R.string.filter_checkins)
    val none = stringResource(R.string.outcome_none)
    LaunchedEffect(Unit) {
        val zone = container.zones.zoneId()
        val today = container.clock.instant().atZone(zone).toLocalDate()
        val checkIns = container.checkIns.between(today.minusDays(30), today)
        val sleep = container.sleep.between(today.minusDays(30), today)
        lines = sleep.map { resources.getString(R.string.history_sleep_line, sleepLabel, it.wakeDate.toString(), it.durationMinutes) } +
            checkIns.map { resources.getString(R.string.history_checkin_line, checkLabel, it.localDate.toString(), it.stress?.toString() ?: none) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (lines.isEmpty()) Text(empty) else lines.forEach { Text(it, modifier = Modifier.padding(vertical = 8.dp)) }
    }
}

@Composable
private fun TrendsScreen(container: AppContainer) {
    val resources = LocalResources.current
    var body by remember { mutableStateOf(listOf<String>()) }
    var points by remember { mutableStateOf(listOf<Float>()) }
    val off = stringResource(R.string.trends_off)
    val similar = stringResource(R.string.compare_similar)
    val higher = stringResource(R.string.compare_higher)
    val better = stringResource(R.string.compare_better)
    val worse = stringResource(R.string.compare_worse)
    val lower = stringResource(R.string.compare_lower)
    val notEnough = stringResource(R.string.compare_need)
    val pattern = stringResource(R.string.possible_pattern)
    val noPattern = stringResource(R.string.no_clear_pattern)
    val footer = stringResource(R.string.not_medical_advice)
    val physical = stringResource(R.string.tile_physical)
    LaunchedEffect(Unit) {
        val settings = container.settings.get()
        if (!settings.trendsEnabled) {
            body = listOf(off)
            return@LaunchedEffect
        }
        val zone = container.zones.zoneId()
        val today = container.clock.instant().atZone(zone).toLocalDate()
        val start = today.minusDays(28)
        val checkIns = container.checkIns.between(start, today.minusDays(1))
        val byDay = checkIns.groupBy { it.localDate }.mapValues { entry -> entry.value.mapNotNull { it.physical } }
        val series = DayAggregator.series(byDay, start, today.minusDays(1))
        val values = series.mapNotNull { it.value }
        val usual = Baseline.usualRange(values)
        val observed = series.count { it.value != null }
        val lines = mutableListOf(resources.getString(R.string.coverage, observed, series.size))
        lines += if (usual.median == null) {
            resources.getString(R.string.usual_range_need, usual.observed)
        } else {
            resources.getString(R.string.usual_range_span, usual.low, usual.high)
        }
        val week = WeekFields.ISO
        val thisWeek = series.filter { it.date.get(week.weekOfWeekBasedYear()) == today.get(week.weekOfWeekBasedYear()) }.mapNotNull { it.value }
        val summary = WeeklySummary.summarize(TileKind.PHYSICAL, thisWeek, emptyList())
        lines += when (summary.relation) {
            WeekRelation.SIMILAR -> similar
            WeekRelation.HIGHER -> higher
            WeekRelation.LOWER -> lower
            WeekRelation.BETTER -> better
            WeekRelation.WORSE -> worse
            WeekRelation.NOT_ENOUGH -> notEnough
        }
        val sleep = container.sleep.between(today.minusDays(120), today)
        val sleepByDate = sleep.associate { it.wakeDate to it.durationMinutes.toDouble() }
        val pairedDates = sleepByDate.keys.filter { byDay[it]?.isNotEmpty() == true }.sorted()
        val result = if (pairedDates.size >= 30) {
            SleepSpearman.evaluate(
                pairedDates.map { sleepByDate.getValue(it) },
                pairedDates.map { DayAggregator.dayValue(byDay.getValue(it)) ?: 0.0 },
                pairedDates,
            )
        } else {
            SpearmanResult.Insufficient(app.kompas.domain.analytics.SpearmanGate.TOO_FEW, pairedDates.size, 0)
        }
        lines += when (result) {
            is SpearmanResult.Pattern -> pattern
            SpearmanResult.NoClearPattern -> noPattern
            is SpearmanResult.Insufficient -> noPattern
        }
        lines += footer
        body = lines
        points = series.map { it.value?.toFloat() ?: Float.NaN }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.nav_trends), style = MaterialTheme.typography.titleLarge)
        val summary = body.joinToString(". ")
        Canvas(Modifier.fillMaxWidth().heightIn(min = 120.dp).semantics { contentDescription = summary }) {
            val finite = points.filter { !it.isNaN() }
            if (finite.isEmpty()) return@Canvas
            val min = finite.min()
            val max = finite.max().coerceAtLeast(min + 1f)
            points.forEachIndexed { index, value ->
                if (!value.isNaN()) {
                    val x = size.width * index / points.size.coerceAtLeast(1)
                    val y = size.height * (1f - (value - min) / (max - min))
                    drawCircle(color = androidx.compose.ui.graphics.Color.Black, radius = 6f, center = Offset(x, y))
                }
            }
        }
        Text(stringResource(R.string.show_table))
        body.forEach { Text(it) }
        Text(stringResource(R.string.chart_summary, physical, summary))
    }
}

@Composable
private fun MedsScreen(container: AppContainer) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var meds by remember { mutableStateOf(listOf<String>()) }
    val nameError = stringResource(R.string.error_name)
    val doseError = stringResource(R.string.error_dose)
    val timeError = stringResource(R.string.error_times)
    val dayError = stringResource(R.string.error_days)
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { meds = container.medications.medications().map { it.name } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (meds.isEmpty()) Text(stringResource(R.string.meds_empty)) else meds.forEach { Text(it) }
        Text(stringResource(R.string.add_medication), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.field_name)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.field_dose)) }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.med_disclaimer))
        NotificationPermissionPrompt(container)
        error?.let { Text(it) }
        Button(onClick = {
            scope.launch {
                val problems = ScheduleRules.validate(name, amount.ifBlank { null }, listOf(LocalTime.of(8, 0)), WeekMask.ALL_DAYS, null, true)
                if (problems.isNotEmpty()) {
                    error = when {
                        app.kompas.domain.medication.ScheduleProblem.DOSE_AMOUNT in problems -> doseError
                        app.kompas.domain.medication.ScheduleProblem.TIMES in problems -> timeError
                        app.kompas.domain.medication.ScheduleProblem.DAYS in problems -> dayError
                        else -> nameError
                    }
                    return@launch
                }
                val zone = container.zones.zoneId()
                container.saveSchedule.create(
                    name, null, null,
                    ScheduleVersion(
                        id = UUID.randomUUID().toString(), medicationId = "", versionNo = 1,
                        effectiveFromDate = LocalDate.now(zone), kind = ScheduleKind.SCHEDULED,
                        doseAmount = amount.ifBlank { null }, doseUnit = null, daysOfWeekMask = WeekMask.ALL_DAYS,
                        zonePolicy = ZonePolicy.FOLLOW_DEVICE, fixedZoneId = null, importance = MedImportance.STANDARD,
                        instructions = null, createdAtUtc = Instant.EPOCH, times = listOf(LocalTime.of(8, 0)),
                    ),
                )
                container.scheduler.reconcile("med")
                meds = container.medications.medications().map { it.name }
                name = ""
                amount = ""
                error = null
            }
        }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_save)) }
        Text(stringResource(R.string.outcome_none))
    }
}

@Composable
private fun RemindersScreen(container: AppContainer) {
    var rows by remember { mutableStateOf(listOf<CheckInReminder>()) }
    var quiet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val overlap = stringResource(R.string.overlap_warning)
    LaunchedEffect(Unit) {
        rows = container.reminders.all()
        quiet = container.reminders.quietHours().enabled
    }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (rows.isEmpty()) Text(stringResource(R.string.reminders_empty))
        rows.forEach { Text(stringResource(R.string.reminder_time, it.localTime.toString())) }
        if (rows.map { it.localTime }.distinct().size != rows.size) Text(overlap)
        Button(onClick = {
            scope.launch {
                container.reminders.save(
                    CheckInReminder(UUID.randomUUID().toString(), LocalTime.of(9, 0), WeekMask.ALL_DAYS, true, null, container.clock.instant()),
                )
                container.scheduler.reconcile("reminder")
                rows = container.reminders.all()
            }
        }) { Text(stringResource(R.string.add_reminder)) }
        Row {
            Switch(checked = quiet, onCheckedChange = { checked ->
                quiet = checked
                scope.launch {
                    val current = container.reminders.quietHours()
                    container.reminders.saveQuietHours(current.copy(enabled = checked, checkInBehavior = CheckInQuietBehavior.SUPPRESS, medicationBehavior = MedicationQuietBehavior.DELIVER_NORMALLY))
                    container.scheduler.reconcile("quiet")
                }
            })
            Text(stringResource(R.string.quiet_hours))
        }
        Text(stringResource(R.string.show_names_body))
        NotificationPermissionPrompt(container)
        Button(onClick = { container.notifications.postTest(Channels.CHECKIN) }) { Text(stringResource(R.string.test_notification)) }
    }
}

@Composable
private fun StatusScreen(container: AppContainer) {
    val context = LocalContext.current
    var late by remember { mutableStateOf<Long?>(null) }
    val rows = container.statusRows()
    val failures by container.backgroundFailures.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { late = container.lateMinutes() }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            TextButton(onClick = { row.fix?.let { context.startActivity(it) } }, enabled = row.fix != null) {
                Text(
                    stringResource(
                        R.string.status_value,
                        stringResource(row.labelRes),
                        stringResource(if (row.enabled) R.string.status_on else R.string.status_off),
                    ),
                )
            }
        }
        late?.let { Text(stringResource(R.string.status_late, it)) }
        if (failures > 0) Text(stringResource(R.string.status_background_failures, failures))
        Text(stringResource(R.string.status_honest))
        Text(stringResource(R.string.status_force_stop))
        Text(stringResource(R.string.status_doze))
        Text(stringResource(R.string.mode_approximate))
        Text(stringResource(R.string.mode_exact))
    }
}

@Composable
private fun BackupScreen(container: AppContainer) {
    var pass by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val short = stringResource(R.string.passphrase_short)
    val mismatch = stringResource(R.string.passphrase_mismatch)
    val done = stringResource(R.string.backup_done)
    val failed = stringResource(R.string.backup_write_error)
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            val chars = pass.toCharArray()
            pass = ""
            again = ""
            busy = true
            message = null
            scope.launch {
                try {
                    val count = withContext(Dispatchers.IO) {
                        val service = backupService(container, context)
                        val snapshot = service.exportSnapshot()
                        try {
                            val sealed = service.seal(snapshot.plaintext, chars)
                            writeExport({ context.contentResolver.openOutputStream(uri) }, sealed) {
                                container.settings.setLastExport(container.clock.instant())
                            }
                            snapshot.rowCount
                        } finally {
                            snapshot.plaintext.fill(0)
                        }
                    }
                    message = done.format(count)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message = failed
                } finally {
                    chars.fill('\u0000')
                    busy = false
                }
            }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.passphrase_warning))
        listOf(pass to { value: String -> pass = value }, again to { value: String -> again = value }).forEachIndexed { index, field ->
            OutlinedTextField(
                value = field.first,
                onValueChange = field.second,
                label = { Text(stringResource(if (index == 0) R.string.passphrase else R.string.passphrase_again)) },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                enabled = !busy,
            )
        }
        TextButton(onClick = { visible = !visible }, enabled = !busy) {
            Text(stringResource(if (visible) R.string.backup_hide_passphrase else R.string.backup_show_passphrase))
        }
        Text(stringResource(R.string.passphrase_hint))
        Button(enabled = !busy, onClick = {
            when {
                pass.length < 10 -> message = short
                pass != again -> message = mismatch
                else -> create.launch("kompas-backup-${LocalDate.now(container.clock)}.ftbk")
            }
        }) { Text(stringResource(R.string.backup_export)) }
        if (busy) Text(stringResource(R.string.backup_progress))
        message?.let { Text(it) }
        RestoreControls(container, backupService(container, context))
    }
}

private fun backupService(container: AppContainer, context: android.content.Context): BackupService {
    val language = "system"
    return BackupService(
        context = context,
        db = { container.database.require() },
        cipher = container.cipher,
        clock = container.clock,
        zone = ZoneId.systemDefault(),
        appVersion = BuildConfig.VERSION_NAME,
        appLanguage = language,
    )
}

@Composable
private fun SettingsScreen(container: AppContainer, onReplayTour: () -> Unit) {
    val scope = rememberCoroutineScope()
    var deleteText by remember { mutableStateOf("") }
    val word = stringResource(R.string.delete_word)
    val context = LocalContext.current
    var licenses by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        licenses = context.assets.open("THIRD_PARTY_NOTICES.txt").bufferedReader().readText()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_language))
        TextButton(onClick = { scope.launch { container.prefs.setLanguage(AppLanguage.SYSTEM) } }) { Text(stringResource(R.string.language_system)) }
        TextButton(onClick = { scope.launch { container.prefs.setLanguage(AppLanguage.PL) } }) { Text(stringResource(R.string.language_pl)) }
        TextButton(onClick = { scope.launch { container.prefs.setLanguage(AppLanguage.EN) } }) { Text(stringResource(R.string.language_en)) }
        Text(stringResource(R.string.settings_theme))
        TextButton(onClick = { scope.launch { container.prefs.setTheme(ThemePref.SYSTEM) } }) { Text(stringResource(R.string.theme_system)) }
        TextButton(onClick = { scope.launch { container.prefs.setTheme(ThemePref.LIGHT) } }) { Text(stringResource(R.string.theme_light)) }
        TextButton(onClick = { scope.launch { container.prefs.setTheme(ThemePref.DARK) } }) { Text(stringResource(R.string.theme_dark)) }
        Text(stringResource(R.string.help_title))
        TextButton(onClick = onReplayTour) { Text(stringResource(R.string.tour_replay)) }
        Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
        Text(stringResource(R.string.about_statement))
        Text(stringResource(R.string.licenses))
        Text(licenses)
        Text(stringResource(R.string.delete_all_hint))
        OutlinedTextField(deleteText, { deleteText = it }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { if (deleteText == word) scope.launch { container.deleteAll() } }, enabled = deleteText == word) {
            Text(stringResource(R.string.delete_all))
        }
    }
}

@Composable
private fun HelpScreen() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.help_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.help_body))
    }
}
