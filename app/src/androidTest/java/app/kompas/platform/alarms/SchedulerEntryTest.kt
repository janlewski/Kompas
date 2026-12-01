package app.kompas.platform.alarms

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.database.sqlite.SQLiteConstraintException
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.core.result.AppResult
import app.kompas.domain.model.AlarmItem
import app.kompas.domain.model.AlarmKind
import app.kompas.domain.model.AlarmMode
import app.kompas.domain.model.AlarmRegistration
import app.kompas.domain.model.AlarmState
import app.kompas.domain.model.DoseStatus
import app.kompas.domain.model.MedImportance
import app.kompas.domain.model.ScheduleKind
import app.kompas.domain.model.ScheduleVersion
import app.kompas.domain.model.ZonePolicy
import app.kompas.domain.medication.WeekMask
import app.kompas.platform.notify.ActionReceiver
import app.kompas.platform.notify.NotificationFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileInputStream
import java.time.Instant
import java.time.LocalTime
import java.util.UUID

/**
 * Delivers the broadcasts the system would deliver to a newly started process.
 * The receivers open the database themselves.
 */
@RunWith(AndroidJUnit4::class)
class SchedulerEntryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as App

    @Before
    fun open() = runBlocking {
        withTimeout(20_000) {
            while (app.container.ensureOpen() !is AppResult.Ok) delay(50)
        }
    }

    @Test
    fun rebootReconcilesAndOtherActionsDoNot() = runBlocking {
        val before = stableGeneration()
        RescheduleReceiver().onReceive(context, Intent("app.kompas.NOT_A_SYSTEM_ACTION"))
        delay(400)
        assertEquals(before, app.container.settings.get().scheduleGeneration)
        RescheduleReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        withTimeout(15_000) {
            while (app.container.settings.get().scheduleGeneration == before) delay(50)
        }
        app.container.scheduler.reconcile("test-join")
    }

    @Test
    fun aTakenBroadcastRecordsOneDoseEvent() = runBlocking {
        val medication = app.container.saveSchedule.create(
            name = "Test med ${UUID.randomUUID()}",
            strengthText = null,
            form = null,
            version = ScheduleVersion(
                id = UUID.randomUUID().toString(),
                medicationId = "ignored",
                versionNo = 1,
                effectiveFromDate = java.time.LocalDate.now().minusDays(1),
                kind = ScheduleKind.SCHEDULED,
                doseAmount = null,
                doseUnit = null,
                daysOfWeekMask = WeekMask.ALL_DAYS,
                zonePolicy = ZonePolicy.FOLLOW_DEVICE,
                fixedZoneId = null,
                importance = MedImportance.STANDARD,
                instructions = null,
                createdAtUtc = Instant.EPOCH,
                times = listOf(LocalTime.of(8, 0)),
            ),
        )
        val occurrence = app.container.medications.occurrences(
            java.time.LocalDate.now().minusDays(1),
            java.time.LocalDate.now().plusDays(1),
        ).first { it.medicationId == medication.id }
        val actionId = UUID.randomUUID().toString()
        val intent = Intent().apply {
            putExtra(NotificationFactory.EXTRA_ACTION, NotificationFactory.ACTION_TAKEN)
            putExtra(NotificationFactory.EXTRA_ACTION_ID, actionId)
            putExtra(NotificationFactory.EXTRA_MEDICATION_ID, medication.id)
            putExtra(NotificationFactory.EXTRA_OCCURRENCE_ID, occurrence.id)
        }
        ActionReceiver().onReceive(context, intent)
        withTimeout(10_000) {
            while (app.container.medications.eventsForMedication(medication.id).isEmpty()) delay(50)
        }
        ActionReceiver().onReceive(context, intent)
        delay(400)
        val events = app.container.medications.eventsForMedication(medication.id)
        assertEquals(1, events.size)
        assertEquals(DoseStatus.TAKEN, events.single().status)
    }

    @Test
    fun anAlarmBroadcastPostsANotification() = runBlocking {
        shell("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
        app.container.scheduler.reconcile("test-settle")
        val generation = app.container.settings.get().scheduleGeneration
        val id = UUID.randomUUID().toString()
        var saved = false
        repeat(5) {
            if (saved) return@repeat
            try {
                app.container.alarms.save(
                    AlarmRegistration(
                        id = id,
                        triggerAtUtc = app.container.clock.instant(),
                        requestCode = app.container.alarms.nextRequestCode(),
                        mode = AlarmMode.APPROXIMATE_WINDOW,
                        items = listOf(
                            AlarmItem(AlarmKind.CHECK_IN, "reminder-$id", false, java.time.LocalDate.now()),
                        ),
                        generation = generation,
                        state = AlarmState.REGISTERED,
                        firedAtUtc = null,
                    ),
                )
                saved = true
            } catch (thrown: Exception) {
                if (generateSequence<Throwable>(thrown) { it.cause }.none { it is SQLiteConstraintException }) {
                    throw thrown
                }
            }
        }
        assertTrue(saved)
        val manager = context.getSystemService(NotificationManager::class.java)
        val before = manager.activeNotifications.map { it.id }.toSet()
        AlarmReceiver().onReceive(context, Intent().putExtra(AlarmScheduler.EXTRA_ID, id))
        withTimeout(10_000) {
            while (manager.activeNotifications.none { it.id !in before }) delay(50)
        }
        assertTrue(manager.activeNotifications.any { it.id !in before })
    }

    @Test
    fun deniedExactAlarmsAreScheduledAsApproximate() = runBlocking {
        if (Build.VERSION.SDK_INT < 31) return@runBlocking
        val manager = context.getSystemService(AlarmManager::class.java)
        // Revoking this permission from a running process kills the app. The denied
        // case is started with the permission already off.
        val exactAllowed = manager.canScheduleExactAlarms()
        val medication = app.container.saveSchedule.create(
                name = "Exact test ${UUID.randomUUID()}",
                strengthText = null,
                form = null,
                version = ScheduleVersion(
                    id = UUID.randomUUID().toString(),
                    medicationId = "ignored",
                    versionNo = 1,
                    effectiveFromDate = java.time.LocalDate.now().minusDays(1),
                    kind = ScheduleKind.SCHEDULED,
                    doseAmount = null,
                    doseUnit = null,
                    daysOfWeekMask = WeekMask.ALL_DAYS,
                    zonePolicy = ZonePolicy.FOLLOW_DEVICE,
                    fixedZoneId = null,
                    importance = MedImportance.STANDARD,
                    instructions = null,
                    createdAtUtc = Instant.EPOCH,
                    times = listOf(LocalTime.of(23, 59)),
                ),
            )
            app.container.scheduler.reconcile("exact-denied")
            val ours = app.container.medications.occurrences(
                java.time.LocalDate.now().minusDays(1),
                java.time.LocalDate.now().plusDays(7),
            ).filter { it.medicationId == medication.id }.map { it.id }.toSet()
            val scheduled = app.container.alarms.registered().filter { registration ->
                registration.items.any { it.kind == AlarmKind.DOSE && it.refId in ours }
            }
            assertTrue(scheduled.isNotEmpty())
            val expected = if (exactAllowed) AlarmMode.EXACT else AlarmMode.APPROXIMATE_WINDOW
            assertTrue(scheduled.all { it.mode == expected })
    }

    private suspend fun stableGeneration(): Long {
        var last = -1L
        var same = 0
        return withTimeout(20_000) {
            while (same < 3) {
                val now = app.container.settings.get().scheduleGeneration
                if (now == last) same += 1 else {
                    last = now
                    same = 0
                }
                delay(150)
            }
            last
        }
    }

    private fun shell(command: String) {
        val pipe: ParcelFileDescriptor = InstrumentationRegistry.getInstrumentation()
            .uiAutomation
            .executeShellCommand(command)
        pipe.use { FileInputStream(it.fileDescriptor).readBytes() }
    }
}
