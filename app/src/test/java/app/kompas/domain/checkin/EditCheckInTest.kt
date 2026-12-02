package app.kompas.domain.checkin

import app.kompas.core.ids.UuidProvider
import app.kompas.domain.model.CheckIn
import app.kompas.domain.model.CheckInSource
import app.kompas.domain.model.ValueProvenance
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class EditCheckInTest {
    private val now = Instant.parse("2026-12-02T10:00:00Z")
    private val zone = ZoneId.of("Europe/Warsaw")
    private val old = Instant.parse("2024-03-31T00:30:00Z")
    private val draft =
        CheckInDraft(
            old,
            zone,
            2,
            false,
            4,
            false,
            null,
            false,
            "old",
            null,
            listOf("tag"),
            null,
            CheckInSource.NOTIFICATION_OPEN,
            "alarm",
        )

    @Test
    fun oldEntryCanBeCorrectedWithoutChangingCaptureDetails() =
        runBlocking {
            val original =
                CheckInRules.assemble(draft, "id", old).copy(
                    stressProv = ValueProvenance.REUSED,
                    reusedFromCheckInId = "previous",
                    scaleVersion = 2,
                    localDate = LocalDate.of(2024, 3, 30),
                )
            val store = FakeStore(original)
            val useCase = SaveCheckInUseCase(store, Clock.fixed(now, zone), UuidProvider { "unused" })
            val result = useCase.edit(original, draft.copy(experiencedAt = now, stress = 2, physical = 5, note = "new"))
            assertTrue(result is SaveCheckInResult.Saved)
            val saved = store.row!!
            assertEquals(original.id, saved.id)
            assertEquals(old, saved.experiencedAtUtc)
            assertEquals(original.localDate, saved.localDate)
            assertEquals(original.recordedAtUtc, saved.recordedAtUtc)
            assertEquals(now, saved.updatedAtUtc)
            assertEquals(original.source, saved.source)
            assertEquals(original.promptAlarmId, saved.promptAlarmId)
            assertEquals(ValueProvenance.REUSED, saved.stressProv)
            assertEquals(ValueProvenance.SELECTED, saved.physicalProv)
            assertEquals("previous", saved.reusedFromCheckInId)
            assertEquals(2, saved.scaleVersion)
            assertEquals(listOf("tag"), saved.tagIds)
        }

    @Test
    fun invalidEditDoesNotOverwriteOriginal() =
        runBlocking {
            val original = CheckInRules.assemble(draft, "id", old)
            val store = FakeStore(original)
            val useCase = SaveCheckInUseCase(store, Clock.fixed(now, zone), UuidProvider { "unused" })
            val result = useCase.edit(original, draft.copy(stress = 9))
            assertTrue(result is SaveCheckInResult.Invalid)
            assertEquals(original, store.row)
        }

    private class FakeStore(
        var row: CheckIn?,
    ) : CheckInStore {
        override suspend fun upsert(checkIn: CheckIn) {
            row = checkIn
        }

        override suspend fun delete(id: String): Boolean = false

        override suspend fun latest(): CheckIn? = row

        override suspend fun find(id: String): CheckIn? = row?.takeIf { it.id == id }

        override suspend fun between(
            start: LocalDate,
            end: LocalDate,
        ): List<CheckIn> = listOfNotNull(row)
    }
}
