package app.kompas.ui.today

import androidx.compose.runtime.saveable.SaverScope
import app.kompas.data.db.BuiltInTags
import app.kompas.domain.checkin.CheckInRules
import app.kompas.domain.checkin.SaveSleepUseCase
import app.kompas.domain.checkin.SleepStore
import app.kompas.domain.model.ALL_TILES
import app.kompas.domain.model.CheckIn
import app.kompas.domain.model.CheckInSource
import app.kompas.domain.model.SleepRecord
import app.kompas.domain.model.SleepSource
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.TILE_SLEEP
import app.kompas.domain.model.TILE_STRESS
import app.kompas.domain.model.ValueProvenance
import app.kompas.core.ids.UuidProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale

class TodayDraftTest {
    private val zone = ZoneOffset.UTC
    private val now = Instant.parse("2026-06-01T12:00:00Z")

    @Test
    fun saveNeedsAVisibleValue() {
        assertFalse(TodayDraft().hasInput(ALL_TILES))
        assertFalse(TodayDraft(note = "   ").hasInput(TILE_NOTES))
        assertTrue(TodayDraft(note = "a").hasInput(TILE_NOTES))
        assertTrue(TodayDraft(pain = 0).hasInput(TILE_NOTES))
        assertTrue(TodayDraft(tagIds = listOf("t")).hasInput(TILE_NOTES))
        assertFalse(TodayDraft(stress = 3).hasInput(TILE_NOTES))
        assertTrue(TodayDraft(stress = 3).hasInput(TILE_STRESS))
        assertTrue(TodayDraft(sleepMinutes = 420).hasInput(TILE_SLEEP))
        assertFalse(TodayDraft(sleepMinutes = 420).hasInput(TILE_NOTES))
        assertFalse(ratingsCardVisible(TILE_NOTES or TILE_SLEEP))
        assertTrue(ratingsCardVisible(TILE_STRESS))
    }

    @Test
    fun tappingTheSelectedRatingClearsItAndTheBanner() {
        val copied = TodayDraft().applyLast(lastRatings(), ALL_TILES)
        assertTrue(copied.bannerVisible(ALL_TILES))
        assertFalse(copied.stressTouched)
        val stressCleared = copied.toggleRating(RatingField.Stress, 2, ALL_TILES)
        assertNull(stressCleared.stress)
        assertTrue(stressCleared.stressTouched)
        assertTrue(stressCleared.bannerVisible(ALL_TILES))
        val cleared = stressCleared
            .toggleRating(RatingField.Physical, 4, ALL_TILES)
            .toggleRating(RatingField.Mental, 3, ALL_TILES)
        assertFalse(cleared.bannerVisible(ALL_TILES))
        assertNull(cleared.reusedFromId)
    }

    @Test
    fun untouchedCopyIsStoredAsReused() {
        val source = sampleCheckIn()
        val draft = TodayDraft().applyLast(lastRatings(), ALL_TILES)
        val assembled = CheckInRules.assemble(draft.toCheckInDraft(now, zone, ALL_TILES, source), "new", now)
        assertEquals(ValueProvenance.REUSED, assembled.stressProv)
        assertEquals(ValueProvenance.REUSED, assembled.physicalProv)
        assertEquals(ValueProvenance.REUSED, assembled.mentalProv)
        assertEquals(source.id, assembled.reusedFromCheckInId)
    }

    @Test
    fun aChangedRatingIsSelectedAndTheOthersStayReused() {
        val source = sampleCheckIn()
        val draft = TodayDraft().applyLast(lastRatings(), ALL_TILES)
            .toggleRating(RatingField.Stress, 5, ALL_TILES)
        val assembled = CheckInRules.assemble(draft.toCheckInDraft(now, zone, ALL_TILES, source), "new", now)
        assertEquals(5, assembled.stress)
        assertEquals(ValueProvenance.SELECTED, assembled.stressProv)
        assertEquals(ValueProvenance.REUSED, assembled.physicalProv)
        assertEquals(ValueProvenance.REUSED, assembled.mentalProv)
        assertEquals(source.id, assembled.reusedFromCheckInId)
    }

    @Test
    fun hiddenTilesAreLeftOutOfTheCheckIn() {
        val draft = TodayDraft(stress = 2, note = "secret", pain = 4, tagIds = listOf("t"))
        val checkIn = draft.toCheckInDraft(now, zone, TILE_STRESS, sampleCheckIn())
        assertEquals(2, checkIn.stress)
        assertNull(checkIn.note)
        assertNull(checkIn.painIntensity)
        assertTrue(checkIn.tagIds.isEmpty())
    }

    @Test
    fun sleepChoicesClearAndReuse() {
        val reused = TodayDraft().withYesterday(450)
        assertEquals(450, reused.sleepMinutes)
        assertTrue(reused.sleepReused)
        assertNull(reused.withYesterday(450).sleepMinutes)
        val preset = reused.withPreset(420)
        assertEquals(420, preset.sleepMinutes)
        assertFalse(preset.sleepReused)
        assertNull(preset.withPreset(420).sleepMinutes)
        assertEquals(90, TodayDraft().withOther(90).sleepMinutes)
    }

    @Test
    fun sleepCardFollowsTheClockAndASavedValue() {
        val morning = LocalTime.of(10, 0)
        val evening = LocalTime.of(15, 0)
        assertEquals(SleepCardMode.Editor, sleepCardMode(morning, null, TodayDraft()))
        assertEquals(SleepCardMode.Editor, sleepCardMode(LocalTime.of(13, 59), null, TodayDraft()))
        assertEquals(SleepCardMode.Add, sleepCardMode(LocalTime.of(14, 0), null, TodayDraft()))
        assertEquals(SleepCardMode.Add, sleepCardMode(evening, null, TodayDraft()))
        assertEquals(SleepCardMode.Editor, sleepCardMode(evening, null, TodayDraft(sleepEditorOpen = true)))
        assertEquals(SleepCardMode.Summary, sleepCardMode(morning, 420, TodayDraft()))
        assertEquals(
            SleepCardMode.Editor,
            sleepCardMode(morning, 420, TodayDraft().editSaved(420, reused = true)),
        )
    }

    @Test
    fun notesStayInsideTheLimit() {
        val full = "a".repeat(CheckInRules.NOTE_LIMIT)
        val accepted = TodayDraft().withNote(full)
        assertEquals(full, accepted.note)
        assertEquals(full, accepted.withNote(full + "b").note)
        assertEquals(3, TodayDraft().withPain(3).pain)
        assertEquals(3, TodayDraft(pain = 3).withPain(3).pain)
        assertNull(TodayDraft(pain = 3).withPain(null).pain)
        assertEquals(listOf("a"), TodayDraft().toggleTag("a").tagIds)
        assertTrue(TodayDraft(tagIds = listOf("a")).toggleTag("a").tagIds.isEmpty())
    }

    @Test
    fun sameAsLastCoversSevenDays() {
        assertTrue(canOfferSameAsLast(now.minusSeconds(6 * 24 * 3600), now))
        assertTrue(canOfferSameAsLast(now.minus(CheckInRules.REUSE_WINDOW), now))
        assertFalse(canOfferSameAsLast(now.minus(CheckInRules.REUSE_WINDOW).minusSeconds(1), now))
        assertTrue(canOfferSameAsLast(now.plus(CheckInRules.FUTURE_GRACE), now))
        assertFalse(canOfferSameAsLast(now.plus(CheckInRules.FUTURE_GRACE).plusSeconds(1), now))
    }

    @Test
    fun saveCannotStartTwice() {
        val state = TodayState(TodayDraft(stress = 1))
        assertTrue(state.beginSave(ALL_TILES))
        assertFalse(state.beginSave(ALL_TILES))
        state.endSave()
        assertFalse(state.beginSave(TILE_SLEEP))
        state.markUndoPending()
        assertFalse(state.beginSave(ALL_TILES))
        state.clearUndoPending()
        assertTrue(state.beginSave(ALL_TILES))
    }

    @Test
    fun theDraftSurvivesTheSaver() {
        val draft = TodayDraft(
            stress = 2,
            physical = 4,
            mental = null,
            stressTouched = true,
            note = "hello, world",
            pain = 0,
            tagIds = listOf("a", "b"),
            notesOpen = true,
            reusedFromId = "last",
            copiedFromEpochMilli = 10L,
            sleepMinutes = 450,
            sleepReused = true,
            sleepEditorOpen = true,
        )
        val scope = SaverScope { true }
        val saved = scope.saveDraft(TodayState(draft))
        val restored = saved?.decodeDraft()
        assertEquals(draft, restored)
    }

    @Test
    fun builtInTagsFollowTheDesignOrder() {
        assertEquals(
            listOf("headache", "fever", "cough", "sore throat", "nausea", "stomach ache", "tiredness", "runny nose"),
            BuiltInTags.rows.map { it.third },
        )
        assertEquals(BuiltInTags.rows.size, builtInTagNameRes.size)
    }

    private fun lastRatings() = LastRatings("last", now.minusSeconds(3600), 2, 4, 3)

    private fun sampleCheckIn(): CheckIn {
        val at = now.minusSeconds(3600)
        return CheckIn(
            id = "last",
            experiencedAtUtc = at,
            recordedAtUtc = at,
            updatedAtUtc = null,
            zoneId = zone,
            localDate = LocalDate.of(2026, 6, 1),
            source = CheckInSource.APP,
            promptAlarmId = null,
            stress = 2,
            stressProv = ValueProvenance.SELECTED,
            physical = 4,
            physicalProv = ValueProvenance.SELECTED,
            mental = 3,
            mentalProv = ValueProvenance.SELECTED,
            reusedFromCheckInId = null,
            painIntensity = null,
            note = null,
            tagIds = emptyList(),
            isRetrospective = false,
        )
    }
}

class TodayClockTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")

    @Test
    fun refreshHitsFourteenThenTheNextMidnight() {
        val morning = ZonedDateTime.of(2026, 12, 1, 12, 0, 0, 0, warsaw)
        assertEquals(LocalTime.of(14, 0), nextRefreshAt(morning).toLocalTime())
        val afternoon = ZonedDateTime.of(2026, 12, 1, 14, 0, 0, 0, warsaw)
        val midnight = nextRefreshAt(afternoon)
        assertEquals(LocalDate.of(2026, 12, 2), midnight.toLocalDate())
        assertEquals(LocalTime.MIDNIGHT, midnight.toLocalTime())
        val soon = morning.toInstant().plusSeconds(30)
        assertEquals(soon, nextRefreshAt(morning, soon).toInstant())
    }

    @Test
    fun springForwardStillRefreshesAtFourteen() {
        val beforeGap = ZonedDateTime.of(2026, 3, 29, 1, 30, 0, 0, warsaw)
        assertEquals(14, nextRefreshAt(beforeGap).hour)
    }

    @Test
    fun hourMinuteDropsSeconds() {
        val time = LocalTime.of(15, 5, 9)
        val english = formatHourMinute(time, Locale.US)
        val polish = formatHourMinute(time, Locale.forLanguageTag("pl-PL"))
        assertFalse(english.contains("09"))
        assertTrue(english.contains("5"))
        assertFalse(polish.contains("09"))
        assertTrue(polish.contains("05"))
        assertFalse(english == time.toString())
    }

    @Test
    fun snackbarWaitsFiveSecondsUnlessFocusHoldsIt() {
        assertEquals(100L, nextSnackbarWait(0, 100, focused = false))
        assertEquals(0L, nextSnackbarWait(0, 100, focused = true))
        assertFalse(snackbarReady(4_999))
        assertTrue(snackbarReady(5_000))
    }

    @Test
    fun undoWindowStaysFiveSecondsUnlessTheSnackbarIsHeld() {
        val clock = SettableClock(Instant.parse("2026-06-01T12:00:05Z"))
        val saved = Instant.parse("2026-06-01T12:00:00Z")
        assertTrue(CheckInRules.canUndo(saved, clock))
        clock.instant = saved.plusSeconds(6)
        assertFalse(CheckInRules.canUndo(saved, clock))
        assertTrue(CheckInRules.canUndo(saved, clock, heldOpen = true))
        clock.instant = saved.plus(CheckInRules.UNDO_HELD_LIMIT).plusSeconds(1)
        assertFalse(CheckInRules.canUndo(saved, clock, heldOpen = true))
    }
}

class SaveSleepUndoTest {
    private val zone = ZoneOffset.UTC
    private val date = LocalDate.of(2026, 6, 1)
    private val clock = SettableClock(Instant.parse("2026-06-01T12:00:00Z"))

    @Test
    fun undoDeletesANewRowAndRestoresAReplacedOne() = runBlocking {
        val store = MemorySleep()
        var ids = 0
        val useCase = SaveSleepUseCase(store, clock, UuidProvider { "sleep-${++ids}" })
        val first = useCase.save(date, 420, SleepSource.MANUAL, zone) as app.kompas.domain.checkin.SaveSleepResult.Saved
        val second = useCase.save(date, 480, SleepSource.MANUAL, zone) as app.kompas.domain.checkin.SaveSleepResult.Saved
        assertTrue(useCase.undo(second.record.id, first.record, clock.instant))
        assertEquals(420, store.find(date)?.durationMinutes)
        clock.instant = clock.instant.plusSeconds(1)
        val third = useCase.save(date, 360, SleepSource.REUSED_CONFIRMED, zone) as app.kompas.domain.checkin.SaveSleepResult.Saved
        assertTrue(useCase.undo(third.record.id, null, clock.instant))
        assertNull(store.find(date))
        clock.instant = clock.instant.plusSeconds(6)
        useCase.save(date, 300, SleepSource.MANUAL, zone)
        assertFalse(useCase.undo("sleep-4", null, clock.instant.minusSeconds(6)))
        assertEquals(300, store.find(date)?.durationMinutes)
    }
}

private class SettableClock(var instant: Instant) : java.time.Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): java.time.Clock = this
    override fun instant(): Instant = instant
}

private class MemorySleep : SleepStore {
    private val rows = linkedMapOf<String, SleepRecord>()

    override suspend fun find(wakeDate: LocalDate): SleepRecord? = rows.values.find { it.wakeDate == wakeDate }

    override suspend fun upsert(record: SleepRecord) {
        rows[record.id] = record
    }

    override suspend fun delete(id: String) {
        rows.remove(id)
    }

    override suspend fun between(start: LocalDate, end: LocalDate): List<SleepRecord> =
        rows.values.filter { !it.wakeDate.isBefore(start) && !it.wakeDate.isAfter(end) }
}
