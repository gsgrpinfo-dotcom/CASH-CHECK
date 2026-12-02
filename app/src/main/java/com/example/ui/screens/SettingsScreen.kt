package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.ui.theme.LocalCashBookColors

@Composable
fun SettingsScreen(
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  businessCount: Int,
  pinEnabled: Boolean,
  onOpenBusinessManagement: () -> Unit,
  onChangeDateFormat: (DateFormatOption) -> Unit,
  onChangeCurrency: (CurrencyOption) -> Unit,
  onSetPin: (String) -> Unit,
  onDisablePin: () -> Unit,
  onExportBackupClick: () -> Unit,
  onRestoreBackupClick: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  var showPinDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("settings_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text("Settings", style = MaterialTheme.typography.headlineSmall)
    }

    // Business Management Shortcut
    item {
      Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpenBusinessManagement() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Filled.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Column(modifier = Modifier.weight(1f)) {
            Text("Business Management", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "$businessCount active business profile${if (businessCount == 1) "" else "s"}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text("Manage", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
      }
    }

    // Optional 4-Digit App PIN Lock
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              imageVector = if (pinEnabled) Icons.Filled.Lock else Icons.Filled.LockOpen,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text("App Lock (Optional PIN)", style = MaterialTheme.typography.titleMedium)
          }
          Text(
            text =
              if (pinEnabled) {
                "Enabled: a 4-digit PIN is requested when opening the app on this device."
              } else {
                "Off (Default): the app opens directly to your Dashboard without any login or password."
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { showPinDialog = true },
              modifier = Modifier.weight(1f).height(48.dp).testTag("configure_pin_button"),
            ) {
              Text(if (pinEnabled) "Change PIN" else "Enable 4-Digit PIN")
            }
            if (pinEnabled) {
              OutlinedButton(
                onClick = onDisablePin,
                modifier = Modifier.weight(1f).height(48.dp).testTag("disable_pin_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.cashOut),
              ) {
                Text("Disable PIN")
              }
            }
          }
        }
      }
    }

    // Date Format Settings
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Date Format", style = MaterialTheme.typography.titleMedium)
          }
          DateFormatOption.entries.forEach { option ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onChangeDateFormat(option) }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = dateFormat == option,
                onClick = { onChangeDateFormat(option) },
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(option.label, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
    }

    // Currency Settings
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CurrencyRupee, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Currency Settings", style = MaterialTheme.typography.titleMedium)
          }
          CurrencyOption.entries.forEach { option ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onChangeCurrency(option) }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                  selected = currency == option,
                  onClick = { onChangeCurrency(option) },
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(option.label, style = MaterialTheme.typography.bodyMedium)
              }
              if (currency == option) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }

    // Local Storage & JSON Backup / Restore
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Local Storage, Backup & Restore", style = MaterialTheme.typography.titleMedium)
          }
          Text(
            text = "All businesses, bank accounts, ledgers, vouchers, and reminders are stored locally on this device (Room SQLite & DataStore) with no login required. Export a JSON backup regularly to move or safeguard your data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onExportBackupClick,
              modifier = Modifier.weight(1f).height(48.dp).testTag("export_backup_button"),
            ) {
              Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Backup JSON")
            }
            OutlinedButton(
              onClick = onRestoreBackupClick,
              modifier = Modifier.weight(1f).height(48.dp).testTag("restore_backup_button"),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Restore")
            }
          }
        }
      }
    }
  }

  if (showPinDialog) {
    SetPinDialog(
      isChanging = pinEnabled,
      onSave = { newPin ->
        onSetPin(newPin)
        showPinDialog = false
      },
      onDismiss = { showPinDialog = false },
    )
  }
}

@Composable
private fun SetPinDialog(
  isChanging: Boolean,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var pin1 by remember { mutableStateOf("") }
  var pin2 by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (isChanging) "Change 4-Digit PIN" else "Set Optional 4-Digit PIN") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Choose any 4 numeric digits. Leave disabled if you prefer instant Dashboard access.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = pin1,
          onValueChange = { raw ->
            pin1 = raw.filter { it.isDigit() }.take(4)
            errorText = null
          },
          label = { Text("Enter 4-Digit PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("settings_pin_input"),
        )
        OutlinedTextField(
          value = pin2,
          onValueChange = { raw ->
            pin2 = raw.filter { it.isDigit() }.take(4)
            errorText = null
          },
          label = { Text("Confirm 4-Digit PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("settings_pin_confirm_input"),
        )
        if (errorText != null) {
          Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when {
            pin1.length != 4 -> errorText = "PIN must be exactly 4 digits."
            pin1 != pin2 -> errorText = "PIN entries do not match."
            else -> onSave(pin1)
          }
        },
        modifier = Modifier.testTag("save_pin_dialog_button"),
      ) {
        Text("Save PIN")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
