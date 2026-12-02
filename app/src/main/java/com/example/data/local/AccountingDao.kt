package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingDao {

  // --- BUSINESSES ---
  @Query("SELECT * FROM businesses ORDER BY LOWER(name) ASC")
  fun observeBusinesses(): Flow<List<BusinessEntity>>

  @Query("SELECT * FROM businesses ORDER BY LOWER(name) ASC")
  suspend fun getAllBusinesses(): List<BusinessEntity>

  @Query("SELECT COUNT(*) FROM businesses")
  suspend fun getBusinessCount(): Int

  @Query("SELECT * FROM businesses WHERE id = :id LIMIT 1")
  suspend fun getBusinessById(id: String): BusinessEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBusiness(entity: BusinessEntity)

  @Query("DELETE FROM businesses WHERE id = :businessId")
  suspend fun deleteBusiness(businessId: String)

  // --- BANK ACCOUNTS ---
  @Query("SELECT * FROM bank_accounts WHERE businessId = :businessId ORDER BY isDefault DESC, LOWER(accountName) ASC")
  fun observeBankAccounts(businessId: String): Flow<List<BankAccountEntity>>

  @Query("SELECT * FROM bank_accounts WHERE businessId = :businessId ORDER BY isDefault DESC, LOWER(accountName) ASC")
  suspend fun getBankAccounts(businessId: String): List<BankAccountEntity>

  @Query("SELECT * FROM bank_accounts WHERE businessId = :businessId AND id = :id LIMIT 1")
  suspend fun getBankAccountById(businessId: String, id: String): BankAccountEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBankAccount(entity: BankAccountEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBankAccounts(entities: List<BankAccountEntity>)

  @Query("DELETE FROM bank_accounts WHERE businessId = :businessId AND id = :bankAccountId")
  suspend fun deleteBankAccount(businessId: String, bankAccountId: String)

  @Query("DELETE FROM bank_accounts WHERE businessId = :businessId")
  suspend fun deleteBankAccountsForBusiness(businessId: String)

  @Query("SELECT COUNT(*) FROM cash_transactions WHERE businessId = :businessId AND (bankAccountId = :bankAccountId OR toBankAccountId = :bankAccountId)")
  suspend fun countTransactionsForBankAccount(businessId: String, bankAccountId: String): Int

  // --- LEDGERS ---
  @Query("SELECT * FROM ledgers WHERE businessId = :businessId ORDER BY nameLower ASC")
  fun observeLedgers(businessId: String): Flow<List<LedgerEntity>>

  @Query("SELECT * FROM ledgers WHERE businessId = :businessId ORDER BY nameLower ASC")
  suspend fun getLedgers(businessId: String): List<LedgerEntity>

  @Query("SELECT * FROM ledgers WHERE businessId = :businessId AND id = :id LIMIT 1")
  suspend fun getLedgerById(businessId: String, id: String): LedgerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLedger(entity: LedgerEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLedgers(entities: List<LedgerEntity>)

  @Query("DELETE FROM ledgers WHERE businessId = :businessId AND id = :ledgerId")
  suspend fun deleteLedger(businessId: String, ledgerId: String)

  @Query("DELETE FROM ledgers WHERE businessId = :businessId")
  suspend fun deleteLedgersForBusiness(businessId: String)

  @Query("SELECT COUNT(*) FROM cash_transactions WHERE businessId = :businessId AND ledgerId = :ledgerId")
  suspend fun countTransactionsForLedger(businessId: String, ledgerId: String): Int

  @Query("UPDATE cash_transactions SET ledgerName = :newName, updatedAtMillis = :updatedAt WHERE businessId = :businessId AND ledgerId = :ledgerId")
  suspend fun updateLedgerNameInTransactions(businessId: String, ledgerId: String, newName: String, updatedAt: Long)

  // --- CASH TRANSACTIONS ---
  @Query("SELECT * FROM cash_transactions WHERE businessId = :businessId ORDER BY dateIso ASC, sequenceOrder ASC")
  fun observeTransactions(businessId: String): Flow<List<CashTransactionEntity>>

  @Query("SELECT * FROM cash_transactions WHERE businessId = :businessId ORDER BY dateIso ASC, sequenceOrder ASC")
  suspend fun getTransactions(businessId: String): List<CashTransactionEntity>

  @Query("SELECT * FROM cash_transactions WHERE businessId = :businessId AND id = :id LIMIT 1")
  suspend fun getTransactionById(businessId: String, id: String): CashTransactionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTransaction(entity: CashTransactionEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTransactions(entities: List<CashTransactionEntity>)

  @Query("DELETE FROM cash_transactions WHERE businessId = :businessId AND id = :transactionId")
  suspend fun deleteTransaction(businessId: String, transactionId: String)

  @Query("DELETE FROM cash_transactions WHERE businessId = :businessId")
  suspend fun deleteTransactionsForBusiness(businessId: String)

  // --- PARTIES ---
  @Query("SELECT * FROM parties WHERE businessId = :businessId ORDER BY nameLower ASC")
  fun observeParties(businessId: String): Flow<List<PartyEntity>>

  @Query("SELECT * FROM parties WHERE businessId = :businessId ORDER BY nameLower ASC")
  suspend fun getParties(businessId: String): List<PartyEntity>

  @Query("SELECT * FROM parties WHERE businessId = :businessId AND id = :partyId LIMIT 1")
  suspend fun getPartyById(businessId: String, partyId: String): PartyEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertParty(entity: PartyEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertParties(entities: List<PartyEntity>)

  @Query("DELETE FROM parties WHERE businessId = :businessId AND id = :partyId")
  suspend fun deleteParty(businessId: String, partyId: String)

  @Query("DELETE FROM parties WHERE businessId = :businessId")
  suspend fun deletePartiesForBusiness(businessId: String)

  @Query("SELECT COUNT(*) FROM accounting_vouchers WHERE businessId = :businessId AND partyId = :partyId")
  suspend fun countVouchersForParty(businessId: String, partyId: String): Int

  @Query("UPDATE accounting_vouchers SET partyName = :newName, updatedAtMillis = :updatedAt WHERE businessId = :businessId AND partyId = :partyId")
  suspend fun updatePartyNameInVouchers(businessId: String, partyId: String, newName: String, updatedAt: Long)

  // --- ACCOUNT LEDGERS ---
  @Query("SELECT * FROM account_ledgers WHERE businessId = :businessId ORDER BY nameLower ASC")
  fun observeAccountLedgers(businessId: String): Flow<List<AccountLedgerEntity>>

  @Query("SELECT * FROM account_ledgers WHERE businessId = :businessId ORDER BY nameLower ASC")
  suspend fun getAccountLedgers(businessId: String): List<AccountLedgerEntity>

  @Query("SELECT * FROM account_ledgers WHERE businessId = :businessId AND id = :id LIMIT 1")
  suspend fun getAccountLedgerById(businessId: String, id: String): AccountLedgerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAccountLedger(entity: AccountLedgerEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAccountLedgers(entities: List<AccountLedgerEntity>)

  @Query("DELETE FROM account_ledgers WHERE businessId = :businessId AND id = :ledgerId")
  suspend fun deleteAccountLedger(businessId: String, ledgerId: String)

  @Query("DELETE FROM account_ledgers WHERE businessId = :businessId")
  suspend fun deleteAccountLedgersForBusiness(businessId: String)

  @Query("UPDATE accounting_vouchers SET accountLedgerName = :newName, updatedAtMillis = :updatedAt WHERE businessId = :businessId AND accountLedgerId = :ledgerId")
  suspend fun updateAccountLedgerNameInVouchers(businessId: String, ledgerId: String, newName: String, updatedAt: Long)

  // --- VOUCHERS ---
  @Query("SELECT * FROM accounting_vouchers WHERE businessId = :businessId ORDER BY dateIso DESC, sequenceOrder DESC")
  fun observeVouchers(businessId: String): Flow<List<AccountingVoucherEntity>>

  @Query("SELECT * FROM accounting_vouchers WHERE businessId = :businessId")
  suspend fun getVouchers(businessId: String): List<AccountingVoucherEntity>

  @Query("SELECT * FROM accounting_vouchers WHERE businessId = :businessId AND id = :voucherId LIMIT 1")
  suspend fun getVoucherById(businessId: String, voucherId: String): AccountingVoucherEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVoucher(entity: AccountingVoucherEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVouchers(entities: List<AccountingVoucherEntity>)

  @Query("DELETE FROM accounting_vouchers WHERE businessId = :businessId AND id = :voucherId")
  suspend fun deleteVoucher(businessId: String, voucherId: String)

  @Query("DELETE FROM accounting_vouchers WHERE businessId = :businessId")
  suspend fun deleteVouchersForBusiness(businessId: String)

  // --- SETTLEMENTS ---
  @Query("SELECT * FROM settlements WHERE businessId = :businessId ORDER BY dateIso DESC, sequenceOrder DESC")
  fun observeSettlements(businessId: String): Flow<List<SettlementEntity>>

  @Query("SELECT * FROM settlements WHERE businessId = :businessId")
  suspend fun getSettlements(businessId: String): List<SettlementEntity>

  @Query("SELECT * FROM settlements WHERE businessId = :businessId AND voucherId = :voucherId")
  suspend fun getSettlementsForVoucher(businessId: String, voucherId: String): List<SettlementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSettlement(entity: SettlementEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSettlements(entities: List<SettlementEntity>)

  @Query("DELETE FROM settlements WHERE businessId = :businessId AND id = :settlementId")
  suspend fun deleteSettlement(businessId: String, settlementId: String)

  @Query("DELETE FROM settlements WHERE businessId = :businessId")
  suspend fun deleteSettlementsForBusiness(businessId: String)

  // --- JOURNAL ENTRIES ---
  @Query("SELECT * FROM journal_entries WHERE businessId = :businessId ORDER BY dateIso DESC, sequenceOrder DESC")
  fun observeJournalEntries(businessId: String): Flow<List<JournalEntryEntity>>

  @Query("SELECT * FROM journal_entries WHERE businessId = :businessId")
  suspend fun getJournalEntries(businessId: String): List<JournalEntryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertJournalEntry(entity: JournalEntryEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertJournalEntries(entities: List<JournalEntryEntity>)

  @Query("DELETE FROM journal_entries WHERE businessId = :businessId AND id = :journalId")
  suspend fun deleteJournalEntry(businessId: String, journalId: String)

  @Query("DELETE FROM journal_entries WHERE businessId = :businessId")
  suspend fun deleteJournalEntriesForBusiness(businessId: String)

  // --- REMINDERS ---
  @Query("SELECT * FROM payment_reminders WHERE businessId = :businessId ORDER BY dueDateIso ASC, reminderTime ASC")
  fun observeReminders(businessId: String): Flow<List<PaymentReminderEntity>>

  @Query("SELECT * FROM payment_reminders WHERE businessId = :businessId")
  suspend fun getReminders(businessId: String): List<PaymentReminderEntity>

  @Query("SELECT * FROM payment_reminders WHERE businessId = :businessId AND id = :reminderId LIMIT 1")
  suspend fun getReminderById(businessId: String, reminderId: String): PaymentReminderEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertReminder(entity: PaymentReminderEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertReminders(entities: List<PaymentReminderEntity>)

  @Query("UPDATE payment_reminders SET status = :status, updatedAtMillis = :updatedAt WHERE businessId = :businessId AND id = :reminderId")
  suspend fun updateReminderStatus(businessId: String, reminderId: String, status: String, updatedAt: Long)

  @Query("DELETE FROM payment_reminders WHERE businessId = :businessId AND id = :reminderId")
  suspend fun deleteReminder(businessId: String, reminderId: String)

  @Query("DELETE FROM payment_reminders WHERE businessId = :businessId")
  suspend fun deleteRemindersForBusiness(businessId: String)
}
