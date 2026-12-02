package com.example.domain

import com.example.export.TabularExportCell
import com.example.export.TabularExportColumn
import com.example.export.TabularReportSpec
import com.example.export.TabularSummaryCard
import com.example.model.AccountLedgerGroup
import com.example.model.AccountLedgerSummaryRow
import com.example.model.AccountingVoucher
import com.example.model.BankAccount
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.DateFormatOption
import com.example.model.Ledger
import com.example.model.Party
import com.example.model.PartySummary
import com.example.model.PartyType
import com.example.model.Settlement
import com.example.model.SettlementType
import com.example.model.VoucherStatusRow
import com.example.model.VoucherType

enum class ExportReportType(
  val title: String,
  val fileSuffix: String,
  val description: String,
) {
  BANK_BOOK(
    "Bank Book Statement",
    "Bank_Book",
    "All Bank deposits, withdrawals & contra transfers with Opening & Closing Balance",
  ),
  SUNDRY_DEBTORS(
    "Sundry Debtors Report",
    "Sundry_Debtors",
    "Customer-wise Total Sales, Amount Received & Balance Due",
  ),
  SUNDRY_CREDITORS(
    "Sundry Creditors Report",
    "Sundry_Creditors",
    "Supplier-wise Total Purchases, Amount Paid & Balance Payable",
  ),
  SALES_ACCOUNT(
    "Sales Account Report",
    "Sales_Account",
    "All Cash & Credit Sales invoices with Received & Due amounts",
  ),
  PURCHASE_ACCOUNT(
    "Purchase Account Report",
    "Purchase_Account",
    "All Cash & Credit Purchase bills with Paid & Due amounts",
  ),
  EXPENSES_ACCOUNT(
    "Expenses Account Report",
    "Expenses_Account",
    "All Cash & Credit Expenses across Expense Ledgers",
  ),
  SERVICE_WISE_SALES(
    "Service-Wise Sales Report",
    "Service_Wise_Sales",
    "Sales totals, received & pending grouped by Service Ledger",
  ),
  PURCHASE_LEDGER_WISE(
    "Purchase Ledger-Wise Summary",
    "Purchase_Ledger_Summary",
    "Purchases grouped by Purchase Ledger with Paid & Pending Due",
  ),
  EXPENSE_LEDGER_WISE(
    "Expense Ledger-Wise Summary",
    "Expense_Ledger_Summary",
    "Expenses grouped by Expense Ledger with Paid & Pending Due",
  ),
  ALL_LEDGER_STATEMENTS(
    "All Ledger Accounts Summary",
    "All_Ledger_Summary",
    "All Cash Book Ledgers with Opening, Debit, Credit & Closing Balances",
  ),
  CUSTOMER_WISE_LEDGER(
    "Customer-Wise Ledger",
    "Customer_Ledger",
    "Customer statement with Debit, Credit & Running Balance",
  ),
  SUPPLIER_WISE_LEDGER(
    "Supplier-Wise Ledger",
    "Supplier_Ledger",
    "Supplier statement with Debit, Credit & Running Balance",
  ),
  OUTSTANDING_RECEIVABLES(
    "Outstanding Receivables",
    "Outstanding_Receivables",
    "Pending customer invoices with Days Overdue & Ageing Bucket",
  ),
  OUTSTANDING_PAYABLES(
    "Outstanding Payables",
    "Outstanding_Payables",
    "Pending supplier & expense bills with Days Overdue & Ageing",
  ),
  PAYMENT_HISTORY(
    "Payment History Report",
    "Payment_History",
    "All Cash & Bank payments made to Creditors / Suppliers",
  ),
  RECEIPT_HISTORY(
    "Receipt History Report",
    "Receipt_History",
    "All Cash & Bank receipts collected from Debtors / Customers",
  ),
}

object ReportSpecBuilder {

  fun buildSpec(
    type: ExportReportType,
    business: Business,
    parties: List<Party>,
    vouchers: List<AccountingVoucher>,
    settlements: List<Settlement>,
    dateBounds: DateRangeBounds,
    dateFormat: DateFormatOption,
    selectedPartyId: String? = null,
    bankAccounts: List<BankAccount> = emptyList(),
    transactions: List<CashTransaction> = emptyList(),
    ledgers: List<Ledger> = emptyList(),
    selectedBankAccountId: String? = null,
    todayIso: String = AccountingFormatters.todayIso(),
  ): TabularReportSpec {
    val todayDisplay = AccountingFormatters.formatIsoDate(todayIso, dateFormat)
    val period = dateBounds.displayLabel
    val voucherRows = AccountingCalculator.buildVoucherStatusRows(vouchers, settlements, todayIso)

    return when (type) {
      ExportReportType.BANK_BOOK -> {
        val bankReport =
          AccountingCalculator.buildBankBookReport(
            business = business,
            bankAccounts = bankAccounts,
            allTransactions = transactions,
            dateBounds = dateBounds,
            selectedBankAccountId = selectedBankAccountId,
          )
        val acctSuffix = bankReport.selectedAccount?.let { " — ${it.accountName}" } ?: " (Consolidated)"
        TabularReportSpec(
          businessName = business.name,
          reportTitle = "${type.title}$acctSuffix",
          periodLabel = period,
          reportDateLabel = todayDisplay,
          summaryCards = listOf(
            TabularSummaryCard("Opening Balance", bankReport.periodOpeningBalancePaise, 0),
            TabularSummaryCard("Total Deposits", bankReport.totalDepositPaise, 1),
            TabularSummaryCard("Total Withdrawals", bankReport.totalWithdrawalPaise, 2),
            TabularSummaryCard("Closing Balance", bankReport.closingBalancePaise, 0),
          ),
          columns = listOf(
            TabularExportColumn("Date", 12),
            TabularExportColumn("Account / Route", 22),
            TabularExportColumn("Type", 18),
            TabularExportColumn("Ledger / Narration", 24),
            TabularExportColumn("Deposit (Dr)", 15, rightAligned = true),
            TabularExportColumn("Withdrawal (Cr)", 15, rightAligned = true),
            TabularExportColumn("Balance", 16, rightAligned = true),
          ),
          rows = bankReport.rowsChronological.map { r ->
            val t = r.transaction
            val desc = buildString {
              append(t.ledgerName)
              t.referenceNumber?.takeIf { it.isNotBlank() }?.let { append(" [Ref: $it]") }
              t.narration?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
            }
            listOf(
              TabularExportCell.Text(AccountingFormatters.formatIsoDate(t.dateIso, dateFormat)),
              TabularExportCell.Text(r.accountLabel, bold = true),
              TabularExportCell.Text(r.directionLabel),
              TabularExportCell.Text(desc),
              if (r.depositPaise > 0L) TabularExportCell.Money(r.depositPaise, tone = 1) else TabularExportCell.Text("—"),
              if (r.withdrawalPaise > 0L) TabularExportCell.Money(r.withdrawalPaise, tone = 2) else TabularExportCell.Text("—"),
              TabularExportCell.Money(r.runningBalancePaise, bold = true),
            )
          },
          totalsRow = listOf(
            TabularExportCell.Text("TOTAL", bold = true),
            TabularExportCell.Text("${bankReport.rowsChronological.size} entries", bold = true),
            TabularExportCell.Text("Opening: ${AccountingFormatters.paiseToDouble(bankReport.periodOpeningBalancePaise)}"),
            TabularExportCell.Text(""),
            TabularExportCell.Money(bankReport.totalDepositPaise, tone = 1, bold = true),
            TabularExportCell.Money(bankReport.totalWithdrawalPaise, tone = 2, bold = true),
            TabularExportCell.Money(bankReport.closingBalancePaise, bold = true),
          ),
        )
      }

      ExportReportType.SUNDRY_DEBTORS -> {
        val summaries = AccountingCalculator.buildPartySummaries(PartyType.DEBTOR, parties, vouchers, settlements, todayIso)
        buildPartyRegisterSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyLabel = "Customer Name",
          volumeLabel = "Total Sales",
          settledLabel = "Amount Received",
          balanceLabel = "Balance Due",
          summaries = summaries,
          dateFormat = dateFormat,
          isDebtor = true,
        )
      }

      ExportReportType.SUNDRY_CREDITORS -> {
        val summaries = AccountingCalculator.buildPartySummaries(PartyType.CREDITOR, parties, vouchers, settlements, todayIso)
        buildPartyRegisterSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyLabel = "Supplier Name",
          volumeLabel = "Total Purchases",
          settledLabel = "Amount Paid",
          balanceLabel = "Balance Payable",
          summaries = summaries,
          dateFormat = dateFormat,
          isDebtor = false,
        )
      }

      ExportReportType.SALES_ACCOUNT -> {
        val filtered = AccountingCalculator.filterVouchers(voucherRows, voucherType = VoucherType.SALE, dateBounds = dateBounds)
        buildVoucherAccountSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Customer",
          ledgerHeader = "Sales / Service",
          refHeader = "Invoice No.",
          settledHeader = "Received",
          rows = filtered,
          dateFormat = dateFormat,
          positiveTone = true,
        )
      }

      ExportReportType.PURCHASE_ACCOUNT -> {
        val filtered = AccountingCalculator.filterVouchers(voucherRows, voucherType = VoucherType.PURCHASE, dateBounds = dateBounds)
        buildVoucherAccountSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Supplier",
          ledgerHeader = "Purchase Ledger",
          refHeader = "Bill No.",
          settledHeader = "Paid",
          rows = filtered,
          dateFormat = dateFormat,
          positiveTone = false,
        )
      }

      ExportReportType.EXPENSES_ACCOUNT -> {
        val filtered = AccountingCalculator.filterVouchers(voucherRows, voucherType = VoucherType.EXPENSE, dateBounds = dateBounds)
        buildVoucherAccountSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Paid To / Party",
          ledgerHeader = "Expense Ledger",
          refHeader = "Ref No.",
          settledHeader = "Paid",
          rows = filtered,
          dateFormat = dateFormat,
          positiveTone = false,
        )
      }

      ExportReportType.SERVICE_WISE_SALES ->
        buildGroupedAccountSummarySpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          ledgerHeader = "Sales / Service Ledger",
          totalHeader = "Total Sales",
          settledHeader = "Received",
          ledgerRows = AccountingCalculator.buildAccountLedgerSummary(AccountLedgerGroup.SALES, vouchers, settlements, dateBounds, todayIso),
          positiveTotal = true,
        )

      ExportReportType.PURCHASE_LEDGER_WISE ->
        buildGroupedAccountSummarySpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          ledgerHeader = "Purchase Ledger",
          totalHeader = "Total Purchases",
          settledHeader = "Paid",
          ledgerRows = AccountingCalculator.buildAccountLedgerSummary(AccountLedgerGroup.PURCHASE, vouchers, settlements, dateBounds, todayIso),
          positiveTotal = false,
        )

      ExportReportType.EXPENSE_LEDGER_WISE ->
        buildGroupedAccountSummarySpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          ledgerHeader = "Expense Ledger",
          totalHeader = "Total Expenses",
          settledHeader = "Paid",
          ledgerRows = AccountingCalculator.buildAccountLedgerSummary(AccountLedgerGroup.EXPENSE, vouchers, settlements, dateBounds, todayIso),
          positiveTotal = false,
        )

      ExportReportType.ALL_LEDGER_STATEMENTS -> {
        val summaries =
          ledgers.map { l ->
            AccountingCalculator.buildLedgerSummary(business.name, l, transactions, dateBounds)
          }
        val totOpen = summaries.sumOf { it.periodOpeningBalancePaise }
        val totIn = summaries.sumOf { it.totalCashInPaise }
        val totOut = summaries.sumOf { it.totalCashOutPaise }
        val totClose = summaries.sumOf { it.closingBalancePaise }
        TabularReportSpec(
          businessName = business.name,
          reportTitle = type.title,
          periodLabel = period,
          reportDateLabel = todayDisplay,
          summaryCards = listOf(
            TabularSummaryCard("Opening Total", totOpen, 0),
            TabularSummaryCard("Total Cash In (Cr)", totIn, 1),
            TabularSummaryCard("Total Cash Out (Dr)", totOut, 2),
            TabularSummaryCard("Closing Total", totClose, 0),
          ),
          columns = listOf(
            TabularExportColumn("Ledger Name", 24),
            TabularExportColumn("Category", 16),
            TabularExportColumn("Entries", 9, rightAligned = true),
            TabularExportColumn("Opening", 15, rightAligned = true),
            TabularExportColumn("Total Cash In", 15, rightAligned = true),
            TabularExportColumn("Total Cash Out", 15, rightAligned = true),
            TabularExportColumn("Closing", 16, rightAligned = true),
          ),
          rows = summaries.map { s ->
            listOf(
              TabularExportCell.Text(s.ledger.name, bold = true),
              TabularExportCell.Text(s.ledger.resolvedCategory.label),
              TabularExportCell.Text(s.transactionCount.toString()),
              TabularExportCell.Money(s.periodOpeningBalancePaise),
              TabularExportCell.Money(s.totalCashInPaise, tone = 1),
              TabularExportCell.Money(s.totalCashOutPaise, tone = 2),
              TabularExportCell.Money(s.closingBalancePaise, bold = true),
            )
          },
          totalsRow = listOf(
            TabularExportCell.Text("TOTAL (${summaries.size})", bold = true),
            TabularExportCell.Text(""),
            TabularExportCell.Text(summaries.sumOf { it.transactionCount }.toString(), bold = true),
            TabularExportCell.Money(totOpen, bold = true),
            TabularExportCell.Money(totIn, tone = 1, bold = true),
            TabularExportCell.Money(totOut, tone = 2, bold = true),
            TabularExportCell.Money(totClose, bold = true),
          ),
        )
      }

      ExportReportType.CUSTOMER_WISE_LEDGER -> {
        val summaries = AccountingCalculator.buildPartySummaries(PartyType.DEBTOR, parties, vouchers, settlements, todayIso)
        val picked = summaries.firstOrNull { it.party.id == selectedPartyId } ?: summaries.firstOrNull()
        buildSinglePartyLedgerSpec(
          businessName = business.name,
          title = picked?.let { "Customer Ledger — ${it.party.name}" } ?: type.title,
          period = period,
          reportDate = todayDisplay,
          summary = picked,
          dateFormat = dateFormat,
          isDebtor = true,
        )
      }

      ExportReportType.SUPPLIER_WISE_LEDGER -> {
        val summaries = AccountingCalculator.buildPartySummaries(PartyType.CREDITOR, parties, vouchers, settlements, todayIso)
        val picked = summaries.firstOrNull { it.party.id == selectedPartyId } ?: summaries.firstOrNull()
        buildSinglePartyLedgerSpec(
          businessName = business.name,
          title = picked?.let { "Supplier Ledger — ${it.party.name}" } ?: type.title,
          period = period,
          reportDate = todayDisplay,
          summary = picked,
          dateFormat = dateFormat,
          isDebtor = false,
        )
      }

      ExportReportType.OUTSTANDING_RECEIVABLES -> {
        val ageing = AccountingCalculator.buildAgeingReport(PartyType.DEBTOR, vouchers, settlements, todayIso)
        buildAgeingReportSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Customer",
          ageing = ageing,
          dateFormat = dateFormat,
        )
      }

      ExportReportType.OUTSTANDING_PAYABLES -> {
        val ageing = AccountingCalculator.buildAgeingReport(PartyType.CREDITOR, vouchers, settlements, todayIso)
        buildAgeingReportSpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Supplier / Payee",
          ageing = ageing,
          dateFormat = dateFormat,
        )
      }

      ExportReportType.PAYMENT_HISTORY -> {
        val list =
          settlements
            .filter {
              it.resolvedType == SettlementType.PAYMENT &&
                (dateBounds.startIso == null || it.dateIso >= dateBounds.startIso) &&
                (dateBounds.endIso == null || it.dateIso <= dateBounds.endIso)
            }
            .sortedWith(compareByDescending<Settlement> { it.dateIso }.thenByDescending { it.sequenceOrder })
        buildSettlementHistorySpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Supplier / Party",
          amountHeader = "Amount Paid",
          items = list,
          dateFormat = dateFormat,
          isReceipt = false,
        )
      }

      ExportReportType.RECEIPT_HISTORY -> {
        val list =
          settlements
            .filter {
              it.resolvedType == SettlementType.RECEIPT &&
                (dateBounds.startIso == null || it.dateIso >= dateBounds.startIso) &&
                (dateBounds.endIso == null || it.dateIso <= dateBounds.endIso)
            }
            .sortedWith(compareByDescending<Settlement> { it.dateIso }.thenByDescending { it.sequenceOrder })
        buildSettlementHistorySpec(
          businessName = business.name,
          title = type.title,
          period = period,
          reportDate = todayDisplay,
          partyHeader = "Customer / Party",
          amountHeader = "Amount Received",
          items = list,
          dateFormat = dateFormat,
          isReceipt = true,
        )
      }
    }
  }

  private fun buildGroupedAccountSummarySpec(
    businessName: String,
    title: String,
    period: String,
    reportDate: String,
    ledgerHeader: String,
    totalHeader: String,
    settledHeader: String,
    ledgerRows: List<AccountLedgerSummaryRow>,
    positiveTotal: Boolean,
  ): TabularReportSpec {
    val total = ledgerRows.sumOf { it.totalAmountPaise }
    val settled = ledgerRows.sumOf { it.paidOrReceivedPaise }
    val due = ledgerRows.sumOf { it.dueAmountPaise }
    return TabularReportSpec(
      businessName = businessName,
      reportTitle = title,
      periodLabel = period,
      reportDateLabel = reportDate,
      summaryCards = listOf(
        TabularSummaryCard(totalHeader, total, if (positiveTotal) 1 else 2),
        TabularSummaryCard(settledHeader, settled, 1),
        TabularSummaryCard("Pending Due", due, if (due > 0L) 2 else 0),
      ),
      columns = listOf(
        TabularExportColumn(ledgerHeader, 32),
        TabularExportColumn("Entries", 10, rightAligned = true),
        TabularExportColumn(totalHeader, 16, rightAligned = true),
        TabularExportColumn(settledHeader, 16, rightAligned = true),
        TabularExportColumn("Balance Due", 16, rightAligned = true),
      ),
      rows = ledgerRows.map { r ->
        listOf(
          TabularExportCell.Text(r.ledgerName, bold = true),
          TabularExportCell.Text(r.entryCount.toString()),
          TabularExportCell.Money(r.totalAmountPaise, tone = 0),
          TabularExportCell.Money(r.paidOrReceivedPaise, tone = 1),
          TabularExportCell.Money(r.dueAmountPaise, tone = if (r.dueAmountPaise > 0L) 2 else 0, bold = true),
        )
      },
      totalsRow = listOf(
        TabularExportCell.Text("TOTAL", bold = true),
        TabularExportCell.Text(ledgerRows.sumOf { it.entryCount }.toString(), bold = true),
        TabularExportCell.Money(total, bold = true),
        TabularExportCell.Money(settled, tone = 1, bold = true),
        TabularExportCell.Money(due, tone = if (due > 0L) 2 else 0, bold = true),
      ),
    )
  }

  private fun buildPartyRegisterSpec(
    businessName: String,
    title: String,
    period: String,
    reportDate: String,
    partyLabel: String,
    volumeLabel: String,
    settledLabel: String,
    balanceLabel: String,
    summaries: List<PartySummary>,
    dateFormat: DateFormatOption,
    isDebtor: Boolean,
  ): TabularReportSpec {
    val totVol = summaries.sumOf { it.totalVolumePaise }
    val totSet = summaries.sumOf { it.totalSettledPaise }
    val totBal = summaries.sumOf { it.outstandingPaise }
    return TabularReportSpec(
      businessName = businessName,
      reportTitle = title,
      periodLabel = period,
      reportDateLabel = reportDate,
      summaryCards = listOf(
        TabularSummaryCard(volumeLabel, totVol, 0),
        TabularSummaryCard(settledLabel, totSet, 1),
        TabularSummaryCard(balanceLabel, totBal, if (totBal > 0L) 2 else 0),
      ),
      columns = listOf(
        TabularExportColumn(partyLabel, 26),
        TabularExportColumn(volumeLabel, 16, rightAligned = true),
        TabularExportColumn(settledLabel, 16, rightAligned = true),
        TabularExportColumn(balanceLabel, 16, rightAligned = true),
        TabularExportColumn("Nearest Due Date", 16),
      ),
      rows = summaries.map { s ->
        listOf(
          TabularExportCell.Text(s.party.name, bold = true),
          TabularExportCell.Money(s.totalVolumePaise, tone = 0),
          TabularExportCell.Money(s.totalSettledPaise, tone = 1),
          TabularExportCell.Money(s.outstandingPaise, tone = if (s.outstandingPaise > 0L) 2 else 0, bold = true),
          TabularExportCell.Text(
            s.nearestDueDateIso?.let { AccountingFormatters.formatIsoDate(it, dateFormat) }
              ?: if (s.outstandingPaise == 0L) "Settled" else "—"
          ),
        )
      },
      totalsRow = listOf(
        TabularExportCell.Text("TOTAL (${summaries.size})", bold = true),
        TabularExportCell.Money(totVol, bold = true),
        TabularExportCell.Money(totSet, tone = 1, bold = true),
        TabularExportCell.Money(totBal, tone = if (isDebtor) 1 else 2, bold = true),
        TabularExportCell.Text(""),
      ),
    )
  }

  private fun buildVoucherAccountSpec(
    businessName: String,
    title: String,
    period: String,
    reportDate: String,
    partyHeader: String,
    ledgerHeader: String,
    refHeader: String,
    settledHeader: String,
    rows: List<VoucherStatusRow>,
    dateFormat: DateFormatOption,
    positiveTone: Boolean,
  ): TabularReportSpec {
    val totAmt = rows.sumOf { it.voucher.totalAmountPaise }
    val totSettled = rows.sumOf { it.totalPaidOrReceivedPaise }
    val totDue = rows.sumOf { it.dueAmountPaise }
    return TabularReportSpec(
      businessName = businessName,
      reportTitle = title,
      periodLabel = period,
      reportDateLabel = reportDate,
      summaryCards = listOf(
        TabularSummaryCard("Total Amount", totAmt, if (positiveTone) 1 else 2),
        TabularSummaryCard("Total $settledHeader", totSettled, 1),
        TabularSummaryCard("Pending Due", totDue, if (totDue > 0L) 2 else 0),
      ),
      columns = listOf(
        TabularExportColumn("Date", 13),
        TabularExportColumn(refHeader, 14),
        TabularExportColumn(partyHeader, 20),
        TabularExportColumn(ledgerHeader, 22),
        TabularExportColumn("Total", 14, rightAligned = true),
        TabularExportColumn(settledHeader, 14, rightAligned = true),
        TabularExportColumn("Due", 14, rightAligned = true),
        TabularExportColumn("Status", 12),
      ),
      rows = rows.map { r ->
        val v = r.voucher
        val status = when {
          r.dueAmountPaise <= 0L -> "Paid"
          r.isOverdue -> "Overdue"
          else -> "Pending"
        }
        listOf(
          TabularExportCell.Text(AccountingFormatters.formatIsoDate(v.dateIso, dateFormat)),
          TabularExportCell.Text(v.referenceNo?.ifBlank { "—" } ?: "—"),
          TabularExportCell.Text(v.partyName.ifBlank { "Cash / Direct" }),
          TabularExportCell.Text(v.accountLedgerName, bold = true),
          TabularExportCell.Money(v.totalAmountPaise),
          TabularExportCell.Money(r.totalPaidOrReceivedPaise, tone = 1),
          TabularExportCell.Money(r.dueAmountPaise, tone = if (r.dueAmountPaise > 0L) 2 else 0),
          TabularExportCell.Text(status),
        )
      },
      totalsRow = listOf(
        TabularExportCell.Text("TOTAL", bold = true),
        TabularExportCell.Text(""),
        TabularExportCell.Text("${rows.size} entries", bold = true),
        TabularExportCell.Text(""),
        TabularExportCell.Money(totAmt, bold = true),
        TabularExportCell.Money(totSettled, tone = 1, bold = true),
        TabularExportCell.Money(totDue, tone = if (totDue > 0L) 2 else 0, bold = true),
        TabularExportCell.Text(""),
      ),
    )
  }

  private fun buildSinglePartyLedgerSpec(
    businessName: String,
    title: String,
    period: String,
    reportDate: String,
    summary: PartySummary?,
    dateFormat: DateFormatOption,
    isDebtor: Boolean,
  ): TabularReportSpec {
    val entries = summary?.historyChronological ?: emptyList()
    val totalDebit = entries.sumOf { it.debitPaise }
    val totalCredit = entries.sumOf { it.creditPaise }
    val bal = summary?.outstandingPaise ?: 0L
    return TabularReportSpec(
      businessName = businessName,
      reportTitle = title,
      periodLabel = period,
      reportDateLabel = reportDate,
      summaryCards = listOf(
        TabularSummaryCard("Opening Bal", summary?.party?.openingBalancePaise ?: 0L, 0),
        TabularSummaryCard("Total Debit", totalDebit, 0),
        TabularSummaryCard("Total Credit", totalCredit, 1),
        TabularSummaryCard("Closing Bal", bal, if (bal > 0L) 2 else 0),
      ),
      columns = listOf(
        TabularExportColumn("Date", 13),
        TabularExportColumn("Particulars", 34),
        TabularExportColumn("Due Date", 13),
        TabularExportColumn("Debit", 14, rightAligned = true),
        TabularExportColumn("Credit", 14, rightAligned = true),
        TabularExportColumn("Balance", 16, rightAligned = true),
      ),
      rows = entries.map { e ->
        listOf(
          TabularExportCell.Text(
            if (e.dateIso == "Opening") "Opening" else AccountingFormatters.formatIsoDate(e.dateIso, dateFormat)
          ),
          TabularExportCell.Text(e.particulars),
          TabularExportCell.Text(e.dueDateIso?.let { AccountingFormatters.formatIsoDate(it, dateFormat) } ?: "—"),
          if (e.debitPaise > 0L) TabularExportCell.Money(e.debitPaise, tone = if (isDebtor) 0 else 1) else TabularExportCell.Text("—"),
          if (e.creditPaise > 0L) TabularExportCell.Money(e.creditPaise, tone = if (isDebtor) 1 else 0) else TabularExportCell.Text("—"),
          TabularExportCell.Money(e.runningBalancePaise, bold = true),
        )
      },
      totalsRow = listOf(
        TabularExportCell.Text("TOTAL", bold = true),
        TabularExportCell.Text("${entries.size} entries", bold = true),
        TabularExportCell.Text(""),
        TabularExportCell.Money(totalDebit, bold = true),
        TabularExportCell.Money(totalCredit, bold = true),
        TabularExportCell.Money(bal, tone = if (bal > 0L) 2 else 0, bold = true),
      ),
    )
  }

  private fun buildAgeingReportSpec(
    businessName: String,
    title: String,
    period: String,
    reportDate: String,
    partyHeader: String,
    ageing: com.example.model.AgeingSummary,
    dateFormat: DateFormatOption,
  ): TabularReportSpec {
    return TabularReportSpec(
      businessName = businessName,
      reportTitle = title,
      periodLabel = period,
      reportDateLabel = reportDate,
      summaryCards = listOf(
        TabularSummaryCard("0–30 Days", ageing.bucket0To30Paise, 0),
        TabularSummaryCard("31–60 Days", ageing.bucket31To60Paise, 0),
        TabularSummaryCard("61–90 Days", ageing.bucket61To90Paise, 2),
        TabularSummaryCard("> 90 Days", ageing.bucketAbove90Paise, 2),
      ),
      columns = listOf(
        TabularExportColumn(partyHeader, 22),
        TabularExportColumn("Ref / Ledger", 18),
        TabularExportColumn("Bill Date", 13),
        TabularExportColumn("Due Date", 13),
        TabularExportColumn("Pending", 15, rightAligned = true),
        TabularExportColumn("Age Bucket", 15),
      ),
      rows = ageing.rows.map { r ->
        listOf(
          TabularExportCell.Text(r.partyName, bold = true),
          TabularExportCell.Text(r.voucherRef),
          TabularExportCell.Text(AccountingFormatters.formatIsoDate(r.dateIso, dateFormat)),
          TabularExportCell.Text(AccountingFormatters.formatIsoDate(r.dueDateIso, dateFormat)),
          TabularExportCell.Money(r.pendingAmountPaise, tone = if (r.daysOverdue > 0) 2 else 0, bold = true),
          TabularExportCell.Text(r.bucket.label),
        )
      },
      totalsRow = listOf(
        TabularExportCell.Text("TOTAL OUTSTANDING", bold = true),
        TabularExportCell.Text("${ageing.rows.size} bills", bold = true),
        TabularExportCell.Text(""),
        TabularExportCell.Text(""),
        TabularExportCell.Money(ageing.totalOutstandingPaise, tone = 2, bold = true),
        TabularExportCell.Text(""),
      ),
    )
  }

  private fun buildSettlementHistorySpec(
    businessName: String,
    title: String,
    period: String,
    reportDate: String,
    partyHeader: String,
    amountHeader: String,
    items: List<Settlement>,
    dateFormat: DateFormatOption,
    isReceipt: Boolean,
  ): TabularReportSpec {
    val total = items.sumOf { it.amountPaise }
    return TabularReportSpec(
      businessName = businessName,
      reportTitle = title,
      periodLabel = period,
      reportDateLabel = reportDate,
      summaryCards = listOf(
        TabularSummaryCard(amountHeader, total, if (isReceipt) 1 else 2),
      ),
      columns = listOf(
        TabularExportColumn("Date", 13),
        TabularExportColumn(partyHeader, 24),
        TabularExportColumn("Against Ref", 16),
        TabularExportColumn("Mode", 10),
        TabularExportColumn("Narration", 24),
        TabularExportColumn(amountHeader, 16, rightAligned = true),
      ),
      rows = items.map { s ->
        listOf(
          TabularExportCell.Text(AccountingFormatters.formatIsoDate(s.dateIso, dateFormat)),
          TabularExportCell.Text(s.partyName, bold = true),
          TabularExportCell.Text(s.voucherRefNo?.ifBlank { "On Account" } ?: "On Account"),
          TabularExportCell.Text(s.resolvedPaymentMode.label),
          TabularExportCell.Text(s.narration?.ifBlank { "—" } ?: "—"),
          TabularExportCell.Money(s.amountPaise, tone = if (isReceipt) 1 else 2, bold = true),
        )
      },
      totalsRow = listOf(
        TabularExportCell.Text("TOTAL", bold = true),
        TabularExportCell.Text("${items.size} entries", bold = true),
        TabularExportCell.Text(""),
        TabularExportCell.Text(""),
        TabularExportCell.Text(""),
        TabularExportCell.Money(total, tone = if (isReceipt) 1 else 2, bold = true),
      ),
    )
  }
}
