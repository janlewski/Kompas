package app.kompas.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import app.kompas.core.crypto.DbKeyManager
import app.kompas.core.crypto.SqlCipherKeys
import app.kompas.core.result.AppResult
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

object DatabaseFactory {
    fun open(
        context: Context,
        keyManager: DbKeyManager,
    ): AppResult<AppDatabase> {
        try {
            RestoreSwap(context, keyManager).recover()
        } catch (_: Exception) {
            return AppResult.Err(app.kompas.core.result.AppError.DbOpenFailed(app.kompas.core.result.DbOpenCause.IO))
        }
        val loaded = keyManager.loadOrCreate()
        if (loaded is AppResult.Err) return loaded
        val key = (loaded as AppResult.Ok).value
        val existed = keyManager.hasDatabase()
        val passphrase = SqlCipherKeys.rawKeyPassphrase(key)
        key.fill(0)
        val factory = RetainedPassphraseFactory(passphrase)
        passphrase.fill(0)
        System.loadLibrary("sqlcipher")
        val name = keyManager.databaseFile().name
        return try {
            val database =
                Room
                    .databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        name,
                    ).openHelperFactory(factory)
                    .addCallback(SeedCallback())
                    .build()
            try {
                database.openHelper.writableDatabase
                    .query("SELECT count(*) FROM app_settings")
                    .close()
            } catch (thrown: Exception) {
                runCatching { database.close() }
                throw thrown
            }
            AppResult.Ok(database)
        } catch (thrown: Exception) {
            factory.wipe()
            // Room may have created the file before the open failed. Drop that incomplete
            // file so Retry can create a new one. A database that was already there stays.
            if (!existed) deleteDatabaseFiles(context, name)
            AppResult.Err(DbOpenClassifier.toAppError(existed, thrown))
        }
    }

    fun openPassphrase(
        context: Context,
        name: String,
        passphrase: ByteArray,
        seed: Boolean,
    ): AppDatabase {
        System.loadLibrary("sqlcipher")
        val builder =
            Room
                .databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .openHelperFactory(RetainedPassphraseFactory(passphrase))
        if (seed) builder.addCallback(SeedCallback())
        return builder.build()
    }

    private fun deleteDatabaseFiles(
        context: Context,
        name: String,
    ) {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.delete()
        File(file.path + "-wal").delete()
        File(file.path + "-shm").delete()
    }
}

/**
 * SQLCipher 4.20 keeps the passphrase array and passes it to sqlite3_key for every pooled
 * connection. The caller's array can be wiped immediately. The retained copy is wiped on close.
 */
private class RetainedPassphraseFactory(
    passphrase: ByteArray,
) : SupportSQLiteOpenHelper.Factory {
    private val retained = passphrase.copyOf()
    private val delegate = SupportOpenHelperFactory(retained)

    fun wipe() {
        retained.fill(0)
    }

    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val helper = delegate.create(configuration)
        return object : SupportSQLiteOpenHelper by helper {
            override fun close() {
                try {
                    helper.close()
                } finally {
                    wipe()
                }
            }
        }
    }
}
