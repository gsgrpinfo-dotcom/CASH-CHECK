package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.model.BankAccount
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.PartySummary
import com.example.model.PaymentMode
import com.example.model.SettlementType
import com.example.model.VoucherStatusRow
import com.example.ui.theme.LocalCashBookColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettlementDialog(
  settlementType: SettlementType,
  partySummaries: List<PartySummary>,
  bankAccounts: List<BankAccount> = emptyList(),
  initialPartyId: String? = null,
  initialVoucherRow: VoucherStatusRow? = null,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
    settlementType: SettlementType,
    partyId: String,
    partyName: String,
    voucherRow: VoucherStatusRow?,
    amountPaise: Long,
    paymentMode: PaymentMode,
    bankAccountId: String?,
    bankAccountName: String?,
    dateIso: String,
    narration: String?,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  val isReceipt = settlementType == SettlementType.RECEIPT

  var selectedPartySummary by remember(initialPartyId, partySummaries) {
    mutableStateOf(
      partySummaries.firstOrNull { it.party.id == (initialPartyId ?: initialVoucherRow?.voucher?.partyId) }
        ?: partySummaries.firstOrNull { it.outstandingPaise > 0L }
        ?: partySummaries.firstOrNull()
    )
  }
  val openVouchers = selectedPartySummary?.openVouchers ?: emptyList()

  var selectedVoucherRow by remember(initialVoucherRow, selectedPartySummary?.party?.id) {
    mutableStateOf(
      initialVoucherRow?.takeIf { it.voucher.partyId == selectedPartySummary?.party?.id }
        ?: openVouchers.firstOrNull()
    )
  }

  var amountText by remember(selectedVoucherRow, selectedPartySummary) {
    val defaultPaise = selectedVoucherRow?.dueAmountPaise ?: selectedPartySummary?.outstandingPaise ?: 0L
    mutableStateOf(
      if (defaultPaise > 0L) AccountingFormatters.formatPlainDecimal(defaultPaise) else ""
    )
  }
  var paymentMode by remember { mutableStateOf(PaymentMode.CASH) }
  var selectedBankAccount by remember(bankAccounts) {
    mutableStateOf(bankAccounts.firstOrNull { it.isDefault } ?: bankAccounts.firstOrNull())
  }
  var dateIso by remember { mutableStateOf(AccountingFormatters.todayIso()) }
  var narration by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = {
      Text(
        text = if (isReceipt) "Record Customer Receipt" else "Record Supplier Payment",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (partySummaries.isEmpty()) {
          Text(
            text =
              if (isReceipt) "No Sundry Debtors found. Create a customer or record a credit sale first."
              else "No Sundry Creditors found. Create a supplier or record a credit purchase first.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        } else {
          Text(
            text = if (isReceipt) "Select Customer (Debtor):" else "Select Supplier (Creditor):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
              partySummaries.forEach { summary ->
                val isPicked = summary.party.id == selectedPartySummary?.party?.id
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      selectedPartySummary = summary
                      selectedVoucherRow = summary.openVouchers.firstOrNull()
                      errorText = null
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      summary.party.name,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(
                      "Due: ${AccountingFormatters.formatCurrency(summary.outstandingPaise, currency)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = if (summary.outstandingPaise > 0L) semantic.cashOut else semantic.cashIn,
                    )
                  }
                  if (isPicked) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }

          if (openVouchers.isNotEmpty()) {
            Text(
              text = "Allocate Against Pending Bill / Invoice:",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(
              modifier = Modifier.fillMaxWidth().heightIn(max = 130.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedVoucherRow = null }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("On-Account (General Settlement)", style = MaterialTheme.typography.bodySmall)
                  if (selectedVoucherRow == null) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                  }
                }
                openVouchers.forEach { vr ->
                  val v = vr.voucher
                  val label = "${v.referenceNo?.takeIf { it.isNotBlank() } ?: v.accountLedgerName} (${AccountingFormatters.formatIsoDate(v.dateIso, dateFormat)})"
                  val picked = selectedVoucherRow?.voucher?.id == v.id
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        selectedVoucherRow = vr
                        amountText = AccountingFormatters.formatPlainDecimal(vr.dueAmountPaise)
                        errorText = null
                      }
                      .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal)
                      Text(
                        "Pending: ${AccountingFormatters.formatCurrency(vr.dueAmountPaise, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.cashOut,
                      )
                    }
                    if (picked) {
                      Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = amountText,
              onValueChange = {
                amountText = it
                errorText = null
              },
              label = { Text("Amount (${currency.symbol}) *") },
              prefix = { Text("${currency.symbol} ") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("settlement_amount_input"),
            )
            val maxDue = selectedVoucherRow?.dueAmountPaise ?: selectedPartySummary?.outstandingPaise ?: 0L
            if (maxDue > 0L) {
              TextButton(onClick = { amountText = AccountingFormatters.formatPlainDecimal(maxDue) }) {
                Text("Full Due")
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Mode:", style = MaterialTheme.typography.labelMedium)
            PaymentMode.entries.forEach { mode ->
              FilterChip(
                selected = paymentMode == mode,
                onClick = { paymentMode = mode },
                label = { Text(mode.label) },
              )
            }
          }

          if (paymentMode == PaymentMode.BANK && bankAccounts.isNotEmpty()) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              bankAccounts.forEach { acct ->
                FilterChip(
                  selected = selectedBankAccount?.id == acct.id,
                  onClick = { selectedBankAccount = acct },
                  label = { Text(acct.accountName) },
                )
              }
            }
          }

          OutlinedTextField(
            value = AccountingFormatters.formatIsoDate(dateIso, dateFormat),
            onValueChange = {},
            readOnly = true,
            label = { Text("Date") },
            trailingIcon = {
              IconButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick date")
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = narration,
            onValueChange = { narration = it.take(500) },
            label = { Text("Narration (Optional)") },
            placeholder = { Text("UPI Ref, Cheque No., Remarks...") },
            maxLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
          )

          if (errorText != null) {
            Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val party = selectedPartySummary?.party
          if (party == null) {
            errorText = "Select a party first."
            return@Button
          }
          val paise = AccountingFormatters.parseAmountToPaise(amountText)
          if (paise == null || paise <= 0L) {
            errorText = "Enter an amount greater than zero."
            return@Button
          }
          val vRow = selectedVoucherRow
          if (vRow != null && paise > vRow.dueAmountPaise) {
            errorText = "Amount exceeds invoice pending balance (${AccountingFormatters.formatCurrency(vRow.dueAmountPaise, currency)})."
            return@Button
          }
          onSave(
            settlementType,
            party.id,
            party.name,
            vRow,
            paise,
            paymentMode,
            if (paymentMode == PaymentMode.BANK) selectedBankAccount?.id else null,
            if (paymentMode == PaymentMode.BANK) selectedBankAccount?.accountName else null,
            dateIso,
            narration.trim().takeIf { it.isNotEmpty() },
          )
        },
        enabled = !isSaving && partySummaries.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = if (isReceipt) semantic.cashIn else semantic.cashOut),
        modifier = Modifier.testTag("save_settlement_button"),
      ) {
        Text(if (isSaving) "Saving..." else if (isReceipt) "Save Receipt" else "Save Payment")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val st = rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(dateIso))
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          st.selectedDateMillis?.let { dateIso = AccountingFormatters.utcMillisToIso(it) }
          showDatePicker = false
        }) { Text("OK") }
      },
      dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
    ) { DatePicker(state = st) }
  }
}
