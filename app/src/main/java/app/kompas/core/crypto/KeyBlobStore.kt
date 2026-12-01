package app.kompas.core.crypto

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Writes a key blob by syncing a sibling temp file, then renaming it over the target.
 *
 * Android's AtomicFile moves the existing file aside before writing the new bytes.
 * A crash in that gap leaves nothing under the name the next start looks for, which this
 * app treats as a lost key. Renaming over the target keeps the previous blob until the
 * new one is durable. On ext4 and f2fs that rename is atomic.
 */
internal object KeyBlobStore {
    const val TMP_SUFFIX = ".tmp"

    fun tmpFile(target: File): File = File(target.parentFile, target.name + TMP_SUFFIX)

    /**
     * A crash can leave only the temp file, or a temp file beside a still-valid target.
     * A complete temp file replaces a missing target. Anything else is discarded so the
     * next write starts clean. A temp file is never promoted over an existing target:
     * that target is the last blob that was renamed into place.
     */
    fun recoverPending(
        target: File,
        isComplete: (ByteArray) -> Boolean,
    ) {
        val tmp = tmpFile(target)
        if (!tmp.isFile) return
        if (target.exists()) {
            tmp.delete()
            return
        }
        val bytes =
            try {
                tmp.readBytes()
            } catch (_: IOException) {
                tmp.delete()
                return
            }
        if (isComplete(bytes)) {
            tmp.renameTo(target)
        } else {
            tmp.delete()
        }
    }

    fun writeReplacing(
        target: File,
        bytes: ByteArray,
    ) {
        val directory = target.parentFile ?: throw IOException("key file")
        if (!directory.exists() && !directory.mkdirs()) throw IOException("key file")
        val tmp = tmpFile(target)
        FileOutputStream(tmp).use { output ->
            output.write(bytes)
            output.fd.sync()
        }
        if (!tmp.renameTo(target)) throw IOException("key file")
    }
}
