package com.example.export

import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountingVoucher
import com.example.model.BankAccount
import com.example.model.BankTransferType
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.JournalEntry
import com.example.model.Ledger
import com.example.model.LedgerCategory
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
import com.example.model.UserSettings
import com.example.model.VoucherType
import org.json.JSONArray
import org.json.JSONObject

data class BackupBusinessBundle(
  val business: Business,
  val ledgers: List<Ledger>,
  val bankAccounts: List<BankAccount> = emptyList(),
  val transactions: List<CashTransaction>,
  val parties: List<Party> = emptyList(),
  val accountLedgers: List<AccountLedger> = emptyList(),
  val vouchers: List<AccountingVoucher> = emptyList(),
  val settlements: List<Settlement> = emptyList(),
  val journalEntries: List<JournalEntry> = emptyList(),
  val reminders: List<PaymentReminder> = emptyList(),
)

data class ParsedBackup(
  val settings: UserSettings?,
  val bundles: List<BackupBusinessBundle>,
)

object BackupSerializer {
  private const val SCHEMA_VERSION = 3

  fun encodeBackupJson(
    settings: UserSettings?,
    bundles: List<BackupBusinessBundle>,
  ): String {
    val root = JSONObject()
    root.put("schemaVersion", SCHEMA_VERSION)
    root.put("exportedAtMillis", System.currentTimeMillis())

    if (settings != null) {
      root.put(
        "settings",
        JSONObject().apply {
          put("dateFormat", settings.dateFormat)
          put("currencyCode", settings.currencyCode)
          put("currencySymbol", settings.currencySymbol)
        },
      )
    }

    val businessesArr = JSONArray()
    for (bundle in bundles) {
      val b = bundle.business
      val bJson = JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("ownerName", b.ownerName ?: "")
        put("address", b.address ?: "")
        put("mobile", b.mobile ?: "")
        put("email", b.email ?: "")
        put("gstin", b.gstin ?: "")
        put("openingBalancePaise", b.openingBalancePaise)
        put("openingBankBalancePaise", b.openingBankBalancePaise)
        put("openingBalanceDate", b.openingBalanceDate)
        put("financialYear", b.financialYear)

        put("bankAccounts", JSONArray().apply {
          bundle.bankAccounts.forEach { ba ->
            put(JSONObject().apply {
              put("id", ba.id)
              put("accountName", ba.accountName)
              put("bankName", ba.bankName)
              put("accountNumber", ba.accountNumber ?: "")
              put("openingBalancePaise", ba.openingBalancePaise)
              put("notes", ba.notes ?: "")
              put("isDefault", ba.isDefault)
            })
          }
        })

        put("ledgers", JSONArray().apply {
          bundle.ledgers.forEach { l ->
            put(JSONObject().apply {
              put("id", l.id)
              put("name", l.name)
              put("category", l.category)
              put("openingBalancePaise", l.openingBalancePaise)
              put("notes", l.notes ?: "")
            })
          }
        })

        put("transactions", JSONArray().apply {
          bundle.transactions.forEach { t ->
            put(JSONObject().apply {
              put("id", t.id)
              put("ledgerId", t.ledgerId)
              put("ledgerName", t.ledgerName)
              put("type", t.type)
              put("paymentMode", t.paymentMode)
              put("sourceModule", t.sourceModule)
              put("sourceDocId", t.sourceDocId ?: "")
              put("referenceNumber", t.referenceNumber ?: "")
              put("bankAccountId", t.bankAccountId ?: "")
              put("bankAccountName", t.bankAccountName ?: "")
              put("toBankAccountId", t.toBankAccountId ?: "")
              put("toBankAccountName", t.toBankAccountName ?: "")
              put("transferType", t.transferType)
              put("amountPaise", t.amountPaise)
              put("dateIso", t.dateIso)
              put("narration", t.narration ?: "")
              put("sequenceOrder", t.sequenceOrder)
            })
          }
        })

        put("parties", JSONArray().apply {
          bundle.parties.forEach { p ->
            put(JSONObject().apply {
              put("id", p.id)
              put("partyType", p.partyType)
              put("name", p.name)
              put("mobile", p.mobile ?: "")
              put("address", p.address ?: "")
              put("openingBalancePaise", p.openingBalancePaise)
              put("notes", p.notes ?: "")
            })
          }
        })

        put("accountLedgers", JSONArray().apply {
          bundle.accountLedgers.forEach { al ->
            put(JSONObject().apply {
              put("id", al.id)
              put("group", al.group)
              put("name", al.name)
            })
          }
        })

        put("vouchers", JSONArray().apply {
          bundle.vouchers.forEach { v ->
            put(JSONObject().apply {
              put("id", v.id)
              put("voucherType", v.voucherType)
              put("dateIso", v.dateIso)
              put("partyId", v.partyId)
              put("partyName", v.partyName)
              put("accountLedgerId", v.accountLedgerId)
              put("accountLedgerName", v.accountLedgerName)
              put("referenceNo", v.referenceNo ?: "")
              put("totalAmountPaise", v.totalAmountPaise)
              put("initialPaidPaise", v.initialPaidPaise)
              put("initialPaymentMode", v.initialPaymentMode)
              put("bankAccountId", v.bankAccountId ?: "")
              put("dueDateIso", v.dueDateIso ?: "")
              put("reminderDateIso", v.reminderDateIso ?: "")
              put("reminderEnabled", v.reminderEnabled)
              put("narration", v.narration ?: "")
              put("linkedCashTxnId", v.linkedCashTxnId ?: "")
              put("linkedReminderId", v.linkedReminderId ?: "")
              put("sequenceOrder", v.sequenceOrder)
            })
          }
        })

        put("settlements", JSONArray().apply {
          bundle.settlements.forEach { s ->
            put(JSONObject().apply {
              put("id", s.id)
              put("settlementType", s.settlementType)
              put("partyId", s.partyId)
              put("partyName", s.partyName)
              put("voucherId", s.voucherId ?: "")
              put("voucherRefNo", s.voucherRefNo ?: "")
              put("amountPaise", s.amountPaise)
              put("paymentMode", s.paymentMode)
              put("bankAccountId", s.bankAccountId ?: "")
              put("dateIso", s.dateIso)
              put("narration", s.narration ?: "")
              put("linkedCashTxnId", s.linkedCashTxnId)
              put("sequenceOrder", s.sequenceOrder)
            })
          }
        })

        put("journalEntries", JSONArray().apply {
          bundle.journalEntries.forEach { j ->
            put(JSONObject().apply {
              put("id", j.id)
              put("sourceModule", j.sourceModule)
              put("sourceDocId", j.sourceDocId)
              put("dateIso", j.dateIso)
              put("totalDebitPaise", j.totalDebitPaise)
              put("totalCreditPaise", j.totalCreditPaise)
              put("summary", j.summary)
              put("linesText", j.linesText)
              put("sequenceOrder", j.sequenceOrder)
            })
          }
        })

        put("reminders", JSONArray().apply {
          bundle.reminders.forEach { r ->
            put(JSONObject().apply {
              put("id", r.id)
              put("category", r.category)
              put("title", r.title)
              put("partyName", r.partyName ?: "")
              put("amountPaise", r.amountPaise)
              put("dueDateIso", r.dueDateIso)
              put("reminderDateIso", r.reminderDateIso)
              put("reminderTime", r.reminderTime)
              put("repeatFrequency", r.repeatFrequency)
              put("notes", r.notes ?: "")
              put("status", r.status)
              put("linkedVoucherId", r.linkedVoucherId ?: "")
            })
          }
        })
      }
      businessesArr.put(bJson)
    }
    root.put("businesses", businessesArr)
    return root.toString(2)
  }

  fun decodeBackupJson(rawJson: String): ParsedBackup {
    val root = JSONObject(rawJson)
    val isoDateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    val timeRegex = Regex("^\\d{2}:\\d{2}$")
    val validDateFormats = setOf("DD-MM-YYYY", "DD/MM/YYYY", "YYYY-MM-DD", "MM-DD-YYYY")
    val validCurrencies = mapOf("INR" to "₹", "USD" to "$", "EUR" to "€", "GBP" to "£", "AED" to "AED")

    val settingsJson = root.optJSONObject("settings")
    val settings =
      if (settingsJson != null) {
        val rawFmt = settingsJson.optString("dateFormat", "DD-MM-YYYY")
        val rawCurr = settingsJson.optString("currencyCode", "INR")
        val safeCurr = if (rawCurr in validCurrencies) rawCurr else "INR"
        val rawSym = settingsJson.optString("currencySymbol", validCurrencies[safeCurr] ?: "₹").trim()
        UserSettings(
          dateFormat = if (rawFmt in validDateFormats) rawFmt else "DD-MM-YYYY",
          currencyCode = safeCurr,
          currencySymbol = rawSym.ifEmpty { validCurrencies[safeCurr] ?: "₹" }.take(8),
        )
      } else {
        null
      }

    val businessesArr = root.optJSONArray("businesses") ?: JSONArray()
    val bundles = mutableListOf<BackupBusinessBundle>()

    for (i in 0 until businessesArr.length()) {
      val bObj = businessesArr.getJSONObject(i)
      val bizName = bObj.optString("name", "").trim()
      if (bizName.isEmpty()) continue

      val rawOpenDate = bObj.optString("openingBalanceDate", "2026-04-01").trim()
      val safeOpenDate = if (isoDateRegex.matches(rawOpenDate)) rawOpenDate else "2026-04-01"
      val rawFy = bObj.optString("financialYear", "2026-2027").trim()
      val safeFy = if (rawFy.length in 4..20) rawFy else "2026-2027"
      val business =
        Business(
          id = bObj.optString("id", "").trim(),
          name = bizName.take(100),
          ownerName = bObj.optString("ownerName", "").trim().takeIf { it.isNotEmpty() }?.take(100),
          address = bObj.optString("address", "").trim().takeIf { it.isNotEmpty() }?.take(300),
          mobile = bObj.optString("mobile", "").trim().takeIf { it.isNotEmpty() }?.take(25),
          email = bObj.optString("email", "").trim().takeIf { it.isNotEmpty() }?.take(120),
          gstin = bObj.optString("gstin", "").trim().takeIf { it.isNotEmpty() }?.take(20),
          openingBalancePaise = bObj.optLong("openingBalancePaise", 0L).coerceIn(-999_999_999_999L, 999_999_999_999L),
          openingBankBalancePaise = bObj.optLong("openingBankBalancePaise", 0L).coerceIn(-999_999_999_999L, 999_999_999_999L),
          openingBalanceDate = safeOpenDate,
          financialYear = safeFy,
        )

      val bankAccounts = mutableListOf<BankAccount>()
      val bankArr = bObj.optJSONArray("bankAccounts") ?: JSONArray()
      for (j in 0 until bankArr.length()) {
        val baObj = bankArr.getJSONObject(j)
        val acctName = baObj.optString("accountName", "").trim()
        if (acctName.isEmpty()) continue
        bankAccounts += BankAccount(
          id = baObj.optString("id", "").trim(),
          accountName = acctName.take(100),
          bankName = baObj.optString("bankName", acctName).trim().ifEmpty { acctName }.take(100),
          accountNumber = baObj.optString("accountNumber", "").trim().takeIf { it.isNotEmpty() }?.take(40),
          openingBalancePaise = baObj.optLong("openingBalancePaise", 0L).coerceIn(-999_999_999_999L, 999_999_999_999L),
          notes = baObj.optString("notes", "").trim().takeIf { it.isNotEmpty() }?.take(300),
          isDefault = baObj.optBoolean("isDefault", false),
        )
      }

      val ledgers = mutableListOf<Ledger>()
      val ledgersArr = bObj.optJSONArray("ledgers") ?: JSONArray()
      for (j in 0 until ledgersArr.length()) {
        val lObj = ledgersArr.getJSONObject(j)
        val lName = lObj.optString("name", "").trim()
        if (lName.isEmpty()) continue
        ledgers += Ledger(
          id = lObj.optString("id", "").trim(),
          name = lName.take(100),
          nameLower = lName.lowercase().take(100),
          category = LedgerCategory.fromWire(lObj.optString("category", LedgerCategory.OTHER.wireValue)).wireValue,
          openingBalancePaise = lObj.optLong("openingBalancePaise", 0L).coerceIn(-999_999_999_999L, 999_999_999_999L),
          notes = lObj.optString("notes", "").trim().takeIf { it.isNotEmpty() }?.take(300),
        )
      }

      val txns = mutableListOf<CashTransaction>()
      val txnsArr = bObj.optJSONArray("transactions") ?: JSONArray()
      for (k in 0 until txnsArr.length()) {
        val tObj = txnsArr.getJSONObject(k)
        val amount = tObj.optLong("amountPaise", 0L)
        if (amount <= 0L || amount > 999_999_999_999L) continue
        val lName = tObj.optString("ledgerName", "General").trim().ifEmpty { "General" }
        val rawDateIso = tObj.optString("dateIso", "2026-04-01").trim()
        txns += CashTransaction(
          id = tObj.optString("id", "").trim(),
          ledgerId = tObj.optString("ledgerId", "").trim(),
          ledgerName = lName.take(100),
          type = TransactionType.fromWire(tObj.optString("type", "CASH_IN")).wireValue,
          paymentMode = PaymentMode.fromWire(tObj.optString("paymentMode", "CASH")).wireValue,
          sourceModule = SourceModule.fromWire(tObj.optString("sourceModule", "MANUAL")).wireValue,
          sourceDocId = tObj.optString("sourceDocId", "").trim().takeIf { it.isNotEmpty() }?.take(128),
          referenceNumber = tObj.optString("referenceNumber", "").trim().takeIf { it.isNotEmpty() }?.take(60),
          bankAccountId = tObj.optString("bankAccountId", "").trim().takeIf { it.isNotEmpty() }?.take(128),
          bankAccountName = tObj.optString("bankAccountName", "").trim().takeIf { it.isNotEmpty() }?.take(100),
          toBankAccountId = tObj.optString("toBankAccountId", "").trim().takeIf { it.isNotEmpty() }?.take(128),
          toBankAccountName = tObj.optString("toBankAccountName", "").trim().takeIf { it.isNotEmpty() }?.take(100),
          transferType = BankTransferType.fromWire(tObj.optString("transferType", BankTransferType.NONE.wireValue)).wireValue,
          amountPaise = amount,
          dateIso = if (isoDateRegex.matches(rawDateIso)) rawDateIso else "2026-04-01",
          narration = tObj.optString("narration", "").trim().takeIf { it.isNotEmpty() }?.take(500),
          sequenceOrder = tObj.optLong("sequenceOrder", k.toLong()).coerceAtLeast(0L),
        )
      }

      val parties = mutableListOf<Party>()
      val partiesArr = bObj.optJSONArray("parties") ?: JSONArray()
      for (j in 0 until partiesArr.length()) {
        val pObj = partiesArr.getJSONObject(j)
        val pName = pObj.optString("name", "").trim()
        if (pName.isEmpty()) continue
        parties += Party(
          id = pObj.optString("id", "").trim(),
          partyType = PartyType.fromWire(pObj.optString("partyType", "DEBTOR")).wireValue,
          name = pName.take(100),
          nameLower = pName.lowercase().take(100),
          mobile = pObj.optString("mobile", "").trim().takeIf { it.isNotEmpty() }?.take(25),
          address = pObj.optString("address", "").trim().takeIf { it.isNotEmpty() }?.take(300),
          openingBalancePaise = pObj.optLong("openingBalancePaise", 0L).coerceIn(0L, 999_999_999_999L),
          notes = pObj.optString("notes", "").trim().takeIf { it.isNotEmpty() }?.take(300),
        )
      }

      val accLedgers = mutableListOf<AccountLedger>()
      val accLedgersArr = bObj.optJSONArray("accountLedgers") ?: JSONArray()
      for (j in 0 until accLedgersArr.length()) {
        val aObj = accLedgersArr.getJSONObject(j)
        val aName = aObj.optString("name", "").trim()
        if (aName.isEmpty()) continue
        accLedgers += AccountLedger(
          id = aObj.optString("id", "").trim(),
          group = AccountLedgerGroup.fromWire(aObj.optString("group", "SALES")).wireValue,
          name = aName.take(100),
          nameLower = aName.lowercase().take(100),
        )
      }

      val vouchers = mutableListOf<AccountingVoucher>()
      val vouchersArr = bObj.optJSONArray("vouchers") ?: JSONArray()
      for (j in 0 until vouchersArr.length()) {
        val vObj = vouchersArr.getJSONObject(j)
        val totalAmt = vObj.optLong("totalAmountPaise", 0L)
        if (totalAmt <= 0L || totalAmt > 999_999_999_999L) continue
        val initialPaid = vObj.optLong("initialPaidPaise", 0L).coerceIn(0L, totalAmt)
        val rawDate = vObj.optString("dateIso", "2026-04-01").trim()
        val rawDue = vObj.optString("dueDateIso", "").trim()
        val rawRemDate = vObj.optString("reminderDateIso", "").trim()
        vouchers += AccountingVoucher(
          id = vObj.optString("id", "").trim(),
          voucherType = VoucherType.fromWire(vObj.optString("voucherType", "SALE")).wireValue,
          dateIso = if (isoDateRegex.matches(rawDate)) rawDate else "2026-04-01",
          partyId = vObj.optString("partyId", "").trim(),
          partyName = vObj.optString("partyName", "").trim().take(100),
          accountLedgerId = vObj.optString("accountLedgerId", "").trim(),
          accountLedgerName = vObj.optString("accountLedgerName", "General").trim().ifEmpty { "General" }.take(100),
          referenceNo = vObj.optString("referenceNo", "").trim().takeIf { it.isNotEmpty() }?.take(60),
          totalAmountPaise = totalAmt,
          initialPaidPaise = initialPaid,
          initialPaymentMode = PaymentMode.fromWire(vObj.optString("initialPaymentMode", "CASH")).wireValue,
          bankAccountId = vObj.optString("bankAccountId", "").trim().takeIf { it.isNotEmpty() },
          dueDateIso = rawDue.takeIf { isoDateRegex.matches(it) },
          reminderDateIso = rawRemDate.takeIf { isoDateRegex.matches(it) },
          reminderEnabled = vObj.optBoolean("reminderEnabled", false),
          narration = vObj.optString("narration", "").trim().takeIf { it.isNotEmpty() }?.take(500),
          linkedCashTxnId = vObj.optString("linkedCashTxnId", "").trim().takeIf { it.isNotEmpty() },
          linkedReminderId = vObj.optString("linkedReminderId", "").trim().takeIf { it.isNotEmpty() },
          sequenceOrder = vObj.optLong("sequenceOrder", j.toLong()).coerceAtLeast(0L),
        )
      }

      val settlements = mutableListOf<Settlement>()
      val settlementsArr = bObj.optJSONArray("settlements") ?: JSONArray()
      for (j in 0 until settlementsArr.length()) {
        val sObj = settlementsArr.getJSONObject(j)
        val amt = sObj.optLong("amountPaise", 0L)
        if (amt <= 0L || amt > 999_999_999_999L) continue
        val rawDate = sObj.optString("dateIso", "2026-04-01").trim()
        settlements += Settlement(
          id = sObj.optString("id", "").trim(),
          settlementType = SettlementType.fromWire(sObj.optString("settlementType", "RECEIPT")).wireValue,
          partyId = sObj.optString("partyId", "").trim(),
          partyName = sObj.optString("partyName", "Party").trim().ifEmpty { "Party" }.take(100),
          voucherId = sObj.optString("voucherId", "").trim().takeIf { it.isNotEmpty() },
          voucherRefNo = sObj.optString("voucherRefNo", "").trim().takeIf { it.isNotEmpty() }?.take(60),
          amountPaise = amt,
          paymentMode = PaymentMode.fromWire(sObj.optString("paymentMode", "CASH")).wireValue,
          bankAccountId = sObj.optString("bankAccountId", "").trim().takeIf { it.isNotEmpty() },
          dateIso = if (isoDateRegex.matches(rawDate)) rawDate else "2026-04-01",
          narration = sObj.optString("narration", "").trim().takeIf { it.isNotEmpty() }?.take(500),
          linkedCashTxnId = sObj.optString("linkedCashTxnId", "").trim(),
          sequenceOrder = sObj.optLong("sequenceOrder", j.toLong()).coerceAtLeast(0L),
        )
      }

      val journalEntries = mutableListOf<JournalEntry>()
      val jeArr = bObj.optJSONArray("journalEntries") ?: JSONArray()
      for (j in 0 until jeArr.length()) {
        val jObj = jeArr.getJSONObject(j)
        val debit = jObj.optLong("totalDebitPaise", 0L)
        val credit = jObj.optLong("totalCreditPaise", 0L)
        val summaryText = jObj.optString("summary", "").trim()
        if (summaryText.isEmpty()) continue
        val rawDate = jObj.optString("dateIso", "2026-04-01").trim()
        journalEntries += JournalEntry(
          id = jObj.optString("id", "").trim(),
          sourceModule = SourceModule.fromWire(jObj.optString("sourceModule", "MANUAL")).wireValue,
          sourceDocId = jObj.optString("sourceDocId", "").trim(),
          dateIso = if (isoDateRegex.matches(rawDate)) rawDate else "2026-04-01",
          totalDebitPaise = debit.coerceAtLeast(0L),
          totalCreditPaise = credit.coerceAtLeast(0L),
          summary = summaryText.take(200),
          linesText = jObj.optString("linesText", "").take(1200),
          sequenceOrder = jObj.optLong("sequenceOrder", j.toLong()).coerceAtLeast(0L),
        )
      }

      val reminders = mutableListOf<PaymentReminder>()
      val remindersArr = bObj.optJSONArray("reminders") ?: JSONArray()
      for (j in 0 until remindersArr.length()) {
        val rObj = remindersArr.getJSONObject(j)
        val title = rObj.optString("title", "").trim()
        if (title.isEmpty()) continue
        val rawDue = rObj.optString("dueDateIso", "2026-04-01").trim()
        val rawRem = rObj.optString("reminderDateIso", rawDue).trim()
        val rawTime = rObj.optString("reminderTime", "10:00").trim()
        reminders += PaymentReminder(
          id = rObj.optString("id", "").trim(),
          category = ReminderCategory.fromWire(rObj.optString("category", "CUSTOM")).wireValue,
          title = title.take(140),
          partyName = rObj.optString("partyName", "").trim().takeIf { it.isNotEmpty() }?.take(100),
          amountPaise = rObj.optLong("amountPaise", 0L).coerceIn(0L, 999_999_999_999L),
          dueDateIso = if (isoDateRegex.matches(rawDue)) rawDue else "2026-04-01",
          reminderDateIso = if (isoDateRegex.matches(rawRem)) rawRem else "2026-04-01",
          reminderTime = if (timeRegex.matches(rawTime)) rawTime else "10:00",
          repeatFrequency = RepeatFrequency.fromWire(rObj.optString("repeatFrequency", "NONE")).wireValue,
          notes = rObj.optString("notes", "").trim().takeIf { it.isNotEmpty() }?.take(500),
          status = ReminderStatus.fromWire(rObj.optString("status", "PENDING")).wireValue,
          linkedVoucherId = rObj.optString("linkedVoucherId", "").trim().takeIf { it.isNotEmpty() },
        )
      }

      bundles += BackupBusinessBundle(
        business = business,
        ledgers = ledgers,
        bankAccounts = bankAccounts,
        transactions = txns,
        parties = parties,
        accountLedgers = accLedgers,
        vouchers = vouchers,
        settlements = settlements,
        journalEntries = journalEntries,
        reminders = reminders,
      )
    }

    return ParsedBackup(settings = settings, bundles = bundles)
  }
}
