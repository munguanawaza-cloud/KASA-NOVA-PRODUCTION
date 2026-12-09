package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

private const val SCHEMA_VERSION = 5

@Database(
    entities = [
        CustomerEntity::class,
        ProductEntity::class,
        SaleEntity::class,
        PaymentEntity::class,
        ExpenseEntity::class,
        ChatEntity::class,
        InstallmentEntity::class
    ],
    version = SCHEMA_VERSION,
    exportSchema = false
)
abstract class KasaDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun chatDao(): ChatDao
    abstract fun installmentDao(): InstallmentDao
    abstract fun kasaDao(): KasaDao

    companion object {
        private const val DB_NAME = "kasa_nova_offline.db"

        @Volatile
        private var INSTANCE: KasaDatabase? = null

        fun getInstance(context: Context): KasaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildEncryptedDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildEncryptedDatabase(context: Context): KasaDatabase {
            val isSqlCipherAvailable = try {
                SQLiteDatabase.loadLibs(context)
                true
            } catch (t: Throwable) {
                false
            }

            val builder = Room.databaseBuilder(
                context,
                KasaDatabase::class.java,
                DB_NAME
            ) // No destructive fallback: a missing migration must stop the app, not erase data.

            if (isSqlCipherAvailable) {
                val (passphraseBytes, passphraseHex) = com.example.core.DbSafety.getOrCreateDeviceEncryptionKey(context)
                val dbFile = context.getDatabasePath(DB_NAME)
                DbRecovery.encryptIfPlaintext(dbFile, passphraseHex)
                DbRecovery.restoreStranded(context, dbFile, passphraseHex, SCHEMA_VERSION)
                val openHelperFactory = SupportFactory(passphraseBytes)
                builder.openHelperFactory(openHelperFactory)
            } else {
                val dbFile = context.getDatabasePath(DB_NAME)
                check(!dbFile.exists() || DbFileGuard.isPlaintext(dbFile)) {
                    "SQLCipher unavailable; refusing to open an encrypted database without it"
                }
            }

            return builder.build()
        }
    }
}
