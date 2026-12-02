package app.kompas

import app.kompas.export.writeExport
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportDestinationTest {
    @Test
    fun recordsOnlyAfterSuccessfulClose() = runBlocking {
        var completed = 0
        var closed = false
        val output = object : ByteArrayOutputStream() {
            override fun close() { closed = true; super.close() }
        }
        writeExport({ output }, byteArrayOf(1, 2)) { assertTrue(closed); completed++ }
        assertArrayEquals(byteArrayOf(1, 2), output.toByteArray())
        assertEquals(1, completed)
        listOf<() -> java.io.OutputStream?>(
            { null },
            { object : ByteArrayOutputStream() { override fun write(b: ByteArray, off: Int, len: Int) { throw IOException() } } },
            { object : ByteArrayOutputStream() { override fun close() { throw IOException() } } },
        ).forEach { open ->
            assertTrue(runCatching { writeExport(open, byteArrayOf(1)) { completed++ } }.isFailure)
        }
        assertEquals(1, completed)
    }
}
