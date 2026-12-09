package com.example.data.local

import android.content.Context
import com.example.core.CrashReporter
import net.sqlcipher.database.SQLiteDatabase
import java.io.File

/**
 * Runs before Room opens the main database. Probing always happens on copies, because a failed
 * open can trigger a corruption handler that deletes the file.
 */
internal object DbRecovery {
    private const val TAG = "DbRecovery"
    private const val STRANDED_NAME = "kasa_plain_pre_encrypt.db"
    private val TABLES = listOf(
        "customers", "products", "sales", "payments", "expenses", "chat_messages", "installments"
    )

    private data class Info(val rows: Long, val version: Int)

    /** Encrypts a legacy plaintext database. Throws on failure so the app never opens over it. */
    fun encryptIfPlaintext(dbFile: File, keyHex: String) {
        if (!DbFileGuard.isPlaintext(dbFile)) return
        val tmp = File(dbFile.path + ".encrypting")
        val work = File(dbFile.path + ".plaincopy")
        DbFileGuard.deleteScratch(tmp)
        DbFileGuard.deleteScratch(work)
        try {
            DbFileGuard.copy(dbFile, work)
            export(work, tmp, keyHex)
            DbFileGuard.replace(dbFile, tmp, File(dbFile.path + ".plain-backup-" + System.currentTimeMillis()))
        } finally {
            DbFileGuard.deleteScratch(work)
        }
    }

    /** Brings back the file renamed by the old migration. The renamed original is left untouched. */
    fun restoreStranded(context: Context, dbFile: File, keyHex: String, expectedVersion: Int) {
        val stranded = File(dbFile.parentFile, STRANDED_NAME)
        if (!stranded.exists()) return

        val probe = File(context.cacheDir, "probe.db")
        val candidate = File(dbFile.path + ".restoring")
        try {
            val current = if (dbFile.exists()) inspect(context, dbFile, probe, keyHex) else Info(0, expectedVersion)
            val old = inspect(context, stranded, probe, keyHex)
            if (!DbFileGuard.shouldRestore(current?.rows, old?.rows, old?.version, expectedVersion)) {
                CrashReporter.logBreadcrumb(
                    TAG, "Stranded database kept, not restored (current=${current?.rows}, old=${old?.rows}, v=${old?.version})"
                )
                return
            }
            DbFileGuard.deleteScratch(candidate)
            if (DbFileGuard.isPlaintext(stranded)) {
                DbFileGuard.deleteScratch(probe)
                DbFileGuard.copy(stranded, probe)
                export(probe, candidate, keyHex)
            } else {
                DbFileGuard.copy(stranded, candidate)
            }
            DbFileGuard.replace(dbFile, candidate, File(dbFile.path + ".before-restore-" + System.currentTimeMillis()))
            CrashReporter.logBreadcrumb(TAG, "Restored ${old?.rows} rows from stranded database")
        } catch (e: Exception) {
            CrashReporter.logBreadcrumb(TAG, "Restore skipped: ${e.javaClass.simpleName}")
        } finally {
            DbFileGuard.deleteScratch(probe)
        }
    }

    /** Returns null when the file cannot be read with this key. */
    private fun inspect(context: Context, source: File, probe: File, keyHex: String): Info? {
        val host = File(context.cacheDir, "probe-host.db")
        DbFileGuard.deleteScratch(probe)
        DbFileGuard.deleteScratch(host)
        return try {
            DbFileGuard.copy(source, probe)
            val key = if (DbFileGuard.isPlaintext(probe)) "''" else "X'$keyHex'"
            val db = SQLiteDatabase.openOrCreateDatabase(host.absolutePath, "", null)
            try {
                db.rawExecSQL("ATTACH DATABASE '${probe.absolutePath}' AS probe KEY $key;")
                Info(countRows(db, "probe"), number(db, "PRAGMA probe.user_version").toInt())
            } finally {
                db.close()
            }
        } catch (e: Exception) {
            null
        } finally {
            DbFileGuard.deleteScratch(probe)
            DbFileGuard.deleteScratch(host)
        }
    }

    private fun export(plain: File, encrypted: File, keyHex: String) {
        val db = SQLiteDatabase.openDatabase(plain.absolutePath, "", null, SQLiteDatabase.OPEN_READWRITE)
        try {
            // A blob literal passes the same 32 bytes that SupportFactory receives.
            db.rawExecSQL("ATTACH DATABASE '${encrypted.absolutePath}' AS encrypted KEY X'$keyHex';")
            db.rawExecSQL("SELECT sqlcipher_export('encrypted');")
            // sqlcipher_export does not copy the schema version that Room relies on.
            val version = number(db, "PRAGMA main.user_version")
            db.rawExecSQL("PRAGMA encrypted.user_version = $version;")
            for (table in existingTables(db, "main")) {
                check(number(db, "SELECT COUNT(*) FROM main.$table") == number(db, "SELECT COUNT(*) FROM encrypted.$table")) {
                    "Row count mismatch in $table"
                }
            }
            db.rawExecSQL("DETACH DATABASE encrypted;")
        } finally {
            db.close()
        }
    }

    private fun existingTables(db: SQLiteDatabase, schema: String): List<String> = TABLES.filter {
        number(db, "SELECT COUNT(*) FROM $schema.sqlite_master WHERE type='table' AND name='$it'") > 0
    }

    private fun countRows(db: SQLiteDatabase, schema: String): Long =
        existingTables(db, schema).sumOf { number(db, "SELECT COUNT(*) FROM $schema.$it") }

    private fun number(db: SQLiteDatabase, sql: String): Long =
        db.rawQuery(sql, emptyArray<String>()).use { cursor ->
            check(cursor.moveToFirst()) { "No result" }
            cursor.getLong(0)
        }
}
