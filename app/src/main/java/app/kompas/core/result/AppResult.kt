package app.kompas.core.result

sealed class AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>()

    data class Err(val error: AppError) : AppResult<Nothing>()
}

sealed class AppError {
    data object KeyLost : AppError()

    /** The database file and key were left in place. [cause] is safe to show in Status. */
    data class DbOpenFailed(val cause: DbOpenCause) : AppError()

    data class Backup(val problem: BackupProblem) : AppError()
}

/** Why an open failed, without the exception text. That text can contain file paths. */
enum class DbOpenCause {
    BUSY,
    READ_ONLY,
    IO,
    MIGRATION,
    OTHER,
}

enum class BackupProblem {
    NOT_A_BACKUP,
    TRUNCATED,
    NEWER_VERSION,
    WRONG_PASSPHRASE_OR_DAMAGED,
    NOT_ENOUGH_STORAGE,
    OVER_LIMIT,
}

class DbUnavailableException(val error: AppError) : RuntimeException()
