package app.kompas.export

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.core.crypto.SqlCipherKeys
import app.kompas.core.result.BackupProblem
import app.kompas.core.time.DstResolution
import app.kompas.data.db.AppDatabase
import app.kompas.data.db.DatabaseFactory
import app.kompas.data.db.entities.*
import app.kompas.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.ZoneId
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun encryptedExportWipeAndRestorePreservesRowsAndPausesReminders() = runBlocking {
        val name = "roundtrip-${UUID.randomUUID()}.db"
        val tempName = "$name.import"
        val raw = ByteArray(32) { (it + 3).toByte() }
        val pass = SqlCipherKeys.rawKeyPassphrase(raw)
        var db: AppDatabase? = null
        try {
            db = DatabaseFactory.openPassphrase(context, name, pass, seed = true)
            pass.fill(0)
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO checkin_reminder (id, localTime, daysOfWeekMask, enabled, label, createdAtUtc) VALUES ('r', '09:00', 127, 1, 'sample', 1)",
            )
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO sleep_record (id, wakeDate, durationMinutes, definition, source, zoneId, recordedAtUtc, updatedAtUtc) VALUES ('s', '2026-01-02', 420, 'ASLEEP_ESTIMATE', 'MANUAL', 'Europe/Warsaw', 1, NULL)",
            )
            db.checkInDao().upsert(CheckInEntity("c", 1, 1, null, "Europe/Warsaw", "2026-01-02", CheckInSource.APP, null, 2, ValueProvenance.SELECTED, null, ValueProvenance.SKIPPED, null, ValueProvenance.SKIPPED, null, null, "note", 1, false))
            db.checkInDao().replaceTags(listOf(CheckInTagEntity("c", "11111111-1111-4111-8111-111111111101")))
            db.medicationDao().upsert(MedicationEntity("m", "Example", null, null, 1, null))
            db.medicationDao().insertVersion(ScheduleVersionEntity("v", "m", 1, "2026-01-01", ScheduleKind.SCHEDULED, "1", "tablet", 127, ZonePolicy.FOLLOW_DEVICE, null, MedImportance.STANDARD, null, 1))
            db.medicationDao().insertTimes(listOf(ScheduleTimeEntity("v", "09:00")))
            db.medicationDao().upsertOccurrence(DoseOccurrenceEntity("o", "m", "v", "2026-01-02", "09:00", "Europe/Warsaw", 1, DstResolution.NORMAL, "1", "tablet", DoseOccurrenceState.PLANNED))
            db.medicationDao().insertEvent(DoseEventEntity("e", "action", "o", "m", DoseStatus.TAKEN, 1, 1, "Europe/Warsaw", "1", "tablet", null, DoseSource.APP, null))
            db.episodeDao().upsert(EpisodeEntity("ep", "Example", "2026-01-01", null, null))
            val original = db
            val service = BackupService(context, { original }, SodiumExportCipher(), Clock.systemUTC(), ZoneId.of("UTC"), "test", "system", tempName)
            val originalTags = db.tagDao().all()
            val originalSleep = db.sleepDao().all()
            val originalSettings = db.settingsDao().get()!!
            val snapshot = service.exportSnapshot()
            val file = service.seal(snapshot.plaintext, "correct horse".toCharArray())
            val second = service.seal(snapshot.plaintext, "correct horse".toCharArray())
            assertFalse(file.copyOfRange(16, 32).contentEquals(second.copyOfRange(16, 32)))
            assertFalse(file.copyOfRange(32, 56).contentEquals(second.copyOfRange(32, 56)))
            val limited = BackupService(context, { original }, SodiumExportCipher(maxPlaintextBytes = 10), Clock.systemUTC(), ZoneId.of("UTC"), "test", "system", tempName)
            assertEquals(BackupProblem.OVER_LIMIT, (limited.open(file, "correct horse".toCharArray()) as OpenedBackup.Failed).problem)
            assertEquals(BackupProblem.WRONG_PASSPHRASE_OR_DAMAGED, (service.open(file, "incorrect pass".toCharArray()) as OpenedBackup.Failed).problem)
            val tampered = file.clone().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            assertEquals(BackupProblem.WRONG_PASSPHRASE_OR_DAMAGED, (service.open(tampered, "correct horse".toCharArray()) as OpenedBackup.Failed).problem)
            assertEquals(BackupProblem.TRUNCATED, (service.open(file.copyOf(file.size - 1), "correct horse".toCharArray()) as OpenedBackup.Failed).problem)
            val newer = file.clone().also { it[5] = 2 }
            assertEquals(BackupProblem.NEWER_VERSION, (service.open(newer, "correct horse".toCharArray()) as OpenedBackup.Failed).problem)
            val opened = service.open(file, "correct horse".toCharArray()) as OpenedBackup.Ready
            assertEquals(opened.counts.values.sum(), snapshot.rowCount)
            val invalid = opened.copy(links = listOf(CheckInTagEntity("missing", opened.tags.first().id)))
            assertTrue(runCatching { service.restore(invalid, ByteArray(32) { 9 }) }.isFailure)
            assertEquals(originalSleep, db.sleepDao().all())
            assertEquals(opened.checkIns, db.checkInDao().all())
            db.close()
            db = null
            assertTrue(context.deleteDatabase(name))
            val newKey = ByteArray(32) { (it + 45).toByte() }
            val restored = service.restore(opened, newKey)
            try {
                assertEquals(originalTags, restored.tagDao().all())
                assertEquals(originalSleep, restored.sleepDao().all())
                assertEquals(opened.checkIns, restored.checkInDao().all())
                assertEquals(opened.links, restored.checkInDao().allTags())
                assertEquals(opened.medications, restored.medicationDao().all())
                assertEquals(opened.versions, restored.medicationDao().allVersions())
                assertEquals(opened.times, restored.medicationDao().allTimes())
                assertEquals(opened.occurrences, restored.medicationDao().allOccurrences())
                assertEquals(opened.events, restored.medicationDao().allEvents())
                assertEquals(opened.quietHours, restored.reminderDao().quietHours())
                assertEquals(opened.episodes, restored.episodeDao().all())
                assertEquals(originalSettings.copy(scheduleGeneration = 0, remindersPausedAfterRestore = true), restored.settingsDao().get())
                val reminder = restored.reminderDao().all().single()
                assertEquals("r", reminder.id)
                assertFalse(reminder.enabled)
                assertEquals(opened.reminders.single().copy(enabled = false), reminder)
                assertTrue(restored.settingsDao().get()!!.remindersPausedAfterRestore)
                assertEquals(opened.counts, mapOf(
                    "symptom_tag" to restored.tagDao().all().size,
                    "check_in" to restored.checkInDao().all().size,
                    "check_in_tag" to restored.checkInDao().allTags().size,
                    "sleep_record" to restored.sleepDao().all().size,
                    "medication" to restored.medicationDao().all().size,
                    "schedule_version" to restored.medicationDao().allVersions().size,
                    "schedule_time" to restored.medicationDao().allTimes().size,
                    "dose_occurrence" to restored.medicationDao().allOccurrences().size,
                    "dose_event" to restored.medicationDao().allEvents().size,
                    "checkin_reminder" to restored.reminderDao().all().size,
                    "quiet_hours" to listOfNotNull(restored.reminderDao().quietHours()).size,
                    "app_settings" to listOfNotNull(restored.settingsDao().get()).size,
                    "episode" to restored.episodeDao().all().size,
                ))
            } finally {
                restored.close()
                newKey.fill(0)
            }
        } finally {
            db?.close()
            raw.fill(0)
            context.deleteDatabase(name)
            context.deleteDatabase(tempName)
        }
    }
}
