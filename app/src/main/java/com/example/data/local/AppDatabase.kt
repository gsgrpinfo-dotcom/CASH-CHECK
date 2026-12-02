package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    BusinessEntity::class,
    BankAccountEntity::class,
    LedgerEntity::class,
    CashTransactionEntity::class,
    PartyEntity::class,
    AccountLedgerEntity::class,
    AccountingVoucherEntity::class,
    SettlementEntity::class,
    JournalEntryEntity::class,
    PaymentReminderEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun accountingDao(): AccountingDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          "cashbook_pro.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
