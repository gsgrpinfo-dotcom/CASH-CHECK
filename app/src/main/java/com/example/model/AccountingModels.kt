package com.example.model

enum class TransactionType(val wireValue: String, val label: String) {
  CASH_IN("CASH_IN", "Cash In"),
  CASH_OUT("CASH_OUT", "Cash Out");

  companion object {
    fun fromWire(raw: String?): TransactionType =
      entries.firstOrNull { it.wireValue == raw } ?: CASH_IN
  }
}

enum class PaymentMode(val wireValue: String, val label: String) {
  CASH("CASH", "Cash"),
  BANK("BANK", "Bank");

  companion object {
    fun fromWire(raw: String?): PaymentMode =
      entries.firstOrNull { it.wireValue == raw } ?: CASH
  }
}

enum class BankTransferType(val wireValue: String, val label: String) {
  NONE("NONE", "Regular"),
  BANK_DEPOSIT("BANK_DEPOSIT", "Bank Deposit"),
  BANK_WITHDRAWAL("BANK_WITHDRAWAL", "Bank Withdrawal"),
  BANK_TO_BANK("BANK_TO_BANK", "Bank-to-Bank Transfer"),
  CASH_TO_BANK("CASH_TO_BANK", "Cash to Bank (Contra)"),
  BANK_TO_CASH("BANK_TO_CASH", "Bank to Cash (Contra)");

  companion object {
    fun fromWire(raw: String?): BankTransferType =
      entries.firstOrNull { it.wireValue == raw } ?: NONE
  }
}

enum class LedgerCategory(val wireValue: String, val label: String) {
  SUNDRY_DEBTORS("SUNDRY_DEBTORS", "Sundry Debtors"),
  SUNDRY_CREDITORS("SUNDRY_CREDITORS", "Sundry Creditors"),
  SALES("SALES", "Sales"),
  PURCHASES("PURCHASES", "Purchases"),
  EXPENSES("EXPENSES", "Expenses"),
  CASH("CASH", "Cash"),
  BANK("BANK", "Bank"),
  OTHER("OTHER", "Other");

  companion object {
    fun fromWire(raw: String?): LedgerCategory =
      entries.firstOrNull { it.wireValue == raw } ?: OTHER
  }
}

enum class SourceModule(val wireValue: String, val label: String) {
  MANUAL("MANUAL", "Cash Book"),
  BANK("BANK", "Bank Book"),
  SALE("SALE", "Sales"),
  PURCHASE("PURCHASE", "Purchases"),
  EXPENSE("EXPENSE", "Expenses"),
  RECEIPT("RECEIPT", "Receipt"),
  PAYMENT("PAYMENT", "Payment");

  companion object {
    fun fromWire(raw: String?): SourceModule =
      entries.firstOrNull { it.wireValue == raw } ?: MANUAL
  }
}

enum class PartyType(val wireValue: String, val label: String, val pluralLabel: String) {
  DEBTOR("DEBTOR", "Sundry Debtor (Customer)", "Sundry Debtors"),
  CREDITOR("CREDITOR", "Sundry Creditor (Supplier)", "Sundry Creditors");

  companion object {
    fun fromWire(raw: String?): PartyType =
      entries.firstOrNull { it.wireValue == raw } ?: DEBTOR
  }
}

enum class AccountLedgerGroup(
  val wireValue: String,
  val label: String,
  val recommendedDefaults: List<String>,
) {
  SALES(
    "SALES",
    "Sales & Services",
    listOf(
      "GST Registration Services",
      "GST Return Filing",
      "Income Tax Return Filing",
      "Accounting Services",
      "Consultancy Fees",
      "Loan Processing Services",
      "Other Services",
    ),
  ),
  PURCHASE(
    "PURCHASE",
    "Purchase Ledgers",
    listOf(
      "Office Supplies",
      "Computer Accessories",
      "Furniture Purchase",
      "Software Purchase",
      "Professional Services",
      "Other Purchases",
    ),
  ),
  EXPENSE(
    "EXPENSE",
    "Expense Ledgers",
    listOf(
      "Office Rent",
      "Electricity Bill",
      "Internet Expenses",
      "Salary Expenses",
      "Travelling Expenses",
      "Printing and Stationery",
      "Advertisement Expenses",
      "Telephone Expenses",
      "Other Expenses",
    ),
  );

  companion object {
    fun fromWire(raw: String?): AccountLedgerGroup =
      entries.firstOrNull { it.wireValue == raw } ?: SALES
  }
}

enum class VoucherType(val wireValue: String, val label: String, val refLabel: String) {
  SALE("SALE", "Sale", "Invoice No."),
  PURCHASE("PURCHASE", "Purchase", "Bill No."),
  EXPENSE("EXPENSE", "Expense", "Voucher / Ref No.");

  companion object {
    fun fromWire(raw: String?): VoucherType =
      entries.firstOrNull { it.wireValue == raw } ?: SALE
  }
}

enum class SettlementType(val wireValue: String, val label: String) {
  RECEIPT("RECEIPT", "Receipt from Customer"),
  PAYMENT("PAYMENT", "Payment to Supplier");

  companion object {
    fun fromWire(raw: String?): SettlementType =
      entries.firstOrNull { it.wireValue == raw } ?: RECEIPT
  }
}

enum class ReminderCategory(val wireValue: String, val label: String) {
  RECEIVABLE("RECEIVABLE", "Customer Receivable"),
  PAYABLE("PAYABLE", "Supplier Payable"),
  PURCHASE_DUE("PURCHASE_DUE", "Purchase Due Date"),
  EXPENSE_DUE("EXPENSE_DUE", "Expense Due Date"),
  CUSTOM("CUSTOM", "Custom Reminder");

  companion object {
    fun fromWire(raw: String?): ReminderCategory =
      entries.firstOrNull { it.wireValue == raw } ?: RECEIVABLE
  }
}

enum class RepeatFrequency(val wireValue: String, val label: String) {
  NONE("NONE", "One-time"),
  DAILY("DAILY", "Daily"),
  WEEKLY("WEEKLY", "Weekly"),
  MONTHLY("MONTHLY", "Monthly");

  companion object {
    fun fromWire(raw: String?): RepeatFrequency =
      entries.firstOrNull { it.wireValue == raw } ?: NONE
  }
}

enum class ReminderStatus(val wireValue: String) {
  PENDING("PENDING"),
  COMPLETED("COMPLETED");

  companion object {
    fun fromWire(raw: String?): ReminderStatus =
      entries.firstOrNull { it.wireValue == raw } ?: PENDING
  }
}

enum class ReminderDisplayState(val label: String) {
  UPCOMING("Upcoming"),
  DUE_TODAY("Due Today"),
  OVERDUE("Overdue"),
  COMPLETED("Completed"),
}

enum class OutstandingStatusFilter(val label: String) {
  ALL("All"),
  OVERDUE("Overdue"),
  PENDING("Pending"),
  FULLY_PAID("Fully Paid"),
}

enum class AgeingBucket(val label: String) {
  BUCKET_0_30("0–30 Days"),
  BUCKET_31_60("31–60 Days"),
  BUCKET_61_90("61–90 Days"),
  BUCKET_90_PLUS("Above 90 Days"),
}

enum class DateFormatOption(val wireValue: String, val displayPattern: String, val label: String) {
  DD_MM_YYYY("DD-MM-YYYY", "dd-MM-yyyy", "DD-MM-YYYY (31-12-2026)"),
  DD_SLASH_MM_YYYY("DD/MM/YYYY", "dd/MM/yyyy", "DD/MM/YYYY (31/12/2026)"),
  YYYY_MM_DD("YYYY-MM-DD", "yyyy-MM-dd", "YYYY-MM-DD (2026-12-31)"),
  MM_DD_YYYY("MM-DD-YYYY", "MM-dd-yyyy", "MM-DD-YYYY (12-31-2026)");

  companion object {
    fun fromWire(raw: String?): DateFormatOption =
      entries.firstOrNull { it.wireValue == raw } ?: DD_MM_YYYY
  }
}

enum class CurrencyOption(val code: String, val symbol: String, val label: String) {
  INR("INR", "₹", "Indian Rupee (₹)"),
  USD("USD", "$", "US Dollar ($)"),
  EUR("EUR", "€", "Euro (€)"),
  GBP("GBP", "£", "British Pound (£)"),
  AED("AED", "AED", "UAE Dirham (AED)");

  companion object {
    fun fromCode(raw: String?): CurrencyOption =
      entries.firstOrNull { it.code == raw } ?: INR
  }
}

enum class DateFilterPreset(val label: String) {
  ALL_TIME("All Time"),
  TODAY("Today"),
  YESTERDAY("Yesterday"),
  THIS_WEEK("This Week"),
  THIS_MONTH("This Month"),
  PREVIOUS_MONTH("Previous Month"),
  CURRENT_FY("Current FY"),
  CUSTOM("Custom Range"),
}

enum class TypeFilter(val label: String) {
  ALL("All"),
  CASH_IN("Cash In"),
  CASH_OUT("Cash Out"),
}

data class UserSettings(
  val id: String = "local_settings",
  val dateFormat: String = DateFormatOption.DD_MM_YYYY.wireValue,
  val currencyCode: String = CurrencyOption.INR.code,
  val currencySymbol: String = CurrencyOption.INR.symbol,
  val defaultBusinessId: String? = null,
  val pinEnabled: Boolean = false,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val dateFormatOption: DateFormatOption
    get() = DateFormatOption.fromWire(dateFormat)

  val currencyOption: CurrencyOption
    get() = CurrencyOption.fromCode(currencyCode)
}

data class Business(
  val id: String = "",
  val name: String = "",
  val ownerName: String? = null,
  val address: String? = null,
  val mobile: String? = null,
  val email: String? = null,
  val gstin: String? = null,
  val openingBalancePaise: Long = 0L,
  val openingBankBalancePaise: Long = 0L,
  val openingBalanceDate: String = "",
  val financialYear: String = "",
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
)

data class BankAccount(
  val id: String = "",
  val businessId: String = "",
  val accountName: String = "",
  val bankName: String = "",
  val accountNumber: String? = null,
  val openingBalancePaise: Long = 0L,
  val notes: String? = null,
  val isDefault: Boolean = false,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
)

data class Ledger(
  val id: String = "",
  val businessId: String = "",
  val name: String = "",
  val nameLower: String = "",
  val category: String = LedgerCategory.OTHER.wireValue,
  val openingBalancePaise: Long = 0L,
  val notes: String? = null,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val resolvedCategory: LedgerCategory
    get() = LedgerCategory.fromWire(category)
}

data class CashTransaction(
  val id: String = "",
  val businessId: String = "",
  val ledgerId: String = "",
  val ledgerName: String = "",
  val type: String = TransactionType.CASH_IN.wireValue,
  val paymentMode: String = PaymentMode.CASH.wireValue,
  val sourceModule: String = SourceModule.MANUAL.wireValue,
  val sourceDocId: String? = null,
  val referenceNumber: String? = null,
  val bankAccountId: String? = null,
  val bankAccountName: String? = null,
  val toBankAccountId: String? = null,
  val toBankAccountName: String? = null,
  val transferType: String = BankTransferType.NONE.wireValue,
  val amountPaise: Long = 0L,
  val dateIso: String = "",
  val narration: String? = null,
  val sequenceOrder: Long = 0L,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val transactionType: TransactionType
    get() = TransactionType.fromWire(type)

  val resolvedPaymentMode: PaymentMode
    get() = PaymentMode.fromWire(paymentMode)

  val resolvedSourceModule: SourceModule
    get() = SourceModule.fromWire(sourceModule)

  val resolvedTransferType: BankTransferType
    get() = BankTransferType.fromWire(transferType)
}

data class Party(
  val id: String = "",
  val businessId: String = "",
  val partyType: String = PartyType.DEBTOR.wireValue,
  val name: String = "",
  val nameLower: String = "",
  val mobile: String? = null,
  val address: String? = null,
  val openingBalancePaise: Long = 0L,
  val notes: String? = null,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val resolvedPartyType: PartyType
    get() = PartyType.fromWire(partyType)
}

data class AccountLedger(
  val id: String = "",
  val businessId: String = "",
  val group: String = AccountLedgerGroup.SALES.wireValue,
  val name: String = "",
  val nameLower: String = "",
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val resolvedGroup: AccountLedgerGroup
    get() = AccountLedgerGroup.fromWire(group)
}

data class AccountingVoucher(
  val id: String = "",
  val businessId: String = "",
  val voucherType: String = VoucherType.SALE.wireValue,
  val dateIso: String = "",
  val partyId: String = "",
  val partyName: String = "",
  val accountLedgerId: String = "",
  val accountLedgerName: String = "",
  val referenceNo: String? = null,
  val totalAmountPaise: Long = 0L,
  val initialPaidPaise: Long = 0L,
  val initialPaymentMode: String = PaymentMode.CASH.wireValue,
  val bankAccountId: String? = null,
  val dueDateIso: String? = null,
  val reminderDateIso: String? = null,
  val reminderEnabled: Boolean = false,
  val narration: String? = null,
  val linkedCashTxnId: String? = null,
  val linkedReminderId: String? = null,
  val sequenceOrder: Long = 0L,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val resolvedVoucherType: VoucherType
    get() = VoucherType.fromWire(voucherType)

  val resolvedPaymentMode: PaymentMode
    get() = PaymentMode.fromWire(initialPaymentMode)
}

data class Settlement(
  val id: String = "",
  val businessId: String = "",
  val settlementType: String = SettlementType.RECEIPT.wireValue,
  val partyId: String = "",
  val partyName: String = "",
  val voucherId: String? = null,
  val voucherRefNo: String? = null,
  val amountPaise: Long = 0L,
  val paymentMode: String = PaymentMode.CASH.wireValue,
  val bankAccountId: String? = null,
  val dateIso: String = "",
  val narration: String? = null,
  val linkedCashTxnId: String = "",
  val sequenceOrder: Long = 0L,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val resolvedType: SettlementType
    get() = SettlementType.fromWire(settlementType)

  val resolvedPaymentMode: PaymentMode
    get() = PaymentMode.fromWire(paymentMode)
}

data class JournalEntry(
  val id: String = "",
  val businessId: String = "",
  val sourceModule: String = SourceModule.MANUAL.wireValue,
  val sourceDocId: String = "",
  val dateIso: String = "",
  val totalDebitPaise: Long = 0L,
  val totalCreditPaise: Long = 0L,
  val summary: String = "",
  val linesText: String = "",
  val sequenceOrder: Long = 0L,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
)

data class PaymentReminder(
  val id: String = "",
  val businessId: String = "",
  val category: String = ReminderCategory.RECEIVABLE.wireValue,
  val title: String = "",
  val partyName: String? = null,
  val amountPaise: Long = 0L,
  val dueDateIso: String = "",
  val reminderDateIso: String = "",
  val reminderTime: String = "10:00",
  val repeatFrequency: String = RepeatFrequency.NONE.wireValue,
  val notes: String? = null,
  val status: String = ReminderStatus.PENDING.wireValue,
  val linkedVoucherId: String? = null,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
) {
  val resolvedCategory: ReminderCategory
    get() = ReminderCategory.fromWire(category)

  val resolvedRepeat: RepeatFrequency
    get() = RepeatFrequency.fromWire(repeatFrequency)

  val resolvedStatus: ReminderStatus
    get() = ReminderStatus.fromWire(status)
}

data class TransactionWithBalance(
  val transaction: CashTransaction,
  val runningBalancePaise: Long,
)

data class DashboardSummary(
  val openingBalancePaise: Long,
  val openingBankBalancePaise: Long,
  val totalCashInPaise: Long,
  val totalCashOutPaise: Long,
  val closingBalancePaise: Long,
  val cashHandBalancePaise: Long,
  val bankBalancePaise: Long,
  val todayCashInPaise: Long,
  val todayCashOutPaise: Long,
  val todayClosingBalancePaise: Long,
  val totalTransactionCount: Int,
  val totalSundryDebtorsPaise: Long = 0L,
  val totalSundryCreditorsPaise: Long = 0L,
  val totalOutstandingReceivablesPaise: Long = 0L,
  val totalOutstandingPayablesPaise: Long = 0L,
  val totalSalesPaise: Long = 0L,
  val totalPurchasesPaise: Long = 0L,
  val totalExpensesPaise: Long = 0L,
  val upcomingReceiptsPaise: Long = 0L,
  val upcomingPaymentsPaise: Long = 0L,
  val overdueReceivablesPaise: Long = 0L,
  val overduePayablesPaise: Long = 0L,
  val totalOverdueAmountPaise: Long = 0L,
)

data class CashBookReport(
  val business: Business,
  val periodLabel: String,
  val startDateIso: String?,
  val endDateIso: String?,
  val periodOpeningBalancePaise: Long,
  val periodCashInPaise: Long,
  val periodCashOutPaise: Long,
  val periodClosingBalancePaise: Long,
  val rowsDescending: List<TransactionWithBalance>,
  val rowsChronological: List<TransactionWithBalance>,
)

data class BankAccountSummary(
  val account: BankAccount,
  val totalDepositPaise: Long,
  val totalWithdrawalPaise: Long,
  val closingBalancePaise: Long,
  val transactionCount: Int,
)

data class BankBookEntry(
  val transaction: CashTransaction,
  val directionLabel: String,
  val accountLabel: String,
  val depositPaise: Long,
  val withdrawalPaise: Long,
  val runningBalancePaise: Long,
)

data class BankBookReport(
  val business: Business,
  val selectedAccount: BankAccount?,
  val periodLabel: String,
  val startDateIso: String?,
  val endDateIso: String?,
  val periodOpeningBalancePaise: Long,
  val totalDepositPaise: Long,
  val totalWithdrawalPaise: Long,
  val closingBalancePaise: Long,
  val accountSummaries: List<BankAccountSummary>,
  val rowsDescending: List<BankBookEntry>,
  val rowsChronological: List<BankBookEntry>,
)

data class LedgerSummary(
  val ledger: Ledger,
  val businessName: String,
  val periodOpeningBalancePaise: Long,
  val totalCashInPaise: Long,
  val totalCashOutPaise: Long,
  val closingBalancePaise: Long,
  val transactionCount: Int,
  val rowsDescending: List<TransactionWithBalance>,
  val rowsChronological: List<TransactionWithBalance>,
)

data class VoucherStatusRow(
  val voucher: AccountingVoucher,
  val settledViaAllocationsPaise: Long,
  val totalPaidOrReceivedPaise: Long,
  val dueAmountPaise: Long,
  val isOverdue: Boolean,
  val daysPastDue: Int,
  val ageingBucket: AgeingBucket,
) {
  val isFullyPaid: Boolean
    get() = dueAmountPaise <= 0L
}

data class PartyHistoryEntry(
  val dateIso: String,
  val particulars: String,
  val debitPaise: Long,
  val creditPaise: Long,
  val runningBalancePaise: Long,
  val dueDateIso: String? = null,
)

data class PartySummary(
  val party: Party,
  val totalVolumePaise: Long,
  val totalSettledPaise: Long,
  val outstandingPaise: Long,
  val nearestDueDateIso: String?,
  val isOverdue: Boolean,
  val overdueAmountPaise: Long,
  val openVouchers: List<VoucherStatusRow>,
  val historyChronological: List<PartyHistoryEntry>,
)

data class AccountLedgerSummaryRow(
  val ledgerId: String,
  val ledgerName: String,
  val group: AccountLedgerGroup,
  val entryCount: Int,
  val totalAmountPaise: Long,
  val paidOrReceivedPaise: Long,
  val dueAmountPaise: Long,
)

data class AgeingRow(
  val partyName: String,
  val voucherRef: String,
  val dateIso: String,
  val dueDateIso: String,
  val totalAmountPaise: Long,
  val pendingAmountPaise: Long,
  val daysOverdue: Int,
  val bucket: AgeingBucket,
)

data class AgeingSummary(
  val bucket0To30Paise: Long,
  val bucket31To60Paise: Long,
  val bucket61To90Paise: Long,
  val bucketAbove90Paise: Long,
  val rows: List<AgeingRow>,
) {
  val totalOutstandingPaise: Long
    get() = bucket0To30Paise + bucket31To60Paise + bucket61To90Paise + bucketAbove90Paise
}

data class ReminderSummaryItem(
  val reminder: PaymentReminder,
  val displayState: ReminderDisplayState,
)
