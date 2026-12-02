package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.domain.ExportReportType
import com.example.model.BankAccount
import com.example.model.Business
import com.example.model.CashBookReport
import com.example.model.CurrencyOption
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.JournalEntry
import com.example.model.LedgerSummary
import com.example.model.PartySummary
import com.example.ui.components.DateFilterBar
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun ReportsExportScreen(
  activeBusiness: Business?,
  cashBookReport: CashBookReport?,
  ledgerSummaries: List<LedgerSummary>,
  bankAccounts: List<BankAccount> = emptyList(),
  debtorSummaries: List<PartySummary>,
  creditorSummaries: List<PartySummary>,
  journalEntries: List<JournalEntry>,
  datePreset: DateFilterPreset,
  dateBounds: DateRangeBounds,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  onSelectDatePreset: (DateFilterPreset) -> Unit,
  onCustomDateRange: (String?, String?) -> Unit,
  onSaveCashBookExcel: () -> Unit,
  onShareCashBookExcel: () -> Unit,
  onSaveCashBookPdf: () -> Unit,
  onShareCashBookPdf: () -> Unit,
  onSaveLedgerExcel: (String) -> Unit,
  onShareLedgerExcel: (String) -> Unit,
  onSaveLedgerPdf: (String) -> Unit,
  onShareLedgerPdf: (String) -> Unit,
  onSaveModuleExcel: (ExportReportType, partyId: String?, bankAccountId: String?) -> Unit,
  onShareModuleExcel: (ExportReportType, partyId: String?, bankAccountId: String?) -> Unit,
  onSaveModulePdf: (ExportReportType, partyId: String?, bankAccountId: String?) -> Unit,
  onShareModulePdf: (ExportReportType, partyId: String?, bankAccountId: String?) -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  if (activeBusiness == null || cashBookReport == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var pickedLedgerId by remember(activeBusiness.id, ledgerSummaries) {
    mutableStateOf(ledgerSummaries.firstOrNull()?.ledger?.id)
  }
  val selectedLedger = ledgerSummaries.firstOrNull { it.ledger.id == pickedLedgerId } ?: ledgerSummaries.firstOrNull()
  var ledgerDropdownExpanded by remember { mutableStateOf(false) }

  var pickedBankAccountId by remember(activeBusiness.id, bankAccounts) {
    mutableStateOf<String?>(null)
  }
  var pickedDebtorId by remember(activeBusiness.id, debtorSummaries) {
    mutableStateOf(debtorSummaries.firstOrNull()?.party?.id)
  }
  var pickedCreditorId by remember(activeBusiness.id, creditorSummaries) {
    mutableStateOf(creditorSummaries.firstOrNull()?.party?.id)
  }
  var showJournalAudit by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("reports_export_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Reports & Export Center",
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = "Download or share print-ready PDF and Excel (.xlsx) statements for ${activeBusiness.name}.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

    // Section A: Complete Cash Book Export
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "A. Complete Cash Book Statement",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              ReportMetricRow("Opening Balance", AccountingFormatters.formatCurrency(cashBookReport.periodOpeningBalancePaise, currency))
              ReportMetricRow("Total Cash In", AccountingFormatters.formatCurrency(cashBookReport.periodCashInPaise, currency), semantic.cashIn)
              ReportMetricRow("Total Cash Out", AccountingFormatters.formatCurrency(cashBookReport.periodCashOutPaise, currency), semantic.cashOut)
              HorizontalDivider()
              ReportMetricRow("Closing Balance (${cashBookReport.rowsChronological.size} entries)", AccountingFormatters.formatCurrency(cashBookReport.periodClosingBalancePaise, currency), MaterialTheme.colorScheme.primary)
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = onSaveCashBookExcel,
              modifier = Modifier.weight(1f).height(46.dp).testTag("export_cashbook_excel_button"),
              colors = ButtonDefaults.buttonColors(containerColor = semantic.cashIn),
            ) {
              Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save Excel")
            }
            OutlinedButton(onClick = onShareCashBookExcel, modifier = Modifier.height(46.dp)) {
              Icon(Icons.Filled.Share, contentDescription = "Share Cash Book Excel", modifier = Modifier.size(18.dp))
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = onSaveCashBookPdf,
              modifier = Modifier.weight(1f).height(46.dp).testTag("export_cashbook_pdf_button"),
            ) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save PDF")
            }
            OutlinedButton(onClick = onShareCashBookPdf, modifier = Modifier.height(46.dp)) {
              Icon(Icons.Filled.Share, contentDescription = "Share Cash Book PDF", modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }

    // Section B: Cash Book Ledger-Wise Export
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "B. Cash Book Ledger Statement",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          if (ledgerSummaries.isEmpty() || selectedLedger == null) {
            Text("No Cash Book ledgers created yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            Box(modifier = Modifier.fillMaxWidth()) {
              OutlinedTextField(
                value = selectedLedger.ledger.name,
                onValueChange = {},
                readOnly = true,
                label = { Text("Select Ledger") },
                leadingIcon = { Icon(Icons.Filled.Book, contentDescription = null) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select ledger") },
                modifier = Modifier.fillMaxWidth().testTag("report_ledger_selector"),
                enabled = false,
              )
              Box(modifier = Modifier.matchParentSize().clickable { ledgerDropdownExpanded = true })
              DropdownMenu(expanded = ledgerDropdownExpanded, onDismissRequest = { ledgerDropdownExpanded = false }) {
                ledgerSummaries.forEach { item ->
                  DropdownMenuItem(
                    text = { Text("${item.ledger.name} (${AccountingFormatters.formatCurrency(item.closingBalancePaise, currency)})") },
                    onClick = {
                      pickedLedgerId = item.ledger.id
                      ledgerDropdownExpanded = false
                    },
                  )
                }
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { onSaveLedgerExcel(selectedLedger.ledger.id) },
                modifier = Modifier.weight(1f).height(46.dp).testTag("export_ledger_excel_button"),
                colors = ButtonDefaults.buttonColors(containerColor = semantic.cashIn),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Excel")
              }
              OutlinedButton(onClick = { onShareLedgerExcel(selectedLedger.ledger.id) }, modifier = Modifier.height(46.dp)) {
                Icon(Icons.Filled.Share, contentDescription = "Share Excel", modifier = Modifier.size(18.dp))
              }
              Button(
                onClick = { onSaveLedgerPdf(selectedLedger.ledger.id) },
                modifier = Modifier.weight(1f).height(46.dp).testTag("export_ledger_pdf_button"),
              ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("PDF")
              }
              OutlinedButton(onClick = { onShareLedgerPdf(selectedLedger.ledger.id) }, modifier = Modifier.height(46.dp)) {
                Icon(Icons.Filled.Share, contentDescription = "Share PDF", modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }

    // Section C: All 16 Accounting, Bank & Party Reports
    item {
      Text(
        text = "C. 16 Accounting, Bank & Party Reports (PDF & Excel)",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }

    items(ExportReportType.entries, key = { it.name }) { reportType ->
      val pickedPartyId =
        when (reportType) {
          ExportReportType.CUSTOMER_WISE_LEDGER -> pickedDebtorId
          ExportReportType.SUPPLIER_WISE_LEDGER -> pickedCreditorId
          else -> null
        }
      val pickedBankForReport =
        if (reportType == ExportReportType.BANK_BOOK) pickedBankAccountId else null

      Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(reportType.title, style = MaterialTheme.typography.titleSmall)
          Text(reportType.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

          if (reportType == ExportReportType.BANK_BOOK && bankAccounts.isNotEmpty()) {
            BankExportPicker(
              accounts = bankAccounts,
              selectedId = pickedBankAccountId,
              onSelect = { pickedBankAccountId = it },
            )
          } else if (reportType == ExportReportType.CUSTOMER_WISE_LEDGER && debtorSummaries.isNotEmpty()) {
            PartyExportPicker(
              label = "Customer",
              summaries = debtorSummaries,
              selectedId = pickedDebtorId,
              currency = currency,
              onSelect = { pickedDebtorId = it },
            )
          } else if (reportType == ExportReportType.SUPPLIER_WISE_LEDGER && creditorSummaries.isNotEmpty()) {
            PartyExportPicker(
              label = "Supplier",
              summaries = creditorSummaries,
              selectedId = pickedCreditorId,
              currency = currency,
              onSelect = { pickedCreditorId = it },
            )
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { onSaveModuleExcel(reportType, pickedPartyId, pickedBankForReport) },
              modifier = Modifier.weight(1f).testTag("export_${reportType.name.lowercase()}_excel"),
            ) {
              Icon(Icons.Filled.TableChart, contentDescription = null, tint = semantic.cashIn, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Save Excel")
            }
            IconButton(onClick = { onShareModuleExcel(reportType, pickedPartyId, pickedBankForReport) }) {
              Icon(Icons.Filled.Share, contentDescription = "Share ${reportType.title} Excel", modifier = Modifier.size(18.dp))
            }
            Button(
              onClick = { onSaveModulePdf(reportType, pickedPartyId, pickedBankForReport) },
              modifier = Modifier.weight(1f).testTag("export_${reportType.name.lowercase()}_pdf"),
            ) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Save PDF")
            }
            IconButton(onClick = { onShareModulePdf(reportType, pickedPartyId, pickedBankForReport) }) {
              Icon(Icons.Filled.Share, contentDescription = "Share ${reportType.title} PDF", modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }

    // Section D: Double-Entry Audit Trail
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Double-Entry Audit Log (${journalEntries.size})", style = MaterialTheme.typography.titleSmall)
              Text("Balanced Debit = Credit posting trail for all modules", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { showJournalAudit = !showJournalAudit }) {
              Text(if (showJournalAudit) "Hide" else "Inspect")
            }
          }
          if (showJournalAudit) {
            HorizontalDivider()
            journalEntries.take(25).forEach { je ->
              Column(modifier = Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${AccountingFormatters.formatIsoDate(je.dateIso, dateFormat)} • ${je.sourceModule}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                  Text("Dr/Cr ${AccountingFormatters.formatCurrency(je.totalDebitPaise, currency)}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMonoFontFamily))
                }
                Text(je.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Text(je.linesText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BankExportPicker(
  accounts: List<BankAccount>,
  selectedId: String?,
  onSelect: (String?) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val picked = selectedId?.let { id -> accounts.firstOrNull { it.id == id } }
  Box(modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = picked?.let { "${it.accountName} (${it.bankName})" } ?: "All Bank Accounts (Consolidated)",
      onValueChange = {},
      readOnly = true,
      enabled = false,
      label = { Text("Select Bank Account") },
      trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
      modifier = Modifier.fillMaxWidth(),
    )
    Box(modifier = Modifier.matchParentSize().clickable { expanded = true })
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      DropdownMenuItem(
        text = { Text("All Bank Accounts (Consolidated)") },
        onClick = {
          onSelect(null)
          expanded = false
        },
      )
      accounts.forEach { acct ->
        DropdownMenuItem(
          text = { Text("${acct.accountName} (${acct.bankName})") },
          onClick = {
            onSelect(acct.id)
            expanded = false
          },
        )
      }
    }
  }
}

@Composable
private fun PartyExportPicker(
  label: String,
  summaries: List<PartySummary>,
  selectedId: String?,
  currency: CurrencyOption,
  onSelect: (String) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val picked = summaries.firstOrNull { it.party.id == selectedId } ?: summaries.firstOrNull()
  Box(modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = picked?.let { "${it.party.name} (Bal: ${AccountingFormatters.formatCurrency(it.outstandingPaise, currency)})" } ?: "",
      onValueChange = {},
      readOnly = true,
      enabled = false,
      label = { Text("Select $label") },
      trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
      modifier = Modifier.fillMaxWidth(),
    )
    Box(modifier = Modifier.matchParentSize().clickable { expanded = true })
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      summaries.forEach { ps ->
        DropdownMenuItem(
          text = { Text("${ps.party.name} (${AccountingFormatters.formatCurrency(ps.outstandingPaise, currency)})") },
          onClick = {
            onSelect(ps.party.id)
            expanded = false
          },
        )
      }
    }
  }
}

@Composable
private fun ReportMetricRow(
  label: String,
  value: String,
  valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
      color = valueColor,
    )
  }
}
