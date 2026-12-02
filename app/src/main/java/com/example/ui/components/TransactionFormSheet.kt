package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.model.BankAccount
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.Ledger
import com.example.model.PaymentMode
import com.example.model.TransactionType
import com.example.ui.theme.LocalCashBookColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormSheet(
  businessName: String,
  editingTransaction: CashTransaction?,
  initialType: TransactionType,
  ledgers: List<Ledger>,
  bankAccounts: List<BankAccount> = emptyList(),
  narrationSuggestions: List<String>,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
    editingTransactionId: String?,
    ledgerId: String?,
    newLedgerName: String?,
    type: TransactionType,
    paymentMode: PaymentMode,
    bankAccountId: String?,
    bankAccountName: String?,
    referenceNumber: String?,
    amountPaise: Long,
    dateIso: String,
    narration: String?,
    addAnother: Boolean,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var type by remember(editingTransaction, initialType) {
    mutableStateOf(editingTransaction?.transactionType ?: initialType)
  }
  var paymentMode by remember(editingTransaction) {
    mutableStateOf(editingTransaction?.resolvedPaymentMode ?: PaymentMode.CASH)
  }
  var selectedBankAccount by remember(editingTransaction, bankAccounts) {
    mutableStateOf(
      editingTransaction?.bankAccountId?.let { id -> bankAccounts.firstOrNull { it.id == id } }
        ?: bankAccounts.firstOrNull { it.isDefault }
        ?: bankAccounts.firstOrNull()
    )
  }
  var referenceText by remember(editingTransaction) {
    mutableStateOf(editingTransaction?.referenceNumber ?: "")
  }
  var dateIso by remember(editingTransaction) {
    mutableStateOf(editingTransaction?.dateIso ?: AccountingFormatters.todayIso())
  }
  var manualDateInput by remember(editingTransaction) {
    mutableStateOf(AccountingFormatters.formatIsoDate(editingTransaction?.dateIso ?: AccountingFormatters.todayIso(), dateFormat))
  }
  var selectedLedger by remember(editingTransaction, ledgers) {
    mutableStateOf(
      editingTransaction?.let { txn -> ledgers.firstOrNull { it.id == txn.ledgerId } }
    )
  }
  var ledgerSearchText by remember(editingTransaction) {
    mutableStateOf(editingTransaction?.ledgerName ?: "")
  }
  var showLedgerPicker by remember { mutableStateOf(false) }

  var amountText by remember(editingTransaction) {
    mutableStateOf(
      editingTransaction?.let { AccountingFormatters.formatPlainDecimal(it.amountPaise) } ?: ""
    )
  }
  var narrationText by remember(editingTransaction) {
    mutableStateOf(editingTransaction?.narration ?: "")
  }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  fun submit(addAnother: Boolean) {
    val parsedIso = AccountingFormatters.parseDisplayOrIsoToIso(manualDateInput) ?: dateIso
    val amountPaise = AccountingFormatters.parseAmountToPaise(amountText)
    if (amountPaise == null || amountPaise <= 0L) {
      errorText = "Amount must be greater than zero."
      return
    }
    val typedLedger = ledgerSearchText.trim()
    val matchedExisting =
      selectedLedger?.takeIf { it.name.equals(typedLedger, ignoreCase = true) }
        ?: ledgers.firstOrNull { it.nameLower == typedLedger.lowercase() }

    if (matchedExisting == null && typedLedger.isEmpty()) {
      errorText = "Please select or enter a ledger name."
      return
    }

    onSave(
      editingTransaction?.id,
      matchedExisting?.id,
      if (matchedExisting == null) typedLedger else null,
      type,
      paymentMode,
      if (paymentMode == PaymentMode.BANK) selectedBankAccount?.id else null,
      if (paymentMode == PaymentMode.BANK) selectedBankAccount?.accountName else null,
      referenceText.trim().takeIf { it.isNotEmpty() },
      amountPaise,
      parsedIso,
      narrationText.trim().takeIf { it.isNotEmpty() },
      addAnother,
    )

    if (addAnother && editingTransaction == null) {
      amountText = ""
      referenceText = ""
      narrationText = ""
      errorText = null
    }
  }

  ModalBottomSheet(
    onDismissRequest = { if (!isSaving) onDismiss() },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = if (editingTransaction == null) "Record Transaction" else "Edit Transaction",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = businessName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, enabled = !isSaving) {
          Icon(Icons.Filled.Close, contentDescription = "Close")
        }
      }

      // Cash In / Cash Out Segmented Toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val cashInSelected = type == TransactionType.CASH_IN
        Surface(
          modifier =
            Modifier.weight(1f)
              .clip(MaterialTheme.shapes.medium)
              .clickable { type = TransactionType.CASH_IN }
              .testTag("type_cash_in_button"),
          shape = MaterialTheme.shapes.medium,
          color = if (cashInSelected) semantic.cashInContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          border = BorderStroke(if (cashInSelected) 2.dp else 1.dp, if (cashInSelected) semantic.cashIn else MaterialTheme.colorScheme.outline),
        ) {
          Row(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.ArrowDownward,
              contentDescription = null,
              tint = if (cashInSelected) semantic.cashIn else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Cash In",
              style = MaterialTheme.typography.labelLarge,
              color = if (cashInSelected) semantic.cashIn else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = if (cashInSelected) FontWeight.Bold else FontWeight.Medium,
            )
          }
        }

        val cashOutSelected = type == TransactionType.CASH_OUT
        Surface(
          modifier =
            Modifier.weight(1f)
              .clip(MaterialTheme.shapes.medium)
              .clickable { type = TransactionType.CASH_OUT }
              .testTag("type_cash_out_button"),
          shape = MaterialTheme.shapes.medium,
          color = if (cashOutSelected) semantic.cashOutContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          border = BorderStroke(if (cashOutSelected) 2.dp else 1.dp, if (cashOutSelected) semantic.cashOut else MaterialTheme.colorScheme.outline),
        ) {
          Row(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.ArrowUpward,
              contentDescription = null,
              tint = if (cashOutSelected) semantic.cashOut else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Cash Out",
              style = MaterialTheme.typography.labelLarge,
              color = if (cashOutSelected) semantic.cashOut else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = if (cashOutSelected) FontWeight.Bold else FontWeight.Medium,
            )
          }
        }
      }

      // Cash / Bank Mode Toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Payment Mode:",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PaymentMode.entries.forEach { mode ->
          FilterChip(
            selected = paymentMode == mode,
            onClick = { paymentMode = mode },
            label = { Text(mode.label) },
            modifier = Modifier.testTag("mode_${mode.name.lowercase()}"),
          )
        }
      }

      if (paymentMode == PaymentMode.BANK && bankAccounts.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Bank Account:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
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
      }

      // Date Field (Manual + DatePicker, DD-MM-YYYY)
      OutlinedTextField(
        value = manualDateInput,
        onValueChange = { input ->
          manualDateInput = input
          AccountingFormatters.parseDisplayOrIsoToIso(input)?.let { iso -> dateIso = iso }
          errorText = null
        },
        label = { Text("Date (${dateFormat.wireValue})") },
        placeholder = { Text("DD-MM-YYYY") },
        singleLine = true,
        trailingIcon = {
          IconButton(onClick = { showDatePicker = true }, modifier = Modifier.testTag("txn_date_picker_button")) {
            Icon(Icons.Filled.CalendarToday, contentDescription = "Open date picker")
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("txn_date_input"),
      )

      // Searchable Ledger Name Dropdown + Direct New Ledger Creation
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = ledgerSearchText,
          onValueChange = {
            ledgerSearchText = it.take(100)
            selectedLedger = ledgers.firstOrNull { l -> l.nameLower == it.trim().lowercase() }
            showLedgerPicker = true
            errorText = null
          },
          label = { Text("Ledger Account *") },
          placeholder = { Text("Search or type new ledger name...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            TextButton(onClick = { showLedgerPicker = !showLedgerPicker }) {
              Text(if (showLedgerPicker) "Hide" else "Browse")
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("txn_ledger_input"),
        )

        if (showLedgerPicker || (ledgerSearchText.isNotBlank() && selectedLedger == null)) {
          val filteredLedgers =
            ledgers.filter {
              ledgerSearchText.isBlank() || it.name.contains(ledgerSearchText.trim(), ignoreCase = true)
            }
          val exactExists = ledgers.any { it.nameLower == ledgerSearchText.trim().lowercase() }

          Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp),
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
              if (ledgerSearchText.trim().isNotEmpty() && !exactExists) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable {
                        selectedLedger = null
                        showLedgerPicker = false
                      }
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Create & use new ledger \"${ledgerSearchText.trim()}\"",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                if (filteredLedgers.isNotEmpty()) {
                  HorizontalDivider()
                }
              }

              if (filteredLedgers.isEmpty() && ledgerSearchText.isBlank()) {
                Text(
                  text = "No saved ledgers yet. Type a name above to create one automatically.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(12.dp),
                )
              } else {
                filteredLedgers.forEach { ledger ->
                  val isPicked = selectedLedger?.id == ledger.id
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable {
                          selectedLedger = ledger
                          ledgerSearchText = ledger.name
                          showLedgerPicker = false
                          errorText = null
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = ledger.name,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal,
                    )
                    if (isPicked) {
                      Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Amount & Reference No. Fields
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            amountText = it
            errorText = null
          },
          label = { Text("Amount (${currency.symbol}) *") },
          placeholder = { Text("0.00") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1.2f).testTag("txn_amount_input"),
        )
        OutlinedTextField(
          value = referenceText,
          onValueChange = { referenceText = it.take(60) },
          label = { Text("Ref / Voucher No.") },
          placeholder = { Text("Optional") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("txn_ref_input"),
        )
      }

      // Narration + Previously Used Narration Suggestions
      OutlinedTextField(
        value = narrationText,
        onValueChange = { narrationText = it.take(500) },
        label = { Text("Narration (Optional)") },
        placeholder = { Text("Invoice no., party details, payment mode...") },
        maxLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().testTag("txn_narration_input"),
      )

      if (narrationSuggestions.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Recent narrations:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            narrationSuggestions.forEach { suggestion ->
              AssistChip(
                onClick = { narrationText = suggestion },
                label = { Text(suggestion, maxLines = 1) },
              )
            }
          }
        }
      }

      if (errorText != null) {
        Text(
          text = errorText ?: "",
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
        )
      }

      // Action Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (editingTransaction == null) {
          OutlinedButton(
            onClick = { submit(addAnother = true) },
            enabled = !isSaving,
            modifier = Modifier.weight(1f).height(48.dp).testTag("save_and_next_button"),
          ) {
            Text("Save & Next")
          }
        }
        Button(
          onClick = { submit(addAnother = false) },
          enabled = !isSaving,
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (type == TransactionType.CASH_IN) semantic.cashIn else semantic.cashOut,
            ),
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_transaction_button"),
        ) {
          Text(if (isSaving) "Saving..." else if (editingTransaction == null) "Save ${type.label}" else "Update Entry")
        }
      }
    }
  }

  if (showDatePicker) {
    val pickerState =
      rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(dateIso))
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { millis ->
              val iso = AccountingFormatters.utcMillisToIso(millis)
              dateIso = iso
              manualDateInput = AccountingFormatters.formatIsoDate(iso, dateFormat)
            }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}
