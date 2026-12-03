package io.github.karlagathon.signumpdf.io

import java.io.File

/** The app's private document folders, independent of shared-storage permissions. */
class LocalDocuments(private val root: File) {
    fun folders(): List<File> = root.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }.orEmpty()

    fun createFolder(name: String): File {
        require(name.isNotBlank())
        root.mkdirs()
        val folder = File(root, FileIO.sanitize(name))
        check(folder.mkdir())
        return folder
    }

    fun renameFolder(folder: File, name: String): File {
        check(folder.parentFile == root && folder.isDirectory)
        require(name.isNotBlank())
        val target = File(root, FileIO.sanitize(name))
        check(!target.exists() && folder.renameTo(target))
        return target
    }

    fun deleteFolder(folder: File) {
        check(folder.parentFile == root && folder.isDirectory)
        check(folder.delete())
    }

    fun save(folder: File, name: String, source: File): File {
        check(folder.parentFile == root && folder.isDirectory)
        val sanitized = FileIO.sanitize(name)
        val target = File(folder, sanitized)
        val stage = File.createTempFile(".save-", ".tmp", folder)
        try {
            source.inputStream().use { input -> stage.outputStream().use { out -> input.copyTo(out); out.fd.sync() } }
            check(source.inputStream().use { it.sha256() }.contentEquals(stage.inputStream().use { it.sha256() }))
            // Private Android storage supports hard links. Publish the verified inode without replacing a collision.
            java.nio.file.Files.createLink(target.toPath(), stage.toPath())
        } finally { stage.delete() }
        return target
    }
}
