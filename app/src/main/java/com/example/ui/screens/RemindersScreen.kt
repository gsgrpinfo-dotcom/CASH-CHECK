package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.model.Business
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.PaymentReminder
import com.example.model.ReminderCategory
import com.example.model.ReminderDisplayState
import com.example.model.ReminderSummaryItem
import com.example.model.RepeatFrequency
import com.example.notifications.ReminderNotificationHelper
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun RemindersScreen(
  activeBusiness: Business?,
  reminders: List<ReminderSummaryItem>,
  upcomingReceiptsPaise: Long,
  upcomingPaymentsPaise: Long,
  overdueTotalPaise: Long,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSaveReminder: (
    existingId: String?,
    category: ReminderCategory,
    title: String,
    partyName: String?,
    amountPaise: Long,
    dueDateIso: String,
    reminderDateIso: String,
    reminderTime: String,
    repeatFrequency: RepeatFrequency,
    notes: String?,
  ) -> Unit,
  onToggleCompleted: (PaymentReminder) -> Unit,
  onRescheduleThreeDays: (PaymentReminder) -> Unit,
  onDeleteReminder: (PaymentReminder) -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  val context = LocalContext.current
  val semantic = LocalCashBookColors.current
  if (activeBusiness == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var hasNotifPermission by remember { mutableStateOf(ReminderNotificationHelper.hasNotificationPermission(context)) }
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifPermission = granted || ReminderNotificationHelper.hasNotificationPermission(context)
    }

  var selectedStateFilter by remember { mutableStateOf<ReminderDisplayState?>(null) }
  var showDialog by remember { mutableStateOf(false) }
  var editingReminder by remember { mutableStateOf<PaymentReminder?>(null) }
  var deletingReminder by remember { mutableStateOf<PaymentReminder?>(null) }

  val visible =
    remember(reminders, selectedStateFilter) {
      if (selectedStateFilter == null) reminders
      else reminders.filter { it.displayState == selectedStateFilter }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("reminders_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Payment Reminders", style = MaterialTheme.typography.headlineSmall)
          Text(
            "On-device alerts for ${activeBusiness.name}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = {
            editingReminder = null
            showDialog = true
          },
          modifier = Modifier.testTag("add_reminder_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("New")
        }
      }
    }

    // Notification Permission & Honest Local-Scheduling Banner
    item {
      Card(
        border = BorderStroke(1.dp, semantic.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
              text =
                if (hasNotifPermission) "Device notifications enabled"
                else "Enable notifications to receive scheduled due alerts",
              style = MaterialTheme.typography.titleSmall,
            )
          }
          Text(
            text = "Alerts are scheduled locally via Android AlarmManager on this device and depend on device permissions and battery settings (no cloud push server).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              Button(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                Text("Allow Notifications")
              }
            }
            OutlinedButton(
              onClick = {
                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  val body =
                    "Receivable: ${AccountingFormatters.formatCurrency(upcomingReceiptsPaise, currency)} | " +
                      "Payable: ${AccountingFormatters.formatCurrency(upcomingPaymentsPaise, currency)} | " +
                      "Overdue: ${AccountingFormatters.formatCurrency(overdueTotalPaise, currency)}"
                  ReminderNotificationHelper.postImmediateNotification(
                    context = context,
                    notificationId = activeBusiness.id.hashCode(),
                    title = "${activeBusiness.name} Pending Summary",
                    body = body,
                  )
                }
              },
            ) {
              Text("Send Daily Summary Alert")
            }
          }
        }
      }
    }

    // Status Filter Chips
    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = selectedStateFilter == null,
          onClick = { selectedStateFilter = null },
          label = { Text("All (${reminders.size})") },
        )
        ReminderDisplayState.entries.forEach { st ->
          val count = reminders.count { it.displayState == st }
          FilterChip(
            selected = selectedStateFilter == st,
            onClick = { selectedStateFilter = st },
            label = { Text("${st.label} ($count)") },
          )
        }
      }
    }

    if (visible.isEmpty()) {
      item {
        Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("No reminders in this filter", style = MaterialTheme.typography.titleMedium)
            Text("Create a custom reminder or enable Reminders when recording a Credit Sale, Purchase, or Expense.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    } else {
      items(visible, key = { it.reminder.id }) { item ->
        val rem = item.reminder
        val stColor =
          when (item.displayState) {
            ReminderDisplayState.OVERDUE -> semantic.cashOut
            ReminderDisplayState.DUE_TODAY -> MaterialTheme.colorScheme.primary
            ReminderDisplayState.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
            ReminderDisplayState.COMPLETED -> semantic.cashIn
          }
        Card(border = BorderStroke(1.dp, semantic.cardBorder)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Surface(color = stColor.copy(alpha = 0.14f), shape = MaterialTheme.shapes.extraSmall) {
                Text(
                  text = "${item.displayState.label} • ${rem.resolvedCategory.label}",
                  style = MaterialTheme.typography.labelSmall,
                  color = stColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              if (rem.amountPaise > 0L) {
                Text(
                  text = AccountingFormatters.formatCurrency(rem.amountPaise, currency),
                  style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                )
              }
            }

            Text(rem.title, style = MaterialTheme.typography.titleSmall)
            val detail = buildString {
              rem.partyName?.takeIf { it.isNotBlank() }?.let { append("$it • ") }
              append("Due ${AccountingFormatters.formatIsoDate(rem.dueDateIso, dateFormat)}")
              append(" • Alert ${AccountingFormatters.formatIsoDate(rem.reminderDateIso, dateFormat)} ${rem.reminderTime}")
              if (rem.resolvedRepeat != RepeatFrequency.NONE) append(" (${rem.resolvedRepeat.label})")
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            rem.notes?.takeIf { it.isNotBlank() }?.let {
              Text(it, style = MaterialTheme.typography.bodySmall)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              TextButton(onClick = { onToggleCompleted(rem) }) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (item.displayState == ReminderDisplayState.COMPLETED) "Reopen" else "Completed")
              }
              Row {
                if (item.displayState != ReminderDisplayState.COMPLETED) {
                  TextButton(onClick = { onRescheduleThreeDays(rem) }) {
                    Icon(Icons.Filled.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+3d")
                  }
                }
                IconButton(onClick = {
                  editingReminder = rem
                  showDialog = true
                }) {
                  Icon(Icons.Filled.Edit, contentDescription = "Edit reminder", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { deletingReminder = rem }) {
                  Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = semantic.cashOut, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    }
  }

  if (showDialog) {
    ReminderFormDialog(
      initial = editingReminder,
      dateFormat = dateFormat,
      currency = currency,
      isSaving = isSaving,
      onSave = { cat, title, party, amt, dueIso, remIso, remTime, repeat, notes ->
        onSaveReminder(editingReminder?.id, cat, title, party, amt, dueIso, remIso, remTime, repeat, notes)
        showDialog = false
        editingReminder = null
      },
      onDismiss = {
        showDialog = false
        editingReminder = null
      },
    )
  }

  deletingReminder?.let { r ->
    ConfirmationDialog(
      title = "Delete Reminder?",
      message = "Remove reminder \"${r.title}\"?",
      onConfirm = {
        onDeleteReminder(r)
        deletingReminder = null
      },
      onDismiss = { deletingReminder = null },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderFormDialog(
  initial: PaymentReminder?,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  isSaving: Boolean,
  onSave: (
    category: ReminderCategory,
    title: String,
    partyName: String?,
    amountPaise: Long,
    dueDateIso: String,
    reminderDateIso: String,
    reminderTime: String,
    repeatFrequency: RepeatFrequency,
    notes: String?,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  var category by remember(initial) { mutableStateOf(initial?.resolvedCategory ?: ReminderCategory.RECEIVABLE) }
  var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
  var partyName by remember(initial) { mutableStateOf(initial?.partyName ?: "") }
  var amountText by remember(initial) {
    mutableStateOf(initial?.takeIf { it.amountPaise > 0L }?.let { AccountingFormatters.formatPlainDecimal(it.amountPaise) } ?: "")
  }
  var dueDateIso by remember(initial) { mutableStateOf(initial?.dueDateIso ?: AccountingFormatters.addDaysIso(AccountingFormatters.todayIso(), 3)) }
  var reminderDateIso by remember(initial) { mutableStateOf(initial?.reminderDateIso ?: AccountingFormatters.addDaysIso(AccountingFormatters.todayIso(), 3)) }
  var reminderTime by remember(initial) { mutableStateOf(initial?.reminderTime ?: "10:00") }
  var repeat by remember(initial) { mutableStateOf(initial?.resolvedRepeat ?: RepeatFrequency.NONE) }
  var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  var pickDue by remember { mutableStateOf(false) }
  var pickRem by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(if (initial == null) "New Payment Reminder" else "Edit Reminder") },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ReminderCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it.take(140)
            errorText = null
          },
          label = { Text("Reminder Title *") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
          modifier = Modifier.fillMaxWidth().testTag("reminder_title_input"),
        )
        OutlinedTextField(
          value = partyName,
          onValueChange = { partyName = it.take(100) },
          label = { Text("Party / Customer / Supplier") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it },
          label = { Text("Amount (${currency.symbol})") },
          prefix = { Text("${currency.symbol} ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = AccountingFormatters.formatIsoDate(dueDateIso, dateFormat),
            onValueChange = {},
            readOnly = true,
            label = { Text("Due Date") },
            trailingIcon = {
              IconButton(onClick = { pickDue = true }) {
                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick due date")
              }
            },
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = AccountingFormatters.formatIsoDate(reminderDateIso, dateFormat),
            onValueChange = {},
            readOnly = true,
            label = { Text("Alert Date") },
            trailingIcon = {
              IconButton(onClick = { pickRem = true }) {
                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick alert date")
              }
            },
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = reminderTime,
          onValueChange = { reminderTime = it.take(5) },
          label = { Text("Alert Time (HH:mm, 24h)") },
          placeholder = { Text("10:00") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          RepeatFrequency.entries.forEach { freq ->
            FilterChip(
              selected = repeat == freq,
              onClick = { repeat = freq },
              label = { Text(freq.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(500) },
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
          val cleanTitle = title.trim()
          if (cleanTitle.isEmpty()) {
            errorText = "Title is required."
            return@Button
          }
          val amt = if (amountText.isBlank()) 0L else (AccountingFormatters.parseAmountToPaise(amountText) ?: 0L).coerceAtLeast(0L)
          onSave(category, cleanTitle, partyName.trim().takeIf { it.isNotEmpty() }, amt, dueDateIso, reminderDateIso, reminderTime, repeat, notes.trim().takeIf { it.isNotEmpty() })
        },
        enabled = !isSaving,
      ) {
        Text(if (isSaving) "Saving..." else "Save Reminder")
      }
    },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } },
  )

  if (pickDue) {
    val st = rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(dueDateIso))
    DatePickerDialog(
      onDismissRequest = { pickDue = false },
      confirmButton = {
        TextButton(onClick = {
          st.selectedDateMillis?.let { dueDateIso = AccountingFormatters.utcMillisToIso(it) }
          pickDue = false
        }) { Text("OK") }
      },
      dismissButton = { TextButton(onClick = { pickDue = false }) { Text("Cancel") } },
    ) { DatePicker(state = st) }
  }

  if (pickRem) {
    val st = rememberDatePickerState(initialSelectedDateMillis = AccountingFormatters.isoToUtcMillis(reminderDateIso))
    DatePickerDialog(
      onDismissRequest = { pickRem = false },
      confirmButton = {
        TextButton(onClick = {
          st.selectedDateMillis?.let { reminderDateIso = AccountingFormatters.utcMillisToIso(it) }
          pickRem = false
        }) { Text("OK") }
      },
      dismissButton = { TextButton(onClick = { pickRem = false }) { Text("Cancel") } },
    ) { DatePicker(state = st) }
  }
}
