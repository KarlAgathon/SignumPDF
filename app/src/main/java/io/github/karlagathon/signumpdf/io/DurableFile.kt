package io.github.karlagathon.signumpdf.io

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Stage in the same directory so a failed write cannot truncate the last good revision. */
internal fun File.replaceDurably(bytes: ByteArray) {
    writeDurably { out -> out.write(bytes) }
}

internal fun File.writeDurably(write: (java.io.OutputStream) -> Unit) {
    val temp = File.createTempFile(".stage-", ".tmp", requireNotNull(parentFile))
    try {
        temp.outputStream().use { out -> write(out); out.fd.sync() }
        Files.move(temp.toPath(), toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally { temp.delete() }
}

internal fun InputStream.sha256(): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        digest.update(buffer, 0, n)
    }
    return digest.digest()
}
