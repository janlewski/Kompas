package app.kompas.core.crypto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class KeyBlobStoreTest {
    @Test
    fun replacingAKeyLeavesNoTempFile() {
        val directory = Files.createTempDirectory("key-blob").toFile()
        val target = File(directory, "dbkey.bin")
        KeyBlobStore.writeReplacing(target, byteArrayOf(1, 2, 3))
        KeyBlobStore.writeReplacing(target, byteArrayOf(4, 5, 6))
        assertTrue(target.readBytes().contentEquals(byteArrayOf(4, 5, 6)))
        assertFalse(KeyBlobStore.tmpFile(target).exists())
    }

    @Test
    fun aCompleteTempFileIsRecoveredWhenTheTargetIsMissing() {
        val directory = Files.createTempDirectory("key-blob").toFile()
        val target = File(directory, "dbkey.bin")
        val bytes = byteArrayOf(9, 8, 7)
        File(directory, "dbkey.bin.tmp").writeBytes(bytes)
        KeyBlobStore.recoverPending(target) { it.contentEquals(bytes) }
        assertTrue(target.readBytes().contentEquals(bytes))
        assertFalse(KeyBlobStore.tmpFile(target).exists())
    }

    @Test
    fun anExistingTargetWinsOverATempFile() {
        val directory = Files.createTempDirectory("key-blob").toFile()
        val target = File(directory, "dbkey.bin")
        target.writeBytes(byteArrayOf(1))
        KeyBlobStore.tmpFile(target).writeBytes(byteArrayOf(2))
        KeyBlobStore.recoverPending(target) { true }
        assertTrue(target.readBytes().contentEquals(byteArrayOf(1)))
        assertFalse(KeyBlobStore.tmpFile(target).exists())
    }

    @Test
    fun anIncompleteTempFileIsRemoved() {
        val directory = Files.createTempDirectory("key-blob").toFile()
        val target = File(directory, "dbkey.bin")
        KeyBlobStore.tmpFile(target).writeBytes(byteArrayOf(1, 2))
        KeyBlobStore.recoverPending(target) { false }
        assertFalse(target.exists())
        assertFalse(KeyBlobStore.tmpFile(target).exists())
    }

    @Test
    fun aFailedRenameDoesNotDeleteThePreviousKey() {
        val directory = Files.createTempDirectory("key-blob").toFile()
        val target = File(directory, "dbkey.bin")
        target.mkdir()
        var threw = false
        try {
            KeyBlobStore.writeReplacing(target, byteArrayOf(1, 2, 3))
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)
        assertTrue(target.isDirectory)
        assertTrue(target.list().isNullOrEmpty())
        assertTrue(KeyBlobStore.tmpFile(target).isFile)
    }
}
