package app.kompas.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.core.time.DstResolution
import app.kompas.data.db.entities.AlarmRegistrationEntity
import app.kompas.data.db.entities.CheckInEntity
import app.kompas.data.db.entities.CheckInTagEntity
import app.kompas.data.db.entities.DoseEventEntity
import app.kompas.data.db.entities.DoseOccurrenceEntity
import app.kompas.data.db.entities.MedicationEntity
import app.kompas.data.db.entities.ScheduleVersionEntity
import app.kompas.data.db.entities.SleepRecordEntity
import app.kompas.data.db.entities.SymptomTagEntity
import app.kompas.domain.model.AlarmMode
import app.kompas.domain.model.AlarmState
import app.kompas.domain.model.CheckInSource
import app.kompas.domain.model.DoseOccurrenceState
import app.kompas.domain.model.DoseSource
import app.kompas.domain.model.DoseStatus
import app.kompas.domain.model.MedImportance
import app.kompas.domain.model.ScheduleKind
import app.kompas.domain.model.SleepDefinition
import app.kompas.domain.model.SleepSource
import app.kompas.domain.model.ValueProvenance
import app.kompas.domain.model.ZonePolicy
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Plain Room, no SQLCipher. These tests check foreign keys and uniqueness, not encryption.
 */
@RunWith(AndroidJUnit4::class)
class DaoWriteTest {
    private lateinit var database: AppDatabase

    @Before
    fun open() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun close() {
        database.close()
    }

    @Test
    fun editingAndStoppingAMedicationKeepsEveryEvent() = runBlocking {
        val meds = database.medicationDao()
        meds.upsert(medication("med-1", "First name"))
        meds.insertVersion(version("ver-1", "med-1", 1, ScheduleKind.SCHEDULED))
        meds.upsertOccurrence(occurrence("occ-1", "med-1", "ver-1"))
        meds.insertEvent(event("evt-1", "action-1", "occ-1", "med-1"))

        meds.upsert(medication("med-1", "Edited name"))
        meds.insertVersion(version("ver-2", "med-1", 2, ScheduleKind.STOPPED))

        assertEquals("Edited name", meds.find("med-1")?.name)
        assertEquals(listOf(1, 2), meds.versions("med-1").map { it.versionNo })
        assertEquals(listOf("evt-1"), meds.allEvents().map { it.id })
        assertEquals("occ-1", meds.occurrence("occ-1")?.id)
    }

    @Test
    fun deletingAMedicationWithEventsIsRejected() = runBlocking {
        val meds = database.medicationDao()
        meds.upsert(medication("med-1", "Name"))
        meds.insertVersion(version("ver-1", "med-1", 1, ScheduleKind.SCHEDULED))
        meds.upsertOccurrence(occurrence("occ-1", "med-1", "ver-1"))
        meds.insertEvent(event("evt-1", "action-1", "occ-1", "med-1"))

        assertConstraint {
            sql().execSQL("DELETE FROM medication WHERE id = ?", arrayOf<Any?>("med-1"))
        }
        assertEquals("evt-1", meds.allEvents().single().id)
        assertEquals("med-1", meds.find("med-1")?.id)
    }

    @Test
    fun editingACheckInKeepsItsTags() = runBlocking {
        val tags = database.tagDao()
        val checkIns = database.checkInDao()
        tags.insert(SymptomTagEntity("tag-1", "ból głowy", "headache", true, null, 0))
        checkIns.upsert(checkIn("check-1", "before"))
        checkIns.replaceTags(listOf(CheckInTagEntity("check-1", "tag-1")))

        checkIns.upsert(checkIn("check-1", "after"))

        assertEquals("after", checkIns.find("check-1")?.note)
        assertEquals(listOf("tag-1"), checkIns.tagIds("check-1"))
    }

    @Test
    fun dateRangeLoadsOnlyItsCheckInsAndTags() =
        runBlocking {
            val dao = database.checkInDao()
            database.tagDao().insert(SymptomTagEntity("tag-1", "ból", "pain", false, null, 0))
            dao.replace(checkIn("inside", "inside"), listOf("tag-1"))
            dao.replace(checkIn("outside", "outside").copy(localDate = "2025-12-31"), listOf("tag-1"))

            val (rows, tags) = dao.betweenWithTags("2026-01-01", "2026-01-31")
            assertEquals(listOf("inside"), rows.map { it.id })
            assertEquals(listOf(CheckInTagEntity("inside", "tag-1")), tags)
        }

    @Test
    fun deletingDoseOutcomesKeepsSnoozeAndOccurrence() =
        runBlocking {
            val meds = database.medicationDao()
            meds.upsert(medication("med-1", "Name"))
            meds.insertVersion(version("ver-1", "med-1", 1, ScheduleKind.SCHEDULED))
            meds.upsertOccurrence(occurrence("occ-1", "med-1", "ver-1"))
            meds.insertEvent(event("taken", "action-taken", "occ-1", "med-1"))
            meds.insertEvent(event("snooze", "action-snooze", "occ-1", "med-1").copy(status = DoseStatus.SNOOZED))
            meds.insertEvent(
                event("corrected", "action-corrected", "occ-1", "med-1").copy(
                    status = DoseStatus.SKIPPED,
                    supersedesEventId = "taken",
                ),
            )

            meds.deleteOutcomeEvents(listOf("taken", "snooze", "corrected"))

            assertEquals(listOf("snooze"), meds.eventsForOccurrences(listOf("occ-1")).map { it.id })
            assertEquals("occ-1", meds.occurrence("occ-1")?.id)
        }

    @Test
    fun uniqueActionIdWakeDateAndOccurrenceKeyHold() = runBlocking {
        val meds = database.medicationDao()
        meds.upsert(medication("med-1", "Name"))
        meds.insertVersion(version("ver-1", "med-1", 1, ScheduleKind.SCHEDULED))
        meds.upsertOccurrence(occurrence("occ-1", "med-1", "ver-1"))
        assertEquals(1L, meds.insertEvent(event("evt-1", "action-1", "occ-1", "med-1")))
        assertEquals(-1L, meds.insertEvent(event("evt-2", "action-1", "occ-1", "med-1")))
        assertEquals(listOf("evt-1"), meds.allEvents().map { it.id })

        database.sleepDao().upsert(sleep("sleep-1", "2026-01-02"))
        assertConstraint {
            sql().execSQL(
                "INSERT INTO sleep_record (id, wakeDate, durationMinutes, definition, source, zoneId, " +
                    "recordedAtUtc, updatedAtUtc) VALUES (?, ?, 60, 'ASLEEP_ESTIMATE', 'MANUAL', " +
                    "'Europe/Warsaw', 0, NULL)",
                arrayOf<Any?>("sleep-2", "2026-01-02"),
            )
        }
        assertEquals("sleep-1", database.sleepDao().find("2026-01-02")?.id)

        assertConstraint {
            sql().execSQL(
                "INSERT INTO dose_occurrence (id, medicationId, scheduleVersionId, localDate, localTime, " +
                    "zoneId, scheduledAtUtc, dstResolution, plannedDoseAmount, plannedDoseUnit, state) " +
                    "VALUES ('occ-2', 'med-1', 'ver-1', '2026-01-02', '08:00', 'Europe/Warsaw', 0, " +
                    "'NORMAL', NULL, NULL, 'PLANNED')",
            )
        }
        assertEquals("occ-1", meds.occurrence("occ-1")?.id)
        assertEquals(null, meds.occurrence("occ-2"))
    }

    @Test
    fun pruneDropsOldFinishedAlarmsOnly() = runBlocking {
        val alarms = database.alarmDao()
        alarms.upsert(alarm("old", 1, AlarmState.FIRED).copy(triggerAtUtc = 1L, firedAtUtc = 1L))
        alarms.upsert(alarm("recent", 2, AlarmState.CANCELLED).copy(triggerAtUtc = 50_000L))
        alarms.upsert(alarm("live", 3, AlarmState.REGISTERED).copy(triggerAtUtc = 1L))
        alarms.prune(1_000L)
        assertEquals(setOf("recent", "live"), alarms.all().map { it.id }.toSet())
    }

    @Test
    fun aTakenRequestCodeDoesNotReplaceTheOtherAlarm() = runBlocking {
        val alarms = database.alarmDao()
        alarms.upsert(alarm("alarm-1", 7, AlarmState.REGISTERED))
        assertConstraint { alarms.upsert(alarm("alarm-2", 7, AlarmState.REGISTERED)) }
        assertEquals(listOf("alarm-1"), alarms.all().map { it.id })
        alarms.upsert(alarm("alarm-1", 7, AlarmState.FIRED))
        assertEquals(AlarmState.FIRED, alarms.find("alarm-1")?.state)
    }

    private fun sql(): SupportSQLiteDatabase = database.openHelper.writableDatabase

    private suspend fun assertConstraint(block: suspend () -> Unit) {
        try {
            block()
            fail("expected a constraint failure")
        } catch (_: SQLiteConstraintException) {
            return
        }
    }

    private fun medication(id: String, name: String) = MedicationEntity(id, name, null, null, 0, null)

    private fun version(id: String, medicationId: String, number: Int, kind: ScheduleKind) = ScheduleVersionEntity(
        id = id,
        medicationId = medicationId,
        versionNo = number,
        effectiveFromDate = "2026-01-01",
        kind = kind,
        doseAmount = null,
        doseUnit = null,
        daysOfWeekMask = 127,
        zonePolicy = ZonePolicy.FOLLOW_DEVICE,
        fixedZoneId = null,
        importance = MedImportance.STANDARD,
        instructions = null,
        createdAtUtc = 0,
    )

    private fun occurrence(id: String, medicationId: String, versionId: String) = DoseOccurrenceEntity(
        id = id,
        medicationId = medicationId,
        scheduleVersionId = versionId,
        localDate = "2026-01-02",
        localTime = "08:00",
        zoneId = "Europe/Warsaw",
        scheduledAtUtc = 0,
        dstResolution = DstResolution.NORMAL,
        plannedDoseAmount = null,
        plannedDoseUnit = null,
        state = DoseOccurrenceState.PLANNED,
    )

    private fun event(id: String, actionId: String, occurrenceId: String, medicationId: String) = DoseEventEntity(
        id = id,
        actionId = actionId,
        occurrenceId = occurrenceId,
        medicationId = medicationId,
        status = DoseStatus.TAKEN,
        actualAtUtc = 0,
        recordedAtUtc = 0,
        zoneId = "Europe/Warsaw",
        actualDoseAmount = null,
        actualDoseUnit = null,
        snoozeUntilUtc = null,
        source = DoseSource.APP,
        supersedesEventId = null,
    )

    private fun checkIn(id: String, note: String) = CheckInEntity(
        id = id,
        experiencedAtUtc = 0,
        recordedAtUtc = 0,
        updatedAtUtc = null,
        zoneId = "Europe/Warsaw",
        localDate = "2026-01-02",
        source = CheckInSource.APP,
        promptAlarmId = null,
        stress = 2,
        stressProv = ValueProvenance.SELECTED,
        physical = null,
        physicalProv = ValueProvenance.SKIPPED,
        mental = null,
        mentalProv = ValueProvenance.SKIPPED,
        reusedFromCheckInId = null,
        painIntensity = null,
        note = note,
        scaleVersion = 1,
        isRetrospective = false,
    )

    private fun sleep(id: String, wakeDate: String) = SleepRecordEntity(
        id = id,
        wakeDate = wakeDate,
        durationMinutes = 420,
        definition = SleepDefinition.ASLEEP_ESTIMATE,
        source = SleepSource.MANUAL,
        zoneId = "Europe/Warsaw",
        recordedAtUtc = 0,
        updatedAtUtc = null,
    )

    private fun alarm(id: String, requestCode: Int, state: AlarmState) = AlarmRegistrationEntity(
        id = id,
        triggerAtUtc = 0,
        requestCode = requestCode,
        mode = AlarmMode.APPROXIMATE_WINDOW,
        payloadJson = "{}",
        generation = 1,
        state = state,
        firedAtUtc = null,
    )
}
