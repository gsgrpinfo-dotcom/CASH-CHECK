package com.example

import com.example.domain.AccountingCalculator
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.domain.DoubleEntryBuilder
import com.example.domain.ExportReportType
import com.example.domain.ReportSpecBuilder
import com.example.export.BackupBusinessBundle
import com.example.export.BackupSerializer
import com.example.export.XlsxGenerator
import com.example.model.AccountingVoucher
import com.example.model.BankAccount
import com.example.model.BankTransferType
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.Ledger
import com.example.model.LedgerCategory
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PaymentMode
import com.example.model.Settlement
import com.example.model.SettlementType
import com.example.model.SourceModule
import com.example.model.TransactionType
import com.example.model.UserSettings
import com.example.model.VoucherType
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CashBookAccountingUnitTest {

  @Test
  fun `indian currency formatting and amount parsing`() {
    assertEquals("₹1,23,456.78", AccountingFormatters.formatCurrency(12345678L, CurrencyOption.INR))
    assertEquals("-₹4,500.50", AccountingFormatters.formatCurrency(-450050L, CurrencyOption.INR))
    assertEquals(150075L, AccountingFormatters.parseAmountToPaise("1,500.75"))
    assertEquals("01-12-2026", AccountingFormatters.formatIsoDate("2026-12-01", DateFormatOption.DD_MM_YYYY))
  }

  @Test
  fun `business A and business B calculations stay strictly isolated`() {
    val bizA = Business(id = "biz_a", name = "Alpha Corp", openingBalancePaise = 100000L, openingBalanceDate = "2026-04-01", financialYear = "2026-2027")
    val bizB = Business(id = "biz_b", name = "Beta Retail", openingBalancePaise = 500000L, openingBalanceDate = "2026-04-01", financialYear = "2026-2027")

    val txnsA = listOf(
      CashTransaction(id = "a1", businessId = "biz_a", ledgerId = "la1", ledgerName = "Alpha Sales", type = TransactionType.CASH_IN.wireValue, amountPaise = 50000L, dateIso = "2026-12-01", sequenceOrder = 1L),
    )
    val txnsB = listOf(
      CashTransaction(id = "b1", businessId = "biz_b", ledgerId = "lb1", ledgerName = "Beta Rent", type = TransactionType.CASH_OUT.wireValue, amountPaise = 120000L, dateIso = "2026-12-01", sequenceOrder = 1L),
    )

    val dashA = AccountingCalculator.computeDashboardSummary(bizA, txnsA, todayIso = "2026-12-01")
    val dashB = AccountingCalculator.computeDashboardSummary(bizB, txnsB, todayIso = "2026-12-01")

    assertEquals(150000L, dashA.closingBalancePaise)
    assertEquals(380000L, dashB.closingBalancePaise)
    assertEquals(1, dashA.totalTransactionCount)
    assertEquals(1, dashB.totalTransactionCount)
  }

  @Test
  fun `running balances recalculate across backdates same-date sequence edits deletes and ledger filter`() {
    val biz =
      Business(
        id = "biz_a",
        name = "Alpha Traders",
        openingBalancePaise = 100000L,
        openingBalanceDate = "2026-04-01",
        financialYear = "2026-2027",
      )

    val t1 =
      CashTransaction(
        id = "t1",
        businessId = "biz_a",
        ledgerId = "l_sales",
        ledgerName = "Sales",
        type = TransactionType.CASH_IN.wireValue,
        amountPaise = 50000L,
        dateIso = "2026-12-01",
        sequenceOrder = 100L,
      )
    val t2 =
      CashTransaction(
        id = "t2",
        businessId = "biz_a",
        ledgerId = "l_rent",
        ledgerName = "Rent",
        type = TransactionType.CASH_OUT.wireValue,
        amountPaise = 20000L,
        dateIso = "2026-12-01",
        sequenceOrder = 200L,
      )
    val t3Backdated =
      CashTransaction(
        id = "t3",
        businessId = "biz_a",
        ledgerId = "l_sales",
        ledgerName = "Sales",
        type = TransactionType.CASH_IN.wireValue,
        amountPaise = 30000L,
        dateIso = "2026-11-15",
        sequenceOrder = 300L,
      )

    val reportAll =
      AccountingCalculator.buildCashBookReport(
        business = biz,
        allTransactions = listOf(t1, t2, t3Backdated),
        dateBounds = DateRangeBounds(null, null, "All Time"),
      )

    assertEquals(3, reportAll.rowsChronological.size)
    assertEquals(130000L, reportAll.rowsChronological[0].runningBalancePaise)
    assertEquals(180000L, reportAll.rowsChronological[1].runningBalancePaise)
    assertEquals(160000L, reportAll.rowsChronological[2].runningBalancePaise)
    assertEquals(160000L, reportAll.periodClosingBalancePaise)

    val decReport =
      AccountingCalculator.buildCashBookReport(
        business = biz,
        allTransactions = listOf(t1, t2, t3Backdated),
        dateBounds = DateRangeBounds("2026-12-01", "2026-12-31", "Dec 2026"),
      )
    assertEquals(130000L, decReport.periodOpeningBalancePaise)
    assertEquals(50000L, decReport.periodCashInPaise)
    assertEquals(20000L, decReport.periodCashOutPaise)
    assertEquals(160000L, decReport.periodClosingBalancePaise)

    val salesOnly =
      AccountingCalculator.buildCashBookReport(
        business = biz,
        allTransactions = listOf(t1, t2, t3Backdated),
        dateBounds = DateRangeBounds(null, null, "All Time"),
        ledgerIdFilter = "l_sales",
      )
    assertEquals(2, salesOnly.rowsChronological.size)
    assertEquals(80000L, salesOnly.periodCashInPaise)
    assertEquals(0L, salesOnly.periodCashOutPaise)

    val afterDelete =
      AccountingCalculator.buildCashBookReport(
        business = biz,
        allTransactions = listOf(t1, t2),
        dateBounds = DateRangeBounds(null, null, "All Time"),
      )
    assertEquals(150000L, afterDelete.rowsChronological[0].runningBalancePaise)
    assertEquals(130000L, afterDelete.rowsChronological[1].runningBalancePaise)
  }

  @Test
  fun `date filter presets resolve accurate ranges including Indian FY`() {
    val decFirst2026Millis = AccountingFormatters.isoToUtcMillis("2026-12-01")!!
    val fyBounds =
      AccountingCalculator.resolveDateRange(
        preset = DateFilterPreset.CURRENT_FY,
        customStartIso = null,
        customEndIso = null,
        dateFormat = DateFormatOption.DD_MM_YYYY,
        nowMillis = decFirst2026Millis,
      )
    assertEquals("2026-04-01", fyBounds.startIso)
    assertEquals("2027-03-31", fyBounds.endIso)

    val customBounds =
      AccountingCalculator.resolveDateRange(
        preset = DateFilterPreset.CUSTOM,
        customStartIso = "2026-12-10",
        customEndIso = "2026-12-01",
        dateFormat = DateFormatOption.DD_MM_YYYY,
      )
    assertEquals("2026-12-01", customBounds.startIso)
    assertEquals("2026-12-10", customBounds.endIso)
  }

  @Test
  fun `dashboard summary respects date range filter while preserving closing cash and bank balances`() {
    val biz =
      Business(
        id = "biz_1",
        name = "Metro Store",
        openingBalancePaise = 200000L,
        openingBalanceDate = "2026-04-01",
        financialYear = "2026-2027",
      )
    val ledger = Ledger(id = "l1", businessId = "biz_1", name = "Wholesale", nameLower = "wholesale", openingBalancePaise = 0L)
    val txns =
      listOf(
        CashTransaction(
          id = "a",
          businessId = "biz_1",
          ledgerId = "l1",
          ledgerName = "Wholesale",
          type = TransactionType.CASH_IN.wireValue,
          amountPaise = 100000L,
          dateIso = "2026-11-30",
          sequenceOrder = 1L,
        ),
        CashTransaction(
          id = "b",
          businessId = "biz_1",
          ledgerId = "l1",
          ledgerName = "Wholesale",
          type = TransactionType.CASH_OUT.wireValue,
          amountPaise = 40000L,
          dateIso = "2026-12-01",
          sequenceOrder = 2L,
        ),
      )

    val dash = AccountingCalculator.computeDashboardSummary(biz, txns, todayIso = "2026-12-01")
    assertEquals(200000L, dash.openingBalancePaise)
    assertEquals(100000L, dash.totalCashInPaise)
    assertEquals(40000L, dash.totalCashOutPaise)
    assertEquals(260000L, dash.closingBalancePaise)
    assertEquals(0L, dash.todayCashInPaise)
    assertEquals(40000L, dash.todayCashOutPaise)
    assertEquals(260000L, dash.todayClosingBalancePaise)

    val decDash =
      AccountingCalculator.computeDashboardSummary(
        business = biz,
        transactions = txns,
        dateBounds = DateRangeBounds("2026-12-01", "2026-12-31", "Dec 2026"),
        todayIso = "2026-12-01",
      )
    assertEquals(300000L, decDash.openingBalancePaise) // 200000 + 100000 carried forward
    assertEquals(0L, decDash.totalCashInPaise)
    assertEquals(40000L, decDash.totalCashOutPaise)
    assertEquals(260000L, decDash.closingBalancePaise)

    val ledgerSummary = AccountingCalculator.buildLedgerSummary("Metro Store", ledger, txns)
    assertEquals(100000L, ledgerSummary.totalCashInPaise)
    assertEquals(40000L, ledgerSummary.totalCashOutPaise)
    assertEquals(60000L, ledgerSummary.closingBalancePaise)
  }

  @Test
  fun `bank deposits withdrawals and contra transfers keep cash hand and bank balances exact without double counting`() {
    val biz =
      Business(
        id = "biz_bank",
        name = "Axis Hardware",
        openingBalancePaise = 100000L, // ₹1,000 cash in hand
        openingBankBalancePaise = 50000L, // ₹500 base opening bank
        openingBalanceDate = "2026-04-01",
        financialYear = "2026-2027",
      )
    val hdfc = BankAccount(id = "ba_hdfc", businessId = "biz_bank", accountName = "HDFC Current", bankName = "HDFC", openingBalancePaise = 200000L)
    val sbi = BankAccount(id = "ba_sbi", businessId = "biz_bank", accountName = "SBI Savings", bankName = "SBI", openingBalancePaise = 100000L)

    val txns =
      listOf(
        // Direct bank deposit +500 into HDFC (no cash impact)
        CashTransaction(
          id = "tx_dep",
          businessId = "biz_bank",
          ledgerId = "bank_deposit",
          ledgerName = "Client NEFT",
          type = TransactionType.CASH_IN.wireValue,
          paymentMode = PaymentMode.BANK.wireValue,
          sourceModule = SourceModule.BANK.wireValue,
          bankAccountId = "ba_hdfc",
          bankAccountName = "HDFC Current",
          transferType = BankTransferType.BANK_DEPOSIT.wireValue,
          amountPaise = 50000L,
          dateIso = "2026-12-01",
          sequenceOrder = 1L,
        ),
        // Direct bank withdrawal -200 from SBI (no cash impact)
        CashTransaction(
          id = "tx_wd",
          businessId = "biz_bank",
          ledgerId = "bank_withdrawal",
          ledgerName = "ATM Payout",
          type = TransactionType.CASH_OUT.wireValue,
          paymentMode = PaymentMode.BANK.wireValue,
          sourceModule = SourceModule.BANK.wireValue,
          bankAccountId = "ba_sbi",
          bankAccountName = "SBI Savings",
          transferType = BankTransferType.BANK_WITHDRAWAL.wireValue,
          amountPaise = 20000L,
          dateIso = "2026-12-01",
          sequenceOrder = 2L,
        ),
        // Contra: Cash to Bank (deposit 300 cash -> HDFC): Cash Hand -300, HDFC +300
        CashTransaction(
          id = "tx_c2b",
          businessId = "biz_bank",
          ledgerId = "contra_c2b",
          ledgerName = "Contra: Cash to HDFC Current",
          type = TransactionType.CASH_OUT.wireValue,
          paymentMode = PaymentMode.CASH.wireValue,
          sourceModule = SourceModule.BANK.wireValue,
          toBankAccountId = "ba_hdfc",
          toBankAccountName = "HDFC Current",
          transferType = BankTransferType.CASH_TO_BANK.wireValue,
          amountPaise = 30000L,
          dateIso = "2026-12-02",
          sequenceOrder = 3L,
        ),
        // Contra: Bank to Cash (withdraw 150 from SBI -> Cash): Cash Hand +150, SBI -150
        CashTransaction(
          id = "tx_b2c",
          businessId = "biz_bank",
          ledgerId = "contra_b2c",
          ledgerName = "Contra: SBI Savings to Cash",
          type = TransactionType.CASH_IN.wireValue,
          paymentMode = PaymentMode.CASH.wireValue,
          sourceModule = SourceModule.BANK.wireValue,
          bankAccountId = "ba_sbi",
          bankAccountName = "SBI Savings",
          transferType = BankTransferType.BANK_TO_CASH.wireValue,
          amountPaise = 15000L,
          dateIso = "2026-12-02",
          sequenceOrder = 4L,
        ),
        // Bank to Bank (100 from HDFC -> SBI): HDFC -100, SBI +100, total bank unchanged, cash unchanged
        CashTransaction(
          id = "tx_b2b",
          businessId = "biz_bank",
          ledgerId = "contra_b2b",
          ledgerName = "Transfer: HDFC Current -> SBI Savings",
          type = TransactionType.CASH_OUT.wireValue,
          paymentMode = PaymentMode.BANK.wireValue,
          sourceModule = SourceModule.BANK.wireValue,
          bankAccountId = "ba_hdfc",
          bankAccountName = "HDFC Current",
          toBankAccountId = "ba_sbi",
          toBankAccountName = "SBI Savings",
          transferType = BankTransferType.BANK_TO_BANK.wireValue,
          amountPaise = 10000L,
          dateIso = "2026-12-03",
          sequenceOrder = 5L,
        ),
      )

    val dash =
      AccountingCalculator.computeDashboardSummary(
        business = biz,
        transactions = txns,
        bankAccounts = listOf(hdfc, sbi),
        todayIso = "2026-12-03",
      )
    // Cash hand: 100000 - 30000 + 15000 = 85000
    assertEquals(85000L, dash.cashHandBalancePaise)
    // Consolidated bank: opening (50000 + 200000 + 100000 = 350000) + 50000 - 20000 + 30000 - 15000 = 395000
    assertEquals(395000L, dash.bankBalancePaise)

    val bankReportAll =
      AccountingCalculator.buildBankBookReport(
        business = biz,
        bankAccounts = listOf(hdfc, sbi),
        allTransactions = txns,
        dateBounds = DateRangeBounds(null, null, "All Time"),
      )
    assertEquals(395000L, bankReportAll.closingBalancePaise)
    assertEquals(5, bankReportAll.rowsChronological.size)

    val hdfcOnly =
      AccountingCalculator.buildBankBookReport(
        business = biz,
        bankAccounts = listOf(hdfc, sbi),
        allTransactions = txns,
        dateBounds = DateRangeBounds(null, null, "All Time"),
        selectedBankAccountId = "ba_hdfc",
      )
    // HDFC: 200000 + 50000 + 30000 - 10000 = 270000
    assertEquals(270000L, hdfcOnly.closingBalancePaise)

    val sbiOnly =
      AccountingCalculator.buildBankBookReport(
        business = biz,
        bankAccounts = listOf(hdfc, sbi),
        allTransactions = txns,
        dateBounds = DateRangeBounds(null, null, "All Time"),
        selectedBankAccountId = "ba_sbi",
      )
    // SBI: 100000 - 20000 - 15000 + 10000 = 75000
    assertEquals(75000L, sbiOnly.closingBalancePaise)

    // Cash Book includes only CASH_TO_BANK & BANK_TO_CASH (plus cash entries), excluding direct bank/bank-to-bank
    val cashBook = AccountingCalculator.buildCashBookReport(biz, txns, DateRangeBounds(null, null, "All Time"))
    assertEquals(2, cashBook.rowsChronological.size)
    assertEquals(85000L, cashBook.periodClosingBalancePaise)

    val jeContra = DoubleEntryBuilder.forBankOperation(
      transferType = BankTransferType.CASH_TO_BANK,
      sourceAccountName = "Cash in Hand",
      targetAccountName = "HDFC Current",
      ledgerOrCounterparty = "HDFC Current",
      amountPaise = 30000L,
      narration = "UTR123",
    )
    assertEquals(30000L, jeContra.totalAmountPaise)
    assertTrue(jeContra.linesText.contains("Dr HDFC Current") && jeContra.linesText.contains("Cr Cash in Hand"))
  }

  @Test
  fun `xlsx export generates valid openxml package for cash book and ledger`() {
    val biz =
      Business(
        id = "biz_x",
        name = "Kaveri Mart",
        address = "45 Residency Road",
        mobile = "9876543210",
        openingBalancePaise = 500000L,
        openingBalanceDate = "2026-04-01",
        financialYear = "2026-2027",
      )
    val ledger = Ledger(id = "l1", businessId = "biz_x", name = "Daily Counter", nameLower = "daily counter")
    val txns =
      listOf(
        CashTransaction(
          id = "tx1",
          businessId = "biz_x",
          ledgerId = "l1",
          ledgerName = "Daily Counter",
          type = TransactionType.CASH_IN.wireValue,
          amountPaise = 250000L,
          dateIso = "2026-12-01",
          narration = "Morning sales",
          sequenceOrder = 1L,
        )
      )

    val cbReport = AccountingCalculator.buildCashBookReport(biz, txns, DateRangeBounds(null, null, "All Time"))
    val xlsxBytes =
      XlsxGenerator.toBytes { out ->
        XlsxGenerator.writeCashBookXlsx(cbReport, DateFormatOption.DD_MM_YYYY, CurrencyOption.INR, out)
      }
    assertTrue(xlsxBytes.isNotEmpty())

    val entries = mutableMapOf<String, String>()
    ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
        entry = zis.nextEntry
      }
    }
    assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
    assertTrue(entries.containsKey("xl/styles.xml"))
    assertTrue(entries.containsKey("xl/workbook.xml"))
    val sheetXml = entries["xl/worksheets/sheet1.xml"]!!
    assertTrue(sheetXml.contains("Kaveri Mart"))
    assertTrue(sheetXml.contains("Daily Counter"))
    assertTrue(sheetXml.contains("Morning sales"))

    val ledgerSummary = AccountingCalculator.buildLedgerSummary(biz.name, ledger, txns)
    val ledgerXlsx =
      XlsxGenerator.toBytes { out ->
        XlsxGenerator.writeLedgerXlsx(ledgerSummary, "All Time", DateFormatOption.DD_MM_YYYY, CurrencyOption.INR, out)
      }
    assertTrue(ledgerXlsx.size > 200)
  }

  @Test
  fun `credit sale and partial receipt update debtors sales and cash balances accurately`() {
    val biz =
      Business(
        id = "biz_1",
        name = "Sharma Consultants",
        openingBalancePaise = 100000L,
        openingBankBalancePaise = 250000L,
        openingBalanceDate = "2026-04-01",
        financialYear = "2026-2027",
      )
    val cust = Party(id = "c1", businessId = "biz_1", partyType = PartyType.DEBTOR.wireValue, name = "Aarav Traders", nameLower = "aarav traders")
    val supp = Party(id = "s1", businessId = "biz_1", partyType = PartyType.CREDITOR.wireValue, name = "Office Hub", nameLower = "office hub")

    val creditSale = AccountingVoucher(
      id = "v_sale",
      businessId = "biz_1",
      voucherType = VoucherType.SALE.wireValue,
      dateIso = "2026-11-01",
      partyId = "c1",
      partyName = "Aarav Traders",
      accountLedgerId = "al1",
      accountLedgerName = "GST Return Filing",
      referenceNo = "INV-101",
      totalAmountPaise = 500000L,
      initialPaidPaise = 0L, // Pure credit sale -> zero cash impact!
      dueDateIso = "2026-11-15",
      sequenceOrder = 10L,
    )
    val partialPurchase = AccountingVoucher(
      id = "v_pur",
      businessId = "biz_1",
      voucherType = VoucherType.PURCHASE.wireValue,
      dateIso = "2026-11-20",
      partyId = "s1",
      partyName = "Office Hub",
      accountLedgerId = "al2",
      accountLedgerName = "Office Supplies",
      referenceNo = "BILL-88",
      totalAmountPaise = 300000L,
      initialPaidPaise = 100000L,
      initialPaymentMode = PaymentMode.BANK.wireValue,
      dueDateIso = "2026-12-10",
      sequenceOrder = 20L,
    )
    val receipt = Settlement(
      id = "st_1",
      businessId = "biz_1",
      settlementType = SettlementType.RECEIPT.wireValue,
      partyId = "c1",
      partyName = "Aarav Traders",
      voucherId = "v_sale",
      voucherRefNo = "INV-101",
      amountPaise = 200000L,
      paymentMode = PaymentMode.BANK.wireValue,
      dateIso = "2026-11-25",
      sequenceOrder = 30L,
    )
    // Cash transactions matching only the initialPaid (100000 BANK out) and receipt (200000 BANK in)
    val txns = listOf(
      CashTransaction(
        id = "tx_p",
        businessId = "biz_1",
        ledgerId = "al2",
        ledgerName = "Office Supplies",
        type = TransactionType.CASH_OUT.wireValue,
        paymentMode = PaymentMode.BANK.wireValue,
        amountPaise = 100000L,
        dateIso = "2026-11-20",
        sequenceOrder = 20L,
      ),
      CashTransaction(
        id = "tx_r",
        businessId = "biz_1",
        ledgerId = "c1",
        ledgerName = "Receipt - Aarav Traders",
        type = TransactionType.CASH_IN.wireValue,
        paymentMode = PaymentMode.BANK.wireValue,
        amountPaise = 200000L,
        dateIso = "2026-11-25",
        sequenceOrder = 30L,
      ),
    )

    val dash = AccountingCalculator.computeDashboardSummary(
      business = biz,
      transactions = txns,
      parties = listOf(cust, supp),
      vouchers = listOf(creditSale, partialPurchase),
      settlements = listOf(receipt),
      todayIso = "2026-12-01",
    )

    assertEquals(100000L, dash.cashHandBalancePaise)
    assertEquals(350000L, dash.bankBalancePaise) // 250000 - 100000 + 200000
    assertEquals(300000L, dash.totalSundryDebtorsPaise) // 500000 - 200000
    assertEquals(200000L, dash.totalSundryCreditorsPaise) // 300000 - 100000
    assertEquals(500000L, dash.totalSalesPaise)
    assertEquals(300000L, dash.totalPurchasesPaise)
    assertEquals(300000L, dash.overdueReceivablesPaise) // due 2026-11-15 < 2026-12-01
    assertEquals(200000L, dash.upcomingPaymentsPaise) // due 2026-12-10 >= 2026-12-01
  }

  @Test
  fun `bank book period filter and enum wire serialization stay consistent`() {
    val biz =
      Business(
        id = "b_bank_period",
        name = "Lotus Trading",
        ownerName = "Rohan Mehta",
        email = "rohan@lotus.example",
        gstin = "27AABCL1234F1Z5",
        openingBalancePaise = 50000L,
        openingBankBalancePaise = 10000L,
        openingBalanceDate = "2026-04-01",
        financialYear = "2026-2027",
      )
    val bank = BankAccount(id = "ba_1", businessId = "b_bank_period", accountName = "ICICI Current", bankName = "ICICI", accountNumber = "4321", openingBalancePaise = 150000L)
    val novTxn = CashTransaction(
      id = "tx_nov",
      businessId = "b_bank_period",
      ledgerId = "bank_deposit",
      ledgerName = "Nov Deposit",
      type = TransactionType.CASH_IN.wireValue,
      paymentMode = PaymentMode.BANK.wireValue,
      sourceModule = SourceModule.BANK.wireValue,
      bankAccountId = "ba_1",
      bankAccountName = "ICICI Current",
      transferType = BankTransferType.BANK_DEPOSIT.wireValue,
      amountPaise = 40000L,
      dateIso = "2026-11-20",
      sequenceOrder = 1L,
    )
    val decTxn = CashTransaction(
      id = "tx_dec",
      businessId = "b_bank_period",
      ledgerId = "bank_withdrawal",
      ledgerName = "Dec Payout",
      type = TransactionType.CASH_OUT.wireValue,
      paymentMode = PaymentMode.BANK.wireValue,
      sourceModule = SourceModule.BANK.wireValue,
      bankAccountId = "ba_1",
      bankAccountName = "ICICI Current",
      transferType = BankTransferType.BANK_WITHDRAWAL.wireValue,
      amountPaise = 15000L,
      dateIso = "2026-12-05",
      sequenceOrder = 2L,
    )

    val decReport = AccountingCalculator.buildBankBookReport(
      business = biz,
      bankAccounts = listOf(bank),
      allTransactions = listOf(novTxn, decTxn),
      dateBounds = DateRangeBounds("2026-12-01", "2026-12-31", "Dec 2026"),
      selectedBankAccountId = "ba_1",
    )
    assertEquals(190000L, decReport.periodOpeningBalancePaise) // 150000 + 40000 carried from Nov
    assertEquals(0L, decReport.totalDepositPaise)
    assertEquals(15000L, decReport.totalWithdrawalPaise)
    assertEquals(175000L, decReport.closingBalancePaise)

    LedgerCategory.entries.forEach { cat ->
      assertEquals(cat, LedgerCategory.fromWire(cat.wireValue))
    }
    BankTransferType.entries.forEach { tt ->
      assertEquals(tt, BankTransferType.fromWire(tt.wireValue))
    }
    val jeSettlement = DoubleEntryBuilder.forSettlement(
      settlementType = SettlementType.RECEIPT,
      partyName = "Aarav Traders",
      amountPaise = 25000L,
      paymentMode = PaymentMode.BANK,
      bankAccountName = "ICICI Current",
      refNo = "UTR-99",
    )
    assertEquals(25000L, jeSettlement.totalAmountPaise)
    assertTrue(jeSettlement.linesText.contains("ICICI Current") && jeSettlement.linesText.contains("Aarav Traders"))
  }

  @Test
  fun `ageing buckets and all 16 export report specs generate cleanly`() {
    val biz = Business(id = "b1", name = "Verma Tax Studio", openingBalanceDate = "2026-04-01", financialYear = "2026-2027")
    val bank = BankAccount(id = "ba1", businessId = "b1", accountName = "SBI Current", bankName = "SBI", openingBalancePaise = 100000L)
    val ledger = Ledger(id = "l1", businessId = "b1", name = "General", nameLower = "general", category = LedgerCategory.SALES.wireValue)
    val txn = CashTransaction(id = "t1", businessId = "b1", ledgerId = "l1", ledgerName = "General", type = TransactionType.CASH_IN.wireValue, paymentMode = PaymentMode.BANK.wireValue, bankAccountId = "ba1", bankAccountName = "SBI Current", transferType = BankTransferType.BANK_DEPOSIT.wireValue, amountPaise = 40000L, dateIso = "2026-12-01")
    val cust = Party(id = "c1", businessId = "b1", partyType = PartyType.DEBTOR.wireValue, name = "Kiran Foods", nameLower = "kiran foods")
    val supp = Party(id = "s1", businessId = "b1", partyType = PartyType.CREDITOR.wireValue, name = "Paper World", nameLower = "paper world")
    val vouchers = listOf(
      AccountingVoucher(
        id = "v1",
        businessId = "b1",
        voucherType = VoucherType.SALE.wireValue,
        dateIso = "2026-08-01", // >90 days from 2026-12-01
        partyId = "c1",
        partyName = "Kiran Foods",
        accountLedgerId = "al1",
        accountLedgerName = "GST Registration Services",
        totalAmountPaise = 400000L,
        dueDateIso = "2026-08-15",
      ),
      AccountingVoucher(
        id = "v2",
        businessId = "b1",
        voucherType = VoucherType.SALE.wireValue,
        dateIso = "2026-11-15", // 0-30 days from 2026-12-01
        partyId = "c1",
        partyName = "Kiran Foods",
        accountLedgerId = "al2",
        accountLedgerName = "Income Tax Return Filing",
        totalAmountPaise = 150000L,
        dueDateIso = "2026-11-25",
      ),
    )

    val ageing = AccountingCalculator.buildAgeingReport(PartyType.DEBTOR, vouchers, emptyList(), todayIso = "2026-12-01")
    assertEquals(150000L, ageing.bucket0To30Paise)
    assertEquals(400000L, ageing.bucketAbove90Paise)
    assertEquals(550000L, ageing.totalOutstandingPaise)

    val jeSale = DoubleEntryBuilder.forVoucher(
      voucherType = VoucherType.SALE,
      partyName = "Kiran Foods",
      accountLedgerName = "GST Registration Services",
      totalAmountPaise = 400000L,
      initialPaidPaise = 100000L,
      paymentMode = PaymentMode.BANK,
      refNo = "INV-1",
    )
    assertEquals(400000L, jeSale.totalAmountPaise)
    assertTrue(jeSale.linesText.contains("Dr Bank Account") && jeSale.linesText.contains("Dr Sundry Debtor") && jeSale.linesText.contains("Cr GST Registration Services"))

    // Verify all 16 ExportReportType specs compile and produce valid non-empty XLSX packages
    assertEquals(16, ExportReportType.entries.size)
    ExportReportType.entries.forEach { reportType ->
      val spec = ReportSpecBuilder.buildSpec(
        type = reportType,
        business = biz,
        parties = listOf(cust, supp),
        vouchers = vouchers,
        settlements = emptyList(),
        dateBounds = DateRangeBounds(null, null, "All Time"),
        dateFormat = DateFormatOption.DD_MM_YYYY,
        selectedPartyId = "c1",
        bankAccounts = listOf(bank),
        transactions = listOf(txn),
        ledgers = listOf(ledger),
        selectedBankAccountId = "ba1",
        todayIso = "2026-12-01",
      )
      val bytes = XlsxGenerator.toBytes { out ->
        XlsxGenerator.writeGenericReportXlsx(spec, CurrencyOption.INR, out)
      }
      assertTrue("Export ${reportType.name} should generate valid XLSX", bytes.size > 300)
    }
  }
}
