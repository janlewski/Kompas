package app.kompas.data.db

import app.kompas.core.result.AppError
import app.kompas.core.result.DbOpenCause
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DbOpenClassifierTest {
    @Test
    fun aWrongKeyOnAnExistingDatabaseIsKeyLoss() {
        val error = RuntimeException("file is not a database (code 26 SQLITE_NOTADB)")
        assertEquals(AppError.KeyLost, DbOpenClassifier.toAppError(databaseExisted = true, error))
    }

    @Test
    fun theOlderSqlCipherMessageIsKeyLoss() {
        val error = RuntimeException("file is encrypted or is not a database (code 26)")
        assertTrue(DbOpenClassifier.isNotADatabase(error))
        assertEquals(AppError.KeyLost, DbOpenClassifier.toAppError(databaseExisted = true, error))
    }

    @Test
    fun anHmacFailureIsKeyLoss() {
        val error = RuntimeException("hmac check failed")
        assertEquals(AppError.KeyLost, DbOpenClassifier.toAppError(databaseExisted = true, error))
    }

    @Test
    fun aWrongKeyBeforeAnyDatabaseExistsIsNotKeyLoss() {
        val error = RuntimeException("file is not a database (code 26)")
        val result = DbOpenClassifier.toAppError(databaseExisted = false, error)
        assertEquals(AppError.DbOpenFailed(DbOpenCause.OTHER), result)
    }

    @Test
    fun aLockedDatabaseIsNotKeyLoss() {
        val error = IllegalStateException("while opening", RuntimeException("database is locked (code 5)"))
        assertEquals(
            AppError.DbOpenFailed(DbOpenCause.BUSY),
            DbOpenClassifier.toAppError(databaseExisted = true, error),
        )
    }

    @Test
    fun aReadOnlyDatabaseIsNotKeyLoss() {
        val error = RuntimeException("attempt to write a readonly database (code 8)")
        assertEquals(
            AppError.DbOpenFailed(DbOpenCause.READ_ONLY),
            DbOpenClassifier.toAppError(databaseExisted = true, error),
        )
    }

    @Test
    fun diskAndMigrationFailuresKeepTheirCause() {
        assertEquals(
            DbOpenCause.IO,
            DbOpenClassifier.cause(RuntimeException("disk I/O error (code 10)")),
        )
        assertEquals(
            DbOpenCause.IO,
            DbOpenClassifier.cause(RuntimeException("database or disk is full (code 13)")),
        )
        assertEquals(
            DbOpenCause.MIGRATION,
            DbOpenClassifier.cause(IllegalStateException("A migration from 1 to 2 was required but not found.")),
        )
        assertFalse(DbOpenClassifier.isNotADatabase(RuntimeException("unable to open database file (code 14)")))
    }
}
