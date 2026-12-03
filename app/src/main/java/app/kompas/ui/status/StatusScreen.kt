package app.kompas.ui.status

import android.app.NotificationManager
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
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) Locale.US else locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale).withZone(container.zones.zoneId()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.menu_status), style = MaterialTheme.typography.headlineSmall)
        if (openFailed) Text(stringResource(R.string.status_open_failed), color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.status_honest))
        rows.forEach { row ->
            StatusCard {
                Text(stringResource(row.labelRes), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(if (row.enabled) R.string.status_on else R.string.status_off))
                if (row.labelRes == R.string.status_battery) Text(stringResource(R.string.status_battery_explain), style = MaterialTheme.typography.bodyMedium)
                row.fix?.let { intent -> TextButton(onClick = { open(intent) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.status_settings, stringResource(row.labelRes))) } }
            }
        }
        Text(stringResource(R.string.status_channels), style = MaterialTheme.typography.titleLarge)
        channels.forEach { channel ->
            StatusCard {
                Text(channel.name.toString(), style = MaterialTheme.typography.titleMedium)
                val importance = when (channel.importance) {
                    NotificationManager.IMPORTANCE_NONE -> R.string.status_importance_none
                    NotificationManager.IMPORTANCE_MIN -> R.string.status_importance_min
                    NotificationManager.IMPORTANCE_LOW -> R.string.status_importance_low
                    NotificationManager.IMPORTANCE_DEFAULT -> R.string.status_importance_default
                    NotificationManager.IMPORTANCE_HIGH, NotificationManager.IMPORTANCE_MAX -> R.string.status_importance_high
                    else -> R.string.status_importance_unknown
                }
                Text(stringResource(R.string.status_importance, stringResource(importance)))
                if (channel.id == Channels.IMPORTANT) {
                    Text(stringResource(R.string.status_value, stringResource(R.string.status_bypass), stringResource(if (channel.canBypassDnd()) R.string.status_on else R.string.status_off)))
                    Text(stringResource(R.string.status_bypass_explain), style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { open(container.channelSettings(channel.id)) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.status_settings, channel.name.toString())) }
            }
        }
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
