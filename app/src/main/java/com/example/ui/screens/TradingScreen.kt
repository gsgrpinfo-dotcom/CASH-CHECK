package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingCalculator
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.domain.ExportReportType
import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountLedgerSummaryRow
import com.example.model.AccountingVoucher
import com.example.model.Business
import com.example.model.CurrencyOption
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.OutstandingStatusFilter
import com.example.model.Settlement
import com.example.model.SettlementType
import com.example.model.VoucherStatusRow
import com.example.model.VoucherType
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.DateFilterBar
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun TradingScreen(
  activeBusiness: Business?,
  voucherRows: List<VoucherStatusRow>,
  settlements: List<Settlement>,
  accountLedgers: List<AccountLedger>,
  salesServiceSummaries: List<AccountLedgerSummaryRow>,
  purchaseLedgerSummaries: List<AccountLedgerSummaryRow>,
  expenseLedgerSummaries: List<AccountLedgerSummaryRow>,
  datePreset: DateFilterPreset,
  dateBounds: DateRangeBounds,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  onSelectDatePreset: (DateFilterPreset) -> Unit,
  onCustomDateRange: (String?, String?) -> Unit,
  onAddVoucherClick: (VoucherType) -> Unit,
  onEditVoucherClick: (AccountingVoucher) -> Unit,
  onDeleteVoucher: (AccountingVoucher) -> Unit,
  onQuickSettleVoucher: (SettlementType, VoucherStatusRow) -> Unit,
  onOpenSettlementDialog: (SettlementType) -> Unit,
  onDeleteSettlement: (Settlement) -> Unit,
  onRenameAccountLedger: (ledgerId: String, newName: String) -> Unit,
  onExportReportExcel: (ExportReportType) -> Unit,
  onExportReportPdf: (ExportReportType) -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  if (activeBusiness == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var tabIndex by remember { mutableIntStateOf(0) } // 0=Sales, 1=Purchases, 2=Expenses, 3=Receipts/Payments
  var searchQuery by remember { mutableStateOf("") }
  var showLedgerSummaryMode by remember { mutableStateOf(false) }
  var statusFilter by remember { mutableStateOf(OutstandingStatusFilter.ALL) }
  var deletingVoucher by remember { mutableStateOf<AccountingVoucher?>(null) }
  var deletingSettlement by remember { mutableStateOf<Settlement?>(null) }
  var renamingLedger by remember { mutableStateOf<AccountLedger?>(null) }

  Column(modifier = Modifier.fillMaxSize().testTag("trading_screen")) {
    ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 12.dp) {
      Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Sales") })
      Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Purchases") })
      Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Expenses") })
      Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("Receipts & Payments") })
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        DateFilterBar(
          selectedPreset = datePreset,
          periodLabel = dateBounds.displayLabel,
          onSelectPreset = onSelectDatePreset,
          onCustomRangeSelected = onCustomDateRange,
        )
      }

      if (tabIndex == 3) {
        val receipts = settlements.filter { it.resolvedType == SettlementType.RECEIPT }
        val payments = settlements.filter { it.resolvedType == SettlementType.PAYMENT }
        val totReceipts = receipts.sumOf { it.amountPaise }
        val totPayments = payments.sumOf { it.amountPaise }

        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { onOpenSettlementDialog(SettlementType.RECEIPT) },
              colors = ButtonDefaults.buttonColors(containerColor = semantic.cashIn),
              modifier = Modifier.weight(1f).height(48.dp).testTag("new_receipt_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Receipt (In)")
            }
            Button(
              onClick = { onOpenSettlementDialog(SettlementType.PAYMENT) },
              colors = ButtonDefaults.buttonColors(containerColor = semantic.cashOut),
              modifier = Modifier.weight(1f).height(48.dp).testTag("new_payment_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Payment (Out)")
            }
          }
        }

        item {
          Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Total Receipts", style = MaterialTheme.typography.labelSmall)
                  Text(
                    AccountingFormatters.formatCurrency(totReceipts, currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = semantic.cashIn,
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text("Total Payments", style = MaterialTheme.typography.labelSmall)
                  Text(
                    AccountingFormatters.formatCurrency(totPayments, currency),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = semantic.cashOut,
                  )
                }
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onExportReportExcel(ExportReportType.RECEIPT_HISTORY) }, modifier = Modifier.weight(1f)) {
                  Text("Receipts .xlsx", maxLines = 1)
                }
                OutlinedButton(onClick = { onExportReportExcel(ExportReportType.PAYMENT_HISTORY) }, modifier = Modifier.weight(1f)) {
                  Text("Payments .xlsx", maxLines = 1)
                }
              }
            }
          }
        }

        val sortedSettlements =
          settlements.sortedWith(compareByDescending<Settlement> { it.dateIso }.thenByDescending { it.sequenceOrder })
        if (sortedSettlements.isEmpty()) {
          item {
            Text(
              "No receipt or payment settlements recorded yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        } else {
          items(sortedSettlements, key = { it.id }) { s ->
            val isRec = s.resolvedType == SettlementType.RECEIPT
            Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("${s.resolvedType.label} • ${s.partyName}", style = MaterialTheme.typography.titleSmall)
                  Text(
                    "${AccountingFormatters.formatIsoDate(s.dateIso, dateFormat)} • ${s.resolvedPaymentMode.label}" +
                      (s.voucherRefNo?.let { " • Against $it" } ?: " • On Account"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  s.narration?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    AccountingFormatters.formatCurrency(s.amountPaise, currency),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = if (isRec) semantic.cashIn else semantic.cashOut,
                  )
                  IconButton(onClick = { deletingSettlement = s }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Reverse settlement", tint = semantic.cashOut, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        }
      } else {
        val voucherType =
          when (tabIndex) {
            0 -> VoucherType.SALE
            1 -> VoucherType.PURCHASE
            else -> VoucherType.EXPENSE
          }
        val ledgerGroup =
          when (voucherType) {
            VoucherType.SALE -> AccountLedgerGroup.SALES
            VoucherType.PURCHASE -> AccountLedgerGroup.PURCHASE
            VoucherType.EXPENSE -> AccountLedgerGroup.EXPENSE
          }
        val ledgerSummaryRows =
          when (voucherType) {
            VoucherType.SALE -> salesServiceSummaries
            VoucherType.PURCHASE -> purchaseLedgerSummaries
            VoucherType.EXPENSE -> expenseLedgerSummaries
          }
        val exportType =
          when (voucherType) {
            VoucherType.SALE -> if (showLedgerSummaryMode) ExportReportType.SERVICE_WISE_SALES else ExportReportType.SALES_ACCOUNT
            VoucherType.PURCHASE -> if (showLedgerSummaryMode) ExportReportType.PURCHASE_LEDGER_WISE else ExportReportType.PURCHASE_ACCOUNT
            VoucherType.EXPENSE -> if (showLedgerSummaryMode) ExportReportType.EXPENSE_LEDGER_WISE else ExportReportType.EXPENSES_ACCOUNT
          }

        val filteredRows =
          AccountingCalculator.filterVouchers(
            rows = voucherRows,
            voucherType = voucherType,
            dateBounds = dateBounds,
            statusFilter = statusFilter,
            searchQuery = searchQuery,
          )
        val totAmount = filteredRows.sumOf { it.voucher.totalAmountPaise }
        val totSettled = filteredRows.sumOf { it.totalPaidOrReceivedPaise }
        val totDue = filteredRows.sumOf { it.dueAmountPaise }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Search ${voucherType.label.lowercase()}, party, ledger...") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear")
                  }
                }
              },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = { onAddVoucherClick(voucherType) },
              modifier = Modifier.height(52.dp).testTag("add_${voucherType.name.lowercase()}_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(voucherType.label)
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = !showLedgerSummaryMode,
              onClick = { showLedgerSummaryMode = false },
              label = { Text("Entries (${filteredRows.size})") },
            )
            FilterChip(
              selected = showLedgerSummaryMode,
              onClick = { showLedgerSummaryMode = true },
              label = { Text("Ledger-Wise (${ledgerSummaryRows.size})") },
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onExportReportExcel(exportType) }) {
              Icon(Icons.Filled.TableChart, contentDescription = "Export Excel", tint = semantic.cashIn)
            }
            IconButton(onClick = { onExportReportPdf(exportType) }) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export PDF", tint = MaterialTheme.colorScheme.primary)
            }
          }
        }

        item {
          Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
              TradeStatCell("Total", AccountingFormatters.formatCurrency(totAmount, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
              TradeStatCell(if (voucherType == VoucherType.SALE) "Received" else "Paid", AccountingFormatters.formatCurrency(totSettled, currency), semantic.cashIn, Modifier.weight(1f))
              TradeStatCell("Pending Due", AccountingFormatters.formatCurrency(totDue, currency), if (totDue > 0L) semantic.cashOut else MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
          }
        }

        if (showLedgerSummaryMode) {
          val matchingSaved = accountLedgers.filter { it.resolvedGroup == ledgerGroup }
          items(ledgerSummaryRows, key = { it.ledgerId.ifBlank { it.ledgerName } }) { ls ->
            val savedObj = matchingSaved.firstOrNull { it.id == ls.ledgerId }
            Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(ls.ledgerName, style = MaterialTheme.typography.titleSmall)
                    Text("${ls.entryCount} entries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  if (savedObj != null) {
                    IconButton(onClick = { renamingLedger = savedObj }) {
                      Icon(Icons.Filled.Edit, contentDescription = "Rename ledger", modifier = Modifier.size(18.dp))
                    }
                  }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  TradeStatCell("Total", AccountingFormatters.formatCurrency(ls.totalAmountPaise, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                  TradeStatCell("Settled", AccountingFormatters.formatCurrency(ls.paidOrReceivedPaise, currency), semantic.cashIn, Modifier.weight(1f))
                  TradeStatCell("Due", AccountingFormatters.formatCurrency(ls.dueAmountPaise, currency), if (ls.dueAmountPaise > 0L) semantic.cashOut else MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
              }
            }
          }
        } else if (filteredRows.isEmpty()) {
          item {
            Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text("No ${voucherType.label.lowercase()} records yet", style = MaterialTheme.typography.titleMedium)
                Text("Tap + ${voucherType.label} above to record Cash or Credit entries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        } else {
          items(filteredRows, key = { it.voucher.id }) { row ->
            val v = row.voucher
            Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(v.accountLedgerName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val meta = buildString {
                      append(AccountingFormatters.formatIsoDate(v.dateIso, dateFormat))
                      if (v.partyName.isNotBlank()) append(" • ${v.partyName}")
                      if (!v.referenceNo.isNullOrBlank()) append(" • #${v.referenceNo}")
                    }
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(
                    AccountingFormatters.formatCurrency(v.totalAmountPaise, currency),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                  )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  val stColor =
                    when {
                      row.dueAmountPaise <= 0L -> semantic.cashIn
                      row.isOverdue -> semantic.cashOut
                      else -> MaterialTheme.colorScheme.primary
                    }
                  Text(
                    text =
                      if (row.dueAmountPaise <= 0L) "Fully Settled (${v.resolvedPaymentMode.label})"
                      else "Due: ${AccountingFormatters.formatCurrency(row.dueAmountPaise, currency)}${v.dueDateIso?.let { " by ${AccountingFormatters.formatIsoDate(it, dateFormat)}" } ?: ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = stColor,
                  )
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.dueAmountPaise > 0L && v.partyId.isNotBlank()) {
                      TextButton(onClick = {
                        onQuickSettleVoucher(
                          if (voucherType == VoucherType.SALE) SettlementType.RECEIPT else SettlementType.PAYMENT,
                          row,
                        )
                      }) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (voucherType == VoucherType.SALE) "Receive" else "Pay")
                      }
                    }
                    IconButton(onClick = { onEditVoucherClick(v) }) {
                      Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { deletingVoucher = v }) {
                      Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = semantic.cashOut, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  renamingLedger?.let { al ->
    var newName by remember(al) { mutableStateOf(al.name) }
    AlertDialog(
      onDismissRequest = { renamingLedger = null },
      title = { Text("Rename Ledger") },
      text = {
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it.take(100) },
          label = { Text("Ledger Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (newName.trim().isNotEmpty()) {
              onRenameAccountLedger(al.id, newName.trim())
              renamingLedger = null
            }
          }
        ) { Text("Update") }
      },
      dismissButton = { OutlinedButton(onClick = { renamingLedger = null }) { Text("Cancel") } },
    )
  }

  deletingVoucher?.let { v ->
    ConfirmationDialog(
      title = "Delete ${v.resolvedVoucherType.label}?",
      message = "Delete \"${v.accountLedgerName}\" (${AccountingFormatters.formatCurrency(v.totalAmountPaise, currency)}) and recalculate Cash/Bank & Party balances?",
      onConfirm = {
        onDeleteVoucher(v)
        deletingVoucher = null
      },
      onDismiss = { deletingVoucher = null },
    )
  }

  deletingSettlement?.let { s ->
    ConfirmationDialog(
      title = "Reverse ${s.resolvedType.label}?",
      message = "Delete ${s.partyName} settlement of ${AccountingFormatters.formatCurrency(s.amountPaise, currency)} and restore Cash/Party balances?",
      onConfirm = {
        onDeleteSettlement(s)
        deletingSettlement = null
      },
      onDismiss = { deletingSettlement = null },
    )
  }
}

@Composable
private fun TradeStatCell(
  label: String,
  value: String,
  color: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
      value,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
