package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.AccountingFormatters
import com.example.domain.DoubleEntryBuilder
import com.example.export.BackupBusinessBundle
import com.example.export.BackupSerializer
import com.example.model.AccountLedger
import com.example.model.AccountingVoucher
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.JournalEntry
import com.example.model.Ledger
import com.example.model.Party
import com.example.model.PaymentMode
import com.example.model.PaymentReminder
import com.example.model.Settlement
import com.example.model.SourceModule
import com.example.model.TransactionType
import com.example.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CashBookRepository(
  internal val db: FirebaseFirestore,
  internal val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  internal fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  internal fun <T> wrapSnapshotFlow(
    uid: String,
    path: String,
    operationType: OperationType,
    flow: Flow<T>,
  ): Flow<T> =
    flow.catch { error ->
      val firestoreError =
        generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val exceptionToLog = firestoreError ?: (error as? Exception)
      if (exceptionToLog != null && auth.currentUser?.uid == uid) {
        handleFirestoreError(exceptionToLog, operationType, path)
      }
      throw error
    }

  fun observeUserSettings(userId: String): Flow<UserSettings> = flow {
    val path = "users/$userId"
    emitAll(
      wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.GET,
        flow =
          db.collection("users")
            .document(userId)
            .snapshots()
            .map { snapshot ->
              if (snapshot.exists()) {
                snapshot.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                  ?: UserSettings(userId = userId)
              } else {
                UserSettings(userId = userId)
              }
            },
      )
    )
  }

  fun observeBusinesses(userId: String): Flow<List<Business>> = flow {
    val path = "users/$userId/businesses"
    emitAll(
      wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow =
          db.collection("users")
            .document(userId)
            .collection("businesses")
            .snapshots()
            .map { snapshot ->
              snapshot
                .toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.name.lowercase() }
            },
      )
    )
  }

  fun observeLedgers(userId: String, businessId: String): Flow<List<Ledger>> = flow {
    require(businessId.isNotBlank()) { "Business ID must not be blank" }
    val path = "users/$userId/businesses/$businessId/ledgers"
    emitAll(
      wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow =
          db.collection("users")
            .document(userId)
            .collection("businesses")
            .document(businessId)
            .collection("ledgers")
            .snapshots()
            .map { snapshot ->
              snapshot
                .toObjects(Ledger::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.name.lowercase() }
            },
      )
    )
  }

  fun observeTransactions(userId: String, businessId: String): Flow<List<CashTransaction>> = flow {
    require(businessId.isNotBlank()) { "Business ID must not be blank" }
    val path = "users/$userId/businesses/$businessId/transactions"
    emitAll(
      wrapSnapshotFlow(
        uid = userId,
        path = path,
        operationType = OperationType.LIST,
        flow =
          db.collection("users")
            .document(userId)
            .collection("businesses")
            .document(businessId)
            .collection("transactions")
            .snapshots()
            .map { snapshot ->
              snapshot.toObjects(
                CashTransaction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            },
      )
    )
  }

  suspend fun saveUserSettings(
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    defaultBusinessId: String?,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()
      if (existing.exists()) {
        val updates =
          mutableMapOf<String, Any>(
            "dateFormat" to dateFormat.wireValue,
            "currencyCode" to currency.code,
            "currencySymbol" to currency.symbol,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (!defaultBusinessId.isNullOrBlank()) {
          updates["defaultBusinessId"] = defaultBusinessId.take(128)
        }
        docRef.update(updates).await()
      } else {
        val payload =
          mapOf(
            "userId" to uid,
            "dateFormat" to dateFormat.wireValue,
            "currencyCode" to currency.code,
            "currencySymbol" to currency.symbol,
            "defaultBusinessId" to defaultBusinessId?.takeIf { it.isNotBlank() }?.take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveDefaultBusinessId(businessId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef
          .update(
            mapOf(
              "defaultBusinessId" to businessId.take(128),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "dateFormat" to DateFormatOption.DD_MM_YYYY.wireValue,
              "currencyCode" to CurrencyOption.INR.code,
              "currencySymbol" to CurrencyOption.INR.symbol,
              "defaultBusinessId" to businessId.take(128),
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun createBusiness(
    name: String,
    address: String?,
    mobile: String?,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long = 0L,
    openingBalanceDate: String,
    financialYear: String,
  ): Result<String> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses"
    return try {
      val uid = requireUserId()
      val trimmedName = name.trim()
      require(trimmedName.isNotEmpty() && trimmedName.length <= 100) { "Business name must be 1–100 characters" }
      require(openingBalanceDate.length == 10) { "Invalid opening balance date" }
      val fy = financialYear.trim().ifEmpty { AccountingFormatters.currentFinancialYearLabel() }.take(20)

      val docRef = db.collection("users").document(uid).collection("businesses").document()
      path = docRef.path

      val payload =
        mapOf(
          "userId" to uid,
          "name" to trimmedName,
          "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          "mobile" to mobile?.trim()?.takeIf { it.isNotEmpty() }?.take(25),
          "openingBalancePaise" to openingBalancePaise,
          "openingBankBalancePaise" to openingBankBalancePaise,
          "openingBalanceDate" to openingBalanceDate,
          "financialYear" to fy,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateBusiness(
    businessId: String,
    name: String,
    address: String?,
    mobile: String?,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long = 0L,
    openingBalanceDate: String,
    financialYear: String,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId"
    return try {
      val uid = requireUserId()
      require(businessId.isNotBlank()) { "Business ID required" }
      val trimmedName = name.trim()
      require(trimmedName.isNotEmpty() && trimmedName.length <= 100) { "Business name must be 1–100 characters" }
      val fy = financialYear.trim().ifEmpty { AccountingFormatters.currentFinancialYearLabel() }.take(20)
      val docRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      path = docRef.path

      docRef
        .update(
          mapOf(
            "name" to trimmedName,
            "address" to (address?.trim()?.take(300) ?: ""),
            "mobile" to (mobile?.trim()?.take(25) ?: ""),
            "openingBalancePaise" to openingBalancePaise,
            "openingBankBalancePaise" to openingBankBalancePaise,
            "openingBalanceDate" to openingBalanceDate,
            "financialYear" to fy,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateOpeningBalance(
    businessId: String,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long,
    openingBalanceDate: String,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      path = docRef.path
      docRef
        .update(
          mapOf(
            "openingBalancePaise" to openingBalancePaise,
            "openingBankBalancePaise" to openingBankBalancePaise,
            "openingBalanceDate" to openingBalanceDate,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteBusinessWithData(businessId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId"
    return try {
      val uid = requireUserId()
      val bizRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      path = bizRef.path

      val subcollections = listOf(
        "transactions",
        "ledgers",
        "parties",
        "accountLedgers",
        "vouchers",
        "settlements",
        "journalEntries",
        "reminders",
      )
      val allRefs = subcollections.flatMap { sub ->
        bizRef.collection(sub).get().await().documents.map { it.reference }
      }

      for (chunk in allRefs.chunked(450)) {
        val batch = db.batch()
        chunk.forEach { batch.delete(it) }
        batch.commit().await()
      }

      bizRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createLedger(
    businessId: String,
    name: String,
    openingBalancePaise: Long = 0L,
    notes: String? = null,
  ): Result<Ledger> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId/ledgers"
    return try {
      val uid = requireUserId()
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 characters" }

      val docRef =
        db.collection("users")
          .document(uid)
          .collection("businesses")
          .document(businessId)
          .collection("ledgers")
          .document()
      path = docRef.path

      val payload =
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "name" to trimmed,
          "nameLower" to trimmed.lowercase(),
          "openingBalancePaise" to openingBalancePaise,
          "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      docRef.set(payload).await()
      Result.success(
        Ledger(
          id = docRef.id,
          userId = uid,
          businessId = businessId,
          name = trimmed,
          nameLower = trimmed.lowercase(),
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

  suspend fun updateLedgerAndTransactions(
    businessId: String,
    ledgerId: String,
    newName: String,
    openingBalancePaise: Long,
    notes: String?,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId/ledgers/$ledgerId"
    return try {
      val uid = requireUserId()
      val trimmed = newName.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 100) { "Ledger name must be 1–100 characters" }

      val bizRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      val ledgerRef = bizRef.collection("ledgers").document(ledgerId)
      path = ledgerRef.path

      ledgerRef
        .update(
          mapOf(
            "name" to trimmed,
            "nameLower" to trimmed.lowercase(),
            "openingBalancePaise" to openingBalancePaise,
            "notes" to (notes?.trim()?.take(300) ?: ""),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      val matchingTxns =
        bizRef.collection("transactions").whereEqualTo("ledgerId", ledgerId).get().await().documents
      for (chunk in matchingTxns.chunked(450)) {
        val batch = db.batch()
        for (doc in chunk) {
          batch.update(
            doc.reference,
            mapOf(
              "ledgerName" to trimmed,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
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

  suspend fun deleteLedger(businessId: String, ledgerId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId/ledgers/$ledgerId"
    return try {
      val uid = requireUserId()
      val ledgerRef =
        db.collection("users")
          .document(uid)
          .collection("businesses")
          .document(businessId)
          .collection("ledgers")
          .document(ledgerId)
      path = ledgerRef.path
      ledgerRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createTransaction(
    businessId: String,
    ledgerId: String,
    ledgerName: String,
    type: TransactionType,
    paymentMode: PaymentMode = PaymentMode.CASH,
    amountPaise: Long,
    dateIso: String,
    narration: String?,
  ): Result<String> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId/transactions"
    return try {
      val uid = requireUserId()
      require(amountPaise > 0L) { "Amount must be greater than zero" }
      require(dateIso.length == 10) { "Date must be YYYY-MM-DD" }
      require(ledgerId.isNotBlank() && ledgerName.isNotBlank()) { "Ledger is required" }

      val bizRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      val docRef = bizRef.collection("transactions").document()
      path = docRef.path
      val seq = System.currentTimeMillis()
      val cleanLedger = ledgerName.trim().take(100)

      val batch = db.batch()
      val payload =
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "ledgerId" to ledgerId,
          "ledgerName" to cleanLedger,
          "type" to type.wireValue,
          "paymentMode" to paymentMode.wireValue,
          "sourceModule" to SourceModule.MANUAL.wireValue,
          "sourceDocId" to docRef.id,
          "amountPaise" to amountPaise,
          "dateIso" to dateIso,
          "narration" to narration?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
          "sequenceOrder" to seq,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      batch.set(docRef, payload)

      val je = DoubleEntryBuilder.forManualCashBook(type, paymentMode, cleanLedger, amountPaise, narration)
      val jeRef = bizRef.collection("journalEntries").document("je_txn_${docRef.id}")
      batch.set(
        jeRef,
        mapOf(
          "userId" to uid,
          "businessId" to businessId,
          "sourceModule" to SourceModule.MANUAL.wireValue,
          "sourceDocId" to docRef.id,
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

      batch.commit().await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateTransaction(
    businessId: String,
    transactionId: String,
    ledgerId: String,
    ledgerName: String,
    type: TransactionType,
    paymentMode: PaymentMode = PaymentMode.CASH,
    amountPaise: Long,
    dateIso: String,
    narration: String?,
  ): Result<Unit> {
    var path =
      "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId/transactions/$transactionId"
    return try {
      val uid = requireUserId()
      require(amountPaise > 0L) { "Amount must be greater than zero" }
      require(dateIso.length == 10) { "Date must be YYYY-MM-DD" }

      val bizRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      val docRef = bizRef.collection("transactions").document(transactionId)
      path = docRef.path
      val cleanLedger = ledgerName.trim().take(100)

      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "ledgerId" to ledgerId,
          "ledgerName" to cleanLedger,
          "type" to type.wireValue,
          "paymentMode" to paymentMode.wireValue,
          "amountPaise" to amountPaise,
          "dateIso" to dateIso,
          "narration" to (narration?.trim()?.take(500) ?: ""),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      val je = DoubleEntryBuilder.forManualCashBook(type, paymentMode, cleanLedger, amountPaise, narration)
      val jeRef = bizRef.collection("journalEntries").document("je_txn_$transactionId")
      if (jeRef.get().await().exists()) {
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
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteTransaction(businessId: String, transactionId: String): Result<Unit> {
    var path =
      "users/${auth.currentUser?.uid ?: "unauthenticated"}/businesses/$businessId/transactions/$transactionId"
    return try {
      val uid = requireUserId()
      val bizRef = db.collection("users").document(uid).collection("businesses").document(businessId)
      val docRef = bizRef.collection("transactions").document(transactionId)
      path = docRef.path
      val batch = db.batch()
      batch.delete(docRef)
      batch.delete(bizRef.collection("journalEntries").document("je_txn_$transactionId"))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun exportFullBackupJson(): Result<String> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val userDoc = db.collection("users").document(uid).get().await()
      val settings =
        if (userDoc.exists()) {
          userDoc.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }

      val bizSnap = db.collection("users").document(uid).collection("businesses").get().await()
      val businesses = bizSnap.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

      val bundles = mutableListOf<BackupBusinessBundle>()
      for (biz in businesses) {
        val bizRef = db.collection("users").document(uid).collection("businesses").document(biz.id)
        val ledgers = bizRef.collection("ledgers").get().await().toObjects(Ledger::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val txns = bizRef.collection("transactions").get().await().toObjects(CashTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val parties = bizRef.collection("parties").get().await().toObjects(Party::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val accLedgers = bizRef.collection("accountLedgers").get().await().toObjects(AccountLedger::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val vouchers = bizRef.collection("vouchers").get().await().toObjects(AccountingVoucher::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val settlements = bizRef.collection("settlements").get().await().toObjects(Settlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val journalEntries = bizRef.collection("journalEntries").get().await().toObjects(JournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val reminders = bizRef.collection("reminders").get().await().toObjects(PaymentReminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        bundles += BackupBusinessBundle(biz, ledgers, txns, parties, accLedgers, vouchers, settlements, journalEntries, reminders)
      }

      Result.success(BackupSerializer.encodeBackupJson(settings, bundles))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun restoreBackupJson(rawJson: String): Result<Int> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val parsed = BackupSerializer.decodeBackupJson(rawJson)

      parsed.settings?.let { s ->
        saveUserSettings(dateFormat = s.dateFormatOption, currency = s.currencyOption, defaultBusinessId = null)
      }

      var restoredBusinesses = 0
      val businessesCol = db.collection("users").document(uid).collection("businesses")

      for (bundle in parsed.bundles) {
        val bizDocRef = businessesCol.document()
        val bizPayload =
          mapOf(
            "userId" to uid,
            "name" to bundle.business.name,
            "address" to bundle.business.address,
            "mobile" to bundle.business.mobile,
            "openingBalancePaise" to bundle.business.openingBalancePaise,
            "openingBankBalancePaise" to bundle.business.openingBankBalancePaise,
            "openingBalanceDate" to bundle.business.openingBalanceDate,
            "financialYear" to bundle.business.financialYear,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        bizDocRef.set(bizPayload).await()
        restoredBusinesses++

        val ledgerIdMap = mutableMapOf<String, String>()
        for (chunk in bundle.ledgers.chunked(400)) {
          val batch = db.batch()
          for (ledger in chunk) {
            val newRef = bizDocRef.collection("ledgers").document()
            if (ledger.id.isNotBlank()) ledgerIdMap[ledger.id] = newRef.id
            ledgerIdMap[ledger.nameLower] = newRef.id
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "name" to ledger.name,
                "nameLower" to ledger.nameLower,
                "openingBalancePaise" to ledger.openingBalancePaise,
                "notes" to ledger.notes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          batch.commit().await()
        }

        for (chunk in bundle.transactions.chunked(400)) {
          val batch = db.batch()
          for (txn in chunk) {
            val resolvedLedgerId = ledgerIdMap[txn.ledgerId] ?: ledgerIdMap[txn.ledgerName.lowercase()] ?: "restored"
            val newRef = bizDocRef.collection("transactions").document()
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "ledgerId" to resolvedLedgerId,
                "ledgerName" to txn.ledgerName,
                "type" to txn.type,
                "paymentMode" to txn.paymentMode,
                "sourceModule" to txn.sourceModule,
                "amountPaise" to txn.amountPaise,
                "dateIso" to txn.dateIso,
                "narration" to txn.narration,
                "sequenceOrder" to txn.sequenceOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          batch.commit().await()
        }

        val partyIdMap = mutableMapOf<String, String>()
        for (chunk in bundle.parties.chunked(400)) {
          val batch = db.batch()
          for (p in chunk) {
            val newRef = bizDocRef.collection("parties").document()
            if (p.id.isNotBlank()) partyIdMap[p.id] = newRef.id
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "partyType" to p.partyType,
                "name" to p.name,
                "nameLower" to p.nameLower,
                "mobile" to p.mobile,
                "address" to p.address,
                "openingBalancePaise" to p.openingBalancePaise,
                "notes" to p.notes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          batch.commit().await()
        }

        val accLedgerIdMap = mutableMapOf<String, String>()
        for (chunk in bundle.accountLedgers.chunked(400)) {
          val batch = db.batch()
          for (al in chunk) {
            val newRef = bizDocRef.collection("accountLedgers").document()
            if (al.id.isNotBlank()) accLedgerIdMap[al.id] = newRef.id
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "group" to al.group,
                "name" to al.name,
                "nameLower" to al.nameLower,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          batch.commit().await()
        }

        val voucherIdMap = mutableMapOf<String, String>()
        for (chunk in bundle.vouchers.chunked(400)) {
          val batch = db.batch()
          for (v in chunk) {
            val newRef = bizDocRef.collection("vouchers").document()
            if (v.id.isNotBlank()) voucherIdMap[v.id] = newRef.id
            val resolvedPartyId = partyIdMap[v.partyId] ?: v.partyId
            val resolvedAccId = accLedgerIdMap[v.accountLedgerId] ?: v.accountLedgerId.ifBlank { "restored_acc" }
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "voucherType" to v.voucherType,
                "dateIso" to v.dateIso,
                "partyId" to resolvedPartyId,
                "partyName" to v.partyName,
                "accountLedgerId" to resolvedAccId,
                "accountLedgerName" to v.accountLedgerName,
                "referenceNo" to v.referenceNo,
                "totalAmountPaise" to v.totalAmountPaise,
                "initialPaidPaise" to v.initialPaidPaise,
                "initialPaymentMode" to v.initialPaymentMode,
                "dueDateIso" to v.dueDateIso,
                "reminderEnabled" to v.reminderEnabled,
                "narration" to v.narration,
                "sequenceOrder" to v.sequenceOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          batch.commit().await()
        }

        for (chunk in bundle.settlements.chunked(400)) {
          val batch = db.batch()
          for (s in chunk) {
            val newRef = bizDocRef.collection("settlements").document()
            val resolvedPartyId = partyIdMap[s.partyId] ?: s.partyId.ifBlank { "restored_party" }
            val resolvedVoucherId = s.voucherId?.let { voucherIdMap[it] ?: it }
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "settlementType" to s.settlementType,
                "partyId" to resolvedPartyId,
                "partyName" to s.partyName,
                "voucherId" to resolvedVoucherId,
                "voucherRefNo" to s.voucherRefNo,
                "amountPaise" to s.amountPaise,
                "paymentMode" to s.paymentMode,
                "dateIso" to s.dateIso,
                "narration" to s.narration,
                "linkedCashTxnId" to s.linkedCashTxnId.ifBlank { "restored_txn" },
                "sequenceOrder" to s.sequenceOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          batch.commit().await()
        }

        for (chunk in bundle.reminders.chunked(400)) {
          val batch = db.batch()
          for (r in chunk) {
            val newRef = bizDocRef.collection("reminders").document()
            batch.set(
              newRef,
              mapOf(
                "userId" to uid,
                "businessId" to bizDocRef.id,
                "category" to r.category,
                "title" to r.title,
                "partyName" to r.partyName,
                "amountPaise" to r.amountPaise,
                "dueDateIso" to r.dueDateIso,
                "reminderDateIso" to r.reminderDateIso,
                "reminderTime" to r.reminderTime,
                "repeatFrequency" to r.repeatFrequency,
                "notes" to r.notes,
                "status" to r.status,
                "linkedVoucherId" to r.linkedVoucherId?.let { voucherIdMap[it] ?: it },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null },
            )
          }
          batch.commit().await()
        }
      }

      Result.success(restoredBusinesses)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }
}
