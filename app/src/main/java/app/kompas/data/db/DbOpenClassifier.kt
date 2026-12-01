package app.kompas.data.db

import app.kompas.core.result.AppError
import app.kompas.core.result.DbOpenCause

/**
 * Maps a failed database open to a typed error.
 *
 * Key loss is only "file is not a database" after a key was unwrapped, and only when a
 * database file was already there. Disk, lock, migration and other failures stay
 * [AppError.DbOpenFailed] so the UI can retry without offering to delete anything.
 */
internal object DbOpenClassifier {
    fun toAppError(
        databaseExisted: Boolean,
        error: Throwable,
    ): AppError =
        if (databaseExisted && isNotADatabase(error)) {
            AppError.KeyLost
        } else {
            AppError.DbOpenFailed(cause(error))
        }

    fun isNotADatabase(error: Throwable): Boolean = messages(error).any { NOT_A_DATABASE.containsMatchIn(it) }

    fun cause(error: Throwable): DbOpenCause {
        val text = messages(error).joinToString("\n")
        return when {
            MIGRATION.containsMatchIn(text) -> DbOpenCause.MIGRATION
            BUSY.containsMatchIn(text) -> DbOpenCause.BUSY
            READ_ONLY.containsMatchIn(text) -> DbOpenCause.READ_ONLY
            IO.containsMatchIn(text) -> DbOpenCause.IO
            else -> DbOpenCause.OTHER
        }
    }

    private fun messages(error: Throwable): Sequence<String> =
        generateSequence(error) { it.cause }
            .mapNotNull { it.message }

    private val NOT_A_DATABASE =
        Regex(
            "not a database|hmac check failed|sqlite_notadb|\\(code 26(?:\\D|$)",
            RegexOption.IGNORE_CASE,
        )
    private val BUSY =
        Regex(
            "database is locked|database table is locked|sqlite_busy|sqlite_locked|\\(code 5(?:\\D|$)|\\(code 6(?:\\D|$)",
            RegexOption.IGNORE_CASE,
        )
    private val READ_ONLY =
        Regex(
            "readonly|read-only|sqlite_readonly|\\(code 8(?:\\D|$)",
            RegexOption.IGNORE_CASE,
        )
    private val IO =
        Regex(
            "disk i/o|disk is full|unable to open database file|sqlite_ioerr|sqlite_full|sqlite_cantopen|" +
                "\\(code 10(?:\\D|$)|\\(code 13(?:\\D|$)|\\(code 14(?:\\D|$)",
            RegexOption.IGNORE_CASE,
        )
    private val MIGRATION = Regex("migration", RegexOption.IGNORE_CASE)
}
