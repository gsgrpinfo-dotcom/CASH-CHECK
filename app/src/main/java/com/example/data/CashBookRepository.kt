package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AccountingDao
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.toEntity
import com.example.data.local.toModel
import com.example.domain.AccountingFormatters
import com.example.domain.DoubleEntryBuilder
import com.example.export.BackupBusinessBundle
import com.example.export.BackupSerializer
import com.example.model.BankAccount
import com.example.model.BankTransferType
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.JournalEntry
import com.example.model.Ledger
import com.example.model.LedgerCategory
import com.example.model.PaymentMode
import com.example.model.SourceModule
import com.example.model.TransactionType
import com.example.model.UserSettings
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CashBookRepository(
  internal val database: AppDatabase,
  internal val prefs: AppPreferences,
) {
  constructor(context: Context) : this(
    AppDatabase.getInstance(context.applicationContext),
    AppPreferences(context.applicationContext),
  )

  internal val dao: AccountingDao get() = database.accountingDao()

  fun observeUserSettings(): Flow<UserSettings> = prefs.userSettingsFlow

  fun observeSelectedBusinessId(): Flow<String?> = prefs.selectedBusinessIdFlow

  fun observePinEnabled(): Flow<Boolean> = prefs.pinEnabledFlow

  fun observeBusinesses(): Flow<List<Business>> =
    dao.observeBusinesses().map { list -> list.map { it.toModel() } }

  fun observeBankAccounts(businessId: String): Flow<List<BankAccount>> =
    dao.observeBankAccounts(businessId).map { list -> list.map { it.toModel() } }

  fun observeLedgers(businessId: String): Flow<List<Ledger>> =
    dao.observeLedgers(businessId).map { list -> list.map { it.toModel() } }

  fun observeTransactions(businessId: String): Flow<List<CashTransaction>> =
    dao.observeTransactions(businessId).map { list -> list.map { it.toModel() } }

  suspend fun ensureStarterBusinessIfEmpty() {
    try {
      val count = dao.getBusinessCount()
      val alreadySeeded = prefs.hasSeededStarter()
      if (count == 0 && !alreadySeeded) {
        val now = System.currentTimeMillis()
        val id = newId("biz")
        val starter =
          Business(
            id = id,
            name = "My Business",
            openingBalancePaise = 0L,
            openingBankBalancePaise = 0L,
            openingBalanceDate = AccountingFormatters.currentFinancialYearStartIso(now),
            financialYear = AccountingFormatters.currentFinancialYearLabel(now),
            createdAtMillis = now,
            updatedAtMillis = now,
          )
        dao.upsertBusiness(starter.toEntity())
        prefs.saveDefaultBusinessId(id)
        prefs.markStarterSeeded()
      } else if (count > 0 && !alreadySeeded) {
        prefs.markStarterSeeded()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Non-fatal; user can create a business manually if needed.
    }
  }

  suspend fun saveUserSettings(
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    defaultBusinessId: String?,
  ): Result<Unit> =
    runSuspendCatching {
      prefs.saveSettings(dateFormat, currency, defaultBusinessId)
    }

  suspend fun saveSelectedBusinessId(businessId: String): Result<Unit> =
    runSuspendCatching {
      prefs.saveSelectedBusinessId(businessId)
    }

  suspend fun saveDefaultBusinessId(businessId: String): Result<Unit> =
    runSuspendCatching {
      prefs.saveDefaultBusinessId(businessId)
    }

  suspend fun setAppPin(pin: String): Result<Unit> =
    runSuspendCatching {
      prefs.setPin(pin)
    }

  suspend fun disableAppPin(): Result<Unit> =
    runSuspendCatching {
      prefs.disablePin()
    }

  suspend fun verifyAppPin(pin: String): Boolean = prefs.verifyPin(pin)

  suspend fun createBusiness(
    name: String,
    ownerName: String? = null,
    address: String?,
    mobile: String?,
    email: String? = null,
    gstin: String? = null,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long = 0L,
    openingBalanceDate: String,
    financialYear: String,
  ): Result<String> =
    runSuspendCatching {
      val trimmedName = name.trim()
      require(trimmedName.isNotEmpty() && trimmedName.length <= 100) { "Business name must be 1–100 characters" }
      require(openingBalanceDate.length == 10) { "Invalid opening balance date" }
      val fy = financialYear.trim().ifEmpty { AccountingFormatters.currentFinancialYearLabel() }.take(20)
      val now = System.currentTimeMillis()
      val id = newId("biz")

      val business =
        Business(
          id = id,
          name = trimmedName,
          ownerName = ownerName?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
          address = address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          mobile = mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
          email = email?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
          gstin = gstin?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }?.take(20),
          openingBalancePaise = openingBalancePaise,
          openingBankBalancePaise = openingBankBalancePaise,
          openingBalanceDate = openingBalanceDate,
          financialYear = fy,
          createdAtMillis = now,
          updatedAtMillis = now,
        )
      dao.upsertBusiness(business.toEntity())
      prefs.markStarterSeeded()
      prefs.saveSelectedBusinessId(id)
      id
    }

  suspend fun updateBusiness(
    businessId: String,
    name: String,
    ownerName: String? = null,
    address: String?,
    mobile: String?,
    email: String? = null,
    gstin: String? = null,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long = 0L,
    openingBalanceDate: String,
    financialYear: String,
  ): Result<Unit> =
    runSuspendCatching {
      require(businessId.isNotBlank()) { "Business ID required" }
      val trimmedName = name.trim()
      require(trimmedName.isNotEmpty() && trimmedName.length <= 100) { "Business name must be 1–100 characters" }
      val fy = financialYear.trim().ifEmpty { AccountingFormatters.currentFinancialYearLabel() }.take(20)
      val existing = dao.getBusinessById(businessId)?.toModel()
        ?: error("Business not found")
      val updated =
        existing.copy(
          name = trimmedName,
          ownerName = ownerName?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
          address = address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          mobile = mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
          email = email?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
          gstin = gstin?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }?.take(20),
          openingBalancePaise = openingBalancePaise,
          openingBankBalancePaise = openingBankBalancePaise,
          openingBalanceDate = openingBalanceDate,
          financialYear = fy,
          updatedAtMillis = System.currentTimeMillis(),
        )
      dao.upsertBusiness(updated.toEntity())
    }

  suspend fun updateOpeningBalance(
    businessId: String,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long,
    openingBalanceDate: String,
  ): Result<Unit> =
    runSuspendCatching {
      val existing = dao.getBusinessById(businessId)?.toModel() ?: error("Business not found")
      dao.upsertBusiness(
        existing.copy(
          openingBalancePaise = openingBalancePaise,
          openingBankBalancePaise = openingBankBalancePaise,
          openingBalanceDate = openingBalanceDate,
          updatedAtMillis = System.currentTimeMillis(),
        ).toEntity()
      )
    }

  suspend fun deleteBusinessWithData(businessId: String): Result<Unit> =
    runSuspendCatching {
      database.withTransaction {
        dao.deleteTransactionsForBusiness(businessId)
        dao.deleteBankAccountsForBusiness(businessId)
        dao.deleteLedgersForBusiness(businessId)
        dao.deletePartiesForBusiness(businessId)
        dao.deleteAccountLedgersForBusiness(businessId)
        dao.deleteVouchersForBusiness(businessId)
        dao.deleteSettlementsForBusiness(businessId)
        dao.deleteJournalEntriesForBusiness(businessId)
        dao.deleteRemindersForBusiness(businessId)
        dao.deleteBusiness(businessId)
      }
      val remaining = dao.getAllBusinesses()
      val currentSettings = prefs.getCurrentSettings()
      if (currentSettings.defaultBusinessId == businessId) {
        prefs.saveDefaultBusinessId(remaining.firstOrNull()?.id)
      } else {
        prefs.saveSelectedBusinessId(remaining.firstOrNull()?.id)
      }
    }

  // --- BANK ACCOUNTS ---

  suspend fun createBankAccount(
    businessId: String,
    accountName: String,
    bankName: String,
    accountNumber: String?,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<BankAccount> =
    runSuspendCatching {
      val cleanAcct = accountName.trim()
      require(cleanAcct.isNotEmpty() && cleanAcct.length <= 100) { "Account name must be 1–100 characters" }
      val cleanBank = bankName.trim().ifEmpty { cleanAcct }.take(100)
      val now = System.currentTimeMillis()
      val existingCount = dao.getBankAccounts(businessId).size
      val acct =
        BankAccount(
          id = newId("bank"),
          businessId = businessId,
          accountName = cleanAcct.take(100),
          bankName = cleanBank,
          accountNumber = accountNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
          openingBalancePaise = openingBalancePaise,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          isDefault = existingCount == 0,
          createdAtMillis = now,
          updatedAtMillis = now,
        )
      dao.upsertBankAccount(acct.toEntity())
      acct
    }

  suspend fun updateBankAccount(
    businessId: String,
    bankAccountId: String,
    accountName: String,
    bankName: String,
    accountNumber: String?,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Unit> =
    runSuspendCatching {
      val cleanAcct = accountName.trim()
      require(cleanAcct.isNotEmpty() && cleanAcct.length <= 100) { "Account name must be 1–100 characters" }
      val cleanBank = bankName.trim().ifEmpty { cleanAcct }.take(100)
      val existing = dao.getBankAccountById(businessId, bankAccountId)?.toModel()
        ?: error("Bank account not found")
      dao.upsertBankAccount(
        existing.copy(
          accountName = cleanAcct.take(100),
          bankName = cleanBank,
          accountNumber = accountNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
          openingBalancePaise = openingBalancePaise,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          updatedAtMillis = System.currentTimeMillis(),
        ).toEntity()
      )
    }

  suspend fun deleteBankAccount(businessId: String, bankAccountId: String): Result<Unit> =
    runSuspendCatching {
      val linked = dao.countTransactionsForBankAccount(businessId, bankAccountId)
      if (linked > 0) {
        throw IllegalStateException(
          "Cannot delete bank account: $linked transaction(s) reference this account."
        )
      }
      dao.deleteBankAccount(businessId, bankAccountId)
    }

  suspend fun saveBankTransferAtomic(
    businessId: String,
    transferType: BankTransferType,
    sourceBankAccount: BankAccount?,
    targetBankAccount: BankAccount?,
    counterpartyLabel: String,
    amountPaise: Long,
    dateIso: String,
    referenceNumber: String?,
    narration: String?,
  ): Result<String> =
    runSuspendCatching {
      require(amountPaise > 0L) { "Amount must be greater than zero" }
      require(dateIso.length == 10) { "Date must be YYYY-MM-DD" }

      when (transferType) {
        BankTransferType.BANK_DEPOSIT ->
          require(targetBankAccount != null) { "Select a bank account for deposit." }
        BankTransferType.BANK_WITHDRAWAL ->
          require(sourceBankAccount != null) { "Select a bank account for withdrawal." }
        BankTransferType.BANK_TO_BANK -> {
          require(sourceBankAccount != null && targetBankAccount != null) {
            "Select both source and destination bank accounts."
          }
          require(sourceBankAccount.id != targetBankAccount.id) {
            "Source and destination bank accounts must be different."
          }
        }
        BankTransferType.CASH_TO_BANK ->
          require(targetBankAccount != null) { "Select destination bank account." }
        BankTransferType.BANK_TO_CASH ->
          require(sourceBankAccount != null) { "Select source bank account." }
        BankTransferType.NONE -> throw IllegalArgumentException("Invalid transfer type")
      }

      val now = System.currentTimeMillis()
      val txnId = newId("btxn")
      val cleanRef = referenceNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
      val cleanNarr = narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
      val cleanCounter = counterpartyLabel.trim().ifEmpty { transferType.label }.take(100)

      val txnType =
        when (transferType) {
          BankTransferType.BANK_DEPOSIT,
          BankTransferType.BANK_TO_CASH -> TransactionType.CASH_IN
          BankTransferType.BANK_WITHDRAWAL,
          BankTransferType.CASH_TO_BANK,
          BankTransferType.BANK_TO_BANK,
          BankTransferType.NONE -> TransactionType.CASH_OUT
        }

      val ledgerName =
        when (transferType) {
          BankTransferType.CASH_TO_BANK -> "Contra: Cash to ${targetBankAccount!!.accountName}".take(100)
          BankTransferType.BANK_TO_CASH -> "Contra: ${sourceBankAccount!!.accountName} to Cash".take(100)
          BankTransferType.BANK_TO_BANK -> "Transfer: ${sourceBankAccount!!.accountName} -> ${targetBankAccount!!.accountName}".take(100)
          else -> cleanCounter
        }

      val entity =
        CashTransaction(
          id = txnId,
          businessId = businessId,
          ledgerId = sourceBankAccount?.id ?: targetBankAccount?.id ?: "bank",
          ledgerName = ledgerName,
          type = txnType.wireValue,
          paymentMode = PaymentMode.BANK.wireValue,
          sourceModule = SourceModule.BANK.wireValue,
          sourceDocId = txnId,
          referenceNumber = cleanRef,
          bankAccountId = sourceBankAccount?.id ?: targetBankAccount?.id,
          bankAccountName = sourceBankAccount?.accountName ?: targetBankAccount?.accountName,
          toBankAccountId = targetBankAccount?.id,
          toBankAccountName = targetBankAccount?.accountName,
          transferType = transferType.wireValue,
          amountPaise = amountPaise,
          dateIso = dateIso,
          narration = cleanNarr,
          sequenceOrder = now,
          createdAtMillis = now,
          updatedAtMillis = now,
        ).toEntity()

      val je =
        DoubleEntryBuilder.forBankOperation(
          transferType = transferType,
          sourceAccountName = sourceBankAccount?.accountName ?: targetBankAccount?.accountName ?: "Bank Account",
          targetAccountName = targetBankAccount?.accountName,
          ledgerOrCounterparty = cleanCounter,
          amountPaise = amountPaise,
          narration = cleanNarr,
        )
      val jeEntity =
        JournalEntry(
          id = "je_txn_$txnId",
          businessId = businessId,
          sourceModule = SourceModule.BANK.wireValue,
          sourceDocId = txnId,
          dateIso = dateIso,
          totalDebitPaise = je.totalAmountPaise,
          totalCreditPaise = je.totalAmountPaise,
          summary = je.summary,
          linesText = je.linesText,
          sequenceOrder = now,
          createdAtMillis = now,
          updatedAtMillis = now,
        ).toEntity()

      database.withTransaction {
        dao.upsertTransaction(entity)
        dao.upsertJournalEntry(jeEntity)
      }
      txnId
    }

  // --- LEDGERS ---

  suspend fun createLedger(
    businessId: String,
    name: String,
    category: LedgerCategory = LedgerCategory.OTHER,
    openingBalancePaise: Long = 0L,
    notes: String? = null,
  ): Result<Ledger> =
    runSuspendCatching {
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 characters" }
      val now = System.currentTimeMillis()
      val ledger =
        Ledger(
          id = newId("led"),
          businessId = businessId,
          name = trimmed,
          nameLower = trimmed.lowercase(),
          category = category.wireValue,
          openingBalancePaise = openingBalancePaise,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          createdAtMillis = now,
          updatedAtMillis = now,
        )
      dao.upsertLedger(ledger.toEntity())
      ledger
    }

  suspend fun updateLedgerAndTransactions(
    businessId: String,
    ledgerId: String,
    newName: String,
    category: LedgerCategory = LedgerCategory.OTHER,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Unit> =
    runSuspendCatching {
      val trimmed = newName.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 characters" }
      val now = System.currentTimeMillis()
      database.withTransaction {
        val existing = dao.getLedgerById(businessId, ledgerId)?.toModel()
          ?: error("Ledger not found")
        dao.upsertLedger(
          existing.copy(
            name = trimmed,
            nameLower = trimmed.lowercase(),
            category = category.wireValue,
            openingBalancePaise = openingBalancePaise,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            updatedAtMillis = now,
          ).toEntity()
        )
        dao.updateLedgerNameInTransactions(businessId, ledgerId, trimmed, now)
      }
    }

  suspend fun deleteLedger(businessId: String, ledgerId: String): Result<Unit> =
    runSuspendCatching {
      val linkedCount = dao.countTransactionsForLedger(businessId, ledgerId)
      if (linkedCount > 0) {
        throw IllegalStateException(
          "Cannot delete ledger: $linkedCount transaction(s) are linked to it. Update or delete those entries first."
        )
      }
      dao.deleteLedger(businessId, ledgerId)
    }

  // --- CASH BOOK TRANSACTIONS ---

  suspend fun createTransaction(
    businessId: String,
    ledgerId: String,
    ledgerName: String,
    type: TransactionType,
    paymentMode: PaymentMode = PaymentMode.CASH,
    bankAccountId: String? = null,
    bankAccountName: String? = null,
    referenceNumber: String? = null,
    amountPaise: Long,
    dateIso: String,
    narration: String?,
  ): Result<String> =
    runSuspendCatching {
      require(amountPaise > 0L) { "Amount must be greater than zero" }
      require(dateIso.length == 10) { "Date must be YYYY-MM-DD" }
      require(ledgerId.isNotBlank() && ledgerName.isNotBlank()) { "Ledger is required" }

      val now = System.currentTimeMillis()
      val txnId = newId("txn")
      val cleanLedger = ledgerName.trim().take(100)
      val cleanNarr = narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
      val cleanRef = referenceNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
      val resolvedBankId = if (paymentMode == PaymentMode.BANK) bankAccountId?.takeIf { it.isNotBlank() } else null
      val resolvedBankName = if (paymentMode == PaymentMode.BANK) bankAccountName?.takeIf { it.isNotBlank() } else null

      val txn =
        CashTransaction(
          id = txnId,
          businessId = businessId,
          ledgerId = ledgerId,
          ledgerName = cleanLedger,
          type = type.wireValue,
          paymentMode = paymentMode.wireValue,
          sourceModule = SourceModule.MANUAL.wireValue,
          sourceDocId = txnId,
          referenceNumber = cleanRef,
          bankAccountId = resolvedBankId,
          bankAccountName = resolvedBankName,
          transferType = BankTransferType.NONE.wireValue,
          amountPaise = amountPaise,
          dateIso = dateIso,
          narration = cleanNarr,
          sequenceOrder = now,
          createdAtMillis = now,
          updatedAtMillis = now,
        )

      val je = DoubleEntryBuilder.forManualCashBook(type, paymentMode, cleanLedger, amountPaise, cleanNarr, resolvedBankName)
      val jeEntity =
        JournalEntry(
          id = "je_txn_$txnId",
          businessId = businessId,
          sourceModule = SourceModule.MANUAL.wireValue,
          sourceDocId = txnId,
          dateIso = dateIso,
          totalDebitPaise = je.totalAmountPaise,
          totalCreditPaise = je.totalAmountPaise,
          summary = je.summary,
          linesText = je.linesText,
          sequenceOrder = now,
          createdAtMillis = now,
          updatedAtMillis = now,
        )

      database.withTransaction {
        dao.upsertTransaction(txn.toEntity())
        dao.upsertJournalEntry(jeEntity.toEntity())
      }
      txnId
    }

  suspend fun updateTransaction(
    businessId: String,
    transactionId: String,
    ledgerId: String,
    ledgerName: String,
    type: TransactionType,
    paymentMode: PaymentMode = PaymentMode.CASH,
    bankAccountId: String? = null,
    bankAccountName: String? = null,
    referenceNumber: String? = null,
    amountPaise: Long,
    dateIso: String,
    narration: String?,
  ): Result<Unit> =
    runSuspendCatching {
      require(amountPaise > 0L) { "Amount must be greater than zero" }
      require(dateIso.length == 10) { "Date must be YYYY-MM-DD" }
      val now = System.currentTimeMillis()
      val cleanLedger = ledgerName.trim().take(100)
      val cleanNarr = narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
      val cleanRef = referenceNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
      val resolvedBankId = if (paymentMode == PaymentMode.BANK) bankAccountId?.takeIf { it.isNotBlank() } else null
      val resolvedBankName = if (paymentMode == PaymentMode.BANK) bankAccountName?.takeIf { it.isNotBlank() } else null

      database.withTransaction {
        val existing = dao.getTransactionById(businessId, transactionId)?.toModel()
          ?: error("Transaction not found")
        dao.upsertTransaction(
          existing.copy(
            ledgerId = ledgerId,
            ledgerName = cleanLedger,
            type = type.wireValue,
            paymentMode = paymentMode.wireValue,
            referenceNumber = cleanRef,
            bankAccountId = resolvedBankId,
            bankAccountName = resolvedBankName,
            amountPaise = amountPaise,
            dateIso = dateIso,
            narration = cleanNarr,
            updatedAtMillis = now,
          ).toEntity()
        )
        val je = DoubleEntryBuilder.forManualCashBook(type, paymentMode, cleanLedger, amountPaise, cleanNarr, resolvedBankName)
        dao.upsertJournalEntry(
          JournalEntry(
            id = "je_txn_$transactionId",
            businessId = businessId,
            sourceModule = existing.sourceModule,
            sourceDocId = transactionId,
            dateIso = dateIso,
            totalDebitPaise = je.totalAmountPaise,
            totalCreditPaise = je.totalAmountPaise,
            summary = je.summary,
            linesText = je.linesText,
            sequenceOrder = existing.sequenceOrder,
            createdAtMillis = existing.createdAtMillis,
            updatedAtMillis = now,
          ).toEntity()
        )
      }
    }

  suspend fun deleteTransaction(businessId: String, transactionId: String): Result<Unit> =
    runSuspendCatching {
      database.withTransaction {
        dao.deleteTransaction(businessId, transactionId)
        dao.deleteJournalEntry(businessId, "je_txn_$transactionId")
      }
    }

  // --- JSON BACKUP & RESTORE ---

  suspend fun exportFullBackupJson(): Result<String> =
    runSuspendCatching {
      val settings = prefs.getCurrentSettings()
      val businesses = dao.getAllBusinesses().map { it.toModel() }
      val bundles =
        businesses.map { biz ->
          BackupBusinessBundle(
            business = biz,
            ledgers = dao.getLedgers(biz.id).map { it.toModel() },
            bankAccounts = dao.getBankAccounts(biz.id).map { it.toModel() },
            transactions = dao.getTransactions(biz.id).map { it.toModel() },
            parties = dao.getParties(biz.id).map { it.toModel() },
            accountLedgers = dao.getAccountLedgers(biz.id).map { it.toModel() },
            vouchers = dao.getVouchers(biz.id).map { it.toModel() },
            settlements = dao.getSettlements(biz.id).map { it.toModel() },
            journalEntries = dao.getJournalEntries(biz.id).map { it.toModel() },
            reminders = dao.getReminders(biz.id).map { it.toModel() },
          )
        }
      BackupSerializer.encodeBackupJson(settings, bundles)
    }

  suspend fun restoreBackupJson(rawJson: String): Result<Int> =
    runSuspendCatching {
      val parsed = BackupSerializer.decodeBackupJson(rawJson)
      val now = System.currentTimeMillis()
      var restoredBusinesses = 0
      var firstRestoredId: String? = null

      database.withTransaction {
        for (bundle in parsed.bundles) {
          val newBizId = newId("biz")
          if (firstRestoredId == null) firstRestoredId = newBizId
          restoredBusinesses++

          dao.upsertBusiness(
            bundle.business.copy(
              id = newBizId,
              createdAtMillis = now,
              updatedAtMillis = now,
            ).toEntity()
          )

          val bankIdMap = mutableMapOf<String, String>()
          val bankNameMap = mutableMapOf<String, BankAccount>()
          dao.upsertBankAccounts(
            bundle.bankAccounts.map { ba ->
              val id = newId("bank")
              if (ba.id.isNotBlank()) bankIdMap[ba.id] = id
              val restored = ba.copy(id = id, businessId = newBizId, createdAtMillis = now, updatedAtMillis = now)
              bankNameMap[id] = restored
              restored.toEntity()
            }
          )

          val ledgerIdMap = mutableMapOf<String, String>()
          dao.upsertLedgers(
            bundle.ledgers.map { l ->
              val id = newId("led")
              if (l.id.isNotBlank()) ledgerIdMap[l.id] = id
              ledgerIdMap[l.nameLower] = id
              l.copy(id = id, businessId = newBizId, createdAtMillis = now, updatedAtMillis = now).toEntity()
            }
          )

          val partyIdMap = mutableMapOf<String, String>()
          dao.upsertParties(
            bundle.parties.map { p ->
              val id = newId("party")
              if (p.id.isNotBlank()) partyIdMap[p.id] = id
              p.copy(id = id, businessId = newBizId, createdAtMillis = now, updatedAtMillis = now).toEntity()
            }
          )

          val accLedgerIdMap = mutableMapOf<String, String>()
          dao.upsertAccountLedgers(
            bundle.accountLedgers.map { al ->
              val id = newId("accl")
              if (al.id.isNotBlank()) accLedgerIdMap[al.id] = id
              al.copy(id = id, businessId = newBizId, createdAtMillis = now, updatedAtMillis = now).toEntity()
            }
          )

          val txnIdMap = mutableMapOf<String, String>()
          dao.upsertTransactions(
            bundle.transactions.map { t ->
              val id = newId("txn")
              if (t.id.isNotBlank()) txnIdMap[t.id] = id
              val resolvedLedgerId = ledgerIdMap[t.ledgerId] ?: ledgerIdMap[t.ledgerName.lowercase()] ?: partyIdMap[t.ledgerId] ?: t.ledgerId
              val resolvedBankId = t.bankAccountId?.let { bankIdMap[it] ?: it }
              val resolvedToBankId = t.toBankAccountId?.let { bankIdMap[it] ?: it }
              t.copy(
                id = id,
                businessId = newBizId,
                ledgerId = resolvedLedgerId,
                bankAccountId = resolvedBankId,
                toBankAccountId = resolvedToBankId,
                createdAtMillis = now,
                updatedAtMillis = now,
              ).toEntity()
            }
          )

          val voucherIdMap = mutableMapOf<String, String>()
          val reminderIdMap = mutableMapOf<String, String>()
          dao.upsertReminders(
            bundle.reminders.map { r ->
              val id = newId("rem")
              if (r.id.isNotBlank()) reminderIdMap[r.id] = id
              r.copy(
                id = id,
                businessId = newBizId,
                createdAtMillis = now,
                updatedAtMillis = now,
              ).toEntity()
            }
          )

          dao.upsertVouchers(
            bundle.vouchers.map { v ->
              val id = newId("vch")
              if (v.id.isNotBlank()) voucherIdMap[v.id] = id
              v.copy(
                id = id,
                businessId = newBizId,
                partyId = partyIdMap[v.partyId] ?: v.partyId,
                accountLedgerId = accLedgerIdMap[v.accountLedgerId] ?: v.accountLedgerId.ifBlank { "restored_acc" },
                bankAccountId = v.bankAccountId?.let { bankIdMap[it] ?: it },
                linkedCashTxnId = v.linkedCashTxnId?.let { txnIdMap[it] ?: it },
                linkedReminderId = v.linkedReminderId?.let { reminderIdMap[it] ?: it },
                createdAtMillis = now,
                updatedAtMillis = now,
              ).toEntity()
            }
          )

          dao.upsertSettlements(
            bundle.settlements.map { s ->
              val id = newId("set")
              s.copy(
                id = id,
                businessId = newBizId,
                partyId = partyIdMap[s.partyId] ?: s.partyId.ifBlank { "restored_party" },
                voucherId = s.voucherId?.let { voucherIdMap[it] ?: it },
                bankAccountId = s.bankAccountId?.let { bankIdMap[it] ?: it },
                linkedCashTxnId = txnIdMap[s.linkedCashTxnId] ?: s.linkedCashTxnId,
                createdAtMillis = now,
                updatedAtMillis = now,
              ).toEntity()
            }
          )

          dao.upsertJournalEntries(
            bundle.journalEntries.map { j ->
              j.copy(
                id = newId("je"),
                businessId = newBizId,
                createdAtMillis = now,
                updatedAtMillis = now,
              ).toEntity()
            }
          )
        }
      }

      parsed.settings?.let { s ->
        prefs.saveSettings(
          dateFormat = s.dateFormatOption,
          currency = s.currencyOption,
          defaultBusinessId = firstRestoredId,
        )
      } ?: firstRestoredId?.let { prefs.saveSelectedBusinessId(it) }
      prefs.markStarterSeeded()

      restoredBusinesses
    }

  internal fun newId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

  internal suspend inline fun <T> runSuspendCatching(crossinline block: suspend () -> T): Result<T> =
    try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
}
