package app.kompas.data.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.core.crypto.DbKeyManager
import app.kompas.core.crypto.KeystoreKeyWrapper
import app.kompas.core.crypto.SqlCipherKeys
import app.kompas.core.result.AppResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/** Invoked by scripts/test-restore-crash.sh; ordinary suite runs skip the waiting phase. */
@RunWith(AndroidJUnit4::class)
class RestoreProcessDeathTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val live = context.getDatabasePath(NAME)
    private val staged = File(live.parentFile, live.name + ".import")
    private val directory = File(context.cacheDir, "restore-death-keys").apply { mkdirs() }
    private val keys = DbKeyManager(context, KeystoreKeyWrapper(), keyDirectory = directory, database = live, managedAlias = ALIAS)
    private val ready = File(context.cacheDir, "restore-death-ready")

    @Test
    fun stageAndWaitForKill() {
        val boundary = InstrumentationRegistry.getArguments().getString("crashBoundary")?.toInt() ?: return
        cleanup()
        directory.mkdirs()
        val old = (DatabaseFactory.open(context, keys) as AppResult.Ok).value
        old.openHelper.writableDatabase.execSQL("UPDATE app_settings SET enabledTilesMask = 7")
        old.close()
        val raw = ByteArray(32) { (it + 1).toByte() }
        val pass = SqlCipherKeys.rawKeyPassphrase(raw)
        val imported = DatabaseFactory.openPassphrase(context, staged.name, pass, seed = true)
        pass.fill(0)
        imported.openHelper.writableDatabase.execSQL("UPDATE app_settings SET enabledTilesMask = 11")
        imported.close()
        val swap = RestoreSwap(context, keys)
        if (boundary >= 1) swap.prepare(raw)
        if (boundary >= 2) assertTrue(staged.renameTo(live))
        if (boundary >= 3) keys.promoteRestoreKey()
        if (boundary >= 4) keys.clearRestoreMarker()
        raw.fill(0)
        FileOutputStream(ready).use { it.write(boundary.toString().toByteArray()); it.fd.sync() }
        while (true) Thread.sleep(1000)
    }

    @Test
    fun verifyAfterKill() {
        val boundary = InstrumentationRegistry.getArguments().getString("crashBoundary")?.toInt() ?: return
        try {
            assertEquals(boundary.toString(), ready.readText())
            val opened = (DatabaseFactory.open(context, keys) as AppResult.Ok).value
            opened.openHelper.readableDatabase.query("SELECT enabledTilesMask FROM app_settings").use {
                assertTrue(it.moveToFirst())
                assertEquals(if (boundary == 0) 7 else 11, it.getInt(0))
            }
            opened.close()
            assertFalse(keys.restoreMarker().exists())
        } finally {
            cleanup()
        }
    }

    private fun cleanup() {
        ready.delete()
        keys.deleteKeyMaterial()
        context.deleteDatabase(NAME)
        context.deleteDatabase(staged.name)
        directory.deleteRecursively()
    }

    companion object {
        private const val NAME = "restore-death-test.db"
        private const val ALIAS = "restore-death-test-key"
    }
}
