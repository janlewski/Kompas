package app.kompas.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Form holder for Today. The draft is stored with [rememberSaveable], so it survives
 * rotation, a language change and process death. A save in progress does not.
 */
class TodayState(initial: TodayDraft = TodayDraft()) {
    var draft by mutableStateOf(initial)
        private set

    var saving by mutableStateOf(false)
        private set

    var undoPending by mutableStateOf(false)
        private set

    fun update(next: TodayDraft) {
        draft = next
    }

    fun beginSave(mask: Int): Boolean {
        if (saving || undoPending || !draft.hasInput(mask)) return false
        saving = true
        return true
    }

    fun endSave() {
        saving = false
    }

    fun markUndoPending() {
        undoPending = true
    }

    fun clearUndoPending() {
        undoPending = false
    }

    companion object {
        val Saver = listSaver<TodayState, String>(
            save = { state -> state.draft.encode() },
            restore = { saved -> saved.decodeDraft()?.let { TodayState(it) } },
        )
    }
}

@Composable
fun rememberTodayState(): TodayState = rememberSaveable(saver = TodayState.Saver) { TodayState() }

internal fun TodayDraft.encode(): List<String> = listOf(
    stress.encoded(),
    physical.encoded(),
    mental.encoded(),
    stressTouched.encoded(),
    physicalTouched.encoded(),
    mentalTouched.encoded(),
    sleepMinutes.encoded(),
    sleepReused.encoded(),
    note,
    pain.encoded(),
    tagIds.joinToString(TAG_SEPARATOR),
    notesOpen.encoded(),
    reusedFromId.orEmpty(),
    copiedFromEpochMilli?.toString() ?: NULL_NUMBER,
    sleepEditorOpen.encoded(),
)

internal fun List<String>.decodeDraft(): TodayDraft? {
    if (size != DRAFT_FIELDS) return null
    return try {
        decodedDraft()
    } catch (_: NumberFormatException) {
        null
    }
}

private fun List<String>.decodedDraft(): TodayDraft = TodayDraft(
        stress = this[0].decodedInt(),
        physical = this[1].decodedInt(),
        mental = this[2].decodedInt(),
        stressTouched = this[3].decodedBoolean(),
        physicalTouched = this[4].decodedBoolean(),
        mentalTouched = this[5].decodedBoolean(),
        sleepMinutes = this[6].decodedInt(),
        sleepReused = this[7].decodedBoolean(),
        note = this[8],
        pain = this[9].decodedInt(),
        tagIds = this[10].decodedTags(),
        notesOpen = this[11].decodedBoolean(),
        reusedFromId = this[12].ifEmpty { null },
        copiedFromEpochMilli = this[13].decodedLong(),
        sleepEditorOpen = this[14].decodedBoolean(),
    )

private const val DRAFT_FIELDS = 15
private const val NULL_NUMBER = "-"
private const val TAG_SEPARATOR = "\u001F"

private fun Int?.encoded(): String = this?.toString() ?: NULL_NUMBER

private fun Boolean.encoded(): String = if (this) "1" else "0"

private fun String.decodedInt(): Int? = if (this == NULL_NUMBER) null else toInt()

private fun String.decodedLong(): Long? = if (this == NULL_NUMBER) null else toLong()

private fun String.decodedBoolean(): Boolean = this == "1"

private fun String.decodedTags(): List<String> =
    if (isEmpty()) emptyList() else split(TAG_SEPARATOR)

/** Exposed so a unit test can round-trip the saver without a composition. */
internal fun SaverScope.saveDraft(state: TodayState): List<String>? {
    val saved = with(TodayState.Saver) { save(state) } ?: return null
    if (saved !is List<*>) return null
    return saved.map { it as String }
}
