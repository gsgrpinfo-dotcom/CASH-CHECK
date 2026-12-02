package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.model.Business
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessFormDialog(
  initialBusiness: Business?,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
    name: String,
    ownerName: String?,
    address: String?,
    mobile: String?,
    email: String?,
    gstin: String?,
    openingBalancePaise: Long,
    openingBankBalancePaise: Long,
    openingBalanceDate: String,
    financialYear: String,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember(initialBusiness) { mutableStateOf(initialBusiness?.name ?: "") }
  var ownerName by remember(initialBusiness) { mutableStateOf(initialBusiness?.ownerName ?: "") }
  var address by remember(initialBusiness) { mutableStateOf(initialBusiness?.address ?: "") }
  var mobile by remember(initialBusiness) { mutableStateOf(initialBusiness?.mobile ?: "") }
  var email by remember(initialBusiness) { mutableStateOf(initialBusiness?.email ?: "") }
  var gstin by remember(initialBusiness) { mutableStateOf(initialBusiness?.gstin ?: "") }
  var openingBalanceText by remember(initialBusiness) {
    mutableStateOf(
      if (initialBusiness != null) AccountingFormatters.formatPlainDecimal(initialBusiness.openingBalancePaise)
      else "0.00"
    )
  }
  var openingBankBalanceText by remember(initialBusiness) {
    mutableStateOf(
      if (initialBusiness != null) AccountingFormatters.formatPlainDecimal(initialBusiness.openingBankBalancePaise)
      else "0.00"
    )
  }
  var openingDateIso by remember(initialBusiness) {
    mutableStateOf(
      initialBusiness?.openingBalanceDate?.takeIf { it.length == 10 }
        ?: AccountingFormatters.currentFinancialYearStartIso()
    )
  }
  var financialYear by remember(initialBusiness) {
    mutableStateOf(initialBusiness?.financialYear ?: AccountingFormatters.currentFinancialYearLabel())
  }
  var validationError by remember { mutableStateOf<String?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = {
      Text(
        text = if (initialBusiness == null) "Add New Business" else "Edit Business",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it.take(100)
            validationError = null
          },
          label = { Text("Business Name *") },
          placeholder = { Text("e.g., Shree Ganesh Enterprises") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("business_name_input"),
        )

        OutlinedTextField(
          value = ownerName,
          onValueChange = { ownerName = it.take(100) },
          label = { Text("Owner Name (Optional)") },
          placeholder = { Text("e.g., Rajesh Sharma") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("business_owner_input"),
        )

        OutlinedTextField(
          value = address,
          onValueChange = { address = it.take(300) },
          label = { Text("Business Address (Optional)") },
          placeholder = { Text("Street, City, State") },
          maxLines = 2,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
          modifier = Modifier.fillMaxWidth().testTag("business_address_input"),
        )

        OutlinedTextField(
          value = mobile,
          onValueChange = { mobile = it.take(25) },
          label = { Text("Mobile Number (Optional)") },
          placeholder = { Text("+91 98765 43210") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          modifier = Modifier.fillMaxWidth().testTag("business_mobile_input"),
        )

        OutlinedTextField(
          value = email,
          onValueChange = { email = it.take(120) },
          label = { Text("Email (Optional)") },
          placeholder = { Text("accounts@business.com") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          modifier = Modifier.fillMaxWidth().testTag("business_email_input"),
        )

        OutlinedTextField(
          value = gstin,
          onValueChange = { gstin = it.uppercase().take(20) },
          label = { Text("GSTIN (Optional)") },
          placeholder = { Text("22AAAAA0000A1Z5") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("business_gstin_input"),
        )

        OutlinedTextField(
          value = openingBalanceText,
          onValueChange = {
            openingBalanceText = it
            validationError = null
          },
          label = { Text("Opening Cash Balance (${currency.symbol})") },
          placeholder = { Text("0.00") },
          singleLine = true,
          prefix = { Text("${currency.symbol} ") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("business_opening_balance_input"),
        )

        OutlinedTextField(
          value = openingBankBalanceText,
          onValueChange = {
            openingBankBalanceText = it
            validationError = null
          },
          label = { Text("Opening Bank Balance (${currency.symbol})") },
          placeholder = { Text("0.00") },
          singleLine = true,
          prefix = { Text("${currency.symbol} ") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("business_opening_bank_input"),
        )

        OutlinedTextField(
          value = AccountingFormatters.formatIsoDate(openingDateIso, dateFormat),
          onValueChange = {},
          readOnly = true,
          label = { Text("Opening Balance Date") },
          trailingIcon = {
            IconButton(onClick = { showDatePicker = true }) {
              Icon(Icons.Filled.CalendarToday, contentDescription = "Pick opening balance date")
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("business_opening_date_field"),
        )

        OutlinedTextField(
          value = financialYear,
          onValueChange = {
            financialYear = it.take(20)
            validationError = null
          },
          label = { Text("Financial Year") },
          placeholder = { Text("2026-2027") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("business_fy_input"),
        )

        if (validationError != null) {
          Text(
            text = validationError ?: "",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmedName = name.trim()
          if (trimmedName.isEmpty()) {
            validationError = "Business Name is required."
            return@Button
          }
          val cashPaise = AccountingFormatters.parseAmountToPaise(openingBalanceText)
          if (cashPaise == null) {
            validationError = "Enter a valid opening cash balance amount."
            return@Button
          }
          val bankPaise = AccountingFormatters.parseAmountToPaise(openingBankBalanceText)
          if (bankPaise == null) {
            validationError = "Enter a valid opening bank balance amount."
            return@Button
          }
          val fy = financialYear.trim()
          if (fy.length < 4) {
            validationError = "Enter a valid Financial Year (e.g. 2026-2027)."
            return@Button
          }
          onSave(
            trimmedName,
            ownerName.trim().takeIf { it.isNotEmpty() },
            address.trim().takeIf { it.isNotEmpty() },
            mobile.trim().takeIf { it.isNotEmpty() },
            email.trim().takeIf { it.isNotEmpty() },
            gstin.trim().uppercase().takeIf { it.isNotEmpty() },
            cashPaise,
            bankPaise,
            openingDateIso,
            fy,
          )
        },
        enabled = !isSaving,
        modifier = Modifier.testTag("save_business_button"),
      ) {
        Text(if (isSaving) "Saving..." else "Save Business")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val pickerState =
      rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(openingDateIso))
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let {
              openingDateIso = AccountingFormatters.utcMillisToIso(it)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningBalanceDialog(
  business: Business,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (openingBalancePaise: Long, openingBankBalancePaise: Long, openingBalanceDate: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var balanceText by remember(business) {
    mutableStateOf(AccountingFormatters.formatPlainDecimal(business.openingBalancePaise))
  }
  var bankBalanceText by remember(business) {
    mutableStateOf(AccountingFormatters.formatPlainDecimal(business.openingBankBalancePaise))
  }
  var dateIso by remember(business) {
    mutableStateOf(business.openingBalanceDate.ifBlank { AccountingFormatters.currentFinancialYearStartIso() })
  }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text("Opening Balance — ${business.name}", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Cash Book and Bank balances recalculate automatically from these opening balances.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = balanceText,
          onValueChange = {
            balanceText = it
            errorText = null
          },
          label = { Text("Opening Cash Balance (${currency.symbol})") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("edit_opening_balance_input"),
        )
        OutlinedTextField(
          value = bankBalanceText,
          onValueChange = {
            bankBalanceText = it
            errorText = null
          },
          label = { Text("Opening Bank Balance (${currency.symbol})") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("edit_opening_bank_input"),
        )
        OutlinedTextField(
          value = AccountingFormatters.formatIsoDate(dateIso, dateFormat),
          onValueChange = {},
          readOnly = true,
          label = { Text("Opening Balance Date") },
          trailingIcon = {
            IconButton(onClick = { showDatePicker = true }) {
              Icon(Icons.Filled.CalendarToday, contentDescription = "Select date")
            }
          },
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
          val cashPaise = AccountingFormatters.parseAmountToPaise(balanceText)
          if (cashPaise == null) {
            errorText = "Enter a valid cash amount."
            return@Button
          }
          val bankPaise = AccountingFormatters.parseAmountToPaise(bankBalanceText)
          if (bankPaise == null) {
            errorText = "Enter a valid bank amount."
            return@Button
          }
          onSave(cashPaise, bankPaise, dateIso)
        },
        enabled = !isSaving,
        modifier = Modifier.testTag("save_opening_balance_button"),
      ) {
        Text(if (isSaving) "Updating..." else "Update")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val pickerState =
      rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(dateIso))
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { dateIso = AccountingFormatters.utcMillisToIso(it) }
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
