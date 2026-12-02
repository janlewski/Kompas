package app.kompas.ui.today

object TodayTags {
    const val SCREEN = "today-screen"
    const val SAVE_BAR = "today-save-bar"
    const val SAVE = "today-save"
    const val NOTES = "today-notes"
    const val BANNER = "today-banner"
    const val SAME_AS_LAST = "today-same-as-last"
    const val SLEEP = "today-sleep"
    const val OTHER = "today-sleep-other"
    const val SAME_YESTERDAY = "today-sleep-yesterday"
    const val ADD_SLEEP = "today-sleep-add"
    const val EDIT_SLEEP = "today-sleep-edit"
    const val OTHER_DONE = "today-sleep-other-done"
    const val ADD_TAG = "today-add-tag"
    const val ADD_TAG_DONE = "today-add-tag-done"
    const val SNACKBAR = "today-snackbar"

    const val NOTE_INPUT = "today-note-input"
    const val PAIN = "today-pain"
    const val CLEAR_PAIN = "today-clear-pain"

    fun rating(row: String, position: Int): String = "today-rating-$row-$position"

    fun echo(row: String): String = "today-echo-$row"

    fun preset(minutes: Int): String = "today-sleep-$minutes"

    fun hour(hour: Int): String = "today-hour-$hour"

    fun minute(minute: Int): String = "today-minute-$minute"

    fun tag(id: String): String = "today-tag-$id"
}
