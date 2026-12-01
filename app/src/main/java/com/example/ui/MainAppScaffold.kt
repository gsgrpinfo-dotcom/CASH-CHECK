package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.domain.AccountingFormatters
import com.example.domain.ExportReportType
import com.example.model.AccountingVoucher
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.SettlementType
import com.example.model.TransactionType
import com.example.model.VoucherStatusRow
import com.example.model.VoucherType
import com.example.ui.components.BusinessFormDialog
import com.example.ui.components.BusinessSelectorHeader
import com.example.ui.components.OpeningBalanceDialog
import com.example.ui.components.SettlementDialog
import com.example.ui.components.TransactionFormSheet
import com.example.ui.components.VoucherFormSheet
import com.example.ui.components.shareGeneratedFile
import com.example.ui.screens.BusinessesScreen
import com.example.ui.screens.CashBookScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LedgersScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TradingScreen
import com.example.ui.theme.LocalCashBookColors
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.launch

enum class AppDestination(val label: String, val icon: ImageVector) {
  DASHBOARD("Dashboard", Icons.Filled.Dashboard),
  CASH_BOOK("Cash Book", Icons.AutoMirrored.Filled.ReceiptLong),
  TRADING("Trade", Icons.Filled.PointOfSale),
  PARTIES("Parties", Icons.Filled.People),
  LEDGERS("Ledgers", Icons.Filled.Book),
  REMINDERS("Reminders", Icons.Filled.Notifications),
  REPORTS("Reports", Icons.Filled.Assessment),
  BUSINESSES("Businesses", Icons.Filled.Business),
  SETTINGS("Settings", Icons.Filled.Settings),
  MORE("More", Icons.Filled.GridView),
}

@Composable
fun MainAppScaffold(
  viewModel: CashBookViewModel,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val firebaseUser = Firebase.auth.currentUser

  val businessesState by viewModel.businessesState.collectAsStateWithLifecycle()
  val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
  val ledgersState by viewModel.ledgersState.collectAsStateWithLifecycle()
  val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
  val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
  val cashBookReport by viewModel.cashBookReport.collectAsStateWithLifecycle()
  val allLedgerSummaries by viewModel.allLedgerSummaries.collectAsStateWithLifecycle()
  val selectedLedgerSummary by viewModel.selectedLedgerSummary.collectAsStateWithLifecycle()

  val partiesState by viewModel.partiesState.collectAsStateWithLifecycle()
  val accountLedgersState by viewModel.accountLedgersState.collectAsStateWithLifecycle()
  val voucherStatusRows by viewModel.voucherStatusRows.collectAsStateWithLifecycle()
  val settlementsState by viewModel.settlementsState.collectAsStateWithLifecycle()
  val journalEntriesState by viewModel.journalEntriesState.collectAsStateWithLifecycle()
  val debtorSummaries by viewModel.debtorSummaries.collectAsStateWithLifecycle()
  val creditorSummaries by viewModel.creditorSummaries.collectAsStateWithLifecycle()
  val receivableAgeing by viewModel.receivableAgeing.collectAsStateWithLifecycle()
  val payableAgeing by viewModel.payableAgeing.collectAsStateWithLifecycle()
  val salesServiceSummaries by viewModel.salesServiceSummaries.collectAsStateWithLifecycle()
  val purchaseLedgerSummaries by viewModel.purchaseLedgerSummaries.collectAsStateWithLifecycle()
  val expenseLedgerSummaries by viewModel.expenseLedgerSummaries.collectAsStateWithLifecycle()
  val classifiedReminders by viewModel.classifiedReminders.collectAsStateWithLifecycle()
  val urgentReminderCount by viewModel.urgentReminderCount.collectAsStateWithLifecycle()

  val dateFormat by viewModel.currentDateFormat.collectAsStateWithLifecycle()
  val currency by viewModel.currentCurrency.collectAsStateWithLifecycle()
  val datePreset by viewModel.datePreset.collectAsStateWithLifecycle()
  val dateBounds by viewModel.resolvedDateBounds.collectAsStateWithLifecycle()
  val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val ledgerSearchQuery by viewModel.ledgerSearchQuery.collectAsStateWithLifecycle()
  val narrationSuggestions by viewModel.narrationSuggestions.collectAsStateWithLifecycle()
  val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

  val businessesList = (businessesState as? UiState.Success)?.data ?: emptyList()
  val ledgersList = (ledgersState as? UiState.Success)?.data ?: emptyList()
  val partiesList = (partiesState as? UiState.Success)?.data ?: emptyList()
  val accountLedgersList = (accountLedgersState as? UiState.Success)?.data ?: emptyList()
  val settlementsList = (settlementsState as? UiState.Success)?.data ?: emptyList()
  val journalEntriesList = (journalEntriesState as? UiState.Success)?.data ?: emptyList()

  var currentDestination by remember { mutableStateOf(AppDestination.DASHBOARD) }
  var partiesInitialTab by remember { mutableIntStateOf(0) }

  var showBusinessDialog by remember { mutableStateOf(false) }
  var editingBusiness by remember { mutableStateOf<Business?>(null) }
  var editingOpeningBalanceBusiness by remember { mutableStateOf<Business?>(null) }

  var showTxnSheet by remember { mutableStateOf(false) }
  var editingTransaction by remember { mutableStateOf<CashTransaction?>(null) }
  var initialTxnType by remember { mutableStateOf(TransactionType.CASH_IN) }

  var showVoucherSheet by remember { mutableStateOf(false) }
  var activeVoucherType by remember { mutableStateOf(VoucherType.SALE) }
  var editingVoucher by remember { mutableStateOf<AccountingVoucher?>(null) }

  var showSettlementDialog by remember { mutableStateOf(false) }
  var activeSettlementType by remember { mutableStateOf(SettlementType.RECEIPT) }
  var settlementInitialPartyId by remember { mutableStateOf<String?>(null) }
  var settlementInitialVoucherRow by remember { mutableStateOf<VoucherStatusRow?>(null) }

  var pendingSaveFile by remember { mutableStateOf<File?>(null) }
  var pendingBackupJson by remember { mutableStateOf<String?>(null) }

  val createDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
      val file = pendingSaveFile
      val backupStr = pendingBackupJson
      pendingSaveFile = null
      pendingBackupJson = null
      if (uri != null) {
        scope.launch {
          runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
              when {
                file != null -> FileInputStream(file).use { input -> input.copyTo(out) }
                backupStr != null -> out.write(backupStr.toByteArray(Charsets.UTF_8))
              }
            }
          }.onSuccess {
            snackbarHostState.showSnackbar("File saved successfully.")
          }.onFailure { err ->
            snackbarHostState.showSnackbar("Failed to save file: ${err.localizedMessage}")
          }
        }
      }
    }

  val restoreBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
              ?: error("Could not read backup file")
          }.onSuccess { rawJson ->
            viewModel.restoreBackupJson(rawJson) { res ->
              scope.launch {
                res.onSuccess { count ->
                  snackbarHostState.showSnackbar("Restored $count business(es) from backup.")
                }.onFailure { err ->
                  snackbarHostState.showSnackbar("Restore failed: ${err.localizedMessage}")
                }
              }
            }
          }.onFailure { err ->
            snackbarHostState.showSnackbar("Could not open file: ${err.localizedMessage}")
          }
        }
      }
    }

  fun showToast(msg: String) {
    scope.launch { snackbarHostState.showSnackbar(msg) }
  }

  fun saveFileViaSaf(fileResult: Result<File>) {
    fileResult.onSuccess { file ->
      pendingSaveFile = file
      pendingBackupJson = null
      createDocumentLauncher.launch(file.name)
    }.onFailure { err ->
      showToast("Export failed: ${err.localizedMessage}")
    }
  }

  fun shareFile(fileResult: Result<File>, mimeType: String, title: String) {
    fileResult.onSuccess { file ->
      shareGeneratedFile(context, file, mimeType, title)
    }.onFailure { err ->
      showToast("Export failed: ${err.localizedMessage}")
    }
  }

  if (currentDestination != AppDestination.DASHBOARD) {
    BackHandler {
      currentDestination = AppDestination.DASHBOARD
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWideScreen = maxWidth >= 840.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      floatingActionButton = {
        if (!isWideScreen && activeBusiness != null &&
          (currentDestination == AppDestination.DASHBOARD || currentDestination == AppDestination.CASH_BOOK)
        ) {
          FloatingActionButton(
            onClick = {
              editingTransaction = null
              initialTxnType = TransactionType.CASH_IN
              showTxnSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("fab_add_transaction"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Transaction")
          }
        }
      },
      bottomBar = {
        if (!isWideScreen) {
          val mobileTabs =
            listOf(
              AppDestination.DASHBOARD,
              AppDestination.CASH_BOOK,
              AppDestination.TRADING,
              AppDestination.PARTIES,
              AppDestination.MORE,
            )
          val secondaryDestinations =
            setOf(
              AppDestination.MORE,
              AppDestination.LEDGERS,
              AppDestination.REMINDERS,
              AppDestination.REPORTS,
              AppDestination.BUSINESSES,
              AppDestination.SETTINGS,
            )
          NavigationBar {
            mobileTabs.forEach { dest ->
              val selected =
                currentDestination == dest ||
                  (dest == AppDestination.MORE && currentDestination in secondaryDestinations)
              NavigationBarItem(
                selected = selected,
                onClick = { currentDestination = dest },
                icon = {
                  if (dest == AppDestination.MORE && urgentReminderCount > 0) {
                    BadgedBox(badge = { Badge { Text(urgentReminderCount.toString()) } }) {
                      Icon(dest.icon, contentDescription = dest.label)
                    }
                  } else {
                    Icon(dest.icon, contentDescription = dest.label)
                  }
                },
                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        if (isWideScreen) {
          val railDestinations =
            listOf(
              AppDestination.DASHBOARD,
              AppDestination.CASH_BOOK,
              AppDestination.TRADING,
              AppDestination.PARTIES,
              AppDestination.LEDGERS,
              AppDestination.REMINDERS,
              AppDestination.REPORTS,
              AppDestination.BUSINESSES,
              AppDestination.SETTINGS,
            )
          NavigationRail(
            modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
            header = {
              Icon(
                imageVector = Icons.Filled.AccountBalanceWallet,
                contentDescription = "CashBook Pro",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 12.dp),
              )
            },
          ) {
            railDestinations.forEach { dest ->
              NavigationRailItem(
                selected = currentDestination == dest,
                onClick = { currentDestination = dest },
                icon = {
                  if (dest == AppDestination.REMINDERS && urgentReminderCount > 0) {
                    BadgedBox(badge = { Badge { Text(urgentReminderCount.toString()) } }) {
                      Icon(dest.icon, contentDescription = dest.label)
                    }
                  } else {
                    Icon(dest.icon, contentDescription = dest.label)
                  }
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
              )
            }
          }
          VerticalDivider()
        }

        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
          BusinessSelectorHeader(
            businesses = businessesList,
            activeBusiness = activeBusiness,
            onSelectBusiness = { viewModel.selectBusiness(it) },
            onAddBusinessClick = {
              editingBusiness = null
              showBusinessDialog = true
            },
            onManageBusinessesClick = { currentDestination = AppDestination.BUSINESSES },
            onQuickAddTransactionClick = {
              editingTransaction = null
              initialTxnType = TransactionType.CASH_IN
              showTxnSheet = true
            },
            urgentReminderCount = urgentReminderCount,
            onRemindersClick = { currentDestination = AppDestination.REMINDERS },
            showQuickAddButton = isWideScreen || currentDestination != AppDestination.CASH_BOOK,
          )

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            when (currentDestination) {
              AppDestination.DASHBOARD ->
                DashboardScreen(
                  businessesState = businessesState,
                  activeBusiness = activeBusiness,
                  summary = dashboardSummary,
                  transactionsState = transactionsState,
                  urgentReminderCount = urgentReminderCount,
                  dateFormat = dateFormat,
                  currency = currency,
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                  onEditOpeningBalanceClick = { editingOpeningBalanceBusiness = it },
                  onQuickCashInClick = {
                    editingTransaction = null
                    initialTxnType = TransactionType.CASH_IN
                    showTxnSheet = true
                  },
                  onQuickCashOutClick = {
                    editingTransaction = null
                    initialTxnType = TransactionType.CASH_OUT
                    showTxnSheet = true
                  },
                  onQuickVoucherClick = { vType ->
                    editingVoucher = null
                    activeVoucherType = vType
                    showVoucherSheet = true
                  },
                  onQuickSettlementClick = { sType ->
                    activeSettlementType = sType
                    settlementInitialPartyId = null
                    settlementInitialVoucherRow = null
                    showSettlementDialog = true
                  },
                  onOpenDebtorsClick = {
                    partiesInitialTab = 0
                    currentDestination = AppDestination.PARTIES
                  },
                  onOpenCreditorsClick = {
                    partiesInitialTab = 1
                    currentDestination = AppDestination.PARTIES
                  },
                  onOpenTradingTabClick = { currentDestination = AppDestination.TRADING },
                  onOpenRemindersClick = { currentDestination = AppDestination.REMINDERS },
                  onViewCashBookClick = { currentDestination = AppDestination.CASH_BOOK },
                  onTransactionClick = { txn ->
                    editingTransaction = txn
                    initialTxnType = txn.transactionType
                    showTxnSheet = true
                  },
                )

              AppDestination.CASH_BOOK ->
                CashBookScreen(
                  activeBusiness = activeBusiness,
                  report = cashBookReport,
                  datePreset = datePreset,
                  dateBounds = dateBounds,
                  typeFilter = typeFilter,
                  searchQuery = searchQuery,
                  dateFormat = dateFormat,
                  currency = currency,
                  onSelectDatePreset = { viewModel.setDatePreset(it) },
                  onCustomDateRange = { s, e -> viewModel.setCustomDateRange(s, e) },
                  onSelectTypeFilter = { viewModel.setTypeFilter(it) },
                  onSearchQueryChange = { viewModel.setSearchQuery(it) },
                  onAddTransactionClick = {
                    editingTransaction = null
                    initialTxnType = TransactionType.CASH_IN
                    showTxnSheet = true
                  },
                  onEditTransactionClick = { txn ->
                    editingTransaction = txn
                    initialTxnType = txn.transactionType
                    showTxnSheet = true
                  },
                  onDeleteTransaction = { txn ->
                    viewModel.deleteTransaction(txn.id) { res ->
                      res.onSuccess { showToast("Transaction deleted & balances recalculated.") }
                        .onFailure { err -> showToast("Delete failed: ${err.localizedMessage}") }
                    }
                  },
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                )

              AppDestination.TRADING ->
                TradingScreen(
                  activeBusiness = activeBusiness,
                  voucherRows = voucherStatusRows,
                  settlements = settlementsList,
                  accountLedgers = accountLedgersList,
                  salesServiceSummaries = salesServiceSummaries,
                  purchaseLedgerSummaries = purchaseLedgerSummaries,
                  expenseLedgerSummaries = expenseLedgerSummaries,
                  datePreset = datePreset,
                  dateBounds = dateBounds,
                  dateFormat = dateFormat,
                  currency = currency,
                  onSelectDatePreset = { viewModel.setDatePreset(it) },
                  onCustomDateRange = { s, e -> viewModel.setCustomDateRange(s, e) },
                  onAddVoucherClick = { vType ->
                    editingVoucher = null
                    activeVoucherType = vType
                    showVoucherSheet = true
                  },
                  onEditVoucherClick = { v ->
                    editingVoucher = v
                    activeVoucherType = v.resolvedVoucherType
                    showVoucherSheet = true
                  },
                  onDeleteVoucher = { v ->
                    viewModel.deleteVoucher(context, v) { res ->
                      res.onSuccess { showToast("${v.resolvedVoucherType.label} deleted.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onQuickSettleVoucher = { sType, row ->
                    activeSettlementType = sType
                    settlementInitialPartyId = row.voucher.partyId
                    settlementInitialVoucherRow = row
                    showSettlementDialog = true
                  },
                  onOpenSettlementDialog = { sType ->
                    activeSettlementType = sType
                    settlementInitialPartyId = null
                    settlementInitialVoucherRow = null
                    showSettlementDialog = true
                  },
                  onDeleteSettlement = { s ->
                    viewModel.deleteSettlement(s) { res ->
                      res.onSuccess { showToast("${s.resolvedType.label} reversed.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onRenameAccountLedger = { id, newName ->
                    viewModel.updateAccountLedger(id, newName) { res ->
                      res.onSuccess { showToast("Ledger renamed.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onExportReportExcel = { rType -> saveFileViaSaf(viewModel.generateModuleReportXlsxFile(context, rType)) },
                  onExportReportPdf = { rType -> saveFileViaSaf(viewModel.generateModuleReportPdfFile(context, rType)) },
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                )

              AppDestination.PARTIES ->
                PartiesScreen(
                  activeBusiness = activeBusiness,
                  initialTabIndex = partiesInitialTab,
                  debtorSummaries = debtorSummaries,
                  creditorSummaries = creditorSummaries,
                  receivableAgeing = receivableAgeing,
                  payableAgeing = payableAgeing,
                  dateFormat = dateFormat,
                  currency = currency,
                  isSaving = isSaving,
                  onSaveParty = { editId, pType, name, mobile, address, openPaise, notes ->
                    viewModel.saveParty(editId, pType, name, mobile, address, openPaise, notes) { res ->
                      res.onSuccess { showToast("${pType.label} saved.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onDeleteParty = { party ->
                    viewModel.deleteParty(party.id) { res ->
                      res.onSuccess { showToast("${party.name} deleted.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onRecordSettlementClick = { sType, pId ->
                    activeSettlementType = sType
                    settlementInitialPartyId = pId
                    settlementInitialVoucherRow = null
                    showSettlementDialog = true
                  },
                  onExportReportExcel = { rType, pId -> saveFileViaSaf(viewModel.generateModuleReportXlsxFile(context, rType, pId)) },
                  onExportReportPdf = { rType, pId -> saveFileViaSaf(viewModel.generateModuleReportPdfFile(context, rType, pId)) },
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                )

              AppDestination.LEDGERS ->
                LedgersScreen(
                  activeBusiness = activeBusiness,
                  ledgerSummaries = allLedgerSummaries,
                  selectedLedgerSummary = selectedLedgerSummary,
                  datePreset = datePreset,
                  dateBounds = dateBounds,
                  ledgerSearchQuery = ledgerSearchQuery,
                  dateFormat = dateFormat,
                  currency = currency,
                  isSaving = isSaving,
                  onSelectLedger = { viewModel.selectLedger(it) },
                  onLedgerSearchChange = { viewModel.setLedgerSearchQuery(it) },
                  onSelectDatePreset = { viewModel.setDatePreset(it) },
                  onCustomDateRange = { s, e -> viewModel.setCustomDateRange(s, e) },
                  onCreateLedger = { name, opening, notes ->
                    viewModel.createLedger(name, opening, notes) { res ->
                      res.onSuccess { created ->
                        viewModel.selectLedger(created.id)
                        showToast("Ledger \"${created.name}\" saved.")
                      }.onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onUpdateLedger = { ledgerId, name, opening, notes ->
                    viewModel.updateLedger(ledgerId, name, opening, notes) { res ->
                      res.onSuccess { showToast("Ledger updated.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onDeleteLedger = { ledger ->
                    viewModel.deleteLedger(ledger.id) { res ->
                      res.onSuccess { showToast("Ledger deleted.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onExportLedgerPdf = { ledgerId -> saveFileViaSaf(viewModel.generateLedgerPdfFile(context, ledgerId)) },
                  onExportLedgerExcel = { ledgerId -> saveFileViaSaf(viewModel.generateLedgerXlsxFile(context, ledgerId)) },
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                )

              AppDestination.REMINDERS ->
                RemindersScreen(
                  activeBusiness = activeBusiness,
                  reminders = classifiedReminders,
                  upcomingReceiptsPaise = dashboardSummary?.upcomingReceiptsPaise ?: 0L,
                  upcomingPaymentsPaise = dashboardSummary?.upcomingPaymentsPaise ?: 0L,
                  overdueTotalPaise = dashboardSummary?.totalOverdueAmountPaise ?: 0L,
                  dateFormat = dateFormat,
                  currency = currency,
                  isSaving = isSaving,
                  onSaveReminder = { exId, cat, title, party, amt, dueIso, remIso, remTime, repeat, notes ->
                    viewModel.saveReminder(context, exId, cat, title, party, amt, dueIso, remIso, remTime, repeat, notes) { res ->
                      res.onSuccess { showToast("Reminder saved.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onToggleCompleted = { rem ->
                    viewModel.toggleReminderCompleted(context, rem) { res ->
                      res.onSuccess { showToast("Reminder updated.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onRescheduleThreeDays = { rem ->
                    val newDue = AccountingFormatters.addDaysIso(rem.dueDateIso, 3)
                    val newRem = AccountingFormatters.addDaysIso(rem.reminderDateIso, 3)
                    viewModel.saveReminder(
                      context,
                      rem.id,
                      rem.resolvedCategory,
                      rem.title,
                      rem.partyName,
                      rem.amountPaise,
                      newDue,
                      newRem,
                      rem.reminderTime,
                      rem.resolvedRepeat,
                      rem.notes,
                    ) { res ->
                      res.onSuccess { showToast("Rescheduled by +3 days.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onDeleteReminder = { rem ->
                    viewModel.deleteReminder(context, rem.id) { res ->
                      res.onSuccess { showToast("Reminder deleted.") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                )

              AppDestination.REPORTS ->
                ReportsExportScreen(
                  activeBusiness = activeBusiness,
                  cashBookReport = viewModel.fullPeriodCashBookReport.collectAsStateWithLifecycle().value,
                  ledgerSummaries = allLedgerSummaries,
                  debtorSummaries = debtorSummaries,
                  creditorSummaries = creditorSummaries,
                  journalEntries = journalEntriesList,
                  datePreset = datePreset,
                  dateBounds = dateBounds,
                  dateFormat = dateFormat,
                  currency = currency,
                  onSelectDatePreset = { viewModel.setDatePreset(it) },
                  onCustomDateRange = { s, e -> viewModel.setCustomDateRange(s, e) },
                  onSaveCashBookExcel = { saveFileViaSaf(viewModel.generateCashBookXlsxFile(context)) },
                  onShareCashBookExcel = {
                    shareFile(
                      viewModel.generateCashBookXlsxFile(context),
                      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                      "Share Cash Book Excel",
                    )
                  },
                  onSaveCashBookPdf = { saveFileViaSaf(viewModel.generateCashBookPdfFile(context)) },
                  onShareCashBookPdf = {
                    shareFile(
                      viewModel.generateCashBookPdfFile(context),
                      "application/pdf",
                      "Share Cash Book PDF",
                    )
                  },
                  onSaveLedgerExcel = { id -> saveFileViaSaf(viewModel.generateLedgerXlsxFile(context, id)) },
                  onShareLedgerExcel = { id ->
                    shareFile(
                      viewModel.generateLedgerXlsxFile(context, id),
                      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                      "Share Ledger Excel",
                    )
                  },
                  onSaveLedgerPdf = { id -> saveFileViaSaf(viewModel.generateLedgerPdfFile(context, id)) },
                  onShareLedgerPdf = { id ->
                    shareFile(
                      viewModel.generateLedgerPdfFile(context, id),
                      "application/pdf",
                      "Share Ledger PDF",
                    )
                  },
                  onSaveModuleExcel = { rType, pId -> saveFileViaSaf(viewModel.generateModuleReportXlsxFile(context, rType, pId)) },
                  onShareModuleExcel = { rType, pId ->
                    shareFile(
                      viewModel.generateModuleReportXlsxFile(context, rType, pId),
                      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                      "Share ${rType.title} Excel",
                    )
                  },
                  onSaveModulePdf = { rType, pId -> saveFileViaSaf(viewModel.generateModuleReportPdfFile(context, rType, pId)) },
                  onShareModulePdf = { rType, pId ->
                    shareFile(
                      viewModel.generateModuleReportPdfFile(context, rType, pId),
                      "application/pdf",
                      "Share ${rType.title} PDF",
                    )
                  },
                  onCreateBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                )

              AppDestination.BUSINESSES ->
                BusinessesScreen(
                  businesses = businessesList,
                  activeBusinessId = activeBusiness?.id,
                  dateFormat = dateFormat,
                  currency = currency,
                  onSelectBusiness = { id ->
                    viewModel.selectBusiness(id)
                    currentDestination = AppDestination.DASHBOARD
                    showToast("Switched active business.")
                  },
                  onAddBusinessClick = {
                    editingBusiness = null
                    showBusinessDialog = true
                  },
                  onEditBusinessClick = { biz ->
                    editingBusiness = biz
                    showBusinessDialog = true
                  },
                  onEditOpeningBalanceClick = { biz -> editingOpeningBalanceBusiness = biz },
                  onDeleteBusiness = { biz ->
                    viewModel.deleteBusiness(biz.id) { res ->
                      res.onSuccess { showToast("Deleted \"${biz.name}\".") }
                        .onFailure { err -> showToast("Error: ${err.localizedMessage}") }
                    }
                  },
                )

              AppDestination.SETTINGS ->
                SettingsScreen(
                  userDisplayName = firebaseUser?.displayName,
                  userEmail = firebaseUser?.email,
                  dateFormat = dateFormat,
                  currency = currency,
                  businessCount = businessesList.size,
                  onOpenBusinessManagement = { currentDestination = AppDestination.BUSINESSES },
                  onChangeDateFormat = { fmt ->
                    viewModel.saveSettings(fmt, currency) { res ->
                      res.onSuccess { showToast("Date format updated to ${fmt.wireValue}.") }
                    }
                  },
                  onChangeCurrency = { curr ->
                    viewModel.saveSettings(dateFormat, curr) { res ->
                      res.onSuccess { showToast("Currency updated to ${curr.code}.") }
                    }
                  },
                  onExportBackupClick = {
                    viewModel.exportBackupJson { res ->
                      res.onSuccess { json ->
                        pendingSaveFile = null
                        pendingBackupJson = json
                        createDocumentLauncher.launch("CashBook_Backup_${AccountingFormatters.todayIso()}.json")
                      }.onFailure { err ->
                        showToast("Backup failed: ${err.localizedMessage}")
                      }
                    }
                  },
                  onRestoreBackupClick = {
                    restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                  },
                  onLogoutClick = { signOut(credentialManager = credentialManager, scope = scope) },
                )

              AppDestination.MORE ->
                MoreMenuScreen(
                  urgentReminderCount = urgentReminderCount,
                  businessCount = businessesList.size,
                  onNavigate = { dest -> currentDestination = dest },
                )
            }
          }
        }
      }
    }
  }

  if (showBusinessDialog) {
    BusinessFormDialog(
      initialBusiness = editingBusiness,
      dateFormat = dateFormat,
      currency = currency,
      isSaving = isSaving,
      onSave = { name, address, mobile, openingCashPaise, openingBankPaise, openingDate, fy ->
        val existing = editingBusiness
        if (existing == null) {
          viewModel.createBusiness(name, address, mobile, openingCashPaise, openingBankPaise, openingDate, fy) { res ->
            res.onSuccess {
              showBusinessDialog = false
              showToast("Business \"$name\" created.")
            }.onFailure { err -> showToast("Failed: ${err.localizedMessage}") }
          }
        } else {
          viewModel.updateBusiness(existing.id, name, address, mobile, openingCashPaise, openingBankPaise, openingDate, fy) { res ->
            res.onSuccess {
              showBusinessDialog = false
              editingBusiness = null
              showToast("Business updated.")
            }.onFailure { err -> showToast("Failed: ${err.localizedMessage}") }
          }
        }
      },
      onDismiss = {
        showBusinessDialog = false
        editingBusiness = null
      },
    )
  }

  editingOpeningBalanceBusiness?.let { biz ->
    OpeningBalanceDialog(
      business = biz,
      dateFormat = dateFormat,
      currency = currency,
      isSaving = isSaving,
      onSave = { openingCashPaise, openingBankPaise, openingDate ->
        viewModel.updateOpeningBalance(biz.id, openingCashPaise, openingBankPaise, openingDate) { res ->
          res.onSuccess {
            editingOpeningBalanceBusiness = null
            showToast("Opening balances updated.")
          }.onFailure { err -> showToast("Failed: ${err.localizedMessage}") }
        }
      },
      onDismiss = { editingOpeningBalanceBusiness = null },
    )
  }

  if (showTxnSheet && activeBusiness != null) {
    TransactionFormSheet(
      businessName = activeBusiness!!.name,
      editingTransaction = editingTransaction,
      initialType = initialTxnType,
      ledgers = ledgersList,
      narrationSuggestions = narrationSuggestions,
      dateFormat = dateFormat,
      currency = currency,
      isSaving = isSaving,
      onSave = { editId, ledgerId, newLedgerName, type, paymentMode, amountPaise, dateIso, narration, addAnother ->
        viewModel.saveTransaction(
          editingTransactionId = editId,
          ledgerId = ledgerId,
          newLedgerName = newLedgerName,
          type = type,
          paymentMode = paymentMode,
          amountPaise = amountPaise,
          dateIso = dateIso,
          narration = narration,
        ) { res ->
          res.onSuccess {
            if (!addAnother) {
              showTxnSheet = false
              editingTransaction = null
            }
            showToast(if (editId == null) "Transaction saved." else "Transaction updated.")
          }.onFailure { err -> showToast("Save failed: ${err.localizedMessage}") }
        }
      },
      onDismiss = {
        showTxnSheet = false
        editingTransaction = null
      },
    )
  }

  if (showVoucherSheet && activeBusiness != null) {
    VoucherFormSheet(
      businessName = activeBusiness!!.name,
      voucherType = activeVoucherType,
      editingVoucher = editingVoucher,
      parties = partiesList,
      accountLedgers = accountLedgersList,
      dateFormat = dateFormat,
      currency = currency,
      isSaving = isSaving,
      onSave = { ex, vType, dateIso, pId, pName, lId, lName, refNo, totalPaise, paidPaise, pMode, dueIso, remOn, narr ->
        viewModel.saveVoucher(
          context = context,
          existingVoucher = ex,
          voucherType = vType,
          dateIso = dateIso,
          partyId = pId,
          partyNameInput = pName,
          accountLedgerId = lId,
          accountLedgerNameInput = lName,
          referenceNo = refNo,
          totalAmountPaise = totalPaise,
          initialPaidPaise = paidPaise,
          initialPaymentMode = pMode,
          dueDateIso = dueIso,
          reminderEnabled = remOn,
          narration = narr,
        ) { res ->
          res.onSuccess {
            showVoucherSheet = false
            editingVoucher = null
            showToast("${vType.label} saved.")
          }.onFailure { err -> showToast("Error: ${err.localizedMessage}") }
        }
      },
      onDismiss = {
        showVoucherSheet = false
        editingVoucher = null
      },
    )
  }

  if (showSettlementDialog && activeBusiness != null) {
    val partySummaries =
      if (activeSettlementType == SettlementType.RECEIPT) debtorSummaries else creditorSummaries
    SettlementDialog(
      settlementType = activeSettlementType,
      partySummaries = partySummaries,
      initialPartyId = settlementInitialPartyId,
      initialVoucherRow = settlementInitialVoucherRow,
      dateFormat = dateFormat,
      currency = currency,
      isSaving = isSaving,
      onSave = { sType, partyId, partyName, vRow, amtPaise, pMode, dateIso, narr ->
        viewModel.recordSettlement(sType, partyId, partyName, vRow, amtPaise, pMode, dateIso, narr) { res ->
          res.onSuccess {
            showSettlementDialog = false
            settlementInitialPartyId = null
            settlementInitialVoucherRow = null
            showToast("${sType.label} recorded.")
          }.onFailure { err -> showToast("Error: ${err.localizedMessage}") }
        }
      },
      onDismiss = {
        showSettlementDialog = false
        settlementInitialPartyId = null
        settlementInitialVoucherRow = null
      },
    )
  }
}

@Composable
private fun MoreMenuScreen(
  urgentReminderCount: Int,
  businessCount: Int,
  onNavigate: (AppDestination) -> Unit,
) {
  val semantic = LocalCashBookColors.current
  val itemsList =
    listOf(
      Triple(AppDestination.REPORTS, "Reports & 14 Excel/PDF Exports", "Debtors, Creditors, Sales, Purchases, Expenses, Ageing & Audit"),
      Triple(AppDestination.REMINDERS, "Payment Reminders & Alerts", if (urgentReminderCount > 0) "$urgentReminderCount urgent alert(s) pending" else "Schedule receivable/payable alerts"),
      Triple(AppDestination.LEDGERS, "Cash Book Ledgers", "Manage individual Cash Book ledger accounts"),
      Triple(AppDestination.BUSINESSES, "Manage Businesses ($businessCount)", "Switch, add, or edit isolated business profiles"),
      Triple(AppDestination.SETTINGS, "Settings & Backup", "Currency, Date Format, JSON Export/Restore & Sign Out"),
    )

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("more_menu_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text("Accounting Modules & Tools", style = MaterialTheme.typography.headlineSmall)
    }
    items(itemsList.size) { idx ->
      val (dest, title, subtitle) = itemsList[idx]
      Card(
        modifier = Modifier.fillMaxWidth().clickable { onNavigate(dest) }.testTag("more_item_${dest.name.lowercase()}"),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(dest.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
      }
    }
  }
}
