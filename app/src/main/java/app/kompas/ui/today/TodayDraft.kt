package app.kompas.ui.today

import app.kompas.domain.checkin.CheckInDraft
import app.kompas.domain.checkin.CheckInRules
import app.kompas.domain.model.CheckIn
import app.kompas.domain.model.CheckInSource
import app.kompas.domain.model.TILE_MENTAL
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.TILE_PHYSICAL
import app.kompas.domain.model.TILE_SLEEP
import app.kompas.domain.model.TILE_STRESS
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The check-in form. A new copy is the empty form. */
data class TodayDraft(
    val stress: Int? = null,
    val physical: Int? = null,
    val mental: Int? = null,
    val stressTouched: Boolean = false,
    val physicalTouched: Boolean = false,
    val mentalTouched: Boolean = false,
    val sleepMinutes: Int? = null,
    val sleepReused: Boolean = false,
    val note: String = "",
    val pain: Int? = null,
    val tagIds: List<String> = emptyList(),
    val notesOpen: Boolean = false,
    val reusedFromId: String? = null,
    val copiedFromEpochMilli: Long? = null,
    val sleepEditorOpen: Boolean = false,
)

enum class RatingField { Stress, Physical, Mental }

enum class SleepCardMode { Editor, Summary, Add }

/** Sleep stays expanded until 14:00 local time when nothing is saved yet. */
val SleepEditorUntil: LocalTime = LocalTime.of(14, 0)

data class LastRatings(
    val id: String,
    val experiencedAt: Instant,
    val stress: Int?,
    val physical: Int?,
    val mental: Int?,
)

fun canOfferSameAsLast(experiencedAt: Instant, now: Instant): Boolean {
    if (experiencedAt.isAfter(now.plus(CheckInRules.FUTURE_GRACE))) return false
    return !experiencedAt.isBefore(now.minus(CheckInRules.REUSE_WINDOW))
}

fun TodayDraft.hasInput(mask: Int): Boolean = hasSleep(mask) || hasCheckIn(mask)

fun TodayDraft.hasSleep(mask: Int): Boolean = mask.hasTile(TILE_SLEEP) && sleepMinutes != null

fun TodayDraft.hasCheckIn(mask: Int): Boolean {
    if (mask.hasTile(TILE_STRESS) && stress != null) return true
    if (mask.hasTile(TILE_PHYSICAL) && physical != null) return true
    if (mask.hasTile(TILE_MENTAL) && mental != null) return true
    if (!mask.hasTile(TILE_NOTES)) return false
    return note.isNotBlank() || pain != null || tagIds.isNotEmpty()
}

fun TodayDraft.anyVisibleRating(mask: Int): Boolean {
    if (mask.hasTile(TILE_STRESS) && stress != null) return true
    if (mask.hasTile(TILE_PHYSICAL) && physical != null) return true
    return mask.hasTile(TILE_MENTAL) && mental != null
}

fun TodayDraft.bannerVisible(mask: Int): Boolean =
    copiedFromEpochMilli != null && anyVisibleRating(mask)

fun ratingsCardVisible(mask: Int): Boolean =
    mask.hasTile(TILE_STRESS) || mask.hasTile(TILE_PHYSICAL) || mask.hasTile(TILE_MENTAL)

fun TodayDraft.toggleRating(field: RatingField, value: Int, mask: Int): TodayDraft {
    val next = when (field) {
        RatingField.Stress -> copy(stress = stress.toggled(value), stressTouched = true)
        RatingField.Physical -> copy(physical = physical.toggled(value), physicalTouched = true)
        RatingField.Mental -> copy(mental = mental.toggled(value), mentalTouched = true)
    }
    return if (next.anyVisibleRating(mask)) {
        next
    } else {
        next.copy(reusedFromId = null, copiedFromEpochMilli = null)
    }
}

fun TodayDraft.applyLast(last: LastRatings, mask: Int): TodayDraft {
    var next = this
    if (mask.hasTile(TILE_STRESS)) next = next.copy(stress = last.stress, stressTouched = false)
    if (mask.hasTile(TILE_PHYSICAL)) next = next.copy(physical = last.physical, physicalTouched = false)
    if (mask.hasTile(TILE_MENTAL)) next = next.copy(mental = last.mental, mentalTouched = false)
    return if (next.anyVisibleRating(mask)) {
        next.copy(reusedFromId = last.id, copiedFromEpochMilli = last.experiencedAt.toEpochMilli())
    } else {
        next.copy(reusedFromId = null, copiedFromEpochMilli = null)
    }
}

fun TodayDraft.withPreset(minutes: Int): TodayDraft =
    if (!sleepReused && sleepMinutes == minutes) {
        copy(sleepMinutes = null, sleepReused = false)
    } else {
        copy(sleepMinutes = minutes, sleepReused = false, sleepEditorOpen = true)
    }

fun TodayDraft.withOther(minutes: Int): TodayDraft =
    copy(sleepMinutes = minutes, sleepReused = false, sleepEditorOpen = true)

fun TodayDraft.withYesterday(minutes: Int): TodayDraft =
    if (sleepReused && sleepMinutes == minutes) {
        copy(sleepMinutes = null, sleepReused = false, sleepEditorOpen = true)
    } else {
        copy(sleepMinutes = minutes, sleepReused = true, sleepEditorOpen = true)
    }

fun TodayDraft.editSaved(minutes: Int, reused: Boolean): TodayDraft =
    copy(sleepMinutes = minutes, sleepReused = reused, sleepEditorOpen = true)

fun TodayDraft.openSleepEditor(): TodayDraft = copy(sleepEditorOpen = true)

fun TodayDraft.withNote(value: String): TodayDraft =
    if (value.length > CheckInRules.NOTE_LIMIT) this else copy(note = value)

fun TodayDraft.toggleNotes(): TodayDraft = copy(notesOpen = !notesOpen)

fun TodayDraft.withPain(value: Int?): TodayDraft = copy(pain = value?.coerceIn(0, 10))

fun TodayDraft.toggleTag(id: String): TodayDraft {
    val next = if (id in tagIds) tagIds - id else tagIds + id
    return copy(tagIds = next)
}

fun TodayDraft.cleared(): TodayDraft = TodayDraft()

fun sleepCardMode(now: LocalTime, savedMinutes: Int?, draft: TodayDraft): SleepCardMode {
    if (draft.sleepEditorOpen) return SleepCardMode.Editor
    if (savedMinutes != null && draft.sleepMinutes == null) return SleepCardMode.Summary
    val collapsed = savedMinutes == null && draft.sleepMinutes == null && !now.isBefore(SleepEditorUntil)
    return if (collapsed) SleepCardMode.Add else SleepCardMode.Editor
}

fun TodayDraft.toCheckInDraft(
    experiencedAt: Instant,
    zone: ZoneId,
    mask: Int,
    reusedFrom: CheckIn?,
): CheckInDraft {
    val notesOn = mask.hasTile(TILE_NOTES)
    return CheckInDraft(
        experiencedAt = experiencedAt,
        zoneId = zone,
        stress = if (mask.hasTile(TILE_STRESS)) stress else null,
        stressTouched = mask.hasTile(TILE_STRESS) && stressTouched,
        physical = if (mask.hasTile(TILE_PHYSICAL)) physical else null,
        physicalTouched = mask.hasTile(TILE_PHYSICAL) && physicalTouched,
        mental = if (mask.hasTile(TILE_MENTAL)) mental else null,
        mentalTouched = mask.hasTile(TILE_MENTAL) && mentalTouched,
        note = if (notesOn) note.trim().ifBlank { null } else null,
        painIntensity = if (notesOn) pain else null,
        tagIds = if (notesOn) tagIds else emptyList(),
        reusedFrom = reusedFrom,
        source = CheckInSource.APP,
        promptAlarmId = null,
    )
}

private fun Int.hasTile(tile: Int): Boolean = this and tile != 0

private fun Int?.toggled(value: Int): Int? = if (this == value) null else value
