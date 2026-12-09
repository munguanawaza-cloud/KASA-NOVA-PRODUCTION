package com.example

import com.example.data.local.DbFileGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DbFileGuardTest {
    @get:Rule val folder = TemporaryFolder()

    private fun file(name: String, text: String) = File(folder.root, name).apply { writeText(text) }

    @Test
    fun encryptedFileIsNeverTreatedAsPlaintext() {
        assertTrue(DbFileGuard.isPlaintext(file("plain.db", "SQLite format 3\u0000rest")))
        assertFalse(DbFileGuard.isPlaintext(file("cipher.db", "q8#kd0Zr1mPa7xLw-random-salt")))
        assertFalse(DbFileGuard.isPlaintext(file("short.db", "SQL")))
        assertFalse(DbFileGuard.isPlaintext(File(folder.root, "missing.db")))
    }

    @Test
    fun replaceKeepsFullCopyOfTarget() {
        val target = file("main.db", "current")
        file("main.db-wal", "current-wal")
        val replacement = file("new.db", "restored")
        val backup = File(folder.root, "backup.db")

        DbFileGuard.replace(target, replacement, backup)

        assertEquals("restored", target.readText())
        assertEquals("current", backup.readText())
        assertEquals("current-wal", File(folder.root, "backup.db-wal").readText())
        assertFalse(File(folder.root, "main.db-wal").exists())
    }

    @Test
    fun existingBackupIsNeverOverwritten() {
        val target = file("main.db", "current")
        val replacement = file("new.db", "restored")
        val backup = file("backup.db", "older")

        assertTrue(runCatching { DbFileGuard.replace(target, replacement, backup) }.isFailure)
        assertEquals("current", target.readText())
        assertEquals("older", backup.readText())
    }

    @Test
    fun restoreOnlyIntoEmptyDatabaseWithSameSchema() {
        assertTrue(DbFileGuard.shouldRestore(0, 3, 5, 5))
        assertFalse(DbFileGuard.shouldRestore(1, 3, 5, 5))
        assertFalse(DbFileGuard.shouldRestore(null, 3, 5, 5))
        assertFalse(DbFileGuard.shouldRestore(0, 0, 5, 5))
        assertFalse(DbFileGuard.shouldRestore(0, null, null, 5))
        assertFalse(DbFileGuard.shouldRestore(0, 3, 4, 5))
    }
}
