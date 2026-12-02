package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.AccountLedger
import com.example.model.AccountingVoucher
import com.example.model.BankAccount
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.JournalEntry
import com.example.model.Ledger
import com.example.model.Party
import com.example.model.PaymentReminder
import com.example.model.Settlement

@Entity(tableName = "businesses")
data class BusinessEntity(
  @PrimaryKey val id: String,
  val name: String,
  val ownerName: String?,
  val address: String?,
  val mobile: String?,
  val email: String?,
  val gstin: String?,
  val openingBalancePaise: Long,
  val openingBankBalancePaise: Long,
  val openingBalanceDate: String,
  val financialYear: String,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "bank_accounts",
  indices = [Index(value = ["businessId"])],
)
data class BankAccountEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val accountName: String,
  val bankName: String,
  val accountNumber: String?,
  val openingBalancePaise: Long,
  val notes: String?,
  val isDefault: Boolean,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "ledgers",
  indices = [Index(value = ["businessId"])],
)
data class LedgerEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val name: String,
  val nameLower: String,
  val category: String,
  val openingBalancePaise: Long,
  val notes: String?,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "cash_transactions",
  indices = [Index(value = ["businessId"]), Index(value = ["ledgerId"])],
)
data class CashTransactionEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val ledgerId: String,
  val ledgerName: String,
  val type: String,
  val paymentMode: String,
  val sourceModule: String,
  val sourceDocId: String?,
  val referenceNumber: String?,
  val bankAccountId: String?,
  val bankAccountName: String?,
  val toBankAccountId: String?,
  val toBankAccountName: String?,
  val transferType: String,
  val amountPaise: Long,
  val dateIso: String,
  val narration: String?,
  val sequenceOrder: Long,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "parties",
  indices = [Index(value = ["businessId"])],
)
data class PartyEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val partyType: String,
  val name: String,
  val nameLower: String,
  val mobile: String?,
  val address: String?,
  val openingBalancePaise: Long,
  val notes: String?,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "account_ledgers",
  indices = [Index(value = ["businessId"])],
)
data class AccountLedgerEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val groupName: String,
  val name: String,
  val nameLower: String,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "accounting_vouchers",
  indices = [Index(value = ["businessId"]), Index(value = ["partyId"])],
)
data class AccountingVoucherEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val voucherType: String,
  val dateIso: String,
  val partyId: String,
  val partyName: String,
  val accountLedgerId: String,
  val accountLedgerName: String,
  val referenceNo: String?,
  val totalAmountPaise: Long,
  val initialPaidPaise: Long,
  val initialPaymentMode: String,
  val bankAccountId: String?,
  val dueDateIso: String?,
  val reminderDateIso: String?,
  val reminderEnabled: Boolean,
  val narration: String?,
  val linkedCashTxnId: String?,
  val linkedReminderId: String?,
  val sequenceOrder: Long,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "settlements",
  indices = [Index(value = ["businessId"]), Index(value = ["voucherId"])],
)
data class SettlementEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val settlementType: String,
  val partyId: String,
  val partyName: String,
  val voucherId: String?,
  val voucherRefNo: String?,
  val amountPaise: Long,
  val paymentMode: String,
  val bankAccountId: String?,
  val dateIso: String,
  val narration: String?,
  val linkedCashTxnId: String,
  val sequenceOrder: Long,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "journal_entries",
  indices = [Index(value = ["businessId"])],
)
data class JournalEntryEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val sourceModule: String,
  val sourceDocId: String,
  val dateIso: String,
  val totalDebitPaise: Long,
  val totalCreditPaise: Long,
  val summary: String,
  val linesText: String,
  val sequenceOrder: Long,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

@Entity(
  tableName = "payment_reminders",
  indices = [Index(value = ["businessId"])],
)
data class PaymentReminderEntity(
  @PrimaryKey val id: String,
  val businessId: String,
  val category: String,
  val title: String,
  val partyName: String?,
  val amountPaise: Long,
  val dueDateIso: String,
  val reminderDateIso: String,
  val reminderTime: String,
  val repeatFrequency: String,
  val notes: String?,
  val status: String,
  val linkedVoucherId: String?,
  val createdAtMillis: Long,
  val updatedAtMillis: Long,
)

fun BusinessEntity.toModel() =
  Business(
    id = id,
    name = name,
    ownerName = ownerName,
    address = address,
    mobile = mobile,
    email = email,
    gstin = gstin,
    openingBalancePaise = openingBalancePaise,
    openingBankBalancePaise = openingBankBalancePaise,
    openingBalanceDate = openingBalanceDate,
    financialYear = financialYear,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun Business.toEntity() =
  BusinessEntity(
    id = id,
    name = name,
    ownerName = ownerName,
    address = address,
    mobile = mobile,
    email = email,
    gstin = gstin,
    openingBalancePaise = openingBalancePaise,
    openingBankBalancePaise = openingBankBalancePaise,
    openingBalanceDate = openingBalanceDate,
    financialYear = financialYear,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun BankAccountEntity.toModel() =
  BankAccount(
    id = id,
    businessId = businessId,
    accountName = accountName,
    bankName = bankName,
    accountNumber = accountNumber,
    openingBalancePaise = openingBalancePaise,
    notes = notes,
    isDefault = isDefault,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun BankAccount.toEntity() =
  BankAccountEntity(
    id = id,
    businessId = businessId,
    accountName = accountName,
    bankName = bankName,
    accountNumber = accountNumber,
    openingBalancePaise = openingBalancePaise,
    notes = notes,
    isDefault = isDefault,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun LedgerEntity.toModel() =
  Ledger(
    id = id,
    businessId = businessId,
    name = name,
    nameLower = nameLower,
    category = category,
    openingBalancePaise = openingBalancePaise,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun Ledger.toEntity() =
  LedgerEntity(
    id = id,
    businessId = businessId,
    name = name,
    nameLower = nameLower,
    category = category,
    openingBalancePaise = openingBalancePaise,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun CashTransactionEntity.toModel() =
  CashTransaction(
    id = id,
    businessId = businessId,
    ledgerId = ledgerId,
    ledgerName = ledgerName,
    type = type,
    paymentMode = paymentMode,
    sourceModule = sourceModule,
    sourceDocId = sourceDocId,
    referenceNumber = referenceNumber,
    bankAccountId = bankAccountId,
    bankAccountName = bankAccountName,
    toBankAccountId = toBankAccountId,
    toBankAccountName = toBankAccountName,
    transferType = transferType,
    amountPaise = amountPaise,
    dateIso = dateIso,
    narration = narration,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun CashTransaction.toEntity() =
  CashTransactionEntity(
    id = id,
    businessId = businessId,
    ledgerId = ledgerId,
    ledgerName = ledgerName,
    type = type,
    paymentMode = paymentMode,
    sourceModule = sourceModule,
    sourceDocId = sourceDocId,
    referenceNumber = referenceNumber,
    bankAccountId = bankAccountId,
    bankAccountName = bankAccountName,
    toBankAccountId = toBankAccountId,
    toBankAccountName = toBankAccountName,
    transferType = transferType,
    amountPaise = amountPaise,
    dateIso = dateIso,
    narration = narration,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun PartyEntity.toModel() =
  Party(
    id = id,
    businessId = businessId,
    partyType = partyType,
    name = name,
    nameLower = nameLower,
    mobile = mobile,
    address = address,
    openingBalancePaise = openingBalancePaise,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun Party.toEntity() =
  PartyEntity(
    id = id,
    businessId = businessId,
    partyType = partyType,
    name = name,
    nameLower = nameLower,
    mobile = mobile,
    address = address,
    openingBalancePaise = openingBalancePaise,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun AccountLedgerEntity.toModel() =
  AccountLedger(
    id = id,
    businessId = businessId,
    group = groupName,
    name = name,
    nameLower = nameLower,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun AccountLedger.toEntity() =
  AccountLedgerEntity(
    id = id,
    businessId = businessId,
    groupName = group,
    name = name,
    nameLower = nameLower,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun AccountingVoucherEntity.toModel() =
  AccountingVoucher(
    id = id,
    businessId = businessId,
    voucherType = voucherType,
    dateIso = dateIso,
    partyId = partyId,
    partyName = partyName,
    accountLedgerId = accountLedgerId,
    accountLedgerName = accountLedgerName,
    referenceNo = referenceNo,
    totalAmountPaise = totalAmountPaise,
    initialPaidPaise = initialPaidPaise,
    initialPaymentMode = initialPaymentMode,
    bankAccountId = bankAccountId,
    dueDateIso = dueDateIso,
    reminderDateIso = reminderDateIso,
    reminderEnabled = reminderEnabled,
    narration = narration,
    linkedCashTxnId = linkedCashTxnId,
    linkedReminderId = linkedReminderId,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun AccountingVoucher.toEntity() =
  AccountingVoucherEntity(
    id = id,
    businessId = businessId,
    voucherType = voucherType,
    dateIso = dateIso,
    partyId = partyId,
    partyName = partyName,
    accountLedgerId = accountLedgerId,
    accountLedgerName = accountLedgerName,
    referenceNo = referenceNo,
    totalAmountPaise = totalAmountPaise,
    initialPaidPaise = initialPaidPaise,
    initialPaymentMode = initialPaymentMode,
    bankAccountId = bankAccountId,
    dueDateIso = dueDateIso,
    reminderDateIso = reminderDateIso,
    reminderEnabled = reminderEnabled,
    narration = narration,
    linkedCashTxnId = linkedCashTxnId,
    linkedReminderId = linkedReminderId,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun SettlementEntity.toModel() =
  Settlement(
    id = id,
    businessId = businessId,
    settlementType = settlementType,
    partyId = partyId,
    partyName = partyName,
    voucherId = voucherId,
    voucherRefNo = voucherRefNo,
    amountPaise = amountPaise,
    paymentMode = paymentMode,
    bankAccountId = bankAccountId,
    dateIso = dateIso,
    narration = narration,
    linkedCashTxnId = linkedCashTxnId,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun Settlement.toEntity() =
  SettlementEntity(
    id = id,
    businessId = businessId,
    settlementType = settlementType,
    partyId = partyId,
    partyName = partyName,
    voucherId = voucherId,
    voucherRefNo = voucherRefNo,
    amountPaise = amountPaise,
    paymentMode = paymentMode,
    bankAccountId = bankAccountId,
    dateIso = dateIso,
    narration = narration,
    linkedCashTxnId = linkedCashTxnId,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun JournalEntryEntity.toModel() =
  JournalEntry(
    id = id,
    businessId = businessId,
    sourceModule = sourceModule,
    sourceDocId = sourceDocId,
    dateIso = dateIso,
    totalDebitPaise = totalDebitPaise,
    totalCreditPaise = totalCreditPaise,
    summary = summary,
    linesText = linesText,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun JournalEntry.toEntity() =
  JournalEntryEntity(
    id = id,
    businessId = businessId,
    sourceModule = sourceModule,
    sourceDocId = sourceDocId,
    dateIso = dateIso,
    totalDebitPaise = totalDebitPaise,
    totalCreditPaise = totalCreditPaise,
    summary = summary,
    linesText = linesText,
    sequenceOrder = sequenceOrder,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun PaymentReminderEntity.toModel() =
  PaymentReminder(
    id = id,
    businessId = businessId,
    category = category,
    title = title,
    partyName = partyName,
    amountPaise = amountPaise,
    dueDateIso = dueDateIso,
    reminderDateIso = reminderDateIso,
    reminderTime = reminderTime,
    repeatFrequency = repeatFrequency,
    notes = notes,
    status = status,
    linkedVoucherId = linkedVoucherId,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )

fun PaymentReminder.toEntity() =
  PaymentReminderEntity(
    id = id,
    businessId = businessId,
    category = category,
    title = title,
    partyName = partyName,
    amountPaise = amountPaise,
    dueDateIso = dueDateIso,
    reminderDateIso = reminderDateIso,
    reminderTime = reminderTime,
    repeatFrequency = repeatFrequency,
    notes = notes,
    status = status,
    linkedVoucherId = linkedVoucherId,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
  )
