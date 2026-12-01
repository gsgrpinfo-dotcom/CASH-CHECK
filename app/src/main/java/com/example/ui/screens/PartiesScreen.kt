package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.domain.ExportReportType
import com.example.model.AgeingSummary
import com.example.model.Business
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.OutstandingStatusFilter
import com.example.model.Party
import com.example.model.PartySummary
import com.example.model.PartyType
import com.example.model.SettlementType
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun PartiesScreen(
  activeBusiness: Business?,
  initialTabIndex: Int = 0, // 0 = Debtors, 1 = Creditors, 2 = Ageing
  debtorSummaries: List<PartySummary>,
  creditorSummaries: List<PartySummary>,
  receivableAgeing: AgeingSummary,
  payableAgeing: AgeingSummary,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSaveParty: (
    editingId: String?,
    partyType: PartyType,
    name: String,
    mobile: String?,
    address: String?,
    openingBalancePaise: Long,
    notes: String?,
  ) -> Unit,
  onDeleteParty: (Party) -> Unit,
  onRecordSettlementClick: (SettlementType, partyId: String) -> Unit,
  onExportReportExcel: (ExportReportType, partyId: String?) -> Unit,
  onExportReportPdf: (ExportReportType, partyId: String?) -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  if (activeBusiness == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var tabIndex by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex) }
  var searchQuery by remember { mutableStateOf("") }
  var statusFilter by remember { mutableStateOf(OutstandingStatusFilter.ALL) }
  var ageingDirectionIsDebtor by remember { mutableStateOf(true) }

  var showPartyForm by remember { mutableStateOf(false) }
  var editingParty by remember { mutableStateOf<Party?>(null) }
  var formPartyType by remember { mutableStateOf(PartyType.DEBTOR) }
  var deletingParty by remember { mutableStateOf<Party?>(null) }
  var viewingStatement by remember { mutableStateOf<PartySummary?>(null) }

  val currentPartyType = if (tabIndex == 1) PartyType.CREDITOR else PartyType.DEBTOR
  val baseList = if (tabIndex == 1) creditorSummaries else debtorSummaries
  val filteredParties =
    remember(baseList, searchQuery, statusFilter) {
      val q = searchQuery.trim().lowercase()
      baseList.filter { ps ->
        val matchSearch =
          q.isEmpty() ||
            ps.party.name.lowercase().contains(q) ||
            (ps.party.mobile?.contains(q) == true)
        val matchStatus =
          when (statusFilter) {
            OutstandingStatusFilter.ALL -> true
            OutstandingStatusFilter.OVERDUE -> ps.isOverdue
            OutstandingStatusFilter.PENDING -> ps.outstandingPaise > 0L
            OutstandingStatusFilter.FULLY_PAID -> ps.outstandingPaise <= 0L
          }
        matchSearch && matchStatus
      }
    }

  Column(modifier = Modifier.fillMaxSize().testTag("parties_screen")) {
    TabRow(selectedTabIndex = tabIndex) {
      Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Debtors (${debtorSummaries.size})") })
      Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Creditors (${creditorSummaries.size})") })
      Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Ageing") })
    }

    if (tabIndex == 2) {
      val activeAgeing = if (ageingDirectionIsDebtor) receivableAgeing else payableAgeing
      val reportType =
        if (ageingDirectionIsDebtor) ExportReportType.OUTSTANDING_RECEIVABLES
        else ExportReportType.OUTSTANDING_PAYABLES

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = ageingDirectionIsDebtor,
              onClick = { ageingDirectionIsDebtor = true },
              label = { Text("Receivables (Debtors)") },
            )
            FilterChip(
              selected = !ageingDirectionIsDebtor,
              onClick = { ageingDirectionIsDebtor = false },
              label = { Text("Payables (Creditors)") },
            )
          }
        }

        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = if (ageingDirectionIsDebtor) "Receivables Ageing Summary" else "Payables Ageing Summary",
                style = MaterialTheme.typography.titleMedium,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AgeingBucketCell("0–30 Days", activeAgeing.bucket0To30Paise, currency, Modifier.weight(1f))
                AgeingBucketCell("31–60 Days", activeAgeing.bucket31To60Paise, currency, Modifier.weight(1f))
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AgeingBucketCell("61–90 Days", activeAgeing.bucket61To90Paise, currency, Modifier.weight(1f))
                AgeingBucketCell("Above 90d", activeAgeing.bucketAbove90Paise, currency, Modifier.weight(1f), warn = activeAgeing.bucketAbove90Paise > 0L)
              }
              HorizontalDivider()
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { onExportReportExcel(reportType, null) },
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Excel")
                }
                OutlinedButton(
                  onClick = { onExportReportPdf(reportType, null) },
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("PDF")
                }
              }
            }
          }
        }

        if (activeAgeing.rows.isEmpty()) {
          item {
            Text(
              text = "No pending outstanding bills for ageing analysis.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        } else {
          items(activeAgeing.rows) { row ->
            Card(
              modifier = Modifier.fillMaxWidth(),
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(row.partyName, style = MaterialTheme.typography.titleSmall)
                  Text(
                    "${row.voucherRef} • Due ${AccountingFormatters.formatIsoDate(row.dueDateIso, dateFormat)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Surface(
                    color = if (row.daysOverdue > 0) semantic.cashOutContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.extraSmall,
                  ) {
                    Text(
                      text = "${row.bucket.label} • ${row.daysOverdue}d",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (row.daysOverdue > 0) semantic.cashOut else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                Text(
                  text = AccountingFormatters.formatCurrency(row.pendingAmountPaise, currency),
                  style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                  color = semantic.cashOut,
                )
              }
            }
          }
        }
      }
    } else {
      val registerReportType =
        if (tabIndex == 0) ExportReportType.SUNDRY_DEBTORS else ExportReportType.SUNDRY_CREDITORS
      val settledLabel = if (tabIndex == 0) "Received" else "Paid"
      val volumeLabel = if (tabIndex == 0) "Total Sales" else "Purchases"
      val balanceLabel = if (tabIndex == 0) "Balance Due" else "Payable"

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Search ${if (tabIndex == 0) "customer" else "supplier"}...") },
              leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear")
                  }
                }
              },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("party_search_input"),
            )
            Button(
              onClick = {
                editingParty = null
                formPartyType = currentPartyType
                showPartyForm = true
              },
              modifier = Modifier.height(52.dp).testTag("add_party_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Add")
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutstandingStatusFilter.entries.forEach { st ->
              FilterChip(
                selected = statusFilter == st,
                onClick = { statusFilter = st },
                label = { Text(st.label) },
              )
            }
          }
        }

        item {
          val totVol = baseList.sumOf { it.totalVolumePaise }
          val totSet = baseList.sumOf { it.totalSettledPaise }
          val totDue = baseList.sumOf { it.outstandingPaise }
          Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PartyMetricCell(volumeLabel, AccountingFormatters.formatCurrency(totVol, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                PartyMetricCell(settledLabel, AccountingFormatters.formatCurrency(totSet, currency), semantic.cashIn, Modifier.weight(1f))
                PartyMetricCell(balanceLabel, AccountingFormatters.formatCurrency(totDue, currency), if (totDue > 0L) semantic.cashOut else MaterialTheme.colorScheme.primary, Modifier.weight(1f))
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { onExportReportExcel(registerReportType, null) },
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Excel Report")
                }
                OutlinedButton(
                  onClick = { onExportReportPdf(registerReportType, null) },
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("PDF Report")
                }
              }
            }
          }
        }

        if (filteredParties.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "No ${currentPartyType.pluralLabel} matching filter",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Tap Add above or record a Credit Sale/Purchase to create one automatically.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(filteredParties, key = { it.party.id }) { ps ->
            Card(
              modifier = Modifier.fillMaxWidth().clickable { viewingStatement = ps },
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(ps.party.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val meta = listOfNotNull(
                      ps.party.mobile?.takeIf { it.isNotBlank() },
                      ps.nearestDueDateIso?.let { "Due: ${AccountingFormatters.formatIsoDate(it, dateFormat)}" },
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                      Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ps.isOverdue) semantic.cashOut else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Surface(
                    color = if (ps.outstandingPaise > 0L) semantic.cashOutContainer else semantic.cashInContainer,
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Text(
                      text = AccountingFormatters.formatCurrency(ps.outstandingPaise, currency),
                      style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                      color = if (ps.outstandingPaise > 0L) semantic.cashOut else semantic.cashIn,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  PartyMetricCell(volumeLabel, AccountingFormatters.formatCurrency(ps.totalVolumePaise, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                  PartyMetricCell(settledLabel, AccountingFormatters.formatCurrency(ps.totalSettledPaise, currency), semantic.cashIn, Modifier.weight(1f))
                  PartyMetricCell(balanceLabel, AccountingFormatters.formatCurrency(ps.outstandingPaise, currency), if (ps.outstandingPaise > 0L) semantic.cashOut else MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  TextButton(
                    onClick = {
                      onRecordSettlementClick(
                        if (currentPartyType == PartyType.DEBTOR) SettlementType.RECEIPT else SettlementType.PAYMENT,
                        ps.party.id,
                      )
                    },
                  ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (currentPartyType == PartyType.DEBTOR) "Receive" else "Pay")
                  }
                  Row {
                    TextButton(onClick = { viewingStatement = ps }) { Text("Ledger") }
                    IconButton(onClick = {
                      editingParty = ps.party
                      formPartyType = ps.party.resolvedPartyType
                      showPartyForm = true
                    }) {
                      Icon(Icons.Filled.Edit, contentDescription = "Edit party", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { deletingParty = ps.party }) {
                      Icon(Icons.Filled.Delete, contentDescription = "Delete party", tint = semantic.cashOut, modifier = Modifier.size(18.dp))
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

  if (showPartyForm) {
    PartyFormDialog(
      initialParty = editingParty,
      partyType = formPartyType,
      currency = currency,
      isSaving = isSaving,
      onSave = { name, mobile, address, openingPaise, notes ->
        onSaveParty(editingParty?.id, formPartyType, name, mobile, address, openingPaise, notes)
        showPartyForm = false
        editingParty = null
      },
      onDismiss = {
        showPartyForm = false
        editingParty = null
      },
    )
  }

  viewingStatement?.let { ps ->
    val ledgerExportType =
      if (ps.party.resolvedPartyType == PartyType.DEBTOR) ExportReportType.CUSTOMER_WISE_LEDGER
      else ExportReportType.SUPPLIER_WISE_LEDGER

    AlertDialog(
      onDismissRequest = { viewingStatement = null },
      title = { Text("${ps.party.name} — Ledger", style = MaterialTheme.typography.titleLarge) },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            "Balance: ${AccountingFormatters.formatCurrency(ps.outstandingPaise, currency)}",
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
            color = if (ps.outstandingPaise > 0L) semantic.cashOut else semantic.cashIn,
          )
          HorizontalDivider()
          if (ps.historyChronological.isEmpty()) {
            Text("No transactions recorded yet.", style = MaterialTheme.typography.bodySmall)
          } else {
            ps.historyChronological.reversed().forEach { h ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(h.particulars, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                  Text(
                    if (h.dateIso == "Opening") "Opening" else AccountingFormatters.formatIsoDate(h.dateIso, dateFormat),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  val amt = if (h.debitPaise > 0L) h.debitPaise else h.creditPaise
                  val isIncrease =
                    (ps.party.resolvedPartyType == PartyType.DEBTOR && h.debitPaise > 0L) ||
                      (ps.party.resolvedPartyType == PartyType.CREDITOR && h.creditPaise > 0L)
                  Text(
                    text = "${if (isIncrease) "+" else "-"}${AccountingFormatters.formatCurrency(amt, currency)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMonoFontFamily),
                    color = if (isIncrease) semantic.cashOut else semantic.cashIn,
                  )
                  Text(
                    text = "Bal: ${AccountingFormatters.formatCurrency(h.runningBalancePaise, currency)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMonoFontFamily),
                  )
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
          }
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(onClick = { onExportReportExcel(ledgerExportType, ps.party.id) }) { Text("Excel") }
          Button(onClick = { onExportReportPdf(ledgerExportType, ps.party.id) }) { Text("PDF") }
        }
      },
      dismissButton = {
        TextButton(onClick = { viewingStatement = null }) { Text("Close") }
      },
    )
  }

  deletingParty?.let { party ->
    ConfirmationDialog(
      title = "Delete ${party.name}?",
      message = "Remove this party ledger from ${activeBusiness.name}? Existing voucher records remain untouched.",
      confirmLabel = "Delete",
      onConfirm = {
        onDeleteParty(party)
        deletingParty = null
      },
      onDismiss = { deletingParty = null },
    )
  }
}

@Composable
private fun PartyFormDialog(
  initialParty: Party?,
  partyType: PartyType,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (name: String, mobile: String?, address: String?, openingBalancePaise: Long, notes: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember(initialParty) { mutableStateOf(initialParty?.name ?: "") }
  var mobile by remember(initialParty) { mutableStateOf(initialParty?.mobile ?: "") }
  var address by remember(initialParty) { mutableStateOf(initialParty?.address ?: "") }
  var openingText by remember(initialParty) {
    mutableStateOf(initialParty?.let { AccountingFormatters.formatPlainDecimal(it.openingBalancePaise) } ?: "0.00")
  }
  var notes by remember(initialParty) { mutableStateOf(initialParty?.notes ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = {
      Text(
        text = if (initialParty == null) "Add ${partyType.label}" else "Edit ${initialParty.name}",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it.take(100)
            errorText = null
          },
          label = { Text("Party Name *") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("party_name_input"),
        )
        OutlinedTextField(
          value = mobile,
          onValueChange = { mobile = it.take(25) },
          label = { Text("Mobile (Optional)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it.take(300) },
          label = { Text("Address (Optional)") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = openingText,
          onValueChange = {
            openingText = it
            errorText = null
          },
          label = { Text("Opening Due (${currency.symbol})") },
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
        if (errorText != null) {
          Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = name.trim()
          if (trimmed.isEmpty()) {
            errorText = "Name is required."
            return@Button
          }
          val openPaise = AccountingFormatters.parseAmountToPaise(openingText) ?: 0L
          if (openPaise < 0L) {
            errorText = "Opening due cannot be negative."
            return@Button
          }
          onSave(trimmed, mobile.trim().takeIf { it.isNotEmpty() }, address.trim().takeIf { it.isNotEmpty() }, openPaise, notes.trim().takeIf { it.isNotEmpty() })
        },
        enabled = !isSaving,
        modifier = Modifier.testTag("save_party_button"),
      ) {
        Text(if (isSaving) "Saving..." else "Save")
      }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun PartyMetricCell(
  label: String,
  value: String,
  color: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    Text(
      value,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AgeingBucketCell(
  label: String,
  paise: Long,
  currency: CurrencyOption,
  modifier: Modifier = Modifier,
  warn: Boolean = false,
) {
  val semantic = LocalCashBookColors.current
  Column(modifier = modifier.padding(vertical = 4.dp)) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
      text = AccountingFormatters.formatCurrency(paise, currency),
      style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
      color = if (warn) semantic.cashOut else MaterialTheme.colorScheme.onSurface,
    )
  }
}
