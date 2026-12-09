package com.example.data.local

import java.io.File

/** File-level safety rules for the local database. No Android APIs, so it runs in plain JVM tests. */
object DbFileGuard {
    private val PLAIN_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val SIDECARS = listOf("-wal", "-shm", "-journal")

    /** An encrypted SQLCipher file starts with a random salt, never with this header. */
    fun isPlaintext(file: File): Boolean {
        if (!file.isFile || file.length() < PLAIN_HEADER.size) return false
        val head = ByteArray(PLAIN_HEADER.size)
        java.io.DataInputStream(file.inputStream()).use { it.readFully(head) }
        return head.contentEquals(PLAIN_HEADER)
    }

    /** Copies a database and its journals. Never overwrites an existing destination. */
    fun copy(source: File, destination: File) {
        source.copyTo(destination, overwrite = false)
        for (suffix in SIDECARS) {
            val side = File(source.path + suffix)
            if (side.exists()) side.copyTo(File(destination.path + suffix), overwrite = false)
        }
    }

    fun deleteScratch(file: File) {
        file.delete()
        SIDECARS.forEach { File(file.path + it).delete() }
    }

    /** Puts [replacement] in place of [target] after keeping a full copy of [target] in [backup]. */
    fun replace(target: File, replacement: File, backup: File) {
        require(replacement.isFile) { "Replacement database is missing" }
        if (target.exists()) copy(target, backup)
        SIDECARS.forEach { suffix ->
            val side = File(target.path + suffix)
            check(!side.exists() || side.delete()) { "Cannot remove stale ${side.name}" }
        }
        check(replacement.renameTo(target)) { "Cannot move ${replacement.name} into place" }
    }

    /** Restore only into a readable, empty database, from a non-empty one with the same schema. */
    fun shouldRestore(currentRows: Long?, strandedRows: Long?, strandedVersion: Int?, expectedVersion: Int): Boolean =
        currentRows == 0L && (strandedRows ?: 0L) > 0L && strandedVersion == expectedVersion
}
