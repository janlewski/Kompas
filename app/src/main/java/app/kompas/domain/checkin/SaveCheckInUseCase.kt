package app.kompas.domain.checkin

import app.kompas.core.ids.UuidProvider
import app.kompas.domain.model.CheckIn
import app.kompas.domain.model.SleepRecord
import app.kompas.domain.model.SleepSource
import app.kompas.domain.model.ValueProvenance
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

interface CheckInStore {
    suspend fun upsert(checkIn: CheckIn)

    suspend fun delete(id: String): Boolean

    suspend fun latest(): CheckIn?

    suspend fun find(id: String): CheckIn?

    suspend fun between(start: LocalDate, end: LocalDate): List<CheckIn>
}

interface SleepStore {
    suspend fun find(wakeDate: LocalDate): SleepRecord?

    suspend fun upsert(record: SleepRecord)

    suspend fun delete(id: String)

    suspend fun between(start: LocalDate, end: LocalDate): List<SleepRecord>
}

sealed class SaveCheckInResult {
    data class Saved(val checkIn: CheckIn) : SaveCheckInResult()

    data class Invalid(val problems: List<CheckInProblem>) : SaveCheckInResult()
}

class SaveCheckInUseCase(
    private val store: CheckInStore,
    private val clock: Clock,
    private val ids: UuidProvider,
) {
    suspend fun save(draft: CheckInDraft): SaveCheckInResult {
        val now = clock.instant()
        val problems = CheckInRules.validate(draft, now)
        if (problems.isNotEmpty()) return SaveCheckInResult.Invalid(problems)
        val id = draft.existingId ?: ids.newId()
        val assembled = CheckInRules.assemble(draft, id, now)
        store.upsert(assembled)
        return SaveCheckInResult.Saved(assembled)
    }

    /** Edits content while keeping the original capture time, source and provenance. */
    suspend fun edit(
        original: CheckIn,
        draft: CheckInDraft,
    ): SaveCheckInResult {
        val now = clock.instant()
        val fixed =
            draft.copy(
                experiencedAt = original.experiencedAtUtc,
                zoneId = original.zoneId,
                existingId = original.id,
                recordedAtUtc = original.recordedAtUtc,
                source = original.source,
                promptAlarmId = original.promptAlarmId,
            )
        // The seven-day limit applies when creating an entry, not when correcting an old one.
        val problems = CheckInRules.validate(fixed, now).filterNot { it == CheckInProblem.TIME_TOO_OLD }
        if (problems.isNotEmpty()) return SaveCheckInResult.Invalid(problems)
        val assembled = CheckInRules.assemble(fixed, original.id, now)

        fun provenance(
            value: Int?,
            old: Int?,
            previous: ValueProvenance,
        ): ValueProvenance =
            when {
                value == old -> previous
                value == null -> ValueProvenance.SKIPPED
                else -> ValueProvenance.SELECTED
            }
        val stressProv = provenance(assembled.stress, original.stress, original.stressProv)
        val physicalProv = provenance(assembled.physical, original.physical, original.physicalProv)
        val mentalProv = provenance(assembled.mental, original.mental, original.mentalProv)
        val edited =
            assembled.copy(
                localDate = original.localDate,
                stressProv = stressProv,
                physicalProv = physicalProv,
                mentalProv = mentalProv,
                reusedFromCheckInId =
                    original.reusedFromCheckInId.takeIf {
                        ValueProvenance.REUSED in listOf(stressProv, physicalProv, mentalProv)
                    },
                scaleVersion = original.scaleVersion,
                isRetrospective = original.isRetrospective,
            )
        store.upsert(edited)
        return SaveCheckInResult.Saved(edited)
    }

    suspend fun undo(id: String, savedAt: java.time.Instant, heldOpen: Boolean = false): Boolean {
        if (!CheckInRules.canUndo(savedAt, clock, heldOpen)) return false
        return store.delete(id)
    }
}

sealed class SaveSleepResult {
    data class Saved(val record: SleepRecord, val warning: SleepWarning?) : SaveSleepResult()

    data class Invalid(val problem: SleepProblem) : SaveSleepResult()
}

class SaveSleepUseCase(
    private val store: SleepStore,
    private val clock: Clock,
    private val ids: UuidProvider,
) {
    suspend fun save(
        wakeDate: LocalDate,
        minutes: Int,
        source: SleepSource,
        zoneId: ZoneId,
    ): SaveSleepResult {
        val problem = CheckInRules.sleepProblem(minutes)
        if (problem != null) return SaveSleepResult.Invalid(problem)
        val existing = store.find(wakeDate)
        val now = clock.instant()
        val record = SleepRecord(
            id = existing?.id ?: ids.newId(),
            wakeDate = wakeDate,
            durationMinutes = minutes,
            source = source,
            zoneId = zoneId,
            recordedAtUtc = existing?.recordedAtUtc ?: now,
            updatedAtUtc = if (existing != null) now else null,
        )
        store.upsert(record)
        return SaveSleepResult.Saved(record, CheckInRules.sleepWarning(minutes))
    }

    /**
     * Undoes the sleep row written by one check-in tap.
     * A new row is deleted. A row that replaced an earlier one is put back.
     * [savedAt] is the instant of that tap, so the same 5 s window as a check-in applies.
     */
    suspend fun undo(savedId: String, previous: SleepRecord?, savedAt: java.time.Instant, heldOpen: Boolean = false): Boolean {
        if (!CheckInRules.canUndo(savedAt, clock, heldOpen)) return false
        if (previous == null) {
            store.delete(savedId)
        } else if (previous.id != savedId) {
            store.delete(savedId)
            store.upsert(previous)
        } else {
            store.upsert(previous)
        }
        return true
    }
}
