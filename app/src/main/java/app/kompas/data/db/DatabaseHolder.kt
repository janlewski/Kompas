package app.kompas.data.db

import app.kompas.core.result.AppError
import app.kompas.core.result.AppResult
import app.kompas.core.result.DbOpenCause
import app.kompas.core.result.DbUnavailableException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DatabaseHolder(
    private val opener: () -> AppResult<AppDatabase>,
) {
    private val mutex = Mutex()
    private var database: AppDatabase? = null
    var failure: AppError? = null
        private set

    suspend fun open(): AppResult<AppDatabase> = mutex.withLock {
        database?.let { return AppResult.Ok(it) }
        return when (val opened = opener()) {
            is AppResult.Ok -> {
                database = opened.value
                failure = null
                opened
            }
            is AppResult.Err -> {
                failure = opened.error
                opened
            }
        }
    }

    suspend fun require(): AppDatabase = mutex.withLock {
        database ?: throw DbUnavailableException(failure ?: AppError.DbOpenFailed(DbOpenCause.OTHER))
    }

    suspend fun closeAndSwap(next: AppDatabase) = mutex.withLock {
        database?.close()
        database = next
        failure = null
    }

    suspend fun closeAndDrop() = mutex.withLock {
        database?.close()
        database = null
        failure = null
    }

    /** Prevents a cold entry point from reopening the old database during replacement. */
    suspend fun replace(block: suspend (AppDatabase?) -> Unit): AppResult<AppDatabase> = mutex.withLock {
        val current = database
        if (current == null && failure != AppError.KeyLost) {
            return AppResult.Err(failure ?: AppError.DbOpenFailed(DbOpenCause.OTHER))
        }
        try {
            block(current)
        } finally {
            current?.close()
            database = null
        }
        when (val opened = opener()) {
            is AppResult.Ok -> { database = opened.value; failure = null; opened }
            is AppResult.Err -> { failure = opened.error; opened }
        }
    }
}
