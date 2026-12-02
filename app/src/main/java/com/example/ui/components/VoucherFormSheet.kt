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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.model.AccountLedger
import com.example.model.AccountLedgerGroup
import com.example.model.AccountingVoucher
import com.example.model.BankAccount
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PaymentMode
import com.example.model.VoucherType
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoucherFormSheet(
  businessName: String,
  voucherType: VoucherType,
  editingVoucher: AccountingVoucher?,
  parties: List<Party>,
  accountLedgers: List<AccountLedger>,
  bankAccounts: List<BankAccount> = emptyList(),
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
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
    paymentMode: PaymentMode,
    bankAccountId: String?,
    bankAccountName: String?,
    dueDateIso: String?,
    reminderDateIso: String?,
    reminderEnabled: Boolean,
    narration: String?,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val targetPartyType = if (voucherType == VoucherType.SALE) PartyType.DEBTOR else PartyType.CREDITOR
  val ledgerGroup =
    when (voucherType) {
      VoucherType.SALE -> AccountLedgerGroup.SALES
      VoucherType.PURCHASE -> AccountLedgerGroup.PURCHASE
      VoucherType.EXPENSE -> AccountLedgerGroup.EXPENSE
    }
  val filteredPartiesList = remember(parties, targetPartyType) {
    parties.filter { it.resolvedPartyType == targetPartyType }.sortedBy { it.nameLower }
  }
  val groupLedgers = remember(accountLedgers, ledgerGroup) {
    accountLedgers.filter { it.resolvedGroup == ledgerGroup }.sortedBy { it.nameLower }
  }

  var dateIso by remember(editingVoucher) {
    mutableStateOf(editingVoucher?.dateIso ?: AccountingFormatters.todayIso())
  }
  var dateText by remember(editingVoucher) {
    mutableStateOf(AccountingFormatters.formatIsoDate(editingVoucher?.dateIso ?: AccountingFormatters.todayIso(), dateFormat))
  }
  var selectedParty by remember(editingVoucher, filteredPartiesList) {
    mutableStateOf(editingVoucher?.let { v -> filteredPartiesList.firstOrNull { it.id == v.partyId } })
  }
  var partyText by remember(editingVoucher) { mutableStateOf(editingVoucher?.partyName ?: "") }
  var showPartyPicker by remember { mutableStateOf(false) }

  var selectedAccLedger by remember(editingVoucher, groupLedgers) {
    mutableStateOf(editingVoucher?.let { v -> groupLedgers.firstOrNull { it.id == v.accountLedgerId } })
  }
  var ledgerText by remember(editingVoucher) { mutableStateOf(editingVoucher?.accountLedgerName ?: "") }
  var showLedgerPicker by remember { mutableStateOf(false) }

  var refNoText by remember(editingVoucher) { mutableStateOf(editingVoucher?.referenceNo ?: "") }
  var totalAmountText by remember(editingVoucher) {
    mutableStateOf(editingVoucher?.let { AccountingFormatters.formatPlainDecimal(it.totalAmountPaise) } ?: "")
  }
  var paidAmountText by remember(editingVoucher) {
    mutableStateOf(editingVoucher?.let { AccountingFormatters.formatPlainDecimal(it.initialPaidPaise) } ?: "0.00")
  }
  var paymentMode by remember(editingVoucher) {
    mutableStateOf(editingVoucher?.resolvedPaymentMode ?: PaymentMode.CASH)
  }
  var selectedBankAccount by remember(editingVoucher, bankAccounts) {
    mutableStateOf(
      editingVoucher?.bankAccountId?.let { id -> bankAccounts.firstOrNull { it.id == id } }
        ?: bankAccounts.firstOrNull { it.isDefault }
        ?: bankAccounts.firstOrNull()
    )
  }
  var dueDateIso by remember(editingVoucher) {
    mutableStateOf(editingVoucher?.dueDateIso?.takeIf { it.length == 10 } ?: AccountingFormatters.addDaysIso(AccountingFormatters.todayIso(), 7))
  }
  var reminderDateIso by remember(editingVoucher) {
    mutableStateOf(
      editingVoucher?.reminderDateIso?.takeIf { it.length == 10 }
        ?: editingVoucher?.dueDateIso?.takeIf { it.length == 10 }
        ?: AccountingFormatters.addDaysIso(AccountingFormatters.todayIso(), 7)
    )
  }
  var reminderEnabled by remember(editingVoucher) { mutableStateOf(editingVoucher?.reminderEnabled ?: false) }
  var narrationText by remember(editingVoucher) { mutableStateOf(editingVoucher?.narration ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  var pickingMainDate by remember { mutableStateOf(false) }
  var pickingDueDate by remember { mutableStateOf(false) }
  var pickingReminderDate by remember { mutableStateOf(false) }

  val totalPaise = AccountingFormatters.parseAmountToPaise(totalAmountText) ?: 0L
  val paidPaise = (AccountingFormatters.parseAmountToPaise(paidAmountText) ?: 0L).coerceAtLeast(0L)
  val duePaise = (totalPaise - paidPaise).coerceAtLeast(0L)

  val settledLabel = if (voucherType == VoucherType.SALE) "Received Amount" else "Paid Amount"
  val partyFieldLabel =
    when (voucherType) {
      VoucherType.SALE -> "Customer / Party Name"
      VoucherType.PURCHASE -> "Supplier Name"
      VoucherType.EXPENSE -> "Paid To / Party Name (Optional)"
    }

  ModalBottomSheet(
    onDismissRequest = { if (!isSaving) onDismiss() },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "${if (editingVoucher == null) "Record" else "Edit"} ${voucherType.label}",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "$businessName • Credit leaves Cash unchanged",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, enabled = !isSaving) {
          Icon(Icons.Filled.Close, contentDescription = "Close")
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = dateText,
          onValueChange = {
            dateText = it
            AccountingFormatters.parseDisplayOrIsoToIso(it)?.let { iso -> dateIso = iso }
          },
          label = { Text("Date (${dateFormat.wireValue})") },
          singleLine = true,
          trailingIcon = {
            IconButton(onClick = { pickingMainDate = true }) {
              Icon(Icons.Filled.CalendarToday, contentDescription = "Pick date")
            }
          },
          modifier = Modifier.weight(1.2f).testTag("voucher_date_input"),
        )
        OutlinedTextField(
          value = refNoText,
          onValueChange = { refNoText = it.take(60) },
          label = { Text(voucherType.refLabel) },
          placeholder = { Text("Optional") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("voucher_ref_input"),
        )
      }

      // Party Selector
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
          value = partyText,
          onValueChange = {
            partyText = it.take(100)
            selectedParty = filteredPartiesList.firstOrNull { p -> p.nameLower == it.trim().lowercase() }
            showPartyPicker = true
            errorText = null
          },
          label = { Text(partyFieldLabel) },
          placeholder = { Text("Search or type new party...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            TextButton(onClick = { showPartyPicker = !showPartyPicker }) {
              Text(if (showPartyPicker) "Hide" else "List")
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("voucher_party_input"),
        )
        if (showPartyPicker) {
          val matches = filteredPartiesList.filter { partyText.isBlank() || it.name.contains(partyText.trim(), true) }
          val exact = filteredPartiesList.any { it.nameLower == partyText.trim().lowercase() }
          Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
              if (partyText.isNotBlank() && !exact) {
                Row(
                  modifier = Modifier.fillMaxWidth().clickable { showPartyPicker = false }.padding(10.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                  Text("Create \"${partyText.trim()}\"", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
              }
              matches.forEach { p ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      selectedParty = p
                      partyText = p.name
                      showPartyPicker = false
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(p.name, style = MaterialTheme.typography.bodyMedium)
                  if (selectedParty?.id == p.id) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }
      }

      // Account Ledger Selector (Sales / Purchase / Expense sub-ledgers)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = ledgerText,
          onValueChange = {
            ledgerText = it.take(100)
            selectedAccLedger = groupLedgers.firstOrNull { l -> l.nameLower == it.trim().lowercase() }
            showLedgerPicker = true
            errorText = null
          },
          label = { Text("${ledgerGroup.label} Ledger *") },
          placeholder = { Text("Search or type new ledger...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            TextButton(onClick = { showLedgerPicker = !showLedgerPicker }) {
              Text(if (showLedgerPicker) "Hide" else "Browse")
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("voucher_ledger_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ledgerGroup.recommendedDefaults.forEach { presetName ->
            AssistChip(
              onClick = {
                ledgerText = presetName
                selectedAccLedger = groupLedgers.firstOrNull { it.nameLower == presetName.lowercase() }
                showLedgerPicker = false
              },
              label = { Text(presetName, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        if (showLedgerPicker && groupLedgers.isNotEmpty()) {
          val matches = groupLedgers.filter { ledgerText.isBlank() || it.name.contains(ledgerText.trim(), true) }
          if (matches.isNotEmpty()) {
            Card(
              modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
              Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                matches.forEach { al ->
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        selectedAccLedger = al
                        ledgerText = al.name
                        showLedgerPicker = false
                      }
                      .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(al.name, style = MaterialTheme.typography.bodyMedium)
                    if (selectedAccLedger?.id == al.id) {
                      Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Amount & Settled Inputs
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = totalAmountText,
          onValueChange = {
            totalAmountText = it
            errorText = null
          },
          label = { Text("Total (${currency.symbol}) *") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("voucher_total_input"),
        )
        OutlinedTextField(
          value = paidAmountText,
          onValueChange = {
            paidAmountText = it
            errorText = null
          },
          label = { Text("$settledLabel (${currency.symbol})") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("voucher_paid_input"),
        )
      }

      // Quick Cash vs Credit Buttons + Live Due Display
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = { if (totalAmountText.isNotBlank()) paidAmountText = totalAmountText },
          modifier = Modifier.weight(1f),
        ) {
          Text("Full Paid", maxLines = 1)
        }
        OutlinedButton(
          onClick = { paidAmountText = "0.00" },
          modifier = Modifier.weight(1f),
        ) {
          Text("Full Credit", maxLines = 1)
        }
        Surface(
          color = if (duePaise > 0L) semantic.cashOutContainer else semantic.cashInContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.weight(1.1f),
        ) {
          Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text("Due Balance", style = MaterialTheme.typography.labelSmall)
            Text(
              text = AccountingFormatters.formatCurrency(duePaise, currency),
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
              color = if (duePaise > 0L) semantic.cashOut else semantic.cashIn,
            )
          }
        }
      }

      if (paidPaise > 0L) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Settlement Mode:", style = MaterialTheme.typography.labelMedium)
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
        }
      }

      if (duePaise > 0L) {
        HorizontalDivider()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = AccountingFormatters.formatIsoDate(dueDateIso, dateFormat),
            onValueChange = {},
            readOnly = true,
            label = { Text("Due Date") },
            trailingIcon = {
              IconButton(onClick = { pickingDueDate = true }) {
                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick due date")
              }
            },
            modifier = Modifier.weight(1f),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("Reminder", style = MaterialTheme.typography.labelMedium)
            Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
          }
        }
        if (reminderEnabled) {
          OutlinedTextField(
            value = AccountingFormatters.formatIsoDate(reminderDateIso, dateFormat),
            onValueChange = {},
            readOnly = true,
            label = { Text("Reminder Alert Date") },
            trailingIcon = {
              IconButton(onClick = { pickingReminderDate = true }) {
                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick reminder date")
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      OutlinedTextField(
        value = narrationText,
        onValueChange = { narrationText = it.take(500) },
        label = { Text("Narration (Optional)") },
        maxLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().testTag("voucher_narration_input"),
      )

      if (errorText != null) {
        Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }

      Button(
        onClick = {
          val parsedIso = AccountingFormatters.parseDisplayOrIsoToIso(dateText) ?: dateIso
          val tot = AccountingFormatters.parseAmountToPaise(totalAmountText)
          if (tot == null || tot <= 0L) {
            errorText = "Total amount must be greater than zero."
            return@Button
          }
          val paid = AccountingFormatters.parseAmountToPaise(paidAmountText) ?: 0L
          if (paid < 0L || paid > tot) {
            errorText = "$settledLabel must be between 0 and Total Amount."
            return@Button
          }
          val trimmedLedger = ledgerText.trim()
          if (trimmedLedger.isEmpty()) {
            errorText = "Select or enter a ${ledgerGroup.label} ledger."
            return@Button
          }
          val due = tot - paid
          if (due > 0L && voucherType != VoucherType.EXPENSE && partyText.trim().isEmpty()) {
            errorText =
              if (voucherType == VoucherType.SALE) "Customer Name is required for Credit Sales."
              else "Supplier Name is required for Credit Purchases."
            return@Button
          }
          val matchedLedger =
            selectedAccLedger?.takeIf { it.name.equals(trimmedLedger, true) }
              ?: groupLedgers.firstOrNull { it.nameLower == trimmedLedger.lowercase() }
          val matchedParty =
            selectedParty?.takeIf { it.name.equals(partyText.trim(), true) }
              ?: filteredPartiesList.firstOrNull { it.nameLower == partyText.trim().lowercase() }

          onSave(
            editingVoucher,
            voucherType,
            parsedIso,
            matchedParty?.id,
            partyText.trim(),
            matchedLedger?.id,
            trimmedLedger,
            refNoText.trim().takeIf { it.isNotEmpty() },
            tot,
            paid,
            paymentMode,
            if (paid > 0L && paymentMode == PaymentMode.BANK) selectedBankAccount?.id else null,
            if (paid > 0L && paymentMode == PaymentMode.BANK) selectedBankAccount?.accountName else null,
            if (due > 0L) dueDateIso else null,
            if (due > 0L && reminderEnabled) reminderDateIso else null,
            reminderEnabled && due > 0L,
            narrationText.trim().takeIf { it.isNotEmpty() },
          )
        },
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (voucherType == VoucherType.SALE) semantic.cashIn else MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_voucher_button"),
      ) {
        Text(if (isSaving) "Saving..." else if (editingVoucher == null) "Save ${voucherType.label}" else "Update ${voucherType.label}")
      }
    }
  }

  if (pickingMainDate) {
    val st = rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(dateIso))
    DatePickerDialog(
      onDismissRequest = { pickingMainDate = false },
      confirmButton = {
        TextButton(onClick = {
          st.selectedDateMillis?.let {
            val iso = AccountingFormatters.utcMillisToIso(it)
            dateIso = iso
            dateText = AccountingFormatters.formatIsoDate(iso, dateFormat)
          }
          pickingMainDate = false
        }) { Text("OK") }
      },
      dismissButton = { TextButton(onClick = { pickingMainDate = false }) { Text("Cancel") } },
    ) { DatePicker(state = st) }
  }

  if (pickingDueDate) {
    val st = rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(dueDateIso))
    DatePickerDialog(
      onDismissRequest = { pickingDueDate = false },
      confirmButton = {
        TextButton(onClick = {
          st.selectedDateMillis?.let {
            val iso = AccountingFormatters.utcMillisToIso(it)
            dueDateIso = iso
            if (!reminderEnabled) reminderDateIso = iso
          }
          pickingDueDate = false
        }) { Text("OK") }
      },
      dismissButton = { TextButton(onClick = { pickingDueDate = false }) { Text("Cancel") } },
    ) { DatePicker(state = st) }
  }

  if (pickingReminderDate) {
    val st = rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(reminderDateIso))
    DatePickerDialog(
      onDismissRequest = { pickingReminderDate = false },
      confirmButton = {
        TextButton(onClick = {
          st.selectedDateMillis?.let { reminderDateIso = AccountingFormatters.utcMillisToIso(it) }
          pickingReminderDate = false
        }) { Text("OK") }
      },
      dismissButton = { TextButton(onClick = { pickingReminderDate = false }) { Text("Cancel") } },
    ) { DatePicker(state = st) }
  }
}
