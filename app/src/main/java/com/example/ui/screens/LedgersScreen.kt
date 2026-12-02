package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.model.Business
import com.example.model.CurrencyOption
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.Ledger
import com.example.model.LedgerCategory
import com.example.model.LedgerSummary
import com.example.model.TransactionType
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.DateFilterBar
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun LedgersScreen(
  activeBusiness: Business?,
  ledgerSummaries: List<LedgerSummary>,
  selectedLedgerSummary: LedgerSummary?,
  datePreset: DateFilterPreset,
  dateBounds: DateRangeBounds,
  ledgerSearchQuery: String,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSelectLedger: (String?) -> Unit,
  onLedgerSearchChange: (String) -> Unit,
  onSelectDatePreset: (DateFilterPreset) -> Unit,
  onCustomDateRange: (String?, String?) -> Unit,
  onCreateLedger: (name: String, category: LedgerCategory, openingPaise: Long, notes: String?) -> Unit,
  onUpdateLedger: (ledgerId: String, name: String, category: LedgerCategory, openingPaise: Long, notes: String?) -> Unit,
  onDeleteLedger: (Ledger) -> Unit,
  onExportLedgerPdf: (String) -> Unit,
  onExportLedgerExcel: (String) -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  if (activeBusiness == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var listSearch by remember { mutableStateOf("") }
  var selectedCategoryFilter by remember { mutableStateOf<LedgerCategory?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var editingLedger by remember { mutableStateOf<Ledger?>(null) }
  var deletingLedger by remember { mutableStateOf<Ledger?>(null) }
  var mobileShowingDetail by remember { mutableStateOf(false) }

  BackHandler(enabled = mobileShowingDetail) {
    mobileShowingDetail = false
  }

  val filteredSummaries =
    ledgerSummaries.filter { summary ->
      val matchSearch = listSearch.isBlank() || summary.ledger.name.contains(listSearch.trim(), ignoreCase = true)
      val matchCat = selectedCategoryFilter == null || summary.ledger.resolvedCategory == selectedCategoryFilter
      matchSearch && matchCat
    }

  BoxWithConstraints(modifier = Modifier.fillMaxSize().testTag("ledgers_screen")) {
    val isWide = maxWidth >= 840.dp

    if (isWide) {
      Row(modifier = Modifier.fillMaxSize()) {
        LedgerListPane(
          businessName = activeBusiness.name,
          summaries = filteredSummaries,
          selectedLedgerId = selectedLedgerSummary?.ledger?.id,
          searchQuery = listSearch,
          selectedCategoryFilter = selectedCategoryFilter,
          currency = currency,
          onSearchChange = { listSearch = it },
          onCategoryFilterChange = { selectedCategoryFilter = it },
          onAddLedgerClick = { showCreateDialog = true },
          onSelectLedger = { onSelectLedger(it) },
          modifier = Modifier.weight(0.4f).fillMaxSize(),
        )
        HorizontalDivider(modifier = Modifier.width(1.dp))
        LedgerStatementPane(
          summary = selectedLedgerSummary,
          datePreset = datePreset,
          dateBounds = dateBounds,
          txnSearchQuery = ledgerSearchQuery,
          dateFormat = dateFormat,
          currency = currency,
          showBackButton = false,
          onBack = {},
          onSelectDatePreset = onSelectDatePreset,
          onCustomDateRange = onCustomDateRange,
          onTxnSearchChange = onLedgerSearchChange,
          onEditLedger = { editingLedger = it },
          onDeleteLedger = { deletingLedger = it },
          onExportPdf = { onExportLedgerPdf(it) },
          onExportExcel = { onExportLedgerExcel(it) },
          modifier = Modifier.weight(0.6f).fillMaxSize(),
        )
      }
    } else if (mobileShowingDetail && selectedLedgerSummary != null) {
      LedgerStatementPane(
        summary = selectedLedgerSummary,
        datePreset = datePreset,
        dateBounds = dateBounds,
        txnSearchQuery = ledgerSearchQuery,
        dateFormat = dateFormat,
        currency = currency,
        showBackButton = true,
        onBack = { mobileShowingDetail = false },
        onSelectDatePreset = onSelectDatePreset,
        onCustomDateRange = onCustomDateRange,
        onTxnSearchChange = onLedgerSearchChange,
        onEditLedger = { editingLedger = it },
        onDeleteLedger = { deletingLedger = it },
        onExportPdf = { onExportLedgerPdf(it) },
        onExportExcel = { onExportLedgerExcel(it) },
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      LedgerListPane(
        businessName = activeBusiness.name,
        summaries = filteredSummaries,
        selectedLedgerId = selectedLedgerSummary?.ledger?.id,
        searchQuery = listSearch,
        selectedCategoryFilter = selectedCategoryFilter,
        currency = currency,
        onSearchChange = { listSearch = it },
        onCategoryFilterChange = { selectedCategoryFilter = it },
        onAddLedgerClick = { showCreateDialog = true },
        onSelectLedger = { id ->
          onSelectLedger(id)
          mobileShowingDetail = true
        },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }

  if (showCreateDialog) {
    LedgerFormDialog(
      initialLedger = null,
      currency = currency,
      isSaving = isSaving,
      onSave = { name, category, opening, notes ->
        onCreateLedger(name, category, opening, notes)
        showCreateDialog = false
      },
      onDismiss = { showCreateDialog = false },
    )
  }

  editingLedger?.let { ledger ->
    LedgerFormDialog(
      initialLedger = ledger,
      currency = currency,
      isSaving = isSaving,
      onSave = { name, category, opening, notes ->
        onUpdateLedger(ledger.id, name, category, opening, notes)
        editingLedger = null
      },
      onDismiss = { editingLedger = null },
    )
  }

  deletingLedger?.let { ledger ->
    ConfirmationDialog(
      title = "Delete Ledger?",
      message = "Remove ledger \"${ledger.name}\"? Ledgers linked to existing transactions cannot be deleted until those transactions are moved or removed.",
      confirmLabel = "Delete",
      onConfirm = {
        onDeleteLedger(ledger)
        deletingLedger = null
        mobileShowingDetail = false
      },
      onDismiss = { deletingLedger = null },
    )
  }
}

@Composable
private fun LedgerListPane(
  businessName: String,
  summaries: List<LedgerSummary>,
  selectedLedgerId: String?,
  searchQuery: String,
  selectedCategoryFilter: LedgerCategory?,
  currency: CurrencyOption,
  onSearchChange: (String) -> Unit,
  onCategoryFilterChange: (LedgerCategory?) -> Unit,
  onAddLedgerClick: () -> Unit,
  onSelectLedger: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalCashBookColors.current
  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchChange,
          placeholder = { Text("Search ledgers...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchChange("") }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear")
              }
            }
          },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("ledger_search_input"),
        )
        Button(
          onClick = onAddLedgerClick,
          modifier = Modifier.height(52.dp).testTag("create_ledger_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("New")
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = selectedCategoryFilter == null,
          onClick = { onCategoryFilterChange(null) },
          label = { Text("All") },
        )
        LedgerCategory.entries.forEach { cat ->
          FilterChip(
            selected = selectedCategoryFilter == cat,
            onClick = { onCategoryFilterChange(if (selectedCategoryFilter == cat) null else cat) },
            label = { Text(cat.label) },
          )
        }
      }
    }

    if (summaries.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Filled.Book,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = "No ledgers for $businessName",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "Create ledger accounts (e.g., Sales, Rent, Supplier) or add them directly while entering transactions.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(summaries, key = { it.ledger.id }) { item ->
        val isSelected = item.ledger.id == selectedLedgerId
        Card(
          modifier = Modifier.fillMaxWidth().clickable { onSelectLedger(item.ledger.id) },
          shape = MaterialTheme.shapes.medium,
          colors =
            CardDefaults.cardColors(
              containerColor =
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.surface
            ),
          border =
            BorderStroke(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = item.ledger.name,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = MaterialTheme.shapes.extraSmall,
                ) {
                  Text(
                    text = item.ledger.resolvedCategory.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                  )
                }
              }
              Text(
                text =
                  "${item.transactionCount} entries  •  Cr ${AccountingFormatters.formatCurrency(item.totalCashInPaise, currency)}  •  Dr ${AccountingFormatters.formatCurrency(item.totalCashOutPaise, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = AccountingFormatters.formatCurrency(item.closingBalancePaise, currency),
              style =
                MaterialTheme.typography.titleSmall.copy(
                  fontFamily = TabularMonoFontFamily,
                  fontWeight = FontWeight.Bold,
                ),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LedgerStatementPane(
  summary: LedgerSummary?,
  datePreset: DateFilterPreset,
  dateBounds: DateRangeBounds,
  txnSearchQuery: String,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  showBackButton: Boolean,
  onBack: () -> Unit,
  onSelectDatePreset: (DateFilterPreset) -> Unit,
  onCustomDateRange: (String?, String?) -> Unit,
  onTxnSearchChange: (String) -> Unit,
  onEditLedger: (Ledger) -> Unit,
  onDeleteLedger: (Ledger) -> Unit,
  onExportPdf: (String) -> Unit,
  onExportExcel: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalCashBookColors.current
  if (summary == null) {
    Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
      Text(
        text = "Select a ledger account to inspect its statement.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }

  LazyColumn(
    modifier = modifier,
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          if (showBackButton) {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to ledgers")
            }
          }
          Column {
            Text(
              text = summary.ledger.name,
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = "${summary.businessName} • ${summary.ledger.resolvedCategory.label}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Row {
          IconButton(onClick = { onEditLedger(summary.ledger) }) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit ledger")
          }
          IconButton(onClick = { onDeleteLedger(summary.ledger) }) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete ledger", tint = semantic.cashOut)
          }
        }
      }
    }

    // Ledger Summary Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LedgerStat("Opening", AccountingFormatters.formatCurrency(summary.periodOpeningBalancePaise, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            LedgerStat("Credit (In)", AccountingFormatters.formatCurrency(summary.totalCashInPaise, currency), semantic.cashIn, Modifier.weight(1f))
            LedgerStat("Debit (Out)", AccountingFormatters.formatCurrency(summary.totalCashOutPaise, currency), semantic.cashOut, Modifier.weight(1f))
            LedgerStat("Closing", AccountingFormatters.formatCurrency(summary.closingBalancePaise, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = { onExportExcel(summary.ledger.id) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Excel (.xlsx)")
            }
            OutlinedButton(
              onClick = { onExportPdf(summary.ledger.id) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("PDF Report")
            }
          }
        }
      }
    }

    item {
      DateFilterBar(
        selectedPreset = datePreset,
        periodLabel = dateBounds.displayLabel,
        onSelectPreset = onSelectDatePreset,
        onCustomRangeSelected = onCustomDateRange,
      )
    }

    item {
      OutlinedTextField(
        value = txnSearchQuery,
        onValueChange = onTxnSearchChange,
        placeholder = { Text("Search narration or date in this ledger...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    if (summary.rowsDescending.isEmpty()) {
      item {
        Text(
          text = "No transactions in this ledger for the selected period.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 16.dp),
        )
      }
    } else {
      items(summary.rowsDescending, key = { it.transaction.id }) { row ->
        val txn = row.transaction
        val isCashIn = txn.transactionType == TransactionType.CASH_IN
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.small,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = txn.narration?.ifBlank { "—" } ?: "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text =
                  AccountingFormatters.formatCurrency(
                    if (isCashIn) txn.amountPaise else -txn.amountPaise,
                    currency,
                    showPositiveSign = true,
                  ),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                color = if (isCashIn) semantic.cashIn else semantic.cashOut,
              )
              Text(
                text = "Bal: ${AccountingFormatters.formatCurrency(row.runningBalancePaise, currency)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LedgerStat(
  label: String,
  amount: String,
  color: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = amount,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun LedgerFormDialog(
  initialLedger: Ledger?,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (name: String, category: LedgerCategory, openingBalancePaise: Long, notes: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember(initialLedger) { mutableStateOf(initialLedger?.name ?: "") }
  var category by remember(initialLedger) { mutableStateOf(initialLedger?.resolvedCategory ?: LedgerCategory.OTHER) }
  var openingText by remember(initialLedger) {
    mutableStateOf(
      if (initialLedger != null) AccountingFormatters.formatPlainDecimal(initialLedger.openingBalancePaise)
      else "0.00"
    )
  }
  var notes by remember(initialLedger) { mutableStateOf(initialLedger?.notes ?: "") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(if (initialLedger == null) "Create Ledger" else "Edit Ledger") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it.take(100)
            error = null
          },
          label = { Text("Ledger Name *") },
          placeholder = { Text("e.g., Retail Sales, Office Rent") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("ledger_name_dialog_input"),
        )
        Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          LedgerCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat.label) },
            )
          }
        }
        OutlinedTextField(
          value = openingText,
          onValueChange = {
            openingText = it
            error = null
          },
          label = { Text("Ledger Opening Balance (${currency.symbol})") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(300) },
          label = { Text("Notes (Optional)") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
          Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = name.trim()
          if (trimmed.isEmpty()) {
            error = "Ledger name is required."
            return@Button
          }
          val opening = AccountingFormatters.parseAmountToPaise(openingText)
          if (opening == null) {
            error = "Enter a valid opening balance."
            return@Button
          }
          onSave(trimmed, category, opening, notes.trim().takeIf { it.isNotEmpty() })
        },
        enabled = !isSaving,
        modifier = Modifier.testTag("save_ledger_dialog_button"),
      ) {
        Text(if (isSaving) "Saving..." else "Save Ledger")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )
}
