package app.kompas.ui.setup

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.domain.medication.WeekMask
import app.kompas.domain.model.*
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.material.LocalKompasMaterial
import app.kompas.ui.material.KompasRim
import app.kompas.ui.material.KompasSurface
import app.kompas.ui.material.KompasSurfaceKind
import app.kompas.ui.theme.rememberReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.UUID

private const val UNANSWERED = -1
private const val CHOOSING = -2
private const val NOT_NOW = -3

@Composable
fun SetupScreen(container: AppContainer, permissionRequest: (((Boolean) -> Unit) -> Unit)? = null) {
    val savedDraft by container.prefs.setupDraft.collectAsStateWithLifecycle(initialValue = null)
    var page by remember { mutableIntStateOf(-1) }
    var reminder by remember { mutableIntStateOf(UNANSWERED) }
    var settings by remember { mutableStateOf<AppSettings?>(null) }
    var help by remember { mutableStateOf(false) }
    var guard by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var settingsWrite by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    val glass = LocalKompasMaterial.current == KompasMaterial.Glass
    val reduced = rememberReducedMotion()
    val slideDistance = with(LocalDensity.current) { 28.dp.roundToPx() }
    val easing = remember { CubicBezierEasing(.05f, .7f, .1f, 1f) }
    LaunchedEffect(savedDraft, settings) {
        val draft = savedDraft
        if (page == -1 && draft != null && settings != null) {
            page = draft.page.coerceIn(0, 2)
            reminder = draft.reminder
        }
    }
    LaunchedEffect(container) { settings = container.settings.get() }
    LaunchedEffect(page) {
        guard = false
        if (page >= 0) { delay(600); guard = true }
    }
    fun move(next: Int) {
        guard = false
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        page = next
        scope.launch { container.prefs.setSetupPage(next) }
    }
    fun answer(value: Int) {
        reminder = value
        scope.launch { container.prefs.setSetupReminder(value) }
    }
    fun saveSettings(updated: AppSettings) {
        settings = updated
        val previous = settingsWrite
        settingsWrite = scope.launch { previous?.join(); container.settings.save(updated) }
    }
    fun finish(denied: Boolean) {
        scope.launch {
            settingsWrite?.join()
            settings?.let { container.settings.save(it) }
            if (reminder >= 0) {
                container.reminders.save(CheckInReminder(
                    UUID.nameUUIDFromBytes("kompas-setup-reminder".toByteArray()).toString(),
                    LocalTime.of(reminder / 60, reminder % 60), WeekMask.ALL_DAYS, true, null, container.clock.instant(),
                ))
                container.scheduler.reconcile("setup")
            }
            container.prefs.finishSetup(denied)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> finish(!granted) }
    BackHandler(enabled = page >= 0) { if (help) help = false else if (page > 0) move(page - 1) }
    if (page < 0 || settings == null) return
    if (help) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TextButton(onClick = { help = false }) { Text(stringResource(R.string.action_back)) }
            Text(stringResource(R.string.welcome_help_numbers), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.help_112))
            Text(stringResource(R.string.help_999))
        }
        return
    }
    val progress by animateFloatAsState(page / 2f, animationSpec = tween(if (reduced) 0 else 300), label = "progress")
    val forwardAlpha by animateFloatAsState(if (guard) 1f else .5f, animationSpec = tween(if (reduced || !guard) 0 else 150), label = "forward guard")
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else (slideInHorizontally(tween(300, easing = easing)) { if (targetState > initialState) slideDistance else -slideDistance } + fadeIn(tween(300, easing = easing))) togetherWith
                    (slideOutHorizontally(tween(300, easing = easing)) { if (targetState > initialState) -slideDistance else slideDistance } + fadeOut(tween(300, easing = easing)))
            }, label = "setup page",
        ) { current ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (current) {
                    0 -> Welcome(settings!!.ageBand, { age ->
                        saveSettings(settings!!.copy(ageBand = age))
                    }, { help = true })
                    1 -> Tiles(settings!!.enabledTilesMask) { mask ->
                        saveSettings(settings!!.copy(enabledTilesMask = mask))
                    }
                    else -> ReminderPage(reminder, ::answer)
                }
            }
        }
        KompasSurface(
            kind = if (glass) KompasSurfaceKind.Pill else KompasSurfaceKind.Bar,
            rim = if (glass) KompasRim.All else KompasRim.Top,
            modifier = Modifier.fillMaxWidth().then(if (glass) Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).clip(CircleShape) else Modifier),
        ) {
            Column((if (glass) Modifier else Modifier.navigationBarsPadding()).padding(horizontal = 20.dp, vertical = 12.dp)) {
                if (page == 0) {
                    Text(stringResource(R.string.setup_next_means), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconButton(onClick = { if (page > 0) move(page - 1) }, enabled = page > 0, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                    Box(
                        modifier = Modifier.weight(1f).height(56.dp).testTag("setup_progress_area"),
                        contentAlignment = Alignment.Center,
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                        )
                    }
                    FilledIconButton(onClick = {
                        if (guard && !finishing) {
                            guard = false
                            if (page < 2) move(page + 1) else {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                finishing = true
                                if (reminder >= 0 && permissionRequest != null) permissionRequest { granted -> finish(!granted) }
                                else if (reminder >= 0 && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else finish(false)
                            }
                        }
                    }, modifier = Modifier.size(56.dp).alpha(forwardAlpha).testTag("setup_forward")) {
                        Icon(if (page == 2) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward, stringResource(if (page == 2) R.string.action_done else R.string.action_next))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Welcome(age: AgeBand, onAge: (AgeBand) -> Unit, onHelp: () -> Unit) {
    var wording by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().height(160.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraLarge), contentAlignment = Alignment.Center) {
        val ring = MaterialTheme.colorScheme.onPrimaryContainer
        val needle = MaterialTheme.colorScheme.primary
        Canvas(Modifier.size(84.dp)) {
            drawCircle(ring, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            drawLine(needle, Offset(center.x, size.height * .17f), center, 5.dp.toPx(), StrokeCap.Round)
            drawLine(ring, center, Offset(center.x, size.height * .83f), 3.dp.toPx(), StrokeCap.Round)
        }
    }
    Text(stringResource(R.string.app_name), Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    Text(stringResource(R.string.welcome_body), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    WelcomeLine(Icons.Outlined.Lock, R.string.welcome_line_private)
    WelcomeLine(Icons.Outlined.Info, R.string.welcome_line_no_diagnosis)
    WelcomeLine(Icons.Outlined.Bolt, R.string.welcome_line_fast)
    if (age == AgeBand.UNDER_13) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) { Text(stringResource(R.string.welcome_guardian), Modifier.padding(16.dp)) }
    HorizontalDivider()
    Text(stringResource(R.string.welcome_emergency), color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = onHelp) { Text(stringResource(R.string.welcome_help_numbers)) }
    TextButton(onClick = { wording = !wording }) { Text(stringResource(R.string.welcome_wording, stringResource(if (age == AgeBand.UNDER_13) R.string.wording_under13 else R.string.wording_general))) }
    if (wording) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = age != AgeBand.UNDER_13, onClick = { onAge(AgeBand.UNSPECIFIED) }, label = { Text(stringResource(R.string.wording_general)) })
            FilterChip(selected = age == AgeBand.UNDER_13, onClick = { onAge(AgeBand.UNDER_13) }, label = { Text(stringResource(R.string.wording_under13)) })
        }
    }
}

@Composable
private fun WelcomeLine(icon: ImageVector, text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) }
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Tiles(mask: Int, onMask: (Int) -> Unit) {
    Text(stringResource(R.string.setup_tiles_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.setup_tiles_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    val tiles = listOf(TILE_SLEEP to R.string.tile_sleep, TILE_STRESS to R.string.tile_stress, TILE_PHYSICAL to R.string.tile_physical, TILE_MENTAL to R.string.tile_mental, TILE_NOTES to R.string.tile_notes)
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column { tiles.forEachIndexed { index, (bit, label) ->
            val checked = mask and bit != 0
            Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { onMask(mask xor bit) }.heightIn(min = 60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(label), Modifier.weight(1f)); Switch(checked = checked, onCheckedChange = null)
            }
            if (index < tiles.lastIndex) HorizontalDivider()
        } }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReminderPage(answer: Int, onAnswer: (Int) -> Unit) {
    var picker by remember { mutableStateOf(false) }
    Text(stringResource(R.string.setup_reminder_title), style = MaterialTheme.typography.headlineSmall)
    if (answer >= 0 || answer == NOT_NOW) {
        Surface(onClick = { onAnswer(if (answer == NOT_NOW) UNANSWERED else CHOOSING) }, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text(if (answer == NOT_NOW) stringResource(R.string.setup_answer_none) else stringResource(R.string.setup_answer_reminder, "%02d:%02d".format(answer / 60, answer % 60)), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.setup_tap_to_change), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (answer == NOT_NOW) Text(stringResource(R.string.setup_reminder_later)) else {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Notifications, null)
                    Text(stringResource(R.string.setup_notif_rationale))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Info, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.setup_battery_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (answer == UNANSWERED) {
                Text(stringResource(R.string.setup_reminder_question), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.setup_reminder_sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onAnswer(CHOOSING) }) { Text(stringResource(R.string.action_yes)) }
                    FilledTonalButton(onClick = { onAnswer(NOT_NOW) }) { Text(stringResource(R.string.action_not_now)) }
                }
            } else {
                Text(stringResource(R.string.setup_reminder_when), style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(540, 840, 1200).forEach { time -> AssistChip(onClick = { onAnswer(time) }, label = { Text("%02d:%02d".format(time / 60, time % 60)) }) }
                    AssistChip(onClick = { picker = true }, label = { Text(stringResource(R.string.time_custom)) })
                }
            }
        }
    }
    if (picker) {
        val state = rememberTimePickerState(initialHour = 9, initialMinute = 0, is24Hour = true)
        ModalBottomSheet(onDismissRequest = { picker = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.setup_reminder_when), style = MaterialTheme.typography.titleLarge)
                TimeInput(state)
                Button(onClick = { onAnswer(state.hour * 60 + state.minute); picker = false }) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
}
