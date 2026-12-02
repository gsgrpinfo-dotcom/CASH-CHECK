package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.model.Business
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun BusinessesScreen(
  businesses: List<Business>,
  activeBusinessId: String?,
  defaultBusinessId: String? = null,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  onSelectBusiness: (String) -> Unit,
  onSetDefaultBusiness: (String) -> Unit = {},
  onAddBusinessClick: () -> Unit,
  onEditBusinessClick: (Business) -> Unit,
  onEditOpeningBalanceClick: (Business) -> Unit,
  onDeleteBusiness: (Business) -> Unit,
) {
  val semantic = LocalCashBookColors.current
  var searchQuery by remember { mutableStateOf("") }
  var deletingBusiness by remember { mutableStateOf<Business?>(null) }

  val trimmedSearch = searchQuery.trim()
  val filtered =
    businesses.filter {
      trimmedSearch.isBlank() ||
        it.name.contains(trimmedSearch, ignoreCase = true) ||
        (it.ownerName?.contains(trimmedSearch, ignoreCase = true) == true) ||
        (it.gstin?.contains(trimmedSearch, ignoreCase = true) == true) ||
        (it.address?.contains(trimmedSearch, ignoreCase = true) == true)
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("businesses_screen"),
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
          Text("Business Management", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "${businesses.size} business${if (businesses.size == 1) "" else "es"} • Unlimited profiles supported",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = onAddBusinessClick,
          modifier = Modifier.height(48.dp).testTag("businesses_add_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Add New")
        }
      }
    }

    if (businesses.isNotEmpty()) {
      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search by name, owner, GSTIN or address...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear")
              }
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("businesses_search_input"),
        )
      }
    }

    if (businesses.isEmpty()) {
      item {
        EmptyBusinessOnboardingCard(onCreateBusinessClick = onAddBusinessClick)
      }
    } else if (filtered.isEmpty()) {
      item {
        Text(
          text = "No businesses match \"$searchQuery\".",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(16.dp),
        )
      }
    } else {
      items(filtered, key = { it.id }) { biz ->
        val isActive = biz.id == activeBusinessId
        val isDefault = biz.id == defaultBusinessId
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors =
            CardDefaults.cardColors(
              containerColor =
                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                else MaterialTheme.colorScheme.surface
            ),
          border =
            BorderStroke(
              width = if (isActive) 1.8.dp else 1.dp,
              color = if (isActive) MaterialTheme.colorScheme.primary else semantic.cardBorder,
            ),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = biz.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  if (isActive) {
                    Surface(
                      color = MaterialTheme.colorScheme.primary,
                      shape = MaterialTheme.shapes.extraSmall,
                    ) {
                      Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  if (isDefault) {
                    Surface(
                      color = semantic.cashInContainer,
                      shape = MaterialTheme.shapes.extraSmall,
                    ) {
                      Text(
                        text = "DEFAULT",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onCashInContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                Text(
                  text = "Financial Year: ${biz.financialYear}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!biz.ownerName.isNullOrBlank()) {
                  Text(
                    text = "Owner: ${biz.ownerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (!biz.address.isNullOrBlank()) {
                  Text(
                    text = biz.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val contactMeta = listOfNotNull(
                  biz.mobile?.takeIf { it.isNotBlank() }?.let { "Mob: $it" },
                  biz.email?.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                if (contactMeta.isNotBlank()) {
                  Text(
                    text = contactMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (!biz.gstin.isNullOrBlank()) {
                  Text(
                    text = "GSTIN: ${biz.gstin}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Opening Cash",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = AccountingFormatters.formatCurrency(biz.openingBalancePaise, currency),
                  style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                )
                if (biz.openingBankBalancePaise != 0L) {
                  Text(
                    text = "Bank: ${AccountingFormatters.formatCurrency(biz.openingBankBalancePaise, currency)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = AccountingFormatters.formatIsoDate(biz.openingBalanceDate, dateFormat),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isActive) {
                  Button(
                    onClick = { onSelectBusiness(biz.id) },
                    modifier = Modifier.height(40.dp),
                  ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Switch")
                  }
                } else {
                  OutlinedButton(
                    onClick = { onEditOpeningBalanceClick(biz) },
                    modifier = Modifier.height(40.dp),
                  ) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Opening Bal.")
                  }
                }
                if (!isDefault) {
                  TextButton(onClick = { onSetDefaultBusiness(biz.id) }) {
                    Text("Set Default")
                  }
                }
              }

              Row {
                TextButton(onClick = { onEditBusinessClick(biz) }) {
                  Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Edit")
                }
                TextButton(onClick = { deletingBusiness = biz }) {
                  Icon(Icons.Filled.Delete, contentDescription = null, tint = semantic.cashOut, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Delete", color = semantic.cashOut)
                }
              }
            }
          }
        }
      }
    }
  }

  deletingBusiness?.let { biz ->
    ConfirmationDialog(
      title = "Delete Business?",
      message = "Permanently delete \"${biz.name}\" along with all its isolated ledgers and Cash Book transactions? This cannot be undone.",
      confirmLabel = "Delete Business",
      onConfirm = {
        onDeleteBusiness(biz)
        deletingBusiness = null
      },
      onDismiss = { deletingBusiness = null },
    )
  }
}
