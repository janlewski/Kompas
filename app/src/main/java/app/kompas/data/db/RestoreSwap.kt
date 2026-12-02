package app.kompas.data.db

import android.content.Context
import android.system.Os
import android.system.OsConstants
import app.kompas.core.crypto.DbKeyManager
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** A marker contains the wrapped new key. The presence of the staged DB identifies
 * the pre-rename state; after rename the marker permits idempotent key promotion. */
class RestoreSwap(context: Context, private val keys: DbKeyManager) {
    private val live = keys.databaseFile()
    private val staged = if (live.name == DbKeyManager.DATABASE_NAME) context.getDatabasePath(TEMP_NAME) else File(live.parentFile, live.name + ".import")

    fun prepare(key: ByteArray) {
        check(staged.isFile)
        FileOutputStream(staged, true).use { it.fd.sync() }
        syncDirectory(staged.parentFile!!)
        keys.stageRestore(key)
    }

    fun finish() {
        check(keys.restoreMarker().isFile)
        keys.validateRestoreKey()
        if (staged.exists()) {
            // The marker makes cleanup recoverable even when the old key was lost.
            sidecars(live).forEach {
                val saved = File(it.path + ".restore-old")
                if (it.exists() && !it.renameTo(saved)) throw IOException("database sidecar")
            }
            syncDirectory(live.parentFile!!)
            if (!staged.renameTo(live)) throw IOException("database rename")
            syncDirectory(live.parentFile!!)
        }
        if (!live.isFile) throw IOException("database missing")
        keys.promoteRestoreKey()
        keys.clearRestoreMarker()
        runCatching { keys.discardPreviousAlias() }
        oldSidecars().forEach { it.delete() }
        sidecars(staged).forEach { it.delete() }
    }

    fun recover() {
        if (keys.restoreMarker().exists()) finish()
        else {
            // An uncommitted stage can never replace the live database.
            staged.delete()
            sidecars(staged).forEach { it.delete() }
            oldSidecars().forEach { it.delete() }
            runCatching { keys.discardPreviousAliasIfPromoted() }
        }
    }

    private fun syncDirectory(directory: File) {
        val fd = Os.open(directory.absolutePath, OsConstants.O_RDONLY, 0)
        try {
            Os.fsync(fd)
        } finally {
            Os.close(fd)
        }
    }

    private fun oldSidecars() = sidecars(live).map { File(it.path + ".restore-old") }

    companion object {
        const val TEMP_NAME = "feelings-import.db"
        private fun sidecars(file: File) = listOf(File(file.path + "-wal"), File(file.path + "-shm"))
    }
}
