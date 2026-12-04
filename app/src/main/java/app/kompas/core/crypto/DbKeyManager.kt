package app.kompas.core.crypto

import android.content.Context
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.system.Os
import android.system.OsConstants
import app.kompas.core.result.AppError
import app.kompas.core.result.AppResult
import app.kompas.core.result.DbOpenCause
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException

/**
 * Key blob layout (no health data): magic "DBK1", alias length, alias, 12-byte IV, ciphertext.
 * The alias is recorded so a restore can swap blobs without deleting the previous Keystore key first.
 *
 * [keyDirectory] and [database] default to the app's real locations. Tests pass their own
 * so they never touch a database that is already on the device.
 */
class DbKeyManager(
    context: Context,
    private val wrapper: KeystoreKeyWrapper,
    private val random: SecureRandom = SecureRandom(),
    keyDirectory: File = context.noBackupFilesDir,
    database: File = context.getDatabasePath(DATABASE_NAME),
    private val managedAlias: String = DEFAULT_ALIAS,
) {
    private val directory = keyDirectory
    private val keyFile = File(directory, FILE_NAME)
    private val databaseFile = database

    fun databaseFile(): File = databaseFile

    fun hasDatabase(): Boolean = databaseFile.exists()

    fun hasKeyFile(): Boolean = keyFile.exists()

    fun loadOrCreate(): AppResult<ByteArray> {
        KeyBlobStore.recoverPending(keyFile) { bytes -> decode(bytes) != null }
        if (!keyFile.exists()) {
            if (databaseFile.exists()) return AppResult.Err(AppError.KeyLost)
            return createNew(managedAlias)
        }
        val wrapped =
            try {
                read(keyFile)
            } catch (_: IOException) {
                return AppResult.Err(AppError.DbOpenFailed(DbOpenCause.IO))
            }
        if (wrapped == null) {
            return if (databaseFile.exists()) {
                AppResult.Err(AppError.KeyLost)
            } else {
                AppResult.Err(AppError.DbOpenFailed(DbOpenCause.OTHER))
            }
        }
        return try {
            AppResult.Ok(wrapper.unwrap(wrapped))
        } catch (thrown: Exception) {
            if (databaseFile.exists() && isPermanentKeyFailure(thrown)) {
                AppResult.Err(AppError.KeyLost)
            } else {
                AppResult.Err(AppError.DbOpenFailed(DbOpenCause.OTHER))
            }
        }
    }

    fun createWithAlias(alias: String): ByteArray {
        val created = createNew(alias)
        check(created is AppResult.Ok)
        return created.value
    }

    fun writeExisting(
        alias: String,
        key: ByteArray,
    ) {
        val wrapped = wrapper.wrap(key, alias)
        val encoded = encode(wrapped)
        try {
            KeyBlobStore.writeReplacing(keyFile, encoded)
            fsyncDirectory(directory)
        } finally {
            encoded.fill(0)
        }
    }

    /** The pending marker is itself an encrypted key blob, never a plaintext key. */
    fun stageRestore(key: ByteArray) {
        val encoded = encode(wrapper.wrap(key, IMPORT_ALIAS))
        try {
            KeyBlobStore.writeReplacing(restoreMarker(), encoded)
            fsyncDirectoryStrict(directory)
        } finally {
            encoded.fill(0)
        }
    }

    fun restoreMarker(): File = File(directory, "restore.pending")

    fun validateRestoreKey() {
        val encoded = restoreMarker().readBytes()
        try {
            val wrapped = decode(encoded) ?: throw IOException("invalid restore marker")
            if (wrapped.alias != IMPORT_ALIAS) throw IOException("invalid restore alias")
            wrapper.unwrap(wrapped).fill(0)
        } finally {
            encoded.fill(0)
        }
    }

    fun promoteRestoreKey() {
        val encoded = restoreMarker().readBytes()
        try {
            val wrapped = decode(encoded) ?: throw IOException("invalid restore marker")
            if (wrapped.alias != IMPORT_ALIAS) throw IOException("invalid restore alias")
            // Verify that the Keystore key is available before replacing the live blob.
            wrapper.unwrap(wrapped).fill(0)
            KeyBlobStore.writeReplacing(keyFile, encoded)
            fsyncDirectoryStrict(directory)
        } finally {
            encoded.fill(0)
        }
    }

    fun clearRestoreMarker() {
        if (restoreMarker().exists() && !restoreMarker().delete()) throw IOException("restore marker")
        fsyncDirectoryStrict(directory)
    }

    fun discardPreviousAlias() {
        if (managedAlias == DEFAULT_ALIAS) wrapper.delete(DEFAULT_ALIAS)
    }

    fun discardPreviousAliasIfPromoted() {
        if (managedAlias == DEFAULT_ALIAS && keyFile.isFile && read(keyFile)?.alias == IMPORT_ALIAS) {
            wrapper.delete(DEFAULT_ALIAS)
        }
    }

    fun deleteKeyMaterial() {
        listOf(keyFile, KeyBlobStore.tmpFile(keyFile), restoreMarker(), KeyBlobStore.tmpFile(restoreMarker())).forEach {
            check(!it.exists() || it.delete()) { "Could not remove key material" }
        }
        wrapper.delete(managedAlias)
        if (managedAlias == DEFAULT_ALIAS) wrapper.delete(IMPORT_ALIAS)
    }

    private fun createNew(alias: String): AppResult<ByteArray> {
        val key = ByteArray(KEY_BYTES)
        random.nextBytes(key)
        return try {
            writeExisting(alias, key)
            AppResult.Ok(key)
        } catch (thrown: Exception) {
            key.fill(0)
            val cause = if (thrown is IOException) DbOpenCause.IO else DbOpenCause.OTHER
            AppResult.Err(AppError.DbOpenFailed(cause))
        }
    }

    private fun isPermanentKeyFailure(thrown: Exception): Boolean =
        generateSequence<Throwable>(thrown) { it.cause }.any { error ->
            error is KeyUnwrapException ||
                error is AEADBadTagException ||
                error is UnrecoverableKeyException ||
                error is KeyPermanentlyInvalidatedException
        }

    private fun fsyncDirectory(dir: File) {
        try {
            fsyncDirectoryStrict(dir)
        } catch (_: Exception) {
            // The blob is already synced. The directory sync only makes the rename durable sooner.
        }
    }

    private fun fsyncDirectoryStrict(dir: File) {
        val fd = Os.open(dir.absolutePath, OsConstants.O_RDONLY, 0)
        try {
            Os.fsync(fd)
        } finally {
            Os.close(fd)
        }
    }

    companion object {
        const val DATABASE_NAME = "feelings.db"
        const val DEFAULT_ALIAS = "db_key_wrap"
        const val IMPORT_ALIAS = "db_key_wrap_import"
        const val FILE_NAME = "dbkey.bin"
        private const val KEY_BYTES = 32
        private val MAGIC = byteArrayOf(0x44, 0x42, 0x4B, 0x31)

        fun encode(wrapped: WrappedSecret): ByteArray {
            val aliasBytes = wrapped.alias.toByteArray(Charsets.UTF_8)
            require(aliasBytes.size <= 0xFFFF)
            require(wrapped.iv.size == 12)
            val out = ByteArray(4 + 2 + aliasBytes.size + wrapped.iv.size + wrapped.ciphertext.size)
            MAGIC.copyInto(out)
            out[4] = (aliasBytes.size shr 8).toByte()
            out[5] = aliasBytes.size.toByte()
            aliasBytes.copyInto(out, 6)
            val ivAt = 6 + aliasBytes.size
            wrapped.iv.copyInto(out, ivAt)
            wrapped.ciphertext.copyInto(out, ivAt + wrapped.iv.size)
            return out
        }

        fun decode(bytes: ByteArray): WrappedSecret? {
            if (bytes.size < 4 + 2 + 12 + 16) return null
            if (!bytes.copyOfRange(0, 4).contentEquals(MAGIC)) return null
            val aliasLen = ((bytes[4].toInt() and 0xFF) shl 8) or (bytes[5].toInt() and 0xFF)
            val aliasEnd = 6 + aliasLen
            if (aliasLen <= 0 || bytes.size < aliasEnd + 12 + 16) return null
            val alias = bytes.copyOfRange(6, aliasEnd).toString(Charsets.UTF_8)
            val iv = bytes.copyOfRange(aliasEnd, aliasEnd + 12)
            val ciphertext = bytes.copyOfRange(aliasEnd + 12, bytes.size)
            return WrappedSecret(alias, iv, ciphertext)
        }

        private fun read(file: File): WrappedSecret? = decode(file.readBytes())
    }
}
