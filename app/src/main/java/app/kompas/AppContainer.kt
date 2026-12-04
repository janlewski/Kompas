package app.kompas

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import app.kompas.core.crypto.DbKeyManager
import app.kompas.core.crypto.KeystoreKeyWrapper
import app.kompas.core.ids.UuidProvider
import app.kompas.core.result.AppResult
import app.kompas.core.result.DbUnavailableException
import app.kompas.core.time.ZoneProvider
import app.kompas.data.db.DatabaseFactory
import app.kompas.data.db.DatabaseHolder
import app.kompas.data.db.RestoreSwap
import app.kompas.data.prefs.UiPrefs
import app.kompas.data.repo.AlarmRepository
import app.kompas.data.repo.CheckInRepository
import app.kompas.data.repo.EpisodeRepository
import app.kompas.data.repo.MedicationRepository
import app.kompas.data.repo.ReminderRepository
import app.kompas.data.repo.SettingsRepository
import app.kompas.data.repo.SleepRepository
import app.kompas.domain.analytics.LateDelivery
import app.kompas.domain.checkin.SaveCheckInUseCase
import app.kompas.domain.checkin.SaveSleepUseCase
import app.kompas.domain.medication.RecordDoseUseCase
import app.kompas.domain.medication.SaveScheduleUseCase
import app.kompas.domain.model.AlarmState
import app.kompas.export.ExportCipher
import app.kompas.export.SodiumExportCipher
import app.kompas.export.BackupService
import app.kompas.export.OpenedBackup
import app.kompas.platform.alarms.AlarmScheduler
import app.kompas.platform.notify.Channels
import app.kompas.platform.notify.NotificationFactory
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.Clock

class AppContainer(
    private val context: Context,
    val cipher: ExportCipher = SodiumExportCipher(),
) {
    private val _backgroundFailures = MutableStateFlow(0)

    /** Failures in receivers and workers. The count has no health data. */
    val backgroundFailures: StateFlow<Int> = _backgroundFailures.asStateFlow()

    val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ ->
            _backgroundFailures.update { it + 1 }
        },
    )
    val clock: Clock = Clock.systemDefaultZone()
    val zones = ZoneProvider.system()
    val ids = UuidProvider.random()
    val prefs = UiPrefs(context)
    val keyManager = DbKeyManager(context, KeystoreKeyWrapper())
    val database = DatabaseHolder { DatabaseFactory.open(context, keyManager) }
    val checkIns = CheckInRepository { database.require() }
    val sleep = SleepRepository { database.require() }
    val medications = MedicationRepository { database.require() }
    val reminders = ReminderRepository { database.require() }
    val settings = SettingsRepository { database.require() }
    val alarms = AlarmRepository { database.require() }
    val episodes = EpisodeRepository { database.require() }
    val saveCheckIn = SaveCheckInUseCase(checkIns, clock, ids)
    val saveSleep = SaveSleepUseCase(sleep, clock, ids)
    val recordDose = RecordDoseUseCase(medications, clock, ids)
    val saveSchedule = SaveScheduleUseCase(medications, clock, ids)
    val notifications = NotificationFactory(context)
    val scheduler = AlarmScheduler(
        context, medications, reminders, settings, alarms, notifications, clock, zones,
    )
    private val restoreGate = Mutex()

    suspend fun <T> withRestoreGuard(block: suspend () -> T): T = restoreGate.withLock { block() }

    suspend fun restore(service: BackupService, backup: OpenedBackup.Ready) = withRestoreGuard {
        val rawKey = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        try {
            // All validation and writes to the temporary database happen before disturbing live data.
            context.deleteDatabase(RestoreSwap.TEMP_NAME)
            val staged = service.restore(backup, rawKey)
            staged.close()
            withContext(NonCancellable) {
                try {
                    scheduler.exclusive {
                        _dbState.value = null
                        try {
                            cancelRegisteredAlarms()
                            NotificationManagerCompat.from(context).cancelAll()
                            val result = database.replace { live ->
                                live?.openHelper?.writableDatabase?.query("PRAGMA wal_checkpoint(TRUNCATE)")?.use {
                                    check(it.moveToFirst() && it.getInt(0) == 0) { "checkpoint busy" }
                                }
                                live?.close()
                                val swap = RestoreSwap(context, keyManager)
                                swap.prepare(rawKey)
                                swap.finish()
                            }
                            _dbState.value = when (result) {
                                is AppResult.Ok -> AppResult.Ok(Unit)
                                is AppResult.Err -> result
                            }
                            check(result is AppResult.Ok)
                        } catch (thrown: Exception) {
                            val committedOrPending = keyManager.restoreMarker().exists() ||
                                !context.getDatabasePath(RestoreSwap.TEMP_NAME).exists()
                            val reopened = ensureOpenUnlocked()
                            _dbState.value = reopened
                            if (!committedOrPending || reopened !is AppResult.Ok) throw thrown
                        }
                    }
                    restoreGeneration.update { it + 1 }
                } finally {
                    if (isReady()) {
                        runCatching {
                            val important = medications.medications().any { med ->
                                medications.versions(med.id).any { it.importance == app.kompas.domain.model.MedImportance.IMPORTANT }
                            }
                            Channels.ensure(context, important)
                            scheduler.reconcile("restore")
                        }.onFailure { _backgroundFailures.update { count -> count + 1 } }
                    }
                }
            }
        } finally {
            rawKey.fill(0)
        }
    }

    private val _dbState = MutableStateFlow<AppResult<Unit>?>(null)
    val dbState: StateFlow<AppResult<Unit>?> = _dbState
    val restoreNotice = MutableStateFlow<Int?>(null)
    val restoreGeneration = MutableStateFlow(0)

    fun start() {
        appScope.launch {
            withRestoreGuard {
                val opened = database.open()
                _dbState.value = when (opened) {
                    is AppResult.Ok -> AppResult.Ok(Unit)
                    is AppResult.Err -> opened
                }
                if (opened is AppResult.Ok) {
                    val important = medications.medications().any { med ->
                        medications.versions(med.id).any { it.importance == app.kompas.domain.model.MedImportance.IMPORTANT }
                    }
                    Channels.ensure(context, important)
                    scheduler.reconcile("start")
                }
            }
        }
    }

    suspend fun ensureOpen(): AppResult<Unit> = withRestoreGuard { ensureOpenUnlocked() }

    /** Caller holds [restoreGate]. */
    internal suspend fun ensureOpenUnlocked(): AppResult<Unit> {
        val opened = when (val result = database.open()) {
            is AppResult.Ok -> AppResult.Ok(Unit)
            is AppResult.Err -> result
        }
        _dbState.value = opened
        return opened
    }

    fun isReady(): Boolean = _dbState.value is AppResult.Ok

    fun retryOpen() {
        _dbState.value = null
        appScope.launch {
            _dbState.value = ensureOpen()
        }
    }

    suspend fun deleteAll() = withRestoreGuard {
        scheduler.exclusive {
            cancelRegisteredAlarms()
            NotificationManagerCompat.from(context).cancelAll()
            _dbState.value = null
            database.closeAndDrop()
            val databaseFile = context.getDatabasePath(DbKeyManager.DATABASE_NAME)
            check(!databaseFile.exists() || context.deleteDatabase(DbKeyManager.DATABASE_NAME))
            val stagedFile = context.getDatabasePath(RestoreSwap.TEMP_NAME)
            check(!stagedFile.exists() || context.deleteDatabase(RestoreSwap.TEMP_NAME))
            listOf("-wal.restore-old", "-shm.restore-old").forEach { suffix ->
                val old = File(databaseFile.path + suffix)
                check(!old.exists() || old.delete())
            }
            keyManager.deleteKeyMaterial()
            prefs.clear()
            prefs.migrateSetup()
        }
        start()
    }

    private suspend fun cancelRegisteredAlarms() {
        val registrations = try {
            alarms.registered()
        } catch (_: DbUnavailableException) {
            return
        }
        registrations.forEach { registration ->
            val intent = Intent(context, app.kompas.platform.alarms.AlarmReceiver::class.java)
            val pending = android.app.PendingIntent.getBroadcast(
                context,
                registration.requestCode,
                intent.putExtra(AlarmScheduler.EXTRA_ID, registration.id),
                android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE,
            )
            if (pending != null) {
                context.getSystemService(AlarmManager::class.java).cancel(pending)
                pending.cancel()
            }
        }
    }

    fun statusRows(): List<StatusRow> {
        val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val exact = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        } else {
            true
        }
        val power = context.getSystemService(PowerManager::class.java)
        val ignoringBattery = power.isIgnoringBatteryOptimizations(context.packageName)
        val manager = context.getSystemService(NotificationManager::class.java)
        val dnd = if (Build.VERSION.SDK_INT >= 23) {
            manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            false
        }
        return listOf(
            StatusRow(R.string.status_notifications, notificationsOn, notificationSettings()),
            StatusRow(R.string.status_exact, exact, exactAlarmSettings()),
            StatusRow(R.string.status_dnd, dnd, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)),
            StatusRow(R.string.status_battery, !ignoringBattery, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)),
        )
    }

    suspend fun lateMinutes(): Long? {
        val fired = alarms.all().filter { it.state == AlarmState.FIRED && it.firedAtUtc != null }
            .maxByOrNull { it.firedAtUtc!! } ?: return null
        return LateDelivery.lateMinutes(fired.triggerAtUtc.toEpochMilli(), fired.firedAtUtc!!.toEpochMilli())
    }

    fun notificationSettings(): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }

    fun exactAlarmSettings(): Intent? = if (Build.VERSION.SDK_INT >= 31) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${context.packageName}"))
    } else {
        null
    }

    fun channelSettings(channelId: String): Intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    }

    fun databaseFiles(): List<File> = listOf(
        context.getDatabasePath(DbKeyManager.DATABASE_NAME),
        File(context.getDatabasePath(DbKeyManager.DATABASE_NAME).path + "-wal"),
        File(context.getDatabasePath(DbKeyManager.DATABASE_NAME).path + "-shm"),
    )
}

data class StatusRow(val labelRes: Int, val enabled: Boolean, val fix: Intent?)
