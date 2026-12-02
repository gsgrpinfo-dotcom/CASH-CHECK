package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.model.Business
import com.example.model.CashBookReport
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.Ledger
import com.example.model.SourceModule
import com.example.model.TransactionType
import com.example.model.TransactionWithBalance
import com.example.model.TypeFilter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.DateFilterBar
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun CashBookScreen(
  activeBusiness: Business?,
  report: CashBookReport?,
  ledgers: List<Ledger> = emptyList(),
  selectedLedgerFilterId: String? = null,
  datePreset: DateFilterPreset,
  dateBounds: DateRangeBounds,
  typeFilter: TypeFilter,
  searchQuery: String,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  onSelectLedgerFilter: (String?) -> Unit = {},
  onSelectDatePreset: (DateFilterPreset) -> Unit,
  onCustomDateRange: (String?, String?) -> Unit,
  onSelectTypeFilter: (TypeFilter) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onAddTransactionClick: () -> Unit,
  onEditTransactionClick: (CashTransaction) -> Unit,
  onDeleteTransaction: (CashTransaction) -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  if (activeBusiness == null || report == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var viewingEntry by remember { mutableStateOf<TransactionWithBalance?>(null) }
  var deletingTransaction by remember { mutableStateOf<CashTransaction?>(null) }
  var forceTableOnMobile by remember { mutableStateOf(false) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize().testTag("cash_book_screen")) {
    val isWideScreen = maxWidth >= 840.dp
    val showTable = isWideScreen || forceTableOnMobile

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Search & View Toggle Row
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search ledger, ref no., bank, or narration...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("cashbook_search_input"),
          )

          if (!isWideScreen) {
            IconButton(
              onClick = { forceTableOnMobile = !forceTableOnMobile },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = if (forceTableOnMobile) Icons.Filled.ViewAgenda else Icons.Filled.TableChart,
                contentDescription = if (forceTableOnMobile) "Card view" else "Table view",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }

          Button(
            onClick = onAddTransactionClick,
            modifier = Modifier.height(52.dp).testTag("cashbook_add_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add")
          }
        }
      }

      // Type Filter Chips (All / Cash In / Cash Out)
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TypeFilter.entries.forEach { tf ->
            FilterChip(
              selected = typeFilter == tf,
              onClick = { onSelectTypeFilter(tf) },
              label = { Text(tf.label) },
              modifier = Modifier.testTag("type_filter_${tf.name.lowercase()}"),
            )
          }
        }
      }

      if (ledgers.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = selectedLedgerFilterId == null,
              onClick = { onSelectLedgerFilter(null) },
              label = { Text("All Ledgers") },
              modifier = Modifier.testTag("cashbook_ledger_filter_all"),
            )
            ledgers.forEach { ledger ->
              FilterChip(
                selected = selectedLedgerFilterId == ledger.id,
                onClick = {
                  onSelectLedgerFilter(if (selectedLedgerFilterId == ledger.id) null else ledger.id)
                },
                label = { Text(ledger.name) },
              )
            }
          }
        }
      }

      // Date Filter Bar
      item {
        DateFilterBar(
          selectedPreset = datePreset,
          periodLabel = dateBounds.displayLabel,
          onSelectPreset = onSelectDatePreset,
          onCustomRangeSelected = onCustomDateRange,
        )
      }

      // Period Summary Strip
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            RegisterSummaryCell(
              label = "Opening",
              amount = AccountingFormatters.formatCurrency(report.periodOpeningBalancePaise, currency),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            RegisterSummaryCell(
              label = "Cash In",
              amount = AccountingFormatters.formatCurrency(report.periodCashInPaise, currency),
              color = semantic.cashIn,
              modifier = Modifier.weight(1f),
            )
            RegisterSummaryCell(
              label = "Cash Out",
              amount = AccountingFormatters.formatCurrency(report.periodCashOutPaise, currency),
              color = semantic.cashOut,
              modifier = Modifier.weight(1f),
            )
            RegisterSummaryCell(
              label = "Closing",
              amount = AccountingFormatters.formatCurrency(report.periodClosingBalancePaise, currency),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      if (report.rowsDescending.isEmpty()) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "No matching Cash Book transactions",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Try adjusting your date filter or tap Add to record a new transaction.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else if (showTable) {
        item {
          val hScroll = rememberScrollState()
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth().let {
                  if (isWideScreen) it else it.horizontalScroll(hScroll)
                }
            ) {
              // Header row: Date | Ledger Name | Narration | Cash In | Cash Out | Running Balance | Actions
              Row(
                modifier =
                  Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TableHeaderText("Date", 104.dp)
                TableHeaderText("Ledger Name", 150.dp)
                TableHeaderText("Narration", 180.dp)
                TableHeaderText("Cash In", 110.dp, TextAlign.End)
                TableHeaderText("Cash Out", 110.dp, TextAlign.End)
                TableHeaderText("Running Bal.", 124.dp, TextAlign.End)
                TableHeaderText("Actions", 96.dp, TextAlign.Center)
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outline)

              report.rowsDescending.forEachIndexed { idx, entry ->
                val txn = entry.transaction
                val isCashIn = txn.transactionType == TransactionType.CASH_IN
                Row(
                  modifier =
                    Modifier.background(
                        if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surface
                      )
                      .clickable { viewingEntry = entry }
                      .padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(104.dp),
                  )
                  Text(
                    text = txn.ledgerName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(150.dp).padding(end = 8.dp),
                  )
                  Text(
                    text = txn.narration?.ifBlank { "—" } ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(180.dp).padding(end = 8.dp),
                  )
                  Text(
                    text =
                      if (isCashIn) AccountingFormatters.formatCurrency(txn.amountPaise, currency)
                      else "—",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = TabularMonoFontFamily),
                    color = if (isCashIn) semantic.cashIn else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isCashIn) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(110.dp),
                  )
                  Text(
                    text =
                      if (!isCashIn) AccountingFormatters.formatCurrency(txn.amountPaise, currency)
                      else "—",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = TabularMonoFontFamily),
                    color = if (!isCashIn) semantic.cashOut else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (!isCashIn) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(110.dp),
                  )
                  Text(
                    text = AccountingFormatters.formatCurrency(entry.runningBalancePaise, currency),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = TabularMonoFontFamily),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(124.dp),
                  )
                  Row(
                    modifier = Modifier.width(96.dp),
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    IconButton(onClick = { onEditTransactionClick(txn) }) {
                      Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Edit transaction",
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(onClick = { deletingTransaction = txn }) {
                      Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete transaction",
                        tint = semantic.cashOut,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              }
            }
          }
        }
      } else {
        itemsIndexed(report.rowsDescending, key = { _, item -> item.transaction.id }) { _, entry ->
          val txn = entry.transaction
          val isCashIn = txn.transactionType == TransactionType.CASH_IN
          Card(
            modifier = Modifier.fillMaxWidth().clickable { viewingEntry = entry },
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  color = if (isCashIn) semantic.cashInContainer else semantic.cashOutContainer,
                  shape = MaterialTheme.shapes.extraSmall,
                ) {
                  Text(
                    text = "${txn.transactionType.label} (${txn.resolvedPaymentMode.label}) • ${AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCashIn) semantic.onCashInContainer else semantic.onCashOutContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                Text(
                  text =
                    AccountingFormatters.formatCurrency(
                      paise = if (isCashIn) txn.amountPaise else -txn.amountPaise,
                      currency = currency,
                      showPositiveSign = true,
                    ),
                  style =
                    MaterialTheme.typography.titleMedium.copy(
                      fontFamily = TabularMonoFontFamily,
                      fontWeight = FontWeight.Bold,
                    ),
                  color = if (isCashIn) semantic.cashIn else semantic.cashOut,
                )
              }

              Text(
                text = txn.ledgerName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )

              val metaLine = buildString {
                txn.bankAccountName?.takeIf { it.isNotBlank() }?.let { append("Bank: $it") }
                txn.referenceNumber?.takeIf { it.isNotBlank() }?.let {
                  if (isNotEmpty()) append(" • ")
                  append("Ref: $it")
                }
                txn.narration?.takeIf { it.isNotBlank() }?.let {
                  if (isNotEmpty()) append(" • ")
                  append(it)
                }
              }
              if (metaLine.isNotEmpty()) {
                Text(
                  text = metaLine,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Bal: ${AccountingFormatters.formatCurrency(entry.runningBalancePaise, currency)}",
                  style =
                    MaterialTheme.typography.labelMedium.copy(
                      fontFamily = TabularMonoFontFamily,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                  TextButton(onClick = { onEditTransactionClick(txn) }) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                  }
                  TextButton(onClick = { deletingTransaction = txn }) {
                    Icon(
                      Icons.Filled.Delete,
                      contentDescription = null,
                      tint = semantic.cashOut,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", color = semantic.cashOut)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  viewingEntry?.let { entry ->
    val txn = entry.transaction
    val isCashIn = txn.transactionType == TransactionType.CASH_IN
    AlertDialog(
      onDismissRequest = { viewingEntry = null },
      title = { Text("Transaction Details", style = MaterialTheme.typography.titleLarge) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          DetailRow("Type", txn.transactionType.label)
          DetailRow("Payment Mode", txn.resolvedPaymentMode.label)
          txn.bankAccountName?.takeIf { it.isNotBlank() }?.let { DetailRow("Bank Account", it) }
          txn.referenceNumber?.takeIf { it.isNotBlank() }?.let { DetailRow("Reference No.", it) }
          DetailRow("Source", txn.resolvedSourceModule.label)
          DetailRow("Date", AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat))
          DetailRow("Ledger", txn.ledgerName)
          DetailRow(
            "Amount",
            AccountingFormatters.formatCurrency(txn.amountPaise, currency),
          )
          DetailRow(
            "Running Balance",
            AccountingFormatters.formatCurrency(entry.runningBalancePaise, currency),
          )
          DetailRow("Narration", txn.narration?.ifBlank { "—" } ?: "—")
        }
      },
      confirmButton = {
        if (txn.resolvedSourceModule != SourceModule.BANK) {
          Button(
            onClick = {
              viewingEntry = null
              onEditTransactionClick(txn)
            }
          ) {
            Text("Edit")
          }
        }
      },
      dismissButton = {
        Row {
          OutlinedButton(
            onClick = {
              viewingEntry = null
              deletingTransaction = txn
            }
          ) {
            Text("Delete", color = if (isCashIn) semantic.cashOut else semantic.cashOut)
          }
          Spacer(modifier = Modifier.width(8.dp))
          TextButton(onClick = { viewingEntry = null }) { Text("Close") }
        }
      },
    )
  }

  deletingTransaction?.let { txn ->
    ConfirmationDialog(
      title = "Delete Transaction?",
      message =
        "Delete ${txn.transactionType.label} of ${AccountingFormatters.formatCurrency(txn.amountPaise, currency)} for ${txn.ledgerName}? Running balances will recalculate automatically.",
      confirmLabel = "Delete",
      onConfirm = {
        onDeleteTransaction(txn)
        deletingTransaction = null
      },
      onDismiss = { deletingTransaction = null },
    )
  }
}

@Composable
private fun TableHeaderText(
  text: String,
  width: androidx.compose.ui.unit.Dp,
  align: TextAlign = TextAlign.Start,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = align,
    modifier = Modifier.width(width).padding(end = 6.dp),
  )
}

@Composable
private fun RegisterSummaryCell(
  label: String,
  amount: String,
  color: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = amount,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontFamily = TabularMonoFontFamily,
          fontWeight = FontWeight.Bold,
        ),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
    )
  }
}
