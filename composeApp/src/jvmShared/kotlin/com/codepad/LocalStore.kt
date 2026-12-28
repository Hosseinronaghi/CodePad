package com.codepad

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.*
import java.security.MessageDigest

internal const val MAX_BYTES = 8 * 1024 * 1024
internal fun java.io.InputStream.bounded(limit: Int = MAX_BYTES): ByteArray = use {
    val result = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16384)
    while (true) {
        val count = it.read(buffer)
        if (count < 0) break
        require(result.size() + count <= limit) { "File too large" }
        result.write(buffer,0,count)
    }
    result.toByteArray()
}

internal fun atomicWriteBytes(file: File, bytes: ByteArray) {
    val parent = requireNotNull(file.absoluteFile.parentFile)
    parent.mkdirs()
    val temp = File.createTempFile(".codepad-", ".tmp", parent)
    try {
        FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
        if (file.exists() && "posix" in file.toPath().fileSystem.supportedFileAttributeViews()) {
            Files.setPosixFilePermissions(temp.toPath(), Files.getPosixFilePermissions(file.toPath()))
        }
        try { Files.move(temp.toPath(),file.toPath(),REPLACE_EXISTING,ATOMIC_MOVE) }
        catch (_: java.nio.file.AtomicMoveNotSupportedException) { Files.move(temp.toPath(),file.toPath(),REPLACE_EXISTING) }
    } finally { temp.delete() }
}

internal class LocalStore(private val root: File) {
    @Synchronized fun drafts() = root.listFiles().orEmpty().filter { it.extension=="draft" }.sortedBy { it.lastModified() }.mapNotNull { f ->
        runCatching { decodeDraft(f.nameWithoutExtension.toLong(), f.readText()) }.getOrNull()
    }
    @Synchronized fun write(s: DraftSnapshot) = runCatching {
        atomicWriteBytes(File(root,"${s.id}.draft"), s.encode().toByteArray())
    }.isSuccess
    @Synchronized fun delete(id: Long) { File(root,"$id.draft").delete() }
    private fun history(token: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(root, "history/$digest")
    }
    @Synchronized fun backup(token: String, data: ByteArray, encoding: String) {
        val dir = history(token)
        val stamp = maxOf(System.currentTimeMillis(), (dir.listFiles()?.maxOfOrNull { it.name.substringBefore('.').toLongOrNull() ?: 0 } ?: 0)+1)
        atomicWriteBytes(File(dir, "$stamp.$encoding"),data)
        dir.listFiles()?.sortedByDescending { it.name }?.drop(5)?.forEach { it.delete() }
    }
    @Synchronized fun revisions(token: String) = history(token).listFiles().orEmpty().sortedByDescending { it.name }.mapNotNull { f ->
        runCatching { Revision(java.util.Date(f.name.substringBefore('.').toLong()).toString(),decodeText(f.inputStream().bounded(),f.extension.removeSuffix("-BOM")).text) }.getOrNull()
    }
}

internal fun checkBase(document: EditorDocument, bytes: ByteArray) {
    check(bytes.contentEquals(encodeText(document.savedText, document.savedEncoding))) { "Changed externally" }
}
