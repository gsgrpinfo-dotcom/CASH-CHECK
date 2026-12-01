package com.example.export

import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountingVoucher
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.JournalEntry
import com.example.model.Ledger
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
  private const val SCHEMA_VERSION = 2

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
        put("address", b.address ?: "")
        put("mobile", b.mobile ?: "")
        put("openingBalancePaise", b.openingBalancePaise)
        put("openingBankBalancePaise", b.openingBankBalancePaise)
        put("openingBalanceDate", b.openingBalanceDate)
        put("financialYear", b.financialYear)

        put("ledgers", JSONArray().apply {
          bundle.ledgers.forEach { l ->
            put(JSONObject().apply {
              put("id", l.id)
              put("name", l.name)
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
              put("dueDateIso", v.dueDateIso ?: "")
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
              put("dateIso", s.dateIso)
              put("narration", s.narration ?: "")
              put("linkedCashTxnId", s.linkedCashTxnId)
              put("sequenceOrder", s.sequenceOrder)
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
    val validCurrencies = mapOf("INR" to "₹", "USD" to "$", "EUR" to "€", "GBP" to "£", "AED" to "د.إ")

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
          address = bObj.optString("address", "").trim().takeIf { it.isNotEmpty() }?.take(300),
          mobile = bObj.optString("mobile", "").trim().takeIf { it.isNotEmpty() }?.take(25),
          openingBalancePaise = bObj.optLong("openingBalancePaise", 0L).coerceIn(-999_999_999_999L, 999_999_999_999L),
          openingBankBalancePaise = bObj.optLong("openingBankBalancePaise", 0L).coerceIn(-999_999_999_999L, 999_999_999_999L),
          openingBalanceDate = safeOpenDate,
          financialYear = safeFy,
        )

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
          dueDateIso = rawDue.takeIf { isoDateRegex.matches(it) },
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
          dateIso = if (isoDateRegex.matches(rawDate)) rawDate else "2026-04-01",
          narration = sObj.optString("narration", "").trim().takeIf { it.isNotEmpty() }?.take(500),
          linkedCashTxnId = sObj.optString("linkedCashTxnId", "").trim(),
          sequenceOrder = sObj.optLong("sequenceOrder", j.toLong()).coerceAtLeast(0L),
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
        transactions = txns,
        parties = parties,
        accountLedgers = accLedgers,
        vouchers = vouchers,
        settlements = settlements,
        reminders = reminders,
      )
    }

    return ParsedBackup(settings = settings, bundles = bundles)
  }
}
