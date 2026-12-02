package com.example.domain

import com.example.model.AccountLedgerGroup
import com.example.model.AccountLedgerSummaryRow
import com.example.model.AccountingVoucher
import com.example.model.AgeingBucket
import com.example.model.AgeingRow
import com.example.model.AgeingSummary
import com.example.model.BankAccount
import com.example.model.BankAccountSummary
import com.example.model.BankBookEntry
import com.example.model.BankBookReport
import com.example.model.BankTransferType
import com.example.model.Business
import com.example.model.CashBookReport
import com.example.model.CashTransaction
import com.example.model.DashboardSummary
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.Ledger
import com.example.model.LedgerSummary
import com.example.model.OutstandingStatusFilter
import com.example.model.Party
import com.example.model.PartyHistoryEntry
import com.example.model.PartySummary
import com.example.model.PartyType
import com.example.model.PaymentMode
import com.example.model.PaymentReminder
import com.example.model.ReminderDisplayState
import com.example.model.ReminderStatus
import com.example.model.ReminderSummaryItem
import com.example.model.Settlement
import com.example.model.SettlementType
import com.example.model.TransactionType
import com.example.model.TransactionWithBalance
import com.example.model.TypeFilter
import com.example.model.VoucherStatusRow
import com.example.model.VoucherType
import java.util.Calendar

data class DateRangeBounds(
  val startIso: String?,
  val endIso: String?,
  val displayLabel: String,
)

object AccountingCalculator {

  private val chronologicalComparator =
    compareBy<CashTransaction>({ it.dateIso }, { it.sequenceOrder }, { it.id })

  fun resolveDateRange(
    preset: DateFilterPreset,
    customStartIso: String?,
    customEndIso: String?,
    dateFormat: DateFormatOption,
    nowMillis: Long = System.currentTimeMillis(),
  ): DateRangeBounds {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val today = AccountingFormatters.calendarToIso(cal)

    return when (preset) {
      DateFilterPreset.ALL_TIME ->
        DateRangeBounds(null, null, "All Time")

      DateFilterPreset.TODAY ->
        DateRangeBounds(today, today, "Today (${AccountingFormatters.formatIsoDate(today, dateFormat)})")

      DateFilterPreset.YESTERDAY -> {
        val yCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
        val yIso = AccountingFormatters.calendarToIso(yCal)
        DateRangeBounds(yIso, yIso, "Yesterday (${AccountingFormatters.formatIsoDate(yIso, dateFormat)})")
      }

      DateFilterPreset.THIS_WEEK -> {
        val startCal = (cal.clone() as Calendar).apply {
          firstDayOfWeek = Calendar.MONDAY
          set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        if (startCal.timeInMillis > cal.timeInMillis) {
          startCal.add(Calendar.DAY_OF_MONTH, -7)
        }
        val startIso = AccountingFormatters.calendarToIso(startCal)
        DateRangeBounds(
          startIso,
          today,
          "${AccountingFormatters.formatIsoDate(startIso, dateFormat)} – ${AccountingFormatters.formatIsoDate(today, dateFormat)}",
        )
      }

      DateFilterPreset.THIS_MONTH -> {
        val startCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val startIso = AccountingFormatters.calendarToIso(startCal)
        DateRangeBounds(
          startIso,
          today,
          "This Month (${AccountingFormatters.formatIsoDate(startIso, dateFormat)} – ${AccountingFormatters.formatIsoDate(today, dateFormat)})",
        )
      }

      DateFilterPreset.PREVIOUS_MONTH -> {
        val startCal = (cal.clone() as Calendar).apply {
          add(Calendar.MONTH, -1)
          set(Calendar.DAY_OF_MONTH, 1)
        }
        val endCal = (startCal.clone() as Calendar).apply {
          set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        val startIso = AccountingFormatters.calendarToIso(startCal)
        val endIso = AccountingFormatters.calendarToIso(endCal)
        DateRangeBounds(
          startIso,
          endIso,
          "Previous Month (${AccountingFormatters.formatIsoDate(startIso, dateFormat)} – ${AccountingFormatters.formatIsoDate(endIso, dateFormat)})",
        )
      }

      DateFilterPreset.CURRENT_FY -> {
        val fyStart = AccountingFormatters.currentFinancialYearStartIso(nowMillis)
        val fyStartYear = fyStart.substring(0, 4).toInt()
        val fyEnd = "${fyStartYear + 1}-03-31"
        DateRangeBounds(
          fyStart,
          fyEnd,
          "FY $fyStartYear-${fyStartYear + 1}",
        )
      }

      DateFilterPreset.CUSTOM -> {
        val s = customStartIso?.takeIf { it.length == 10 }
        val e = customEndIso?.takeIf { it.length == 10 }
        val (normStart, normEnd) =
          if (s != null && e != null && s > e) e to s else s to e
        val label =
          when {
            normStart != null && normEnd != null ->
              "${AccountingFormatters.formatIsoDate(normStart, dateFormat)} – ${AccountingFormatters.formatIsoDate(normEnd, dateFormat)}"
            normStart != null ->
              "From ${AccountingFormatters.formatIsoDate(normStart, dateFormat)}"
            normEnd != null ->
              "Up to ${AccountingFormatters.formatIsoDate(normEnd, dateFormat)}"
            else -> "Custom Range"
          }
        DateRangeBounds(normStart, normEnd, label)
      }
    }
  }

  /**
   * Physical cash-in-hand signed delta for a transaction.
   */
  fun cashHandDelta(txn: CashTransaction): Long =
    when (txn.resolvedTransferType) {
      BankTransferType.CASH_TO_BANK -> -txn.amountPaise
      BankTransferType.BANK_TO_CASH -> +txn.amountPaise
      BankTransferType.BANK_TO_BANK,
      BankTransferType.BANK_DEPOSIT,
      BankTransferType.BANK_WITHDRAWAL -> 0L
      BankTransferType.NONE -> {
        if (txn.resolvedPaymentMode == PaymentMode.CASH) {
          if (txn.transactionType == TransactionType.CASH_IN) txn.amountPaise else -txn.amountPaise
        } else {
          0L
        }
      }
    }

  /**
   * Consolidated (all bank accounts) or single-account signed delta for a transaction.
   */
  fun bankDelta(txn: CashTransaction, bankAccountIdFilter: String? = null): Long {
    val amt = txn.amountPaise
    return when (txn.resolvedTransferType) {
      BankTransferType.NONE -> {
        if (txn.resolvedPaymentMode != PaymentMode.BANK) 0L
        else if (bankAccountIdFilter == null || txn.bankAccountId == bankAccountIdFilter) {
          if (txn.transactionType == TransactionType.CASH_IN) amt else -amt
        } else {
          0L
        }
      }
      BankTransferType.BANK_DEPOSIT -> {
        val targetId = txn.toBankAccountId ?: txn.bankAccountId
        if (bankAccountIdFilter == null || targetId == bankAccountIdFilter) amt else 0L
      }
      BankTransferType.BANK_WITHDRAWAL -> {
        val srcId = txn.bankAccountId
        if (bankAccountIdFilter == null || srcId == bankAccountIdFilter) -amt else 0L
      }
      BankTransferType.CASH_TO_BANK -> {
        val targetId = txn.toBankAccountId ?: txn.bankAccountId
        if (bankAccountIdFilter == null || targetId == bankAccountIdFilter) amt else 0L
      }
      BankTransferType.BANK_TO_CASH -> {
        val srcId = txn.bankAccountId
        if (bankAccountIdFilter == null || srcId == bankAccountIdFilter) -amt else 0L
      }
      BankTransferType.BANK_TO_BANK -> {
        if (bankAccountIdFilter == null) {
          0L // internal swap leaves consolidated bank total unchanged
        } else {
          var d = 0L
          if (txn.bankAccountId == bankAccountIdFilter) d -= amt
          if (txn.toBankAccountId == bankAccountIdFilter) d += amt
          d
        }
      }
    }
  }

  /**
   * Cash Book report inclusion & signed cash-book impact:
   * - Includes all regular (`NONE`) Cash Book / Sales / Purchase / Expense / Receipt / Payment entries
   * - Includes Cash <-> Bank contra transfers (`CASH_TO_BANK` as Cash Out, `BANK_TO_CASH` as Cash In)
   * - Excludes pure bank-only operations (`BANK_DEPOSIT`, `BANK_WITHDRAWAL`, `BANK_TO_BANK`), which belong in Bank Book
   */
  private fun cashBookFlowDelta(txn: CashTransaction): Long? =
    when (txn.resolvedTransferType) {
      BankTransferType.BANK_DEPOSIT,
      BankTransferType.BANK_WITHDRAWAL,
      BankTransferType.BANK_TO_BANK -> null
      BankTransferType.CASH_TO_BANK -> -txn.amountPaise
      BankTransferType.BANK_TO_CASH -> +txn.amountPaise
      BankTransferType.NONE ->
        if (txn.transactionType == TransactionType.CASH_IN) +txn.amountPaise else -txn.amountPaise
    }

  private fun consolidatedBankOpening(business: Business, bankAccounts: List<BankAccount>): Long =
    business.openingBankBalancePaise + bankAccounts.sumOf { it.openingBalancePaise }

  fun computeDashboardSummary(
    business: Business,
    transactions: List<CashTransaction>,
    parties: List<Party> = emptyList(),
    vouchers: List<AccountingVoucher> = emptyList(),
    settlements: List<Settlement> = emptyList(),
    bankAccounts: List<BankAccount> = emptyList(),
    dateBounds: DateRangeBounds = DateRangeBounds(null, null, "All Time"),
    todayIso: String = AccountingFormatters.todayIso(),
  ): DashboardSummary {
    val sorted = transactions.sortedWith(chronologicalComparator)
    val startIso = dateBounds.startIso
    val endIso = dateBounds.endIso

    var periodOpening = business.openingBalancePaise
    var periodCashIn = 0L
    var periodCashOut = 0L
    var todayIn = 0L
    var todayOut = 0L
    var beforeTodayNet = 0L
    var cashHand = business.openingBalancePaise
    val bankOpening = consolidatedBankOpening(business, bankAccounts)
    var bankBal = bankOpening
    var periodTxnCount = 0

    for (txn in sorted) {
      val amount = txn.amountPaise
      val cashDelta = cashHandDelta(txn)
      val bDelta = bankDelta(txn, null)

      if (endIso == null || txn.dateIso <= endIso) {
        cashHand += cashDelta
        bankBal += bDelta
      }

      val cbDelta = cashBookFlowDelta(txn)
      if (cbDelta != null) {
        if (txn.dateIso == todayIso) {
          if (cbDelta >= 0L) todayIn += cbDelta else todayOut += -cbDelta
        } else if (txn.dateIso < todayIso) {
          beforeTodayNet += cbDelta
        }

        if (startIso != null && txn.dateIso < startIso) {
          periodOpening += cbDelta
        } else if (endIso == null || txn.dateIso <= endIso) {
          periodTxnCount++
          if (cbDelta >= 0L) periodCashIn += cbDelta else periodCashOut += -cbDelta
        }
      }
    }

    val closing = periodOpening + periodCashIn - periodCashOut
    val todayOpening = business.openingBalancePaise + beforeTodayNet
    val todayClosing = todayOpening + todayIn - todayOut

    val allVoucherRows = buildVoucherStatusRows(vouchers, settlements, todayIso)
    val rangedVouchers =
      allVoucherRows.filter { row ->
        (startIso == null || row.voucher.dateIso >= startIso) &&
          (endIso == null || row.voucher.dateIso <= endIso)
      }

    var totalSales = 0L
    var totalPurchases = 0L
    var totalExpenses = 0L
    for (row in rangedVouchers) {
      when (row.voucher.resolvedVoucherType) {
        VoucherType.SALE -> totalSales += row.voucher.totalAmountPaise
        VoucherType.PURCHASE -> totalPurchases += row.voucher.totalAmountPaise
        VoucherType.EXPENSE -> totalExpenses += row.voucher.totalAmountPaise
      }
    }

    var upcomingReceipts = 0L
    var upcomingPayments = 0L
    var overdueReceivables = 0L
    var overduePayables = 0L

    for (row in allVoucherRows) {
      if (row.dueAmountPaise <= 0L) continue
      when (row.voucher.resolvedVoucherType) {
        VoucherType.SALE -> {
          if (row.isOverdue) overdueReceivables += row.dueAmountPaise
          else upcomingReceipts += row.dueAmountPaise
        }
        VoucherType.PURCHASE,
        VoucherType.EXPENSE -> {
          if (row.isOverdue) overduePayables += row.dueAmountPaise
          else upcomingPayments += row.dueAmountPaise
        }
      }
    }

    val debtorSummaries = buildPartySummaries(PartyType.DEBTOR, parties, vouchers, settlements, todayIso)
    val creditorSummaries = buildPartySummaries(PartyType.CREDITOR, parties, vouchers, settlements, todayIso)
    val totalDebtors = debtorSummaries.sumOf { it.outstandingPaise.coerceAtLeast(0L) }
    val totalCreditors = creditorSummaries.sumOf { it.outstandingPaise.coerceAtLeast(0L) }

    val unlinkedExpenseDue =
      allVoucherRows
        .filter { it.voucher.resolvedVoucherType == VoucherType.EXPENSE && it.voucher.partyId.isBlank() }
        .sumOf { it.dueAmountPaise }

    return DashboardSummary(
      openingBalancePaise = periodOpening,
      openingBankBalancePaise = bankOpening,
      totalCashInPaise = periodCashIn,
      totalCashOutPaise = periodCashOut,
      closingBalancePaise = closing,
      cashHandBalancePaise = cashHand,
      bankBalancePaise = bankBal,
      todayCashInPaise = todayIn,
      todayCashOutPaise = todayOut,
      todayClosingBalancePaise = todayClosing,
      totalTransactionCount = periodTxnCount,
      totalSundryDebtorsPaise = totalDebtors,
      totalSundryCreditorsPaise = totalCreditors,
      totalOutstandingReceivablesPaise = totalDebtors,
      totalOutstandingPayablesPaise = totalCreditors + unlinkedExpenseDue,
      totalSalesPaise = totalSales,
      totalPurchasesPaise = totalPurchases,
      totalExpensesPaise = totalExpenses,
      upcomingReceiptsPaise = upcomingReceipts,
      upcomingPaymentsPaise = upcomingPayments,
      overdueReceivablesPaise = overdueReceivables,
      overduePayablesPaise = overduePayables,
      totalOverdueAmountPaise = overdueReceivables + overduePayables,
    )
  }

  fun buildCashBookReport(
    business: Business,
    allTransactions: List<CashTransaction>,
    dateBounds: DateRangeBounds,
    typeFilter: TypeFilter = TypeFilter.ALL,
    searchQuery: String = "",
    ledgerIdFilter: String? = null,
    ledgers: List<Ledger> = emptyList(),
  ): CashBookReport {
    val sortedChronological = allTransactions.sortedWith(chronologicalComparator)
    val startIso = dateBounds.startIso
    val endIso = dateBounds.endIso
    val trimmedQuery = searchQuery.trim().lowercase()

    val baseOpening =
      if (!ledgerIdFilter.isNullOrBlank()) {
        ledgers.firstOrNull { it.id == ledgerIdFilter }?.openingBalancePaise ?: 0L
      } else {
        business.openingBalancePaise
      }

    var runningBalance = baseOpening
    var periodOpening = baseOpening
    var periodIn = 0L
    var periodOut = 0L
    val periodRows = mutableListOf<TransactionWithBalance>()

    for (txn in sortedChronological) {
      val cbDelta = cashBookFlowDelta(txn) ?: continue
      if (!ledgerIdFilter.isNullOrBlank() && txn.ledgerId != ledgerIdFilter) continue

      if (startIso != null && txn.dateIso < startIso) {
        runningBalance += cbDelta
        periodOpening += cbDelta
        continue
      }

      if (endIso != null && txn.dateIso > endIso) {
        continue
      }

      runningBalance += cbDelta

      val effectiveType =
        if (cbDelta >= 0L) TransactionType.CASH_IN else TransactionType.CASH_OUT

      val matchesType =
        when (typeFilter) {
          TypeFilter.ALL -> true
          TypeFilter.CASH_IN -> effectiveType == TransactionType.CASH_IN
          TypeFilter.CASH_OUT -> effectiveType == TransactionType.CASH_OUT
        }

      val matchesSearch =
        trimmedQuery.isEmpty() ||
          txn.ledgerName.lowercase().contains(trimmedQuery) ||
          (txn.narration?.lowercase()?.contains(trimmedQuery) == true) ||
          (txn.referenceNumber?.lowercase()?.contains(trimmedQuery) == true) ||
          (txn.bankAccountName?.lowercase()?.contains(trimmedQuery) == true)

      if (matchesType && matchesSearch) {
        if (cbDelta >= 0L) {
          periodIn += cbDelta
        } else {
          periodOut += -cbDelta
        }
        periodRows += TransactionWithBalance(txn, runningBalance)
      }
    }

    val periodClosing = periodOpening + periodIn - periodOut

    return CashBookReport(
      business = business,
      periodLabel = dateBounds.displayLabel,
      startDateIso = startIso,
      endDateIso = endIso,
      periodOpeningBalancePaise = periodOpening,
      periodCashInPaise = periodIn,
      periodCashOutPaise = periodOut,
      periodClosingBalancePaise = periodClosing,
      rowsDescending = periodRows.asReversed(),
      rowsChronological = periodRows,
    )
  }

  fun buildBankBookReport(
    business: Business,
    bankAccounts: List<BankAccount>,
    allTransactions: List<CashTransaction>,
    dateBounds: DateRangeBounds = DateRangeBounds(null, null, "All Time"),
    selectedBankAccountId: String? = null,
    searchQuery: String = "",
  ): BankBookReport {
    val sorted = allTransactions.sortedWith(chronologicalComparator)
    val startIso = dateBounds.startIso
    val endIso = dateBounds.endIso
    val trimmedQuery = searchQuery.trim().lowercase()

    // Per-account closing summary (up to endIso if set)
    val accountSummaries =
      bankAccounts.map { acct ->
        var dep = 0L
        var wdr = 0L
        var cnt = 0
        for (txn in sorted) {
          if (endIso != null && txn.dateIso > endIso) continue
          val d = bankDelta(txn, acct.id)
          if (d != 0L) {
            cnt++
            if (d > 0L) dep += d else wdr += -d
          }
        }
        BankAccountSummary(
          account = acct,
          totalDepositPaise = dep,
          totalWithdrawalPaise = wdr,
          closingBalancePaise = acct.openingBalancePaise + dep - wdr,
          transactionCount = cnt,
        )
      }

    val selectedAccount =
      selectedBankAccountId?.takeIf { it.isNotBlank() }?.let { id ->
        bankAccounts.firstOrNull { it.id == id }
      }

    val baseOpening =
      selectedAccount?.openingBalancePaise ?: consolidatedBankOpening(business, bankAccounts)

    var runningBalance = baseOpening
    var periodOpening = baseOpening
    var totalDeposit = 0L
    var totalWithdrawal = 0L
    val rows = mutableListOf<BankBookEntry>()

    for (txn in sorted) {
      val bDelta =
        if (selectedAccount != null) {
          bankDelta(txn, selectedAccount.id)
        } else {
          // For consolidated ledger rows, still show BANK_TO_BANK transfers in listing (as Transfer / 0 consolidated net)
          // or compute consolidated net directly for running balance
          bankDelta(txn, null)
        }

      val isBankToBankConsolidated =
        selectedAccount == null && txn.resolvedTransferType == BankTransferType.BANK_TO_BANK

      if (bDelta == 0L && !isBankToBankConsolidated) continue

      if (startIso != null && txn.dateIso < startIso) {
        runningBalance += bDelta
        periodOpening += bDelta
        continue
      }

      if (endIso != null && txn.dateIso > endIso) continue

      runningBalance += bDelta

      val accountLabel =
        when (txn.resolvedTransferType) {
          BankTransferType.BANK_TO_BANK ->
            "${txn.bankAccountName ?: "Bank A"} -> ${txn.toBankAccountName ?: "Bank B"}"
          BankTransferType.CASH_TO_BANK ->
            "Cash -> ${txn.toBankAccountName ?: txn.bankAccountName ?: "Bank"}"
          BankTransferType.BANK_TO_CASH ->
            "${txn.bankAccountName ?: "Bank"} -> Cash"
          else -> txn.bankAccountName?.takeIf { it.isNotBlank() } ?: "Primary Bank"
        }

      val matchesSearch =
        trimmedQuery.isEmpty() ||
          txn.ledgerName.lowercase().contains(trimmedQuery) ||
          accountLabel.lowercase().contains(trimmedQuery) ||
          (txn.narration?.lowercase()?.contains(trimmedQuery) == true) ||
          (txn.referenceNumber?.lowercase()?.contains(trimmedQuery) == true)

      if (matchesSearch) {
        val dep =
          when {
            bDelta > 0L -> bDelta
            isBankToBankConsolidated -> 0L
            else -> 0L
          }
        val wdr =
          when {
            bDelta < 0L -> -bDelta
            else -> 0L
          }
        val directionLabel =
          when (txn.resolvedTransferType) {
            BankTransferType.BANK_DEPOSIT -> "Deposit"
            BankTransferType.BANK_WITHDRAWAL -> "Withdrawal"
            BankTransferType.BANK_TO_BANK ->
              when {
                selectedAccount == null -> "Internal Transfer"
                bDelta > 0L -> "Transfer In"
                else -> "Transfer Out"
              }
            BankTransferType.CASH_TO_BANK -> "Contra (Cash In Bank)"
            BankTransferType.BANK_TO_CASH -> "Contra (Bank to Cash)"
            BankTransferType.NONE ->
              if (bDelta >= 0L) "Bank Receipt" else "Bank Payment"
          }
        totalDeposit += dep
        totalWithdrawal += wdr
        rows +=
          BankBookEntry(
            transaction = txn,
            directionLabel = directionLabel,
            accountLabel = accountLabel,
            depositPaise = dep,
            withdrawalPaise = wdr,
            runningBalancePaise = runningBalance,
          )
      }
    }

    val closing = periodOpening + totalDeposit - totalWithdrawal

    return BankBookReport(
      business = business,
      selectedAccount = selectedAccount,
      periodLabel = dateBounds.displayLabel,
      startDateIso = startIso,
      endDateIso = endIso,
      periodOpeningBalancePaise = periodOpening,
      totalDepositPaise = totalDeposit,
      totalWithdrawalPaise = totalWithdrawal,
      closingBalancePaise = closing,
      accountSummaries = accountSummaries,
      rowsDescending = rows.asReversed(),
      rowsChronological = rows,
    )
  }

  fun buildLedgerSummary(
    businessName: String,
    ledger: Ledger,
    allBusinessTransactions: List<CashTransaction>,
    dateBounds: DateRangeBounds = DateRangeBounds(null, null, "All Time"),
    searchQuery: String = "",
  ): LedgerSummary {
    val ledgerTxns =
      allBusinessTransactions
        .filter { it.ledgerId == ledger.id }
        .sortedWith(chronologicalComparator)

    val startIso = dateBounds.startIso
    val endIso = dateBounds.endIso
    var runningBalance = ledger.openingBalancePaise
    var periodOpening = ledger.openingBalancePaise
    var totalIn = 0L
    var totalOut = 0L
    val rows = mutableListOf<TransactionWithBalance>()
    val trimmedQuery = searchQuery.trim().lowercase()

    for (txn in ledgerTxns) {
      val delta =
        if (txn.transactionType == TransactionType.CASH_IN) txn.amountPaise else -txn.amountPaise

      if (startIso != null && txn.dateIso < startIso) {
        runningBalance += delta
        periodOpening += delta
        continue
      }

      if (endIso != null && txn.dateIso > endIso) {
        continue
      }

      runningBalance += delta

      val matchesSearch =
        trimmedQuery.isEmpty() ||
          (txn.narration?.lowercase()?.contains(trimmedQuery) == true) ||
          (txn.referenceNumber?.lowercase()?.contains(trimmedQuery) == true) ||
          txn.dateIso.contains(trimmedQuery)

      if (matchesSearch) {
        if (txn.transactionType == TransactionType.CASH_IN) {
          totalIn += txn.amountPaise
        } else {
          totalOut += txn.amountPaise
        }
        rows += TransactionWithBalance(txn, runningBalance)
      }
    }

    val closing = periodOpening + totalIn - totalOut

    return LedgerSummary(
      ledger = ledger,
      businessName = businessName,
      periodOpeningBalancePaise = periodOpening,
      totalCashInPaise = totalIn,
      totalCashOutPaise = totalOut,
      closingBalancePaise = closing,
      transactionCount = rows.size,
      rowsDescending = rows.asReversed(),
      rowsChronological = rows,
    )
  }

  fun buildVoucherStatusRows(
    vouchers: List<AccountingVoucher>,
    settlements: List<Settlement>,
    todayIso: String = AccountingFormatters.todayIso(),
  ): List<VoucherStatusRow> {
    val settledByVoucher = settlements
      .filter { !it.voucherId.isNullOrBlank() }
      .groupBy { it.voucherId!! }
      .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

    return vouchers
      .sortedWith(compareByDescending<AccountingVoucher> { it.dateIso }.thenByDescending { it.sequenceOrder })
      .map { v ->
        val extraSettled = settledByVoucher[v.id] ?: 0L
        val totalPaid = (v.initialPaidPaise + extraSettled).coerceAtMost(v.totalAmountPaise)
        val due = (v.totalAmountPaise - totalPaid).coerceAtLeast(0L)
        val dueRef = v.dueDateIso?.takeIf { it.length == 10 } ?: v.dateIso
        val daysPastDue = AccountingFormatters.daysBetweenIso(dueRef, todayIso)
        val isOverdue = due > 0L && dueRef < todayIso
        val ageDays = AccountingFormatters.daysBetweenIso(v.dateIso, todayIso).coerceAtLeast(0)
        val bucket =
          when {
            ageDays <= 30 -> AgeingBucket.BUCKET_0_30
            ageDays <= 60 -> AgeingBucket.BUCKET_31_60
            ageDays <= 90 -> AgeingBucket.BUCKET_61_90
            else -> AgeingBucket.BUCKET_90_PLUS
          }
        VoucherStatusRow(
          voucher = v,
          settledViaAllocationsPaise = extraSettled,
          totalPaidOrReceivedPaise = totalPaid,
          dueAmountPaise = due,
          isOverdue = isOverdue,
          daysPastDue = daysPastDue,
          ageingBucket = bucket,
        )
      }
  }

  fun filterVouchers(
    rows: List<VoucherStatusRow>,
    voucherType: VoucherType? = null,
    partyId: String? = null,
    accountLedgerName: String = "",
    dateBounds: DateRangeBounds = DateRangeBounds(null, null, "All Time"),
    dueDateIso: String? = null,
    statusFilter: OutstandingStatusFilter = OutstandingStatusFilter.ALL,
    searchQuery: String = "",
  ): List<VoucherStatusRow> {
    val q = searchQuery.trim().lowercase()
    val led = accountLedgerName.trim().lowercase()
    return rows.filter { row ->
      val v = row.voucher
      val matchType = voucherType == null || v.resolvedVoucherType == voucherType
      val matchParty = partyId.isNullOrBlank() || v.partyId == partyId
      val matchLedger = led.isEmpty() || v.accountLedgerName.lowercase().contains(led)
      val matchStart = dateBounds.startIso == null || v.dateIso >= dateBounds.startIso
      val matchEnd = dateBounds.endIso == null || v.dateIso <= dateBounds.endIso
      val matchDue = dueDateIso.isNullOrBlank() || v.dueDateIso == dueDateIso
      val matchStatus =
        when (statusFilter) {
          OutstandingStatusFilter.ALL -> true
          OutstandingStatusFilter.OVERDUE -> row.isOverdue
          OutstandingStatusFilter.PENDING -> row.dueAmountPaise > 0L
          OutstandingStatusFilter.FULLY_PAID -> row.dueAmountPaise <= 0L
        }
      val matchQuery =
        q.isEmpty() ||
          v.partyName.lowercase().contains(q) ||
          v.accountLedgerName.lowercase().contains(q) ||
          (v.referenceNo?.lowercase()?.contains(q) == true) ||
          (v.narration?.lowercase()?.contains(q) == true)
      matchType && matchParty && matchLedger && matchStart && matchEnd && matchDue && matchStatus && matchQuery
    }
  }

  fun buildPartySummaries(
    partyType: PartyType,
    parties: List<Party>,
    vouchers: List<AccountingVoucher>,
    settlements: List<Settlement>,
    todayIso: String = AccountingFormatters.todayIso(),
  ): List<PartySummary> {
    val voucherRows = buildVoucherStatusRows(vouchers, settlements, todayIso)
    val matchingParties = parties.filter { it.resolvedPartyType == partyType }.sortedBy { it.nameLower }
    val validVoucherTypes =
      if (partyType == PartyType.DEBTOR) setOf(VoucherType.SALE)
      else setOf(VoucherType.PURCHASE, VoucherType.EXPENSE)
    val targetSettlementType =
      if (partyType == PartyType.DEBTOR) SettlementType.RECEIPT else SettlementType.PAYMENT

    return matchingParties.map { party ->
      val pVouchers = voucherRows.filter { it.voucher.partyId == party.id && it.voucher.resolvedVoucherType in validVoucherTypes }
      val pSettlements = settlements.filter { it.partyId == party.id && it.resolvedType == targetSettlementType }

      val totalVoucherAmount = pVouchers.sumOf { it.voucher.totalAmountPaise }
      val totalVolume = party.openingBalancePaise + totalVoucherAmount
      val totalInitialSettled = pVouchers.sumOf { it.voucher.initialPaidPaise }
      val totalAllocSettled = pSettlements.sumOf { it.amountPaise }
      val totalSettled = totalInitialSettled + totalAllocSettled
      val outstanding = (totalVolume - totalSettled).coerceAtLeast(0L)

      val openVouchers = pVouchers.filter { it.dueAmountPaise > 0L }.sortedBy { it.voucher.dueDateIso ?: it.voucher.dateIso }
      val nearestDue = openVouchers.mapNotNull { it.voucher.dueDateIso?.takeIf { d -> d.length == 10 } }.minOrNull()
      val overdueAmount = openVouchers.filter { it.isOverdue }.sumOf { it.dueAmountPaise }

      data class RawEvent(val dateIso: String, val seq: Long, val particulars: String, val increase: Long, val decrease: Long, val due: String?)
      val events = mutableListOf<RawEvent>()
      if (party.openingBalancePaise > 0L) {
        events += RawEvent("0000-01-01", 0L, "Opening Balance", party.openingBalancePaise, 0L, null)
      }
      for (vr in pVouchers) {
        val v = vr.voucher
        val ref = v.referenceNo?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        events += RawEvent(v.dateIso, v.sequenceOrder, "${v.resolvedVoucherType.label}: ${v.accountLedgerName}$ref", v.totalAmountPaise, 0L, v.dueDateIso)
        if (v.initialPaidPaise > 0L) {
          events += RawEvent(v.dateIso, v.sequenceOrder + 1L, "Paid at entry (${v.resolvedPaymentMode.label})", 0L, v.initialPaidPaise, null)
        }
      }
      for (s in pSettlements) {
        val ref = s.voucherRefNo?.takeIf { it.isNotBlank() }?.let { " against $it" }.orEmpty()
        events += RawEvent(s.dateIso, s.sequenceOrder, "${s.resolvedType.label} (${s.resolvedPaymentMode.label})$ref", 0L, s.amountPaise, null)
      }

      val history = mutableListOf<PartyHistoryEntry>()
      var running = 0L
      for (ev in events.sortedWith(compareBy({ it.dateIso }, { it.seq }))) {
        running += ev.increase - ev.decrease
        history +=
          PartyHistoryEntry(
            dateIso = if (ev.dateIso == "0000-01-01") "Opening" else ev.dateIso,
            particulars = ev.particulars,
            debitPaise = if (partyType == PartyType.DEBTOR) ev.increase else ev.decrease,
            creditPaise = if (partyType == PartyType.DEBTOR) ev.decrease else ev.increase,
            runningBalancePaise = running,
            dueDateIso = ev.due,
          )
      }

      PartySummary(
        party = party,
        totalVolumePaise = totalVolume,
        totalSettledPaise = totalSettled,
        outstandingPaise = outstanding,
        nearestDueDateIso = nearestDue,
        isOverdue = overdueAmount > 0L,
        overdueAmountPaise = overdueAmount,
        openVouchers = openVouchers,
        historyChronological = history,
      )
    }
  }

  fun buildAccountLedgerSummary(
    group: AccountLedgerGroup,
    vouchers: List<AccountingVoucher>,
    settlements: List<Settlement>,
    dateBounds: DateRangeBounds = DateRangeBounds(null, null, "All Time"),
    todayIso: String = AccountingFormatters.todayIso(),
  ): List<AccountLedgerSummaryRow> {
    val targetVoucherType =
      when (group) {
        AccountLedgerGroup.SALES -> VoucherType.SALE
        AccountLedgerGroup.PURCHASE -> VoucherType.PURCHASE
        AccountLedgerGroup.EXPENSE -> VoucherType.EXPENSE
      }
    val filtered =
      filterVouchers(
        rows = buildVoucherStatusRows(vouchers, settlements, todayIso),
        voucherType = targetVoucherType,
        dateBounds = dateBounds,
      )

    return filtered
      .groupBy { it.voucher.accountLedgerId.ifBlank { it.voucher.accountLedgerName.lowercase() } }
      .values
      .map { list ->
        val first = list.first().voucher
        AccountLedgerSummaryRow(
          ledgerId = first.accountLedgerId,
          ledgerName = first.accountLedgerName,
          group = group,
          entryCount = list.size,
          totalAmountPaise = list.sumOf { it.voucher.totalAmountPaise },
          paidOrReceivedPaise = list.sumOf { it.totalPaidOrReceivedPaise },
          dueAmountPaise = list.sumOf { it.dueAmountPaise },
        )
      }
      .sortedByDescending { it.totalAmountPaise }
  }

  fun buildAgeingReport(
    partyType: PartyType,
    vouchers: List<AccountingVoucher>,
    settlements: List<Settlement>,
    todayIso: String = AccountingFormatters.todayIso(),
  ): AgeingSummary {
    val targetTypes =
      if (partyType == PartyType.DEBTOR) setOf(VoucherType.SALE)
      else setOf(VoucherType.PURCHASE, VoucherType.EXPENSE)

    val rows =
      buildVoucherStatusRows(vouchers, settlements, todayIso)
        .filter { it.voucher.resolvedVoucherType in targetTypes && it.dueAmountPaise > 0L }

    var b0 = 0L
    var b31 = 0L
    var b61 = 0L
    var b90 = 0L
    val ageingRows = mutableListOf<AgeingRow>()

    for (r in rows) {
      val v = r.voucher
      when (r.ageingBucket) {
        AgeingBucket.BUCKET_0_30 -> b0 += r.dueAmountPaise
        AgeingBucket.BUCKET_31_60 -> b31 += r.dueAmountPaise
        AgeingBucket.BUCKET_61_90 -> b61 += r.dueAmountPaise
        AgeingBucket.BUCKET_90_PLUS -> b90 += r.dueAmountPaise
      }
      ageingRows +=
        AgeingRow(
          partyName = v.partyName.ifBlank { v.accountLedgerName },
          voucherRef = v.referenceNo?.ifBlank { v.accountLedgerName } ?: v.accountLedgerName,
          dateIso = v.dateIso,
          dueDateIso = v.dueDateIso?.ifBlank { v.dateIso } ?: v.dateIso,
          totalAmountPaise = v.totalAmountPaise,
          pendingAmountPaise = r.dueAmountPaise,
          daysOverdue = r.daysPastDue.coerceAtLeast(0),
          bucket = r.ageingBucket,
        )
    }

    return AgeingSummary(
      bucket0To30Paise = b0,
      bucket31To60Paise = b31,
      bucket61To90Paise = b61,
      bucketAbove90Paise = b90,
      rows = ageingRows.sortedByDescending { it.daysOverdue },
    )
  }

  fun classifyReminders(
    reminders: List<PaymentReminder>,
    todayIso: String = AccountingFormatters.todayIso(),
  ): List<ReminderSummaryItem> {
    return reminders
      .sortedWith(compareBy<PaymentReminder> { it.status == ReminderStatus.COMPLETED.wireValue }.thenBy { it.dueDateIso }.thenBy { it.reminderTime })
      .map { rem ->
        val state =
          when {
            rem.resolvedStatus == ReminderStatus.COMPLETED -> ReminderDisplayState.COMPLETED
            rem.dueDateIso < todayIso -> ReminderDisplayState.OVERDUE
            rem.dueDateIso == todayIso -> ReminderDisplayState.DUE_TODAY
            else -> ReminderDisplayState.UPCOMING
          }
        ReminderSummaryItem(rem, state)
      }
  }
}

data class DoubleEntryBuildResult(
  val totalAmountPaise: Long,
  val summary: String,
  val linesText: String,
)

object DoubleEntryBuilder {
  fun forManualCashBook(
    type: TransactionType,
    paymentMode: PaymentMode,
    ledgerName: String,
    amountPaise: Long,
    narration: String?,
    bankAccountName: String? = null,
  ): DoubleEntryBuildResult {
    val cashOrBank =
      if (paymentMode == PaymentMode.BANK) {
        bankAccountName?.takeIf { it.isNotBlank() } ?: "Bank Account"
      } else {
        "Cash Account"
      }
    val amt = AccountingFormatters.formatPlainDecimal(amountPaise)
    val lines =
      if (type == TransactionType.CASH_IN) {
        "Dr $cashOrBank $amt | Cr $ledgerName $amt"
      } else {
        "Dr $ledgerName $amt | Cr $cashOrBank $amt"
      }
    val summary = "${type.label} (${paymentMode.label}) - $ledgerName${narration?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""}".take(200)
    return DoubleEntryBuildResult(amountPaise, summary, lines.take(1200))
  }

  fun forBankOperation(
    transferType: BankTransferType,
    sourceAccountName: String,
    targetAccountName: String?,
    ledgerOrCounterparty: String,
    amountPaise: Long,
    narration: String?,
  ): DoubleEntryBuildResult {
    val amt = AccountingFormatters.formatPlainDecimal(amountPaise)
    val lines =
      when (transferType) {
        BankTransferType.BANK_DEPOSIT ->
          "Dr ${targetAccountName ?: sourceAccountName} $amt | Cr $ledgerOrCounterparty $amt"
        BankTransferType.BANK_WITHDRAWAL ->
          "Dr $ledgerOrCounterparty $amt | Cr $sourceAccountName $amt"
        BankTransferType.BANK_TO_BANK ->
          "Dr ${targetAccountName ?: "Destination Bank"} $amt | Cr $sourceAccountName $amt"
        BankTransferType.CASH_TO_BANK ->
          "Dr ${targetAccountName ?: sourceAccountName} $amt | Cr Cash in Hand $amt"
        BankTransferType.BANK_TO_CASH ->
          "Dr Cash in Hand $amt | Cr $sourceAccountName $amt"
        BankTransferType.NONE ->
          "Dr $sourceAccountName $amt | Cr $ledgerOrCounterparty $amt"
      }
    val suffix = narration?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    val summary = "${transferType.label}: $sourceAccountName${targetAccountName?.let { " -> $it" } ?: ""}$suffix".take(200)
    return DoubleEntryBuildResult(amountPaise, summary, lines.take(1200))
  }

  fun forVoucher(
    voucherType: VoucherType,
    partyName: String,
    accountLedgerName: String,
    totalAmountPaise: Long,
    initialPaidPaise: Long,
    paymentMode: PaymentMode,
    refNo: String?,
    bankAccountName: String? = null,
  ): DoubleEntryBuildResult {
    val cashOrBank =
      if (paymentMode == PaymentMode.BANK) {
        bankAccountName?.takeIf { it.isNotBlank() } ?: "Bank Account"
      } else {
        "Cash Account"
      }
    val duePaise = (totalAmountPaise - initialPaidPaise).coerceAtLeast(0L)
    val totalStr = AccountingFormatters.formatPlainDecimal(totalAmountPaise)
    val paidStr = AccountingFormatters.formatPlainDecimal(initialPaidPaise)
    val dueStr = AccountingFormatters.formatPlainDecimal(duePaise)
    val partyLabel = partyName.ifBlank { "Sundry Party" }
    val refSuffix = refNo?.takeIf { it.isNotBlank() }?.let { " #$it" }.orEmpty()

    val lines =
      when (voucherType) {
        VoucherType.SALE -> buildList {
          if (initialPaidPaise > 0L) add("Dr $cashOrBank $paidStr")
          if (duePaise > 0L) add("Dr Sundry Debtor ($partyLabel) $dueStr")
          add("Cr $accountLedgerName $totalStr")
        }.joinToString(" | ")

        VoucherType.PURCHASE, VoucherType.EXPENSE -> buildList {
          add("Dr $accountLedgerName $totalStr")
          if (initialPaidPaise > 0L) add("Cr $cashOrBank $paidStr")
          if (duePaise > 0L) add("Cr Sundry Creditor ($partyLabel) $dueStr")
        }.joinToString(" | ")
      }

    val summary = "${voucherType.label}$refSuffix - $accountLedgerName${if (partyName.isNotBlank()) " ($partyName)" else ""}".take(200)
    return DoubleEntryBuildResult(totalAmountPaise, summary, lines.take(1200))
  }

  fun forSettlement(
    settlementType: SettlementType,
    partyName: String,
    amountPaise: Long,
    paymentMode: PaymentMode,
    refNo: String?,
    bankAccountName: String? = null,
  ): DoubleEntryBuildResult {
    val cashOrBank =
      if (paymentMode == PaymentMode.BANK) {
        bankAccountName?.takeIf { it.isNotBlank() } ?: "Bank Account"
      } else {
        "Cash Account"
      }
    val amtStr = AccountingFormatters.formatPlainDecimal(amountPaise)
    val refSuffix = refNo?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    val lines =
      if (settlementType == SettlementType.RECEIPT) {
        "Dr $cashOrBank $amtStr | Cr Sundry Debtor ($partyName) $amtStr"
      } else {
        "Dr Sundry Creditor ($partyName) $amtStr | Cr $cashOrBank $amtStr"
      }
    val summary = "${settlementType.label} - $partyName$refSuffix".take(200)
    return DoubleEntryBuildResult(amountPaise, summary, lines.take(1200))
  }
}
