package app.kompas.ui.status

import android.Manifest
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.domain.analytics.LateDelivery
import app.kompas.domain.model.AlarmMode
import app.kompas.domain.model.AlarmRegistration
import app.kompas.domain.model.AlarmState
import app.kompas.platform.notify.Channels
import kotlinx.coroutines.CancellationException
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun StatusScreen(container: AppContainer) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var generation by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) generation++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val rows = remember(generation) { container.statusRows() }
    val manager = context.getSystemService(NotificationManager::class.java)
    val channels = remember(generation) {
        listOf(Channels.CHECKIN, Channels.MEDICATION, Channels.IMPORTANT, Channels.STATUS)
            .mapNotNull { manager.getNotificationChannel(it) }
    }
    var registrations by remember { mutableStateOf<List<AlarmRegistration>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var openFailed by remember { mutableStateOf(false) }
    val failures by container.backgroundFailures.collectAsStateWithLifecycle()
    var showNotificationRationale by remember { mutableStateOf(false) }
    var showNotificationSettings by remember { mutableStateOf(false) }
    var showDndInfo by remember { mutableStateOf(false) }
    val notificationRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        generation++
        if (!granted) showNotificationSettings = true
    }
    LaunchedEffect(generation) {
        try {
            registrations = container.alarms.all()
            loadFailed = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            registrations = null
            loadFailed = true
        }
    }
    fun open(intent: Intent) {
        try { context.startActivity(intent); openFailed = false } catch (_: ActivityNotFoundException) { openFailed = true } catch (_: SecurityException) { openFailed = true }
    }
    if (showNotificationRationale) {
        AlertDialog(
            onDismissRequest = { showNotificationRationale = false },
            title = { Text(stringResource(R.string.status_allow_title)) },
            text = { Text(stringResource(R.string.setup_notif_rationale)) },
            confirmButton = { TextButton(onClick = { showNotificationRationale = false; notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.notif_allow)) } },
            dismissButton = { TextButton(onClick = { showNotificationRationale = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showNotificationSettings) {
        AlertDialog(
            onDismissRequest = { showNotificationSettings = false },
            title = { Text(stringResource(R.string.status_notifications_blocked)) },
            text = { Text(stringResource(R.string.status_denied_help)) },
            confirmButton = { TextButton(onClick = { showNotificationSettings = false; open(container.notificationSettings()) }) { Text(stringResource(R.string.status_open_settings)) } },
            dismissButton = { TextButton(onClick = { showNotificationSettings = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showDndInfo) {
        val importantExists = channels.any { it.id == Channels.IMPORTANT }
        AlertDialog(
            onDismissRequest = { showDndInfo = false },
            title = { Text(stringResource(R.string.status_dnd_info_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.status_dnd_info_body))
                    Text(stringResource(if (importantExists) R.string.status_dnd_channel_available else R.string.status_dnd_channel_unavailable))
                    Text(stringResource(R.string.status_bypass_explain))
                }
            },
            confirmButton = {
                if (importantExists) TextButton(onClick = { showDndInfo = false; open(container.channelSettings(Channels.IMPORTANT)) }) {
                    Text(stringResource(R.string.status_dnd_open_channel))
                } else TextButton(onClick = { showDndInfo = false }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = {
                TextButton(onClick = { showDndInfo = false; rows.firstOrNull { it.labelRes == R.string.status_dnd }?.fix?.let(::open) }) {
                    Text(stringResource(R.string.status_dnd_open_access))
                }
            },
        )
    }
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) Locale.US else locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale).withZone(container.zones.zoneId()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.menu_status), style = MaterialTheme.typography.headlineSmall)
        if (openFailed) Text(stringResource(R.string.status_open_failed), color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.status_honest))
        ElevatedCard(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider()
                val state = when (row.labelRes) {
                    R.string.status_notifications -> stringResource(if (row.enabled) R.string.status_allowed else R.string.status_blocked)
                    R.string.status_exact -> stringResource(if (row.enabled) R.string.status_available else R.string.mode_approximate)
                    else -> stringResource(if (row.enabled) R.string.status_on else R.string.status_off)
                }
                val hint = when (row.labelRes) {
                    R.string.status_notifications -> stringResource(if (!row.enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) R.string.status_allow_action else R.string.status_app_settings)
                    R.string.status_exact -> stringResource(R.string.status_alarm_settings)
                    R.string.status_dnd -> stringResource(R.string.status_dnd_about)
                    else -> stringResource(R.string.status_battery_settings)
                }
                StatusActionRow(stringResource(row.labelRes), state, if (row.fix != null) hint else null) {
                    if (row.labelRes == R.string.status_dnd) {
                        showDndInfo = true
                    } else if (row.labelRes == R.string.status_notifications && !row.enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        showNotificationRationale = true
                    } else row.fix?.let(::open)
                }
            }
        }
        Text(stringResource(R.string.status_channels), style = MaterialTheme.typography.titleLarge)
        ElevatedCard(Modifier.fillMaxWidth()) {
            channels.forEachIndexed { index, channel ->
                if (index > 0) HorizontalDivider()
                val importance = when (channel.importance) {
                    NotificationManager.IMPORTANCE_NONE -> R.string.status_importance_none
                    NotificationManager.IMPORTANCE_MIN -> R.string.status_importance_min
                    NotificationManager.IMPORTANCE_LOW -> R.string.status_importance_low
                    NotificationManager.IMPORTANCE_DEFAULT -> R.string.status_importance_default
                    NotificationManager.IMPORTANCE_HIGH, NotificationManager.IMPORTANCE_MAX -> R.string.status_importance_high
                    else -> R.string.status_importance_unknown
                }
                val state = stringResource(R.string.status_importance, stringResource(importance))
                val bypass = if (channel.id == Channels.IMPORTANT) stringResource(R.string.status_value, stringResource(R.string.status_bypass), stringResource(if (channel.canBypassDnd()) R.string.status_on else R.string.status_off)) else null
                StatusActionRow(channel.name.toString(), state, stringResource(R.string.status_channel_settings), bypass) { open(container.channelSettings(channel.id)) }
                if (channel.id == Channels.IMPORTANT) Text(stringResource(R.string.status_bypass_explain), modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(stringResource(R.string.status_battery_explain), style = MaterialTheme.typography.bodyMedium)
        StatusCard {
            Text(stringResource(R.string.status_delivery), style = MaterialTheme.typography.titleLarge)
            if (loadFailed) Text(stringResource(R.string.status_load_failed))
            else if (registrations == null) Text(stringResource(R.string.loading))
            else {
                val last = registrations!!.filter { it.state == AlarmState.FIRED && it.firedAtUtc != null }.maxByOrNull { it.firedAtUtc!! }
                if (last == null) Text(stringResource(R.string.status_never)) else {
                    Text(stringResource(R.string.status_last, formatter.format(last.firedAtUtc)))
                    LateDelivery.lateMinutes(last.triggerAtUtc.toEpochMilli(), last.firedAtUtc!!.toEpochMilli())?.let { Text(stringResource(R.string.status_late, it)) }
                }
                Text(stringResource(R.string.status_upcoming), style = MaterialTheme.typography.titleMedium)
                val next = registrations!!.filter { it.state == AlarmState.REGISTERED }.sortedBy { it.triggerAtUtc }.take(3)
                if (next.isEmpty()) Text(stringResource(R.string.status_no_upcoming))
                next.forEach { Text(stringResource(R.string.status_next, formatter.format(it.triggerAtUtc), stringResource(if (it.mode == AlarmMode.EXACT) R.string.mode_exact else R.string.mode_approximate))) }
            }
            if (failures > 0) Text(stringResource(R.string.status_background_failures, failures))
            Text(stringResource(R.string.status_force_stop))
            Text(stringResource(R.string.status_doze))
        }
    }
}

@Composable
private fun StatusCard(content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun StatusActionRow(title: String, state: String, action: String?, extra: String? = null, onClick: () -> Unit) {
    val modifier = if (action == null) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = action, onClick = onClick)
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(state, style = MaterialTheme.typography.bodyMedium)
            if (extra != null) Text(extra, style = MaterialTheme.typography.bodyMedium)
            if (action != null) Text(action, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        if (action != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}
