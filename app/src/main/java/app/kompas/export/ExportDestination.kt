package app.kompas.export

import java.io.IOException
import java.io.OutputStream

/** Records completion only after a non-null destination has accepted and closed the file. */
suspend fun writeExport(open: () -> OutputStream?, bytes: ByteArray, completed: suspend () -> Unit) {
    val output = open() ?: throw IOException("No output stream")
    output.use { it.write(bytes) }
    completed()
}
