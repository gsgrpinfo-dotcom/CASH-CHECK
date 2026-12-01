package com.example.ui.components

import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.AccountingFormatters
import com.example.model.Business
import com.example.model.DateFilterPreset
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily
import java.io.File

@Composable
fun BusinessSelectorHeader(
  businesses: List<Business>,
  activeBusiness: Business?,
  onSelectBusiness: (String) -> Unit,
  onAddBusinessClick: () -> Unit,
  onManageBusinessesClick: () -> Unit,
  onQuickAddTransactionClick: () -> Unit,
  urgentReminderCount: Int = 0,
  onRemindersClick: (() -> Unit)? = null,
  showQuickAddButton: Boolean = true,
) {
  var dropdownExpanded by remember { mutableStateOf(false) }
  var businessSearch by remember { mutableStateOf("") }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    shadowElevation = 1.dp,
  ) {
    Column {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(modifier = Modifier.weight(1f)) {
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(MaterialTheme.shapes.medium)
                .clickable { dropdownExpanded = true }
                .testTag("business_selector_dropdown"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Business,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = activeBusiness?.name ?: "Select or Create Business",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (activeBusiness != null) {
                      "FY ${activeBusiness.financialYear}"
                    } else {
                      "Tap to get started"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
              Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Switch business",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          DropdownMenu(
            expanded = dropdownExpanded,
            onDismissRequest = {
              dropdownExpanded = false
              businessSearch = ""
            },
            modifier = Modifier.width(300.dp).heightIn(max = 400.dp),
          ) {
            if (businesses.size > 3) {
              OutlinedTextField(
                value = businessSearch,
                onValueChange = { businessSearch = it },
                placeholder = { Text("Search businesses...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }

            val filtered =
              businesses.filter {
                businessSearch.isBlank() || it.name.contains(businessSearch.trim(), ignoreCase = true)
              }

            if (filtered.isEmpty()) {
              DropdownMenuItem(
                text = {
                  Text(
                    text = if (businesses.isEmpty()) "No businesses yet" else "No matching business",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                },
                onClick = {},
                enabled = false,
              )
            } else {
              filtered.forEach { biz ->
                val isSelected = biz.id == activeBusiness?.id
                DropdownMenuItem(
                  text = {
                    Column {
                      Text(
                        text = biz.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      )
                      Text(
                        text = "FY ${biz.financialYear}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  },
                  trailingIcon = {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  },
                  onClick = {
                    onSelectBusiness(biz.id)
                    dropdownExpanded = false
                    businessSearch = ""
                  },
                )
              }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
              text = {
                Text(
                  text = "Add New Business",
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold,
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              },
              onClick = {
                dropdownExpanded = false
                businessSearch = ""
                onAddBusinessClick()
              },
              modifier = Modifier.testTag("dropdown_add_business"),
            )
            DropdownMenuItem(
              text = { Text("Manage All Businesses") },
              leadingIcon = {
                Icon(Icons.Filled.Business, contentDescription = null)
              },
              onClick = {
                dropdownExpanded = false
                businessSearch = ""
                onManageBusinessesClick()
              },
            )
          }
        }

        if (onRemindersClick != null && activeBusiness != null) {
          IconButton(
            onClick = onRemindersClick,
            modifier = Modifier.size(48.dp).testTag("header_reminders_button"),
          ) {
            BadgedBox(
              badge = {
                if (urgentReminderCount > 0) {
                  Badge { Text(urgentReminderCount.toString()) }
                }
              }
            ) {
              Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = "Payment reminders",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (showQuickAddButton && activeBusiness != null) {
          Button(
            onClick = onQuickAddTransactionClick,
            modifier = Modifier.height(48.dp).testTag("header_add_entry_button"),
            shape = MaterialTheme.shapes.medium,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Entry", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
  }
}

@Composable
fun KpiMetricCard(
  title: String,
  amountText: String,
  subtitle: String? = null,
  icon: ImageVector,
  accentColor: Color,
  containerTint: Color,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) {
  val semantic = LocalCashBookColors.current
  Card(
    modifier =
      modifier.then(
        if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
      ),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, semantic.cardBorder),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Box(
          modifier =
            Modifier.size(28.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(containerTint),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Text(
        text = amountText,
        style =
          MaterialTheme.typography.titleLarge.copy(
            fontFamily = TabularMonoFontFamily,
            fontWeight = FontWeight.Bold,
          ),
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateFilterBar(
  selectedPreset: DateFilterPreset,
  periodLabel: String,
  onSelectPreset: (DateFilterPreset) -> Unit,
  onCustomRangeSelected: (String?, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showRangePicker by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DateFilterPreset.entries.forEach { preset ->
        val selected = preset == selectedPreset
        FilterChip(
          selected = selected,
          onClick = {
            if (preset == DateFilterPreset.CUSTOM) {
              showRangePicker = true
            } else {
              onSelectPreset(preset)
            }
          },
          label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
          leadingIcon =
            if (preset == DateFilterPreset.CUSTOM) {
              {
                Icon(
                  imageVector = Icons.Filled.DateRange,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              }
            } else null,
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          modifier = Modifier.testTag("date_filter_${preset.name.lowercase()}"),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.CalendarMonth,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = "Showing: $periodLabel",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }

  if (showRangePicker) {
    val pickerState = rememberDateRangePickerState()
    DatePickerDialog(
      onDismissRequest = { showRangePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            val startIso = pickerState.selectedStartDateMillis?.let { AccountingFormatters.utcMillisToIso(it) }
            val endIso = pickerState.selectedEndDateMillis?.let { AccountingFormatters.utcMillisToIso(it) }
            onCustomRangeSelected(startIso, endIso)
            showRangePicker = false
          },
          enabled = pickerState.selectedStartDateMillis != null,
        ) {
          Text("Apply Range")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRangePicker = false }) { Text("Cancel") }
      },
    ) {
      DateRangePicker(
        state = pickerState,
        modifier = Modifier.height(420.dp),
        title = {
          Text(
            text = "Select Date Range",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 24.dp, top = 16.dp),
          )
        },
      )
    }
  }
}

@Composable
fun ConfirmationDialog(
  title: String,
  message: String,
  confirmLabel: String = "Delete",
  isDestructive: Boolean = true,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors =
          if (isDestructive) {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            )
          } else {
            ButtonDefaults.buttonColors()
          },
        modifier = Modifier.testTag("confirm_dialog_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun EmptyBusinessOnboardingCard(
  onCreateBusinessClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Business,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(30.dp),
        )
      }
      Text(
        text = "Create Your First Business",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "Add a business profile with its opening cash balance and financial year. You can create unlimited businesses, each with its own isolated cash book and ledgers.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Button(
        onClick = onCreateBusinessClick,
        modifier = Modifier.height(48.dp).testTag("onboarding_create_business_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add New Business")
      }
    }
  }
}

fun shareGeneratedFile(
  context: Context,
  file: File,
  mimeType: String,
  chooserTitle: String,
) {
  val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  val shareIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
}
