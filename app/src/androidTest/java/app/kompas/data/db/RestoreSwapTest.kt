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
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RestoreSwapTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun recoveryAtEachDurableBoundaryOpensExactlyOneMatchingDatabaseAndKey() {
        for (boundary in 0..3) {
            val suffix = UUID.randomUUID().toString().replace("-", "")
            val name = "restore-$suffix.db"
            val live = context.getDatabasePath(name)
            val staged = File(live.parentFile, live.name + ".import")
            val directory = File(context.cacheDir, "keys-$suffix").apply { mkdirs() }
            val keys = DbKeyManager(context, KeystoreKeyWrapper(), keyDirectory = directory, database = live, managedAlias = "test-$suffix")
            val raw = ByteArray(32) { (it + 1).toByte() }
            try {
                val old = (DatabaseFactory.open(context, keys) as AppResult.Ok).value
                old.openHelper.writableDatabase.execSQL("UPDATE app_settings SET enabledTilesMask = 7")
                old.close()
                val pass = SqlCipherKeys.rawKeyPassphrase(raw)
                val imported = DatabaseFactory.openPassphrase(context, staged.name, pass, seed = true)
                pass.fill(0)
                imported.openHelper.writableDatabase.execSQL("UPDATE app_settings SET enabledTilesMask = 11")
                imported.close()
                val swap = RestoreSwap(context, keys)
                if (boundary >= 1) swap.prepare(raw)
                if (boundary >= 2) assertTrue(staged.renameTo(live))
                if (boundary >= 3) keys.promoteRestoreKey()

                // A fresh factory invocation represents the first open after process loss.
                val reopened = (DatabaseFactory.open(context, keys) as AppResult.Ok).value
                reopened.openHelper.readableDatabase.query("SELECT enabledTilesMask FROM app_settings").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(if (boundary == 0) 7 else 11, it.getInt(0))
                }
                reopened.close()
                assertFalse(keys.restoreMarker().exists())
                assertFalse(staged.exists())
            } finally {
                raw.fill(0)
                keys.deleteKeyMaterial()
                context.deleteDatabase(name)
                context.deleteDatabase(staged.name)
                directory.deleteRecursively()
            }
        }
    }
}
