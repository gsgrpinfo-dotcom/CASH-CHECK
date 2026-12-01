package com.example.data

import com.example.domain.AccountingFormatters
import com.example.domain.DoubleEntryBuilder
import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountingVoucher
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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AccountingModuleRepository(
  private val base: CashBookRepository,
) {
  private val db get() = base.db

  private fun bizRef(uid: String, businessId: String) =
    db.collection("users").document(uid).collection("businesses").document(businessId)

  fun observeParties(userId: String, businessId: String): Flow<List<Party>> = flow {
    val path = "users/$userId/businesses/$businessId/parties"
    emitAll(
      base.wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow = bizRef(userId, businessId).collection("parties").snapshots().map { snap ->
          snap.toObjects(Party::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.nameLower }
        },
      )
    )
  }

  fun observeAccountLedgers(userId: String, businessId: String): Flow<List<AccountLedger>> = flow {
    val path = "users/$userId/businesses/$businessId/accountLedgers"
    emitAll(
      base.wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow = bizRef(userId, businessId).collection("accountLedgers").snapshots().map { snap ->
          snap.toObjects(AccountLedger::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.nameLower }
        },
      )
    )
  }

  fun observeVouchers(userId: String, businessId: String): Flow<List<AccountingVoucher>> = flow {
    val path = "users/$userId/businesses/$businessId/vouchers"
    emitAll(
      base.wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow = bizRef(userId, businessId).collection("vouchers").snapshots().map { snap ->
          snap.toObjects(AccountingVoucher::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        },
      )
    )
  }

  fun observeSettlements(userId: String, businessId: String): Flow<List<Settlement>> = flow {
    val path = "users/$userId/businesses/$businessId/settlements"
    emitAll(
      base.wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow = bizRef(userId, businessId).collection("settlements").snapshots().map { snap ->
          snap.toObjects(Settlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        },
      )
    )
  }

  fun observeJournalEntries(userId: String, businessId: String): Flow<List<JournalEntry>> = flow {
    val path = "users/$userId/businesses/$businessId/journalEntries"
    emitAll(
      base.wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow = bizRef(userId, businessId).collection("journalEntries").snapshots().map { snap ->
          snap.toObjects(JournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareByDescending<JournalEntry> { it.dateIso }.thenByDescending { it.sequenceOrder })
        },
      )
    )
  }

  fun observeReminders(userId: String, businessId: String): Flow<List<PaymentReminder>> = flow {
    val path = "users/$userId/businesses/$businessId/reminders"
    emitAll(
      base.wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow = bizRef(userId, businessId).collection("reminders").snapshots().map { snap ->
          snap.toObjects(PaymentReminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        },
      )
    )
  }

  suspend fun createParty(
    businessId: String,
    partyType: PartyType,
    name: String,
    mobile: String?,
    address: String?,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Party> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/parties"
    return try {
      val uid = base.requireUserId()
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Party name must be 1–100 chars" }
      require(openingBalancePaise >= 0L) { "Opening balance cannot be negative" }

      val docRef = bizRef(uid, businessId).collection("parties").document()
      path = docRef.path
      val payload =
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "partyType" to partyType.wireValue,
          "name" to trimmed,
          "nameLower" to trimmed.lowercase(),
          "mobile" to mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
          "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          "openingBalancePaise" to openingBalancePaise,
          "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(
        Party(
          id = docRef.id,
          userId = uid,
          businessId = businessId,
          partyType = partyType.wireValue,
          name = trimmed,
          nameLower = trimmed.lowercase(),
          mobile = mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
          address = address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          openingBalancePaise = openingBalancePaise,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateParty(
    businessId: String,
    partyId: String,
    name: String,
    mobile: String?,
    address: String?,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/parties/$partyId"
    return try {
      val uid = base.requireUserId()
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Party name must be 1–100 chars" }
      val bRef = bizRef(uid, businessId)
      val docRef = bRef.collection("parties").document(partyId)
      path = docRef.path

      docRef.update(
        mapOf(
          "name" to trimmed,
          "nameLower" to trimmed.lowercase(),
          "mobile" to (mobile?.trim()?.take(25) ?: ""),
          "address" to (address?.trim()?.take(300) ?: ""),
          "openingBalancePaise" to openingBalancePaise.coerceAtLeast(0L),
          "notes" to (notes?.trim()?.take(300) ?: ""),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val matchingVouchers = bRef.collection("vouchers").whereEqualTo("partyId", partyId).get().await().documents
      for (chunk in matchingVouchers.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { doc ->
          batch.update(doc.reference, mapOf("partyName" to trimmed, "updatedAt" to FieldValue.serverTimestamp()))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteParty(businessId: String, partyId: String): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/parties/$partyId"
    return try {
      val uid = base.requireUserId()
      val ref = bizRef(uid, businessId).collection("parties").document(partyId)
      path = ref.path
      ref.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createAccountLedger(
    businessId: String,
    group: AccountLedgerGroup,
    name: String,
  ): Result<AccountLedger> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/accountLedgers"
    return try {
      val uid = base.requireUserId()
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 chars" }
      val ref = bizRef(uid, businessId).collection("accountLedgers").document()
      path = ref.path
      ref.set(
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "group" to group.wireValue,
          "name" to trimmed,
          "nameLower" to trimmed.lowercase(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(
        AccountLedger(
          id = ref.id,
          userId = uid,
          businessId = businessId,
          group = group.wireValue,
          name = trimmed,
          nameLower = trimmed.lowercase(),
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateAccountLedger(
    businessId: String,
    ledgerId: String,
    newName: String,
  ): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/accountLedgers/$ledgerId"
    return try {
      val uid = base.requireUserId()
      val trimmed = newName.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 chars" }
      val bRef = bizRef(uid, businessId)
      val ref = bRef.collection("accountLedgers").document(ledgerId)
      path = ref.path
      ref.update(
        mapOf(
          "name" to trimmed,
          "nameLower" to trimmed.lowercase(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val matching = bRef.collection("vouchers").whereEqualTo("accountLedgerId", ledgerId).get().await().documents
      for (chunk in matching.chunked(400)) {
        val batch = db.batch()
        chunk.forEach { doc ->
          batch.update(doc.reference, mapOf("accountLedgerName" to trimmed, "updatedAt" to FieldValue.serverTimestamp()))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteAccountLedger(businessId: String, ledgerId: String): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/accountLedgers/$ledgerId"
    return try {
      val uid = base.requireUserId()
      val ref = bizRef(uid, businessId).collection("accountLedgers").document(ledgerId)
      path = ref.path
      ref.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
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
    dueDateIso: String?,
    reminderEnabled: Boolean,
    narration: String?,
  ): Result<Pair<String, PaymentReminder?>> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/vouchers"
    return try {
      val uid = base.requireUserId()
      require(totalAmountPaise > 0L) { "Total amount must be greater than zero." }
      require(initialPaidPaise in 0L..totalAmountPaise) { "Paid/Received amount must be between 0 and Total Amount." }
      require(dateIso.length == 10) { "Invalid date format." }

      val bRef = bizRef(uid, businessId)
      val voucherRef =
        if (existingVoucher == null) bRef.collection("vouchers").document()
        else bRef.collection("vouchers").document(existingVoucher.id)
      path = voucherRef.path
      val voucherId = voucherRef.id
      val seq = existingVoucher?.sequenceOrder ?: System.currentTimeMillis()
      val sourceModule =
        when (voucherType) {
          VoucherType.SALE -> SourceModule.SALE
          VoucherType.PURCHASE -> SourceModule.PURCHASE
          VoucherType.EXPENSE -> SourceModule.EXPENSE
        }

      val batch = db.batch()

      // 1. Linked Cash/Bank transaction (only when initialPaidPaise > 0; preserves zero cash impact for Credit entries!)
      val existingCashId = existingVoucher?.linkedCashTxnId?.takeIf { it.isNotBlank() }
      val newCashTxnId: String? =
        if (initialPaidPaise > 0L) {
          val cashDocId = existingCashId ?: "vtxn_$voucherId"
          val cashRef = bRef.collection("transactions").document(cashDocId)
          val txnType = if (voucherType == VoucherType.SALE) TransactionType.CASH_IN else TransactionType.CASH_OUT
          val cashLedgerDisplay =
            buildString {
              append(accountLedgerName.trim())
              if (partyName.isNotBlank()) {
                append(" - ")
                append(partyName.trim())
              }
            }.take(100)
          val refPrefix = referenceNo?.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
          val fullNarration = "$refPrefix${narration?.trim().orEmpty()}".trim().take(500)

          if (existingCashId != null && cashRef.get().await().exists()) {
            batch.update(
              cashRef,
              mapOf(
                "ledgerId" to accountLedgerId,
                "ledgerName" to cashLedgerDisplay,
                "type" to txnType.wireValue,
                "paymentMode" to initialPaymentMode.wireValue,
                "amountPaise" to initialPaidPaise,
                "dateIso" to dateIso,
                "narration" to fullNarration,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            batch.set(
              cashRef,
              mapOf(
                "userId" to uid,
                "businessId" to businessId,
                "ledgerId" to accountLedgerId,
                "ledgerName" to cashLedgerDisplay,
                "type" to txnType.wireValue,
                "paymentMode" to initialPaymentMode.wireValue,
                "sourceModule" to sourceModule.wireValue,
                "sourceDocId" to voucherId,
                "amountPaise" to initialPaidPaise,
                "dateIso" to dateIso,
                "narration" to fullNarration.takeIf { it.isNotEmpty() },
                "sequenceOrder" to seq,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          cashDocId
        } else {
          if (existingCashId != null) {
            batch.delete(bRef.collection("transactions").document(existingCashId))
          }
          null
        }

      // 2. Linked Payment Reminder
      val duePaise = (totalAmountPaise - initialPaidPaise).coerceAtLeast(0L)
      val existingRemId = existingVoucher?.linkedReminderId?.takeIf { it.isNotBlank() }
      var createdOrUpdatedReminder: PaymentReminder? = null
      val newRemId: String? =
        if (reminderEnabled && duePaise > 0L) {
          val remDocId = existingRemId ?: "vrem_$voucherId"
          val remRef = bRef.collection("reminders").document(remDocId)
          val remCat =
            when (voucherType) {
              VoucherType.SALE -> ReminderCategory.RECEIVABLE
              VoucherType.PURCHASE -> ReminderCategory.PURCHASE_DUE
              VoucherType.EXPENSE -> ReminderCategory.EXPENSE_DUE
            }
          val effDue = dueDateIso?.takeIf { it.length == 10 } ?: AccountingFormatters.addDaysIso(dateIso, 7)
          val remTitle =
            buildString {
              append(if (voucherType == VoucherType.SALE) "Collect " else "Pay ")
              append(accountLedgerName)
              referenceNo?.takeIf { it.isNotBlank() }?.let { append(" ($it)") }
            }.take(140)

          if (existingRemId != null && remRef.get().await().exists()) {
            batch.update(
              remRef,
              mapOf(
                "category" to remCat.wireValue,
                "title" to remTitle,
                "partyName" to partyName.trim().take(100),
                "amountPaise" to duePaise,
                "dueDateIso" to effDue,
                "reminderDateIso" to effDue,
                "notes" to (narration?.trim()?.take(500) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            batch.set(
              remRef,
              mapOf(
                "userId" to uid,
                "businessId" to businessId,
                "category" to remCat.wireValue,
                "title" to remTitle,
                "partyName" to partyName.trim().takeIf { it.isNotEmpty() }?.take(100),
                "amountPaise" to duePaise,
                "dueDateIso" to effDue,
                "reminderDateIso" to effDue,
                "reminderTime" to "10:00",
                "repeatFrequency" to RepeatFrequency.NONE.wireValue,
                "notes" to narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "status" to ReminderStatus.PENDING.wireValue,
                "linkedVoucherId" to voucherId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          createdOrUpdatedReminder = PaymentReminder(
            id = remDocId,
            userId = uid,
            businessId = businessId,
            category = remCat.wireValue,
            title = remTitle,
            partyName = partyName.trim().takeIf { it.isNotEmpty() },
            amountPaise = duePaise,
            dueDateIso = effDue,
            reminderDateIso = effDue,
            reminderTime = "10:00",
            status = ReminderStatus.PENDING.wireValue,
            linkedVoucherId = voucherId,
          )
          remDocId
        } else {
          if (existingRemId != null) {
            batch.delete(bRef.collection("reminders").document(existingRemId))
          }
          null
        }

      // 3. Save or Update Voucher Document
      val cleanDueDate = dueDateIso?.trim()?.takeIf { it.length == 10 }
      if (existingVoucher == null) {
        batch.set(
          voucherRef,
          mapOf(
            "userId" to uid,
            "businessId" to businessId,
            "voucherType" to voucherType.wireValue,
            "dateIso" to dateIso,
            "partyId" to partyId.takeIf { it.isNotBlank() }?.take(128),
            "partyName" to partyName.trim().takeIf { it.isNotEmpty() }?.take(100),
            "accountLedgerId" to accountLedgerId,
            "accountLedgerName" to accountLedgerName.trim().take(100),
            "referenceNo" to referenceNo?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
            "totalAmountPaise" to totalAmountPaise,
            "initialPaidPaise" to initialPaidPaise,
            "initialPaymentMode" to initialPaymentMode.wireValue,
            "dueDateIso" to cleanDueDate,
            "reminderEnabled" to (reminderEnabled && duePaise > 0L),
            "narration" to narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "linkedCashTxnId" to newCashTxnId,
            "linkedReminderId" to newRemId,
            "sequenceOrder" to seq,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null },
        )
      } else {
        batch.update(
          voucherRef,
          mapOf(
            "dateIso" to dateIso,
            "partyId" to partyId.take(128),
            "partyName" to partyName.trim().take(100),
            "accountLedgerId" to accountLedgerId,
            "accountLedgerName" to accountLedgerName.trim().take(100),
            "referenceNo" to (referenceNo?.trim()?.take(60) ?: ""),
            "totalAmountPaise" to totalAmountPaise,
            "initialPaidPaise" to initialPaidPaise,
            "initialPaymentMode" to initialPaymentMode.wireValue,
            "dueDateIso" to (cleanDueDate ?: ""),
            "reminderEnabled" to (reminderEnabled && duePaise > 0L),
            "narration" to (narration?.trim()?.take(500) ?: ""),
            "linkedCashTxnId" to (newCashTxnId ?: ""),
            "linkedReminderId" to (newRemId ?: ""),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      // 4. Balanced Double-Entry Journal Audit Entry
      val je = DoubleEntryBuilder.forVoucher(
        voucherType = voucherType,
        partyName = partyName,
        accountLedgerName = accountLedgerName,
        totalAmountPaise = totalAmountPaise,
        initialPaidPaise = initialPaidPaise,
        paymentMode = initialPaymentMode,
        refNo = referenceNo,
      )
      val jeRef = bRef.collection("journalEntries").document("je_v_$voucherId")
      if (existingVoucher != null && jeRef.get().await().exists()) {
        batch.update(
          jeRef,
          mapOf(
            "dateIso" to dateIso,
            "totalDebitPaise" to je.totalAmountPaise,
            "totalCreditPaise" to je.totalAmountPaise,
            "summary" to je.summary,
            "linesText" to je.linesText,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        batch.set(
          jeRef,
          mapOf(
            "userId" to uid,
            "businessId" to businessId,
            "sourceModule" to sourceModule.wireValue,
            "sourceDocId" to voucherId,
            "dateIso" to dateIso,
            "totalDebitPaise" to je.totalAmountPaise,
            "totalCreditPaise" to je.totalAmountPaise,
            "summary" to je.summary,
            "linesText" to je.linesText,
            "sequenceOrder" to seq,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.commit().await()
      Result.success(voucherId to createdOrUpdatedReminder)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteVoucherAtomic(businessId: String, voucher: AccountingVoucher): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/vouchers/${voucher.id}"
    return try {
      val uid = base.requireUserId()
      val bRef = bizRef(uid, businessId)
      val batch = db.batch()
      batch.delete(bRef.collection("vouchers").document(voucher.id))
      voucher.linkedCashTxnId?.takeIf { it.isNotBlank() }?.let { cashId ->
        batch.delete(bRef.collection("transactions").document(cashId))
      }
      voucher.linkedReminderId?.takeIf { it.isNotBlank() }?.let { remId ->
        batch.delete(bRef.collection("reminders").document(remId))
      }
      batch.delete(bRef.collection("journalEntries").document("je_v_${voucher.id}"))

      // Also clean up any settlements allocated directly to this voucher
      val linkedSettlements = bRef.collection("settlements").whereEqualTo("voucherId", voucher.id).get().await()
      for (doc in linkedSettlements.documents) {
        val cashId = doc.getString("linkedCashTxnId")
        if (!cashId.isNullOrBlank()) {
          batch.delete(bRef.collection("transactions").document(cashId))
        }
        batch.delete(bRef.collection("journalEntries").document("je_set_${doc.id}"))
        batch.delete(doc.reference)
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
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
    dateIso: String,
    narration: String?,
    markLinkedReminderCompleted: String? = null,
  ): Result<String> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/settlements"
    return try {
      val uid = base.requireUserId()
      require(amountPaise > 0L) { "Amount must be greater than zero." }
      require(partyId.isNotBlank() && partyName.isNotBlank()) { "Party is required." }

      val bRef = bizRef(uid, businessId)
      val setRef = bRef.collection("settlements").document()
      path = setRef.path
      val cashRef = bRef.collection("transactions").document("stxn_${setRef.id}")
      val seq = System.currentTimeMillis()
      val isReceipt = settlementType == SettlementType.RECEIPT

      val cashLedgerLabel =
        if (isReceipt) "Receipt - ${partyName.trim()}".take(100)
        else "Payment - ${partyName.trim()}".take(100)
      val cleanNarr =
        buildString {
          voucherRefNo?.takeIf { it.isNotBlank() }?.let { append("Ref: $it ") }
          narration?.trim()?.takeIf { it.isNotEmpty() }?.let { append(it) }
        }.trim().take(500)

      val batch = db.batch()
      batch.set(
        cashRef,
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "ledgerId" to partyId,
          "ledgerName" to cashLedgerLabel,
          "type" to (if (isReceipt) TransactionType.CASH_IN.wireValue else TransactionType.CASH_OUT.wireValue),
          "paymentMode" to paymentMode.wireValue,
          "sourceModule" to (if (isReceipt) SourceModule.RECEIPT.wireValue else SourceModule.PAYMENT.wireValue),
          "sourceDocId" to setRef.id,
          "amountPaise" to amountPaise,
          "dateIso" to dateIso,
          "narration" to cleanNarr.takeIf { it.isNotEmpty() },
          "sequenceOrder" to seq,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )

      batch.set(
        setRef,
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "settlementType" to settlementType.wireValue,
          "partyId" to partyId,
          "partyName" to partyName.trim().take(100),
          "voucherId" to voucherId?.takeIf { it.isNotBlank() },
          "voucherRefNo" to voucherRefNo?.takeIf { it.isNotBlank() }?.take(60),
          "amountPaise" to amountPaise,
          "paymentMode" to paymentMode.wireValue,
          "dateIso" to dateIso,
          "narration" to narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
          "linkedCashTxnId" to cashRef.id,
          "sequenceOrder" to seq,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )

      val je = DoubleEntryBuilder.forSettlement(settlementType, partyName, amountPaise, paymentMode, voucherRefNo)
      batch.set(
        bRef.collection("journalEntries").document("je_set_${setRef.id}"),
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "sourceModule" to (if (isReceipt) SourceModule.RECEIPT.wireValue else SourceModule.PAYMENT.wireValue),
          "sourceDocId" to setRef.id,
          "dateIso" to dateIso,
          "totalDebitPaise" to je.totalAmountPaise,
          "totalCreditPaise" to je.totalAmountPaise,
          "summary" to je.summary,
          "linesText" to je.linesText,
          "sequenceOrder" to seq,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      if (!markLinkedReminderCompleted.isNullOrBlank()) {
        val remRef = bRef.collection("reminders").document(markLinkedReminderCompleted)
        if (remRef.get().await().exists()) {
          batch.update(
            remRef,
            mapOf("status" to ReminderStatus.COMPLETED.wireValue, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
      }

      batch.commit().await()
      Result.success(setRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteSettlementAtomic(businessId: String, settlement: Settlement): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/settlements/${settlement.id}"
    return try {
      val uid = base.requireUserId()
      val bRef = bizRef(uid, businessId)
      val batch = db.batch()
      batch.delete(bRef.collection("settlements").document(settlement.id))
      if (settlement.linkedCashTxnId.isNotBlank()) {
        batch.delete(bRef.collection("transactions").document(settlement.linkedCashTxnId))
      }
      batch.delete(bRef.collection("journalEntries").document("je_set_${settlement.id}"))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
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
  ): Result<PaymentReminder> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/reminders"
    return try {
      val uid = base.requireUserId()
      val cleanTitle = title.trim().take(140)
      require(cleanTitle.isNotEmpty()) { "Reminder title is required." }
      val bRef = bizRef(uid, businessId)
      val ref = if (existingId.isNullOrBlank()) bRef.collection("reminders").document() else bRef.collection("reminders").document(existingId)
      path = ref.path
      val safeTime = if (Regex("^\\d{2}:\\d{2}$").matches(reminderTime.trim())) reminderTime.trim() else "10:00"

      if (existingId.isNullOrBlank()) {
        ref.set(
          mapOf(
            "userId" to uid,
            "businessId" to businessId,
            "category" to category.wireValue,
            "title" to cleanTitle,
            "partyName" to partyName?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
            "amountPaise" to amountPaise.coerceAtLeast(0L),
            "dueDateIso" to dueDateIso,
            "reminderDateIso" to reminderDateIso,
            "reminderTime" to safeTime,
            "repeatFrequency" to repeatFrequency.wireValue,
            "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "status" to status.wireValue,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        ).await()
      } else {
        ref.update(
          mapOf(
            "category" to category.wireValue,
            "title" to cleanTitle,
            "partyName" to (partyName?.trim()?.take(100) ?: ""),
            "amountPaise" to amountPaise.coerceAtLeast(0L),
            "dueDateIso" to dueDateIso,
            "reminderDateIso" to reminderDateIso,
            "reminderTime" to safeTime,
            "repeatFrequency" to repeatFrequency.wireValue,
            "notes" to (notes?.trim()?.take(500) ?: ""),
            "status" to status.wireValue,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      Result.success(
        PaymentReminder(
          id = ref.id,
          userId = uid,
          businessId = businessId,
          category = category.wireValue,
          title = cleanTitle,
          partyName = partyName?.trim()?.takeIf { it.isNotEmpty() },
          amountPaise = amountPaise.coerceAtLeast(0L),
          dueDateIso = dueDateIso,
          reminderDateIso = reminderDateIso,
          reminderTime = safeTime,
          repeatFrequency = repeatFrequency.wireValue,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() },
          status = status.wireValue,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateReminderStatus(
    businessId: String,
    reminderId: String,
    status: ReminderStatus,
  ): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/reminders/$reminderId"
    return try {
      val uid = base.requireUserId()
      val ref = bizRef(uid, businessId).collection("reminders").document(reminderId)
      path = ref.path
      ref.update(
        mapOf("status" to status.wireValue, "updatedAt" to FieldValue.serverTimestamp())
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteReminder(businessId: String, reminderId: String): Result<Unit> {
    var path = "users/${base.auth.currentUser?.uid ?: "unauth"}/businesses/$businessId/reminders/$reminderId"
    return try {
      val uid = base.requireUserId()
      val ref = bizRef(uid, businessId).collection("reminders").document(reminderId)
      path = ref.path
      ref.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
