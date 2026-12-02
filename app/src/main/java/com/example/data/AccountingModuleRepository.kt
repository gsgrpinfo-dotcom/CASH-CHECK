package com.example.data

import androidx.room.withTransaction
import com.example.data.local.toEntity
import com.example.data.local.toModel
import com.example.domain.AccountingFormatters
import com.example.domain.DoubleEntryBuilder
import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountingVoucher
import com.example.model.BankTransferType
import com.example.model.CashTransaction
import com.example.model.JournalEntry
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PaymentMode
import com.example.model.PaymentReminder
import com.example.model.ReminderCategory
import com.example.model.ReminderStatus
import com.example.model.RepeatFrequency
import com.example.model.Settlement
import com.example.model.SettlementType
import com.example.model.SourceModule
import com.example.model.TransactionType
import com.example.model.VoucherType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AccountingModuleRepository(
  private val base: CashBookRepository,
) {
  private val dao get() = base.dao
  private val db get() = base.database

  fun observeParties(businessId: String): Flow<List<Party>> =
    dao.observeParties(businessId).map { list -> list.map { it.toModel() } }

  fun observeAccountLedgers(businessId: String): Flow<List<AccountLedger>> =
    dao.observeAccountLedgers(businessId).map { list -> list.map { it.toModel() } }

  fun observeVouchers(businessId: String): Flow<List<AccountingVoucher>> =
    dao.observeVouchers(businessId).map { list -> list.map { it.toModel() } }

  fun observeSettlements(businessId: String): Flow<List<Settlement>> =
    dao.observeSettlements(businessId).map { list -> list.map { it.toModel() } }

  fun observeJournalEntries(businessId: String): Flow<List<JournalEntry>> =
    dao.observeJournalEntries(businessId).map { list -> list.map { it.toModel() } }

  fun observeReminders(businessId: String): Flow<List<PaymentReminder>> =
    dao.observeReminders(businessId).map { list -> list.map { it.toModel() } }

  suspend fun createParty(
    businessId: String,
    partyType: PartyType,
    name: String,
    mobile: String?,
    address: String?,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Party> =
    base.runSuspendCatching {
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Party name must be 1–100 chars" }
      require(openingBalancePaise >= 0L) { "Opening balance cannot be negative" }
      val now = System.currentTimeMillis()
      val party =
        Party(
          id = base.newId("party"),
          businessId = businessId,
          partyType = partyType.wireValue,
          name = trimmed,
          nameLower = trimmed.lowercase(),
          mobile = mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
          address = address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          openingBalancePaise = openingBalancePaise,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          createdAtMillis = now,
          updatedAtMillis = now,
        )
      dao.upsertParty(party.toEntity())
      party
    }

  suspend fun updateParty(
    businessId: String,
    partyId: String,
    name: String,
    mobile: String?,
    address: String?,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Unit> =
    base.runSuspendCatching {
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Party name must be 1–100 chars" }
      val now = System.currentTimeMillis()
      db.withTransaction {
        val existing = dao.getPartyById(businessId, partyId)?.toModel() ?: error("Party not found")
        dao.upsertParty(
          existing.copy(
            name = trimmed,
            nameLower = trimmed.lowercase(),
            mobile = mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
            address = address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            openingBalancePaise = openingBalancePaise.coerceAtLeast(0L),
            notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            updatedAtMillis = now,
          ).toEntity()
        )
        dao.updatePartyNameInVouchers(businessId, partyId, trimmed, now)
      }
    }

  suspend fun deleteParty(businessId: String, partyId: String): Result<Unit> =
    base.runSuspendCatching {
      val linked = dao.countVouchersForParty(businessId, partyId)
      if (linked > 0) {
        throw IllegalStateException("Cannot delete party: $linked voucher(s) reference this party.")
      }
      dao.deleteParty(businessId, partyId)
    }

  suspend fun createAccountLedger(
    businessId: String,
    group: AccountLedgerGroup,
    name: String,
  ): Result<AccountLedger> =
    base.runSuspendCatching {
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 chars" }
      val now = System.currentTimeMillis()
      val al =
        AccountLedger(
          id = base.newId("accl"),
          businessId = businessId,
          group = group.wireValue,
          name = trimmed,
          nameLower = trimmed.lowercase(),
          createdAtMillis = now,
          updatedAtMillis = now,
        )
      dao.upsertAccountLedger(al.toEntity())
      al
    }

  suspend fun updateAccountLedger(
    businessId: String,
    ledgerId: String,
    newName: String,
  ): Result<Unit> =
    base.runSuspendCatching {
      val trimmed = newName.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 chars" }
      val now = System.currentTimeMillis()
      db.withTransaction {
        val existing = dao.getAccountLedgerById(businessId, ledgerId)?.toModel()
          ?: error("Ledger not found")
        dao.upsertAccountLedger(
          existing.copy(
            name = trimmed,
            nameLower = trimmed.lowercase(),
            updatedAtMillis = now,
          ).toEntity()
        )
        dao.updateAccountLedgerNameInVouchers(businessId, ledgerId, trimmed, now)
      }
    }

  suspend fun deleteAccountLedger(businessId: String, ledgerId: String): Result<Unit> =
    base.runSuspendCatching {
      dao.deleteAccountLedger(businessId, ledgerId)
    }

  suspend fun saveVoucherAtomic(
    businessId: String,
    existingVoucher: AccountingVoucher?,
    voucherType: VoucherType,
    dateIso: String,
    partyId: String,
    partyName: String,
    accountLedgerId: String,
    accountLedgerName: String,
    referenceNo: String?,
    totalAmountPaise: Long,
    initialPaidPaise: Long,
    initialPaymentMode: PaymentMode,
    bankAccountId: String? = null,
    bankAccountName: String? = null,
    dueDateIso: String?,
    reminderDateIso: String? = null,
    reminderEnabled: Boolean,
    narration: String?,
  ): Result<Pair<String, PaymentReminder?>> =
    base.runSuspendCatching {
      require(totalAmountPaise > 0L) { "Total amount must be greater than zero." }
      require(initialPaidPaise in 0L..totalAmountPaise) {
        "Paid/Received amount must be between 0 and Total Amount."
      }
      require(dateIso.length == 10) { "Invalid date format." }

      val now = System.currentTimeMillis()
      val voucherId = existingVoucher?.id ?: base.newId("vch")
      val seq = existingVoucher?.sequenceOrder ?: now
      val sourceModule =
        when (voucherType) {
          VoucherType.SALE -> SourceModule.SALE
          VoucherType.PURCHASE -> SourceModule.PURCHASE
          VoucherType.EXPENSE -> SourceModule.EXPENSE
        }
      val resolvedBankId =
        if (initialPaymentMode == PaymentMode.BANK) bankAccountId?.takeIf { it.isNotBlank() } else null
      val resolvedBankName =
        if (initialPaymentMode == PaymentMode.BANK) bankAccountName?.takeIf { it.isNotBlank() } else null

      val cleanRef = referenceNo?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
      val cleanNarr = narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
      val cleanDueDate = dueDateIso?.trim()?.takeIf { it.length == 10 }
      val cleanRemDate = reminderDateIso?.trim()?.takeIf { it.length == 10 } ?: cleanDueDate

      var createdOrUpdatedReminder: PaymentReminder? = null

      db.withTransaction {
        // 1. Linked Cash/Bank Transaction (only if initialPaidPaise > 0; pure Credit keeps Cash/Bank untouched)
        val existingCashId = existingVoucher?.linkedCashTxnId?.takeIf { it.isNotBlank() }
        val newCashTxnId: String? =
          if (initialPaidPaise > 0L) {
            val cashDocId = existingCashId ?: "vtxn_$voucherId"
            val txnType = if (voucherType == VoucherType.SALE) TransactionType.CASH_IN else TransactionType.CASH_OUT
            val cashLedgerDisplay =
              buildString {
                append(accountLedgerName.trim())
                if (partyName.isNotBlank()) {
                  append(" - ")
                  append(partyName.trim())
                }
              }.take(100)
            val cashEntity =
              CashTransaction(
                id = cashDocId,
                businessId = businessId,
                ledgerId = accountLedgerId,
                ledgerName = cashLedgerDisplay,
                type = txnType.wireValue,
                paymentMode = initialPaymentMode.wireValue,
                sourceModule = sourceModule.wireValue,
                sourceDocId = voucherId,
                referenceNumber = cleanRef,
                bankAccountId = resolvedBankId,
                bankAccountName = resolvedBankName,
                transferType = BankTransferType.NONE.wireValue,
                amountPaise = initialPaidPaise,
                dateIso = dateIso,
                narration = cleanNarr,
                sequenceOrder = seq,
                createdAtMillis = existingVoucher?.createdAtMillis ?: now,
                updatedAtMillis = now,
              ).toEntity()
            dao.upsertTransaction(cashEntity)
            cashDocId
          } else {
            if (existingCashId != null) {
              dao.deleteTransaction(businessId, existingCashId)
            }
            null
          }

        // 2. Linked Payment Reminder
        val duePaise = (totalAmountPaise - initialPaidPaise).coerceAtLeast(0L)
        val existingRemId = existingVoucher?.linkedReminderId?.takeIf { it.isNotBlank() }
        val newRemId: String? =
          if (reminderEnabled && duePaise > 0L) {
            val remDocId = existingRemId ?: "vrem_$voucherId"
            val remCat =
              when (voucherType) {
                VoucherType.SALE -> ReminderCategory.RECEIVABLE
                VoucherType.PURCHASE -> ReminderCategory.PURCHASE_DUE
                VoucherType.EXPENSE -> ReminderCategory.EXPENSE_DUE
              }
            val effDue = cleanDueDate ?: AccountingFormatters.addDaysIso(dateIso, 7)
            val effRemDate = cleanRemDate ?: effDue
            val remTitle =
              buildString {
                append(if (voucherType == VoucherType.SALE) "Collect " else "Pay ")
                append(accountLedgerName)
                cleanRef?.let { append(" ($it)") }
              }.take(140)
            val oldRem = existingRemId?.let { dao.getReminderById(businessId, it)?.toModel() }
            val reminder =
              PaymentReminder(
                id = remDocId,
                businessId = businessId,
                category = remCat.wireValue,
                title = remTitle,
                partyName = partyName.trim().takeIf { it.isNotEmpty() }?.take(100),
                amountPaise = duePaise,
                dueDateIso = effDue,
                reminderDateIso = effRemDate,
                reminderTime = oldRem?.reminderTime ?: "10:00",
                repeatFrequency = oldRem?.repeatFrequency ?: RepeatFrequency.NONE.wireValue,
                notes = cleanNarr,
                status = ReminderStatus.PENDING.wireValue,
                linkedVoucherId = voucherId,
                createdAtMillis = oldRem?.createdAtMillis ?: now,
                updatedAtMillis = now,
              )
            dao.upsertReminder(reminder.toEntity())
            createdOrUpdatedReminder = reminder
            remDocId
          } else {
            if (existingRemId != null) {
              dao.deleteReminder(businessId, existingRemId)
            }
            null
          }

        // 3. Save Voucher
        val voucher =
          AccountingVoucher(
            id = voucherId,
            businessId = businessId,
            voucherType = voucherType.wireValue,
            dateIso = dateIso,
            partyId = partyId,
            partyName = partyName.trim().take(100),
            accountLedgerId = accountLedgerId,
            accountLedgerName = accountLedgerName.trim().take(100),
            referenceNo = cleanRef,
            totalAmountPaise = totalAmountPaise,
            initialPaidPaise = initialPaidPaise,
            initialPaymentMode = initialPaymentMode.wireValue,
            bankAccountId = resolvedBankId,
            dueDateIso = cleanDueDate,
            reminderDateIso = cleanRemDate,
            reminderEnabled = reminderEnabled && duePaise > 0L,
            narration = cleanNarr,
            linkedCashTxnId = newCashTxnId,
            linkedReminderId = newRemId,
            sequenceOrder = seq,
            createdAtMillis = existingVoucher?.createdAtMillis ?: now,
            updatedAtMillis = now,
          )
        dao.upsertVoucher(voucher.toEntity())

        // 4. Balanced Double-Entry Journal Audit Entry
        val je =
          DoubleEntryBuilder.forVoucher(
            voucherType = voucherType,
            partyName = partyName,
            accountLedgerName = accountLedgerName,
            totalAmountPaise = totalAmountPaise,
            initialPaidPaise = initialPaidPaise,
            paymentMode = initialPaymentMode,
            refNo = cleanRef,
            bankAccountName = resolvedBankName,
          )
        dao.upsertJournalEntry(
          JournalEntry(
            id = "je_v_$voucherId",
            businessId = businessId,
            sourceModule = sourceModule.wireValue,
            sourceDocId = voucherId,
            dateIso = dateIso,
            totalDebitPaise = je.totalAmountPaise,
            totalCreditPaise = je.totalAmountPaise,
            summary = je.summary,
            linesText = je.linesText,
            sequenceOrder = seq,
            createdAtMillis = existingVoucher?.createdAtMillis ?: now,
            updatedAtMillis = now,
          ).toEntity()
        )
      }

      voucherId to createdOrUpdatedReminder
    }

  suspend fun deleteVoucherAtomic(businessId: String, voucher: AccountingVoucher): Result<Unit> =
    base.runSuspendCatching {
      db.withTransaction {
        dao.deleteVoucher(businessId, voucher.id)
        voucher.linkedCashTxnId?.takeIf { it.isNotBlank() }?.let { dao.deleteTransaction(businessId, it) }
        voucher.linkedReminderId?.takeIf { it.isNotBlank() }?.let { dao.deleteReminder(businessId, it) }
        dao.deleteJournalEntry(businessId, "je_v_${voucher.id}")

        val linkedSettlements = dao.getSettlementsForVoucher(businessId, voucher.id)
        for (s in linkedSettlements) {
          if (s.linkedCashTxnId.isNotBlank()) {
            dao.deleteTransaction(businessId, s.linkedCashTxnId)
          }
          dao.deleteJournalEntry(businessId, "je_set_${s.id}")
          dao.deleteSettlement(businessId, s.id)
        }
      }
    }

  suspend fun recordSettlementAtomic(
    businessId: String,
    settlementType: SettlementType,
    partyId: String,
    partyName: String,
    voucherId: String?,
    voucherRefNo: String?,
    amountPaise: Long,
    paymentMode: PaymentMode,
    bankAccountId: String? = null,
    bankAccountName: String? = null,
    dateIso: String,
    narration: String?,
    markLinkedReminderCompleted: String? = null,
  ): Result<String> =
    base.runSuspendCatching {
      require(amountPaise > 0L) { "Amount must be greater than zero." }
      require(partyId.isNotBlank() && partyName.isNotBlank()) { "Party is required." }
      require(dateIso.length == 10) { "Invalid date format." }

      val now = System.currentTimeMillis()
      val setId = base.newId("set")
      val cashId = "stxn_$setId"
      val isReceipt = settlementType == SettlementType.RECEIPT
      val resolvedBankId =
        if (paymentMode == PaymentMode.BANK) bankAccountId?.takeIf { it.isNotBlank() } else null
      val resolvedBankName =
        if (paymentMode == PaymentMode.BANK) bankAccountName?.takeIf { it.isNotBlank() } else null

      val cashLedgerLabel =
        if (isReceipt) "Receipt - ${partyName.trim()}".take(100)
        else "Payment - ${partyName.trim()}".take(100)
      val cleanNarr = narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
      val cleanRef = voucherRefNo?.trim()?.takeIf { it.isNotEmpty() }?.take(60)

      db.withTransaction {
        // Atomic over-allocation check against selected voucher
        if (!voucherId.isNullOrBlank()) {
          val v = dao.getVoucherById(businessId, voucherId)?.toModel()
            ?: error("Linked voucher not found.")
          val priorSettled = dao.getSettlementsForVoucher(businessId, voucherId).sumOf { it.amountPaise }
          val due = (v.totalAmountPaise - v.initialPaidPaise - priorSettled).coerceAtLeast(0L)
          if (amountPaise > due) {
            throw IllegalArgumentException("Amount exceeds current pending due on this bill/invoice.")
          }
        }

        dao.upsertTransaction(
          CashTransaction(
            id = cashId,
            businessId = businessId,
            ledgerId = partyId,
            ledgerName = cashLedgerLabel,
            type = if (isReceipt) TransactionType.CASH_IN.wireValue else TransactionType.CASH_OUT.wireValue,
            paymentMode = paymentMode.wireValue,
            sourceModule = if (isReceipt) SourceModule.RECEIPT.wireValue else SourceModule.PAYMENT.wireValue,
            sourceDocId = setId,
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
          ).toEntity()
        )

        dao.upsertSettlement(
          Settlement(
            id = setId,
            businessId = businessId,
            settlementType = settlementType.wireValue,
            partyId = partyId,
            partyName = partyName.trim().take(100),
            voucherId = voucherId?.takeIf { it.isNotBlank() },
            voucherRefNo = cleanRef,
            amountPaise = amountPaise,
            paymentMode = paymentMode.wireValue,
            bankAccountId = resolvedBankId,
            dateIso = dateIso,
            narration = cleanNarr,
            linkedCashTxnId = cashId,
            sequenceOrder = now,
            createdAtMillis = now,
            updatedAtMillis = now,
          ).toEntity()
        )

        val je =
          DoubleEntryBuilder.forSettlement(
            settlementType = settlementType,
            partyName = partyName,
            amountPaise = amountPaise,
            paymentMode = paymentMode,
            refNo = cleanRef,
            bankAccountName = resolvedBankName,
          )
        dao.upsertJournalEntry(
          JournalEntry(
            id = "je_set_$setId",
            businessId = businessId,
            sourceModule = if (isReceipt) SourceModule.RECEIPT.wireValue else SourceModule.PAYMENT.wireValue,
            sourceDocId = setId,
            dateIso = dateIso,
            totalDebitPaise = je.totalAmountPaise,
            totalCreditPaise = je.totalAmountPaise,
            summary = je.summary,
            linesText = je.linesText,
            sequenceOrder = now,
            createdAtMillis = now,
            updatedAtMillis = now,
          ).toEntity()
        )

        if (!markLinkedReminderCompleted.isNullOrBlank()) {
          dao.updateReminderStatus(
            businessId = businessId,
            reminderId = markLinkedReminderCompleted,
            status = ReminderStatus.COMPLETED.wireValue,
            updatedAt = now,
          )
        }
      }
      setId
    }

  suspend fun deleteSettlementAtomic(businessId: String, settlement: Settlement): Result<Unit> =
    base.runSuspendCatching {
      db.withTransaction {
        dao.deleteSettlement(businessId, settlement.id)
        if (settlement.linkedCashTxnId.isNotBlank()) {
          dao.deleteTransaction(businessId, settlement.linkedCashTxnId)
        }
        dao.deleteJournalEntry(businessId, "je_set_${settlement.id}")
      }
    }

  suspend fun saveReminder(
    businessId: String,
    existingId: String?,
    category: ReminderCategory,
    title: String,
    partyName: String?,
    amountPaise: Long,
    dueDateIso: String,
    reminderDateIso: String,
    reminderTime: String,
    repeatFrequency: RepeatFrequency,
    notes: String?,
    status: ReminderStatus = ReminderStatus.PENDING,
  ): Result<PaymentReminder> =
    base.runSuspendCatching {
      val cleanTitle = title.trim().take(140)
      require(cleanTitle.isNotEmpty()) { "Reminder title is required." }
      val safeTime = if (Regex("^\\d{2}:\\d{2}$").matches(reminderTime.trim())) reminderTime.trim() else "10:00"
      val now = System.currentTimeMillis()
      val existing = existingId?.takeIf { it.isNotBlank() }?.let { dao.getReminderById(businessId, it)?.toModel() }
      val id = existing?.id ?: base.newId("rem")
      val reminder =
        PaymentReminder(
          id = id,
          businessId = businessId,
          category = category.wireValue,
          title = cleanTitle,
          partyName = partyName?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
          amountPaise = amountPaise.coerceAtLeast(0L),
          dueDateIso = dueDateIso,
          reminderDateIso = reminderDateIso,
          reminderTime = safeTime,
          repeatFrequency = repeatFrequency.wireValue,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
          status = status.wireValue,
          linkedVoucherId = existing?.linkedVoucherId,
          createdAtMillis = existing?.createdAtMillis ?: now,
          updatedAtMillis = now,
        )
      dao.upsertReminder(reminder.toEntity())
      reminder
    }

  suspend fun updateReminderStatus(
    businessId: String,
    reminderId: String,
    status: ReminderStatus,
  ): Result<Unit> =
    base.runSuspendCatching {
      dao.updateReminderStatus(businessId, reminderId, status.wireValue, System.currentTimeMillis())
    }

  suspend fun deleteReminder(businessId: String, reminderId: String): Result<Unit> =
    base.runSuspendCatching {
      dao.deleteReminder(businessId, reminderId)
    }
}
