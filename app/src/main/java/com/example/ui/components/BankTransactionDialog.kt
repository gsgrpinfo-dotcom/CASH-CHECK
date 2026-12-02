package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.model.BankTransferType
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption

@Composable
fun BankAccountFormDialog(
  initialAccount: BankAccount?,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
    accountName: String,
    bankName: String,
    accountNumber: String?,
    openingBalancePaise: Long,
    notes: String?,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  var accountName by remember(initialAccount) { mutableStateOf(initialAccount?.accountName ?: "") }
  var bankName by remember(initialAccount) { mutableStateOf(initialAccount?.bankName ?: "") }
  var accountNumber by remember(initialAccount) { mutableStateOf(initialAccount?.accountNumber ?: "") }
  var openingText by remember(initialAccount) {
    mutableStateOf(
      if (initialAccount != null) AccountingFormatters.formatPlainDecimal(initialAccount.openingBalancePaise)
      else "0.00"
    )
  }
  var notes by remember(initialAccount) { mutableStateOf(initialAccount?.notes ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(if (initialAccount == null) "Add Bank Account" else "Edit Bank Account") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = accountName,
          onValueChange = {
            accountName = it.take(100)
            errorText = null
          },
          label = { Text("Account Label *") },
          placeholder = { Text("e.g., HDFC Current, SBI Savings") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("bank_account_name_input"),
        )
        OutlinedTextField(
          value = bankName,
          onValueChange = { bankName = it.take(100) },
          label = { Text("Bank Name") },
          placeholder = { Text("e.g., HDFC Bank") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("bank_institution_input"),
        )
        OutlinedTextField(
          value = accountNumber,
          onValueChange = { accountNumber = it.take(40) },
          label = { Text("Account Number / Last 4 Digits (Optional)") },
          placeholder = { Text("XXXX-4321") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = openingText,
          onValueChange = {
            openingText = it
            errorText = null
          },
          label = { Text("Opening Balance (${currency.symbol})") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("bank_opening_input"),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(300) },
          label = { Text("Notes / IFSC / Branch (Optional)") },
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
          val cleanName = accountName.trim()
          if (cleanName.isEmpty()) {
            errorText = "Account label is required."
            return@Button
          }
          val paise = AccountingFormatters.parseAmountToPaise(openingText)
          if (paise == null) {
            errorText = "Enter a valid opening balance."
            return@Button
          }
          onSave(
            cleanName,
            bankName.trim().ifEmpty { cleanName },
            accountNumber.trim().takeIf { it.isNotEmpty() },
            paise,
            notes.trim().takeIf { it.isNotEmpty() },
          )
        },
        enabled = !isSaving,
        modifier = Modifier.testTag("save_bank_account_button"),
      ) {
        Text(if (isSaving) "Saving..." else "Save Account")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankTransactionDialog(
  bankAccounts: List<BankAccount>,
  initialTransferType: BankTransferType = BankTransferType.BANK_DEPOSIT,
  initialAccountId: String? = null,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
    transferType: BankTransferType,
    sourceAccount: BankAccount?,
    targetAccount: BankAccount?,
    counterpartyLabel: String,
    amountPaise: Long,
    dateIso: String,
    referenceNumber: String?,
    narration: String?,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val supportedTypes = listOf(
    BankTransferType.BANK_DEPOSIT,
    BankTransferType.BANK_WITHDRAWAL,
    BankTransferType.CASH_TO_BANK,
    BankTransferType.BANK_TO_CASH,
    BankTransferType.BANK_TO_BANK,
  )
  var transferType by remember(initialTransferType) {
    mutableStateOf(
      if (initialTransferType == BankTransferType.NONE) BankTransferType.BANK_DEPOSIT else initialTransferType
    )
  }
  var sourceAccount by remember(bankAccounts, initialAccountId) {
    mutableStateOf(bankAccounts.firstOrNull { it.id == initialAccountId } ?: bankAccounts.firstOrNull())
  }
  var targetAccount by remember(bankAccounts, initialAccountId) {
    mutableStateOf(
      bankAccounts.firstOrNull { it.id != (initialAccountId ?: bankAccounts.firstOrNull()?.id) }
        ?: bankAccounts.firstOrNull()
    )
  }
  var counterpartyText by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var dateIso by remember { mutableStateOf(AccountingFormatters.todayIso()) }
  var refText by remember { mutableStateOf("") }
  var narration by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("Bank Entry / Contra Transfer") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (bankAccounts.isEmpty()) {
          Text(
            text = "Create a Bank Account first using '+ Account' so deposits, withdrawals, and contra transfers track accurately per account.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        } else {
          Text("Operation Type", style = MaterialTheme.typography.labelMedium)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            supportedTypes.forEach { t ->
              FilterChip(
                selected = transferType == t,
                onClick = {
                  transferType = t
                  errorText = null
                },
                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("bank_op_${t.name.lowercase()}"),
              )
            }
          }

          val needsSource = transferType in setOf(
            BankTransferType.BANK_WITHDRAWAL,
            BankTransferType.BANK_TO_CASH,
            BankTransferType.BANK_TO_BANK,
          )
          val needsTarget = transferType in setOf(
            BankTransferType.BANK_DEPOSIT,
            BankTransferType.CASH_TO_BANK,
            BankTransferType.BANK_TO_BANK,
          )

          if (needsSource) {
            BankAccountPickerCard(
              title = if (transferType == BankTransferType.BANK_TO_BANK) "From Bank Account *" else "Bank Account *",
              accounts = bankAccounts,
              selected = sourceAccount,
              onSelect = {
                sourceAccount = it
                errorText = null
              },
            )
          }

          if (needsTarget) {
            BankAccountPickerCard(
              title = if (transferType == BankTransferType.BANK_TO_BANK) "To Bank Account *" else "Deposit Into Bank *",
              accounts = bankAccounts,
              selected = targetAccount,
              onSelect = {
                targetAccount = it
                errorText = null
              },
            )
          }

          if (transferType == BankTransferType.BANK_DEPOSIT || transferType == BankTransferType.BANK_WITHDRAWAL) {
            OutlinedTextField(
              value = counterpartyText,
              onValueChange = { counterpartyText = it.take(100) },
              label = {
                Text(
                  if (transferType == BankTransferType.BANK_DEPOSIT) "Received From / Source"
                  else "Paid To / Purpose"
                )
              },
              placeholder = { Text("e.g., Client NEFT, Vendor Payout, ATM") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
              modifier = Modifier.fillMaxWidth().testTag("bank_counterparty_input"),
            )
          }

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
            modifier = Modifier.fillMaxWidth().testTag("bank_amount_input"),
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = refText,
              onValueChange = { refText = it.take(60) },
              label = { Text("Ref / UTR / Chq") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }

          OutlinedTextField(
            value = narration,
            onValueChange = { narration = it.take(500) },
            label = { Text("Narration (Optional)") },
            maxLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
          )

          val helperNote =
            when (transferType) {
              BankTransferType.CASH_TO_BANK -> "Contra: Reduces Cash in Hand and increases selected Bank Balance."
              BankTransferType.BANK_TO_CASH -> "Contra: Reduces selected Bank Balance and increases Cash in Hand."
              BankTransferType.BANK_TO_BANK -> "Internal transfer: Moves funds between accounts; total Bank Balance stays unchanged."
              BankTransferType.BANK_DEPOSIT -> "Direct Bank Receipt: Increases selected Bank Balance without changing Cash in Hand."
              BankTransferType.BANK_WITHDRAWAL -> "Direct Bank Withdrawal: Decreases selected Bank Balance without changing Cash in Hand."
              BankTransferType.NONE -> ""
            }
          if (helperNote.isNotEmpty()) {
            Text(helperNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          }

          if (errorText != null) {
            Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amt = AccountingFormatters.parseAmountToPaise(amountText)
          if (amt == null || amt <= 0L) {
            errorText = "Amount must be greater than zero."
            return@Button
          }
          if (transferType == BankTransferType.BANK_TO_BANK) {
            if (sourceAccount == null || targetAccount == null || sourceAccount!!.id == targetAccount!!.id) {
              errorText = "Select two distinct bank accounts for Bank-to-Bank transfer."
              return@Button
            }
          }
          val label =
            counterpartyText.trim().ifEmpty { transferType.label }
          onSave(
            transferType,
            sourceAccount,
            targetAccount,
            label,
            amt,
            dateIso,
            refText.trim().takeIf { it.isNotEmpty() },
            narration.trim().takeIf { it.isNotEmpty() },
          )
        },
        enabled = !isSaving && bankAccounts.isNotEmpty(),
        modifier = Modifier.testTag("save_bank_transfer_button"),
      ) {
        Text(if (isSaving) "Saving..." else "Save Entry")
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

@Composable
private fun BankAccountPickerCard(
  title: String,
  accounts: List<BankAccount>,
  selected: BankAccount?,
  onSelect: (BankAccount) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(
      modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        accounts.forEach { acct ->
          val picked = selected?.id == acct.id
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onSelect(acct) }
              .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(acct.accountName, style = MaterialTheme.typography.bodyMedium, fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal)
              val sub = listOfNotNull(acct.bankName.takeIf { it != acct.accountName }, acct.accountNumber).joinToString(" • ")
              if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            if (picked) {
              Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}
