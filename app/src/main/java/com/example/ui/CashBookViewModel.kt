package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountingModuleRepository
import com.example.data.CashBookRepository
import com.example.domain.AccountingCalculator
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.domain.ExportReportType
import com.example.domain.ReportSpecBuilder
import com.example.export.PdfGenerator
import com.example.export.XlsxGenerator
import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountLedgerSummaryRow
import com.example.model.AccountingVoucher
import com.example.model.AgeingSummary
import com.example.model.Business
import com.example.model.CashBookReport
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DashboardSummary
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.JournalEntry
import com.example.model.Ledger
import com.example.model.LedgerSummary
import com.example.model.Party
import com.example.model.PartySummary
import com.example.model.PartyType
import com.example.model.PaymentMode
import com.example.model.PaymentReminder
import com.example.model.ReminderCategory
import com.example.model.ReminderDisplayState
import com.example.model.ReminderStatus
import com.example.model.ReminderSummaryItem
import com.example.model.RepeatFrequency
import com.example.model.Settlement
import com.example.model.SettlementType
import com.example.model.TransactionType
import com.example.model.TypeFilter
import com.example.model.UserSettings
import com.example.model.VoucherStatusRow
import com.example.model.VoucherType
import com.example.notifications.ReminderNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CashBookViewModel(
  private val repository: CashBookRepository,
  val currentUserId: String,
  private val moduleRepository: AccountingModuleRepository = AccountingModuleRepository(repository),
) : ViewModel() {

  private fun <T> Flow<T>.toSafeUiState(
    initial: UiState<T> = UiState.Loading,
    errorContext: String,
  ): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error $errorContext", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed: $errorContext"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = initial,
      )

  private fun <T> observeForActiveBusiness(
    errorContext: String,
    loader: (String) -> Flow<List<T>>,
  ): StateFlow<UiState<List<T>>> =
    activeBusiness
      .flatMapLatest { biz ->
        if (biz == null) {
          flowOf(UiState.Success(emptyList()))
        } else {
          loader(biz.id)
            .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
              val fsErr =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (fsErr == null && error is CancellationException) throw error
              emit(UiState.Error((fsErr ?: error).localizedMessage ?: "Failed $errorContext"))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val userSettingsState: StateFlow<UiState<UserSettings>> =
    repository
      .observeUserSettings(currentUserId)
      .toSafeUiState(errorContext = "observing user settings")

  val businessesState: StateFlow<UiState<List<Business>>> =
    repository
      .observeBusinesses(currentUserId)
      .toSafeUiState(errorContext = "observing businesses")

  private val _selectedBusinessId = MutableStateFlow<String?>(null)

  val activeBusiness: StateFlow<Business?> =
    combine(businessesState, userSettingsState, _selectedBusinessId) { bizState, settingsState, manualId ->
        val list = (bizState as? UiState.Success)?.data ?: return@combine null
        if (list.isEmpty()) return@combine null
        val savedDefault = (settingsState as? UiState.Success)?.data?.defaultBusinessId
        list.firstOrNull { it.id == manualId }
          ?: list.firstOrNull { it.id == savedDefault }
          ?: list.first()
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val ledgersState: StateFlow<UiState<List<Ledger>>> =
    observeForActiveBusiness("loading ledgers") { bizId ->
      repository.observeLedgers(currentUserId, bizId)
    }

  val transactionsState: StateFlow<UiState<List<CashTransaction>>> =
    observeForActiveBusiness("loading transactions") { bizId ->
      repository.observeTransactions(currentUserId, bizId)
    }

  val partiesState: StateFlow<UiState<List<Party>>> =
    observeForActiveBusiness("loading parties") { bizId ->
      moduleRepository.observeParties(currentUserId, bizId)
    }

  val accountLedgersState: StateFlow<UiState<List<AccountLedger>>> =
    observeForActiveBusiness("loading account ledgers") { bizId ->
      moduleRepository.observeAccountLedgers(currentUserId, bizId)
    }

  val vouchersState: StateFlow<UiState<List<AccountingVoucher>>> =
    observeForActiveBusiness("loading vouchers") { bizId ->
      moduleRepository.observeVouchers(currentUserId, bizId)
    }

  val settlementsState: StateFlow<UiState<List<Settlement>>> =
    observeForActiveBusiness("loading settlements") { bizId ->
      moduleRepository.observeSettlements(currentUserId, bizId)
    }

  val journalEntriesState: StateFlow<UiState<List<JournalEntry>>> =
    observeForActiveBusiness("loading journal entries") { bizId ->
      moduleRepository.observeJournalEntries(currentUserId, bizId)
    }

  val remindersState: StateFlow<UiState<List<PaymentReminder>>> =
    observeForActiveBusiness("loading reminders") { bizId ->
      moduleRepository.observeReminders(currentUserId, bizId)
    }

  // Filters & search state
  private val _datePreset = MutableStateFlow(DateFilterPreset.ALL_TIME)
  val datePreset: StateFlow<DateFilterPreset> = _datePreset.asStateFlow()

  private val _customStartIso = MutableStateFlow<String?>(null)
  val customStartIso: StateFlow<String?> = _customStartIso.asStateFlow()

  private val _customEndIso = MutableStateFlow<String?>(null)
  val customEndIso: StateFlow<String?> = _customEndIso.asStateFlow()

  private val _typeFilter = MutableStateFlow(TypeFilter.ALL)
  val typeFilter: StateFlow<TypeFilter> = _typeFilter.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _selectedLedgerId = MutableStateFlow<String?>(null)
  val selectedLedgerId: StateFlow<String?> = _selectedLedgerId.asStateFlow()

  private val _ledgerSearchQuery = MutableStateFlow("")
  val ledgerSearchQuery: StateFlow<String> = _ledgerSearchQuery.asStateFlow()

  private val _isSaving = MutableStateFlow(false)
  val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

  val currentDateFormat: StateFlow<DateFormatOption> =
    userSettingsState
      .map { (it as? UiState.Success)?.data?.dateFormatOption ?: DateFormatOption.DD_MM_YYYY }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), DateFormatOption.DD_MM_YYYY)

  val currentCurrency: StateFlow<CurrencyOption> =
    userSettingsState
      .map { (it as? UiState.Success)?.data?.currencyOption ?: CurrencyOption.INR }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CurrencyOption.INR)

  val resolvedDateBounds: StateFlow<DateRangeBounds> =
    combine(_datePreset, _customStartIso, _customEndIso, currentDateFormat) { preset, start, end, fmt ->
        AccountingCalculator.resolveDateRange(preset, start, end, fmt)
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        DateRangeBounds(null, null, "All Time"),
      )

  val dashboardSummary: StateFlow<DashboardSummary?> =
    combine(activeBusiness, transactionsState, partiesState, vouchersState, settlementsState) {
        biz,
        txnState,
        partiesUi,
        vouchersUi,
        settlementsUi,
      ->
        if (biz == null) return@combine null
        val txns = (txnState as? UiState.Success)?.data ?: emptyList()
        val parties = (partiesUi as? UiState.Success)?.data ?: emptyList()
        val vouchers = (vouchersUi as? UiState.Success)?.data ?: emptyList()
        val settlements = (settlementsUi as? UiState.Success)?.data ?: emptyList()
        AccountingCalculator.computeDashboardSummary(biz, txns, parties, vouchers, settlements)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  val cashBookReport: StateFlow<CashBookReport?> =
    combine(activeBusiness, transactionsState, resolvedDateBounds, _typeFilter, _searchQuery) {
        biz,
        txnState,
        bounds,
        type,
        query ->
        if (biz == null) return@combine null
        val txns = (txnState as? UiState.Success)?.data ?: emptyList()
        AccountingCalculator.buildCashBookReport(biz, txns, bounds, type, query)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  val fullPeriodCashBookReport: StateFlow<CashBookReport?> =
    combine(activeBusiness, transactionsState, resolvedDateBounds) { biz, txnState, bounds ->
        if (biz == null) return@combine null
        val txns = (txnState as? UiState.Success)?.data ?: emptyList()
        AccountingCalculator.buildCashBookReport(biz, txns, bounds, TypeFilter.ALL, "")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  val allLedgerSummaries: StateFlow<List<LedgerSummary>> =
    combine(activeBusiness, ledgersState, transactionsState, resolvedDateBounds) {
        biz,
        ledgersUi,
        txnsUi,
        bounds ->
        if (biz == null) return@combine emptyList()
        val ledgers = (ledgersUi as? UiState.Success)?.data ?: return@combine emptyList()
        val txns = (txnsUi as? UiState.Success)?.data ?: emptyList()
        ledgers.map { ledger ->
          AccountingCalculator.buildLedgerSummary(biz.name, ledger, txns, bounds, "")
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val selectedLedgerSummary: StateFlow<LedgerSummary?> =
    combine(activeBusiness, ledgersState, transactionsState, _selectedLedgerId, resolvedDateBounds, _ledgerSearchQuery) {
        values ->
        val biz = values[0] as Business? ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        val ledgers = (values[1] as UiState<List<Ledger>>).let { (it as? UiState.Success)?.data } ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        val txns = (values[2] as UiState<List<CashTransaction>>).let { (it as? UiState.Success)?.data } ?: emptyList()
        val ledgerId = values[3] as String?
        val bounds = values[4] as DateRangeBounds
        val query = values[5] as String

        val target = ledgers.firstOrNull { it.id == ledgerId } ?: ledgers.firstOrNull() ?: return@combine null
        AccountingCalculator.buildLedgerSummary(biz.name, target, txns, bounds, query)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  val voucherStatusRows: StateFlow<List<VoucherStatusRow>> =
    combine(vouchersState, settlementsState) { vUi, sUi ->
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildVoucherStatusRows(vouchers, settlements)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val debtorSummaries: StateFlow<List<PartySummary>> =
    combine(partiesState, vouchersState, settlementsState) { pUi, vUi, sUi ->
      val parties = (pUi as? UiState.Success)?.data ?: emptyList()
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildPartySummaries(PartyType.DEBTOR, parties, vouchers, settlements)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val creditorSummaries: StateFlow<List<PartySummary>> =
    combine(partiesState, vouchersState, settlementsState) { pUi, vUi, sUi ->
      val parties = (pUi as? UiState.Success)?.data ?: emptyList()
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildPartySummaries(PartyType.CREDITOR, parties, vouchers, settlements)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val receivableAgeing: StateFlow<AgeingSummary> =
    combine(vouchersState, settlementsState) { vUi, sUi ->
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildAgeingReport(PartyType.DEBTOR, vouchers, settlements)
    }.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      AgeingSummary(0L, 0L, 0L, 0L, emptyList()),
    )

  val payableAgeing: StateFlow<AgeingSummary> =
    combine(vouchersState, settlementsState) { vUi, sUi ->
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildAgeingReport(PartyType.CREDITOR, vouchers, settlements)
    }.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      AgeingSummary(0L, 0L, 0L, 0L, emptyList()),
    )

  val salesServiceSummaries: StateFlow<List<AccountLedgerSummaryRow>> =
    combine(vouchersState, settlementsState, resolvedDateBounds) { vUi, sUi, bounds ->
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildAccountLedgerSummary(AccountLedgerGroup.SALES, vouchers, settlements, bounds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val purchaseLedgerSummaries: StateFlow<List<AccountLedgerSummaryRow>> =
    combine(vouchersState, settlementsState, resolvedDateBounds) { vUi, sUi, bounds ->
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildAccountLedgerSummary(AccountLedgerGroup.PURCHASE, vouchers, settlements, bounds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val expenseLedgerSummaries: StateFlow<List<AccountLedgerSummaryRow>> =
    combine(vouchersState, settlementsState, resolvedDateBounds) { vUi, sUi, bounds ->
      val vouchers = (vUi as? UiState.Success)?.data ?: emptyList()
      val settlements = (sUi as? UiState.Success)?.data ?: emptyList()
      AccountingCalculator.buildAccountLedgerSummary(AccountLedgerGroup.EXPENSE, vouchers, settlements, bounds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val classifiedReminders: StateFlow<List<ReminderSummaryItem>> =
    remindersState
      .map { state ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        AccountingCalculator.classifyReminders(list)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val urgentReminderCount: StateFlow<Int> =
    classifiedReminders
      .map { list ->
        list.count {
          it.displayState == ReminderDisplayState.OVERDUE || it.displayState == ReminderDisplayState.DUE_TODAY
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

  val narrationSuggestions: StateFlow<List<String>> =
    transactionsState
      .map { state ->
        val txns = (state as? UiState.Success)?.data ?: emptyList()
        txns
          .sortedByDescending { it.sequenceOrder }
          .mapNotNull { it.narration?.trim()?.takeIf { s -> s.isNotEmpty() } }
          .distinct()
          .take(8)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  fun selectBusiness(businessId: String) {
    _selectedBusinessId.value = businessId
    _selectedLedgerId.value = null
    _searchQuery.value = ""
    _ledgerSearchQuery.value = ""
    viewModelScope.launch {
      repository.saveDefaultBusinessId(businessId)
    }
  }

  fun setDatePreset(preset: DateFilterPreset) {
    _datePreset.value = preset
  }

  fun setCustomDateRange(startIso: String?, endIso: String?) {
    _customStartIso.value = startIso
    _customEndIso.value = endIso
    _datePreset.value = DateFilterPreset.CUSTOM
  }

  fun setTypeFilter(filter: TypeFilter) {
    _typeFilter.value = filter
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun selectLedger(ledgerId: String?) {
    _selectedLedgerId.value = ledgerId
  }

  fun setLedgerSearchQuery(query: String) {
    _ledgerSearchQuery.value = query
  }

  fun createBusiness(
    name: String,
    address: String?,
    mobile: String?,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long = 0L,
    openingBalanceDate: String,
    financialYear: String,
    onResult: (Result<String>) -> Unit,
  ) {
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res =
        repository.createBusiness(
          name = name,
          address = address,
          mobile = mobile,
          openingBalancePaise = openingBalancePaise,
          openingBankBalancePaise = openingBankBalancePaise,
          openingBalanceDate = openingBalanceDate,
          financialYear = financialYear,
        )
      res.onSuccess { newId ->
        _selectedBusinessId.value = newId
        _selectedLedgerId.value = null
        repository.saveDefaultBusinessId(newId)
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  fun updateBusiness(
    businessId: String,
    name: String,
    address: String?,
    mobile: String?,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long = 0L,
    openingBalanceDate: String,
    financialYear: String,
    onResult: (Result<Unit>) -> Unit,
  ) {
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res =
        repository.updateBusiness(
          businessId = businessId,
          name = name,
          address = address,
          mobile = mobile,
          openingBalancePaise = openingBalancePaise,
          openingBankBalancePaise = openingBankBalancePaise,
          openingBalanceDate = openingBalanceDate,
          financialYear = financialYear,
        )
      _isSaving.value = false
      onResult(res)
    }
  }

  fun updateOpeningBalance(
    businessId: String,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long,
    openingBalanceDate: String,
    onResult: (Result<Unit>) -> Unit,
  ) {
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.updateOpeningBalance(businessId, openingBalancePaise, openingBankBalancePaise, openingBalanceDate)
      _isSaving.value = false
      onResult(res)
    }
  }

  fun deleteBusiness(businessId: String, onResult: (Result<Unit>) -> Unit) {
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.deleteBusinessWithData(businessId)
      res.onSuccess {
        if (_selectedBusinessId.value == businessId) {
          _selectedBusinessId.value = null
        }
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  fun createLedger(
    name: String,
    openingBalancePaise: Long = 0L,
    notes: String? = null,
    onResult: (Result<Ledger>) -> Unit,
  ) {
    val biz = activeBusiness.value
    if (biz == null) {
      onResult(Result.failure(IllegalStateException("Select a business first.")))
      return
    }
    val existingLedgers = (ledgersState.value as? UiState.Success)?.data ?: emptyList()
    val duplicate = existingLedgers.firstOrNull { it.nameLower == name.trim().lowercase() }
    if (duplicate != null) {
      onResult(Result.success(duplicate))
      return
    }
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.createLedger(biz.id, name, openingBalancePaise, notes)
      _isSaving.value = false
      onResult(res)
    }
  }

  fun updateLedger(
    ledgerId: String,
    name: String,
    openingBalancePaise: Long,
    notes: String?,
    onResult: (Result<Unit>) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.updateLedgerAndTransactions(biz.id, ledgerId, name, openingBalancePaise, notes)
      _isSaving.value = false
      onResult(res)
    }
  }

  fun deleteLedger(ledgerId: String, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.deleteLedger(biz.id, ledgerId)
      res.onSuccess {
        if (_selectedLedgerId.value == ledgerId) _selectedLedgerId.value = null
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  fun saveTransaction(
    editingTransactionId: String?,
    ledgerId: String?,
    newLedgerName: String?,
    type: TransactionType,
    paymentMode: PaymentMode = PaymentMode.CASH,
    amountPaise: Long,
    dateIso: String,
    narration: String?,
    onResult: (Result<Unit>) -> Unit,
  ) {
    val biz = activeBusiness.value
    if (biz == null) {
      onResult(Result.failure(IllegalStateException("Please create or select a business first.")))
      return
    }
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      try {
        val existingLedgers = (ledgersState.value as? UiState.Success)?.data ?: emptyList()
        val resolvedLedger: Ledger =
          if (!ledgerId.isNullOrBlank()) {
            existingLedgers.firstOrNull { it.id == ledgerId }
              ?: throw IllegalStateException("Selected ledger was not found.")
          } else {
            val trimmedNew = newLedgerName?.trim().orEmpty()
            require(trimmedNew.isNotEmpty()) { "Please select or enter a ledger name." }
            val match = existingLedgers.firstOrNull { it.nameLower == trimmedNew.lowercase() }
            match ?: repository.createLedger(biz.id, trimmedNew, 0L, null).getOrThrow()
          }

        val res =
          if (editingTransactionId == null) {
            repository
              .createTransaction(
                businessId = biz.id,
                ledgerId = resolvedLedger.id,
                ledgerName = resolvedLedger.name,
                type = type,
                paymentMode = paymentMode,
                amountPaise = amountPaise,
                dateIso = dateIso,
                narration = narration,
              )
              .map { Unit }
          } else {
            repository.updateTransaction(
              businessId = biz.id,
              transactionId = editingTransactionId,
              ledgerId = resolvedLedger.id,
              ledgerName = resolvedLedger.name,
              type = type,
              paymentMode = paymentMode,
              amountPaise = amountPaise,
              dateIso = dateIso,
              narration = narration,
            )
          }
        onResult(res)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        onResult(Result.failure(e))
      } finally {
        _isSaving.value = false
      }
    }
  }

  fun deleteTransaction(transactionId: String, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.deleteTransaction(biz.id, transactionId)
      _isSaving.value = false
      onResult(res)
    }
  }

  // --- SUNDRY DEBTORS / CREDITORS ---

  fun saveParty(
    editingPartyId: String?,
    partyType: PartyType,
    name: String,
    mobile: String?,
    address: String?,
    openingBalancePaise: Long,
    notes: String?,
    onResult: (Result<String>) -> Unit,
  ) {
    val biz = activeBusiness.value
    if (biz == null) {
      onResult(Result.failure(IllegalStateException("Select a business first.")))
      return
    }
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res =
        if (editingPartyId == null) {
          moduleRepository.createParty(biz.id, partyType, name, mobile, address, openingBalancePaise, notes).map { it.id }
        } else {
          moduleRepository.updateParty(biz.id, editingPartyId, name, mobile, address, openingBalancePaise, notes).map { editingPartyId }
        }
      _isSaving.value = false
      onResult(res)
    }
  }

  fun deleteParty(partyId: String, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.deleteParty(biz.id, partyId)
      _isSaving.value = false
      onResult(res)
    }
  }

  // --- SALES / PURCHASE / EXPENSE SUB-LEDGERS ---

  fun createAccountLedger(
    group: AccountLedgerGroup,
    name: String,
    onResult: (Result<AccountLedger>) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    val existing = (accountLedgersState.value as? UiState.Success)?.data ?: emptyList()
    val dup = existing.firstOrNull { it.resolvedGroup == group && it.nameLower == name.trim().lowercase() }
    if (dup != null) {
      onResult(Result.success(dup))
      return
    }
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.createAccountLedger(biz.id, group, name)
      _isSaving.value = false
      onResult(res)
    }
  }

  fun updateAccountLedger(ledgerId: String, newName: String, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.updateAccountLedger(biz.id, ledgerId, newName)
      _isSaving.value = false
      onResult(res)
    }
  }

  fun deleteAccountLedger(ledgerId: String, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.deleteAccountLedger(biz.id, ledgerId)
      _isSaving.value = false
      onResult(res)
    }
  }

  // --- SALES / PURCHASE / EXPENSE VOUCHERS ---

  fun saveVoucher(
    context: Context?,
    existingVoucher: AccountingVoucher?,
    voucherType: VoucherType,
    dateIso: String,
    partyId: String?,
    partyNameInput: String,
    accountLedgerId: String?,
    accountLedgerNameInput: String,
    referenceNo: String?,
    totalAmountPaise: Long,
    initialPaidPaise: Long,
    initialPaymentMode: PaymentMode,
    dueDateIso: String?,
    reminderEnabled: Boolean,
    narration: String?,
    onResult: (Result<String>) -> Unit,
  ) {
    val biz = activeBusiness.value
    if (biz == null) {
      onResult(Result.failure(IllegalStateException("Select a business first.")))
      return
    }
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      try {
        val ledgerGroup =
          when (voucherType) {
            VoucherType.SALE -> AccountLedgerGroup.SALES
            VoucherType.PURCHASE -> AccountLedgerGroup.PURCHASE
            VoucherType.EXPENSE -> AccountLedgerGroup.EXPENSE
          }
        val currentAccLedgers = (accountLedgersState.value as? UiState.Success)?.data ?: emptyList()
        val resolvedLedger =
          if (!accountLedgerId.isNullOrBlank()) {
            currentAccLedgers.firstOrNull { it.id == accountLedgerId }
              ?: throw IllegalStateException("Selected ledger was not found.")
          } else {
            val trimmed = accountLedgerNameInput.trim()
            require(trimmed.isNotEmpty()) { "Select or enter a ${ledgerGroup.label} ledger." }
            currentAccLedgers.firstOrNull { it.resolvedGroup == ledgerGroup && it.nameLower == trimmed.lowercase() }
              ?: moduleRepository.createAccountLedger(biz.id, ledgerGroup, trimmed).getOrThrow()
          }

        val targetPartyType = if (voucherType == VoucherType.SALE) PartyType.DEBTOR else PartyType.CREDITOR
        val duePaise = (totalAmountPaise - initialPaidPaise).coerceAtLeast(0L)
        val trimmedParty = partyNameInput.trim()
        val currentParties = (partiesState.value as? UiState.Success)?.data ?: emptyList()

        val (resolvedPartyId, resolvedPartyName) =
          when {
            !partyId.isNullOrBlank() -> {
              val found = currentParties.firstOrNull { it.id == partyId }
              if (found != null) found.id to found.name else "" to trimmedParty
            }
            trimmedParty.isNotEmpty() -> {
              val match = currentParties.firstOrNull { it.resolvedPartyType == targetPartyType && it.nameLower == trimmedParty.lowercase() }
                ?: if (voucherType != VoucherType.EXPENSE || duePaise > 0L) {
                  moduleRepository.createParty(biz.id, targetPartyType, trimmedParty, null, null, 0L, null).getOrThrow()
                } else {
                  null
                }
              (match?.id ?: "") to (match?.name ?: trimmedParty)
            }
            else -> {
              if (duePaise > 0L && voucherType != VoucherType.EXPENSE) {
                throw IllegalArgumentException(
                  if (voucherType == VoucherType.SALE) "Customer name is required for Credit Sales."
                  else "Supplier name is required for Credit Purchases."
                )
              }
              "" to ""
            }
          }

        val res =
          moduleRepository.saveVoucherAtomic(
            businessId = biz.id,
            existingVoucher = existingVoucher,
            voucherType = voucherType,
            dateIso = dateIso,
            partyId = resolvedPartyId,
            partyName = resolvedPartyName,
            accountLedgerId = resolvedLedger.id,
            accountLedgerName = resolvedLedger.name,
            referenceNo = referenceNo,
            totalAmountPaise = totalAmountPaise,
            initialPaidPaise = initialPaidPaise,
            initialPaymentMode = initialPaymentMode,
            dueDateIso = dueDateIso,
            reminderEnabled = reminderEnabled,
            narration = narration,
          )

        res.onSuccess { (_, rem) ->
          if (context != null) {
            if (rem != null) {
              ReminderNotificationHelper.scheduleReminder(context, rem, currentCurrency.value)
            } else {
              val oldReminderId = existingVoucher?.linkedReminderId
              if (!oldReminderId.isNullOrBlank()) {
                ReminderNotificationHelper.cancelReminder(context, oldReminderId)
              }
            }
          }
        }
        onResult(res.map { it.first })
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        onResult(Result.failure(e))
      } finally {
        _isSaving.value = false
      }
    }
  }

  fun deleteVoucher(context: Context?, voucher: AccountingVoucher, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.deleteVoucherAtomic(biz.id, voucher)
      res.onSuccess {
        if (context != null && !voucher.linkedReminderId.isNullOrBlank()) {
          ReminderNotificationHelper.cancelReminder(context, voucher.linkedReminderId)
        }
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  // --- RECEIPTS & PAYMENTS (SETTLEMENTS) ---

  fun recordSettlement(
    settlementType: SettlementType,
    partyId: String,
    partyName: String,
    voucherRow: VoucherStatusRow?,
    amountPaise: Long,
    paymentMode: PaymentMode,
    dateIso: String,
    narration: String?,
    onResult: (Result<String>) -> Unit,
  ) {
    val biz = activeBusiness.value
    if (biz == null) {
      onResult(Result.failure(IllegalStateException("Select a business first.")))
      return
    }
    if (voucherRow != null && amountPaise > voucherRow.dueAmountPaise) {
      onResult(
        Result.failure(
          IllegalArgumentException(
            "Amount exceeds pending due (${AccountingFormatters.formatCurrency(voucherRow.dueAmountPaise, currentCurrency.value)})."
          )
        )
      )
      return
    }
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val completeRemId =
        if (voucherRow != null && amountPaise >= voucherRow.dueAmountPaise) {
          voucherRow.voucher.linkedReminderId?.takeIf { it.isNotBlank() }
        } else {
          null
        }
      val refLabel =
        voucherRow?.voucher?.let { v ->
          v.referenceNo?.takeIf { it.isNotBlank() } ?: v.accountLedgerName
        }
      val res =
        moduleRepository.recordSettlementAtomic(
          businessId = biz.id,
          settlementType = settlementType,
          partyId = partyId,
          partyName = partyName,
          voucherId = voucherRow?.voucher?.id,
          voucherRefNo = refLabel,
          amountPaise = amountPaise,
          paymentMode = paymentMode,
          dateIso = dateIso,
          narration = narration,
          markLinkedReminderCompleted = completeRemId,
        )
      _isSaving.value = false
      onResult(res)
    }
  }

  fun deleteSettlement(settlement: Settlement, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.deleteSettlementAtomic(biz.id, settlement)
      _isSaving.value = false
      onResult(res)
    }
  }

  // --- PAYMENT REMINDERS ---

  fun saveReminder(
    context: Context?,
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
    onResult: (Result<PaymentReminder>) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res =
        moduleRepository.saveReminder(
          businessId = biz.id,
          existingId = existingId,
          category = category,
          title = title,
          partyName = partyName,
          amountPaise = amountPaise,
          dueDateIso = dueDateIso,
          reminderDateIso = reminderDateIso,
          reminderTime = reminderTime,
          repeatFrequency = repeatFrequency,
          notes = notes,
        )
      res.onSuccess { rem ->
        if (context != null) {
          ReminderNotificationHelper.scheduleReminder(context, rem, currentCurrency.value)
        }
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  fun toggleReminderCompleted(
    context: Context?,
    reminder: PaymentReminder,
    onResult: (Result<Unit>) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val newStatus =
        if (reminder.resolvedStatus == ReminderStatus.COMPLETED) ReminderStatus.PENDING
        else ReminderStatus.COMPLETED
      val res = moduleRepository.updateReminderStatus(biz.id, reminder.id, newStatus)
      res.onSuccess {
        if (context != null) {
          if (newStatus == ReminderStatus.COMPLETED) {
            ReminderNotificationHelper.cancelReminder(context, reminder.id)
          } else {
            ReminderNotificationHelper.scheduleReminder(
              context,
              reminder.copy(status = newStatus.wireValue),
              currentCurrency.value,
            )
          }
        }
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  fun deleteReminder(context: Context?, reminderId: String, onResult: (Result<Unit>) -> Unit) {
    val biz = activeBusiness.value ?: return
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = moduleRepository.deleteReminder(biz.id, reminderId)
      res.onSuccess {
        if (context != null) ReminderNotificationHelper.cancelReminder(context, reminderId)
      }
      _isSaving.value = false
      onResult(res)
    }
  }

  // --- SETTINGS & EXPORTS ---

  fun saveSettings(
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    onResult: (Result<Unit>) -> Unit,
  ) {
    viewModelScope.launch {
      val res = repository.saveUserSettings(dateFormat, currency, activeBusiness.value?.id)
      onResult(res)
    }
  }

  fun generateCashBookXlsxFile(context: Context): Result<File> =
    runCatching {
      val report = fullPeriodCashBookReport.value ?: error("No business selected")
      val safeName = sanitizeFilename(report.business.name)
      val file = prepareExportFile(context, "${safeName}_CashBook.xlsx")
      FileOutputStream(file).use { out ->
        XlsxGenerator.writeCashBookXlsx(report, currentDateFormat.value, currentCurrency.value, out)
      }
      file
    }

  fun generateCashBookPdfFile(context: Context): Result<File> =
    runCatching {
      val report = fullPeriodCashBookReport.value ?: error("No business selected")
      val safeName = sanitizeFilename(report.business.name)
      val file = prepareExportFile(context, "${safeName}_CashBook.pdf")
      FileOutputStream(file).use { out ->
        PdfGenerator.writeCashBookPdf(report, currentDateFormat.value, currentCurrency.value, out)
      }
      file
    }

  fun generateLedgerXlsxFile(context: Context, ledgerId: String): Result<File> =
    runCatching {
      val biz = activeBusiness.value ?: error("No business selected")
      val ledgers = (ledgersState.value as? UiState.Success)?.data ?: emptyList()
      val ledger = ledgers.firstOrNull { it.id == ledgerId } ?: error("Ledger not found")
      val txns = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
      val bounds = resolvedDateBounds.value
      val summary = AccountingCalculator.buildLedgerSummary(biz.name, ledger, txns, bounds)
      val safeName = sanitizeFilename("${biz.name}_${ledger.name}")
      val file = prepareExportFile(context, "${safeName}_Ledger.xlsx")
      FileOutputStream(file).use { out ->
        XlsxGenerator.writeLedgerXlsx(summary, bounds.displayLabel, currentDateFormat.value, currentCurrency.value, out)
      }
      file
    }

  fun generateLedgerPdfFile(context: Context, ledgerId: String): Result<File> =
    runCatching {
      val biz = activeBusiness.value ?: error("No business selected")
      val ledgers = (ledgersState.value as? UiState.Success)?.data ?: emptyList()
      val ledger = ledgers.firstOrNull { it.id == ledgerId } ?: error("Ledger not found")
      val txns = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
      val bounds = resolvedDateBounds.value
      val summary = AccountingCalculator.buildLedgerSummary(biz.name, ledger, txns, bounds)
      val safeName = sanitizeFilename("${biz.name}_${ledger.name}")
      val file = prepareExportFile(context, "${safeName}_Ledger.pdf")
      FileOutputStream(file).use { out ->
        PdfGenerator.writeLedgerPdf(summary, bounds.displayLabel, currentDateFormat.value, currentCurrency.value, out)
      }
      file
    }

  fun generateModuleReportXlsxFile(
    context: Context,
    reportType: ExportReportType,
    selectedPartyId: String? = null,
  ): Result<File> =
    runCatching {
      val biz = activeBusiness.value ?: error("No business selected")
      val spec =
        ReportSpecBuilder.buildSpec(
          type = reportType,
          business = biz,
          parties = (partiesState.value as? UiState.Success)?.data ?: emptyList(),
          vouchers = (vouchersState.value as? UiState.Success)?.data ?: emptyList(),
          settlements = (settlementsState.value as? UiState.Success)?.data ?: emptyList(),
          dateBounds = resolvedDateBounds.value,
          dateFormat = currentDateFormat.value,
          selectedPartyId = selectedPartyId,
        )
      val safeName = sanitizeFilename("${biz.name}_${reportType.fileSuffix}")
      val file = prepareExportFile(context, "$safeName.xlsx")
      FileOutputStream(file).use { out ->
        XlsxGenerator.writeGenericReportXlsx(spec, currentCurrency.value, out)
      }
      file
    }

  fun generateModuleReportPdfFile(
    context: Context,
    reportType: ExportReportType,
    selectedPartyId: String? = null,
  ): Result<File> =
    runCatching {
      val biz = activeBusiness.value ?: error("No business selected")
      val spec =
        ReportSpecBuilder.buildSpec(
          type = reportType,
          business = biz,
          parties = (partiesState.value as? UiState.Success)?.data ?: emptyList(),
          vouchers = (vouchersState.value as? UiState.Success)?.data ?: emptyList(),
          settlements = (settlementsState.value as? UiState.Success)?.data ?: emptyList(),
          dateBounds = resolvedDateBounds.value,
          dateFormat = currentDateFormat.value,
          selectedPartyId = selectedPartyId,
        )
      val safeName = sanitizeFilename("${biz.name}_${reportType.fileSuffix}")
      val file = prepareExportFile(context, "$safeName.pdf")
      FileOutputStream(file).use { out ->
        PdfGenerator.writeGenericReportPdf(spec, currentDateFormat.value, currentCurrency.value, out)
      }
      file
    }

  fun exportBackupJson(onResult: (Result<String>) -> Unit) {
    viewModelScope.launch {
      val res = repository.exportFullBackupJson()
      onResult(res)
    }
  }

  fun restoreBackupJson(rawJson: String, onResult: (Result<Int>) -> Unit) {
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      val res = repository.restoreBackupJson(rawJson)
      _isSaving.value = false
      onResult(res)
    }
  }

  private fun prepareExportFile(context: Context, filename: String): File {
    val dir = File(context.cacheDir, "exports")
    if (!dir.exists()) dir.mkdirs()
    return File(dir, filename)
  }

  private fun sanitizeFilename(raw: String): String =
    raw.replace(Regex("[^a-zA-Z0-9_\\-]+"), "_").trim('_').ifEmpty { "Report" }

  private companion object {
    const val TAG = "CashBookVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
