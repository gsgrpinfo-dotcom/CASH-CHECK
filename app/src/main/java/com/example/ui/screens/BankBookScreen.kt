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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.model.BankAccount
import com.example.model.BankBookReport
import com.example.model.BankTransferType
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.DateFilterBar
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun BankBookScreen(
  activeBusiness: Business?,
  report: BankBookReport?,
  bankAccounts: List<BankAccount>,
  selectedBankAccountId: String?,
  datePreset: DateFilterPreset,
  dateBounds: DateRangeBounds,
  searchQuery: String,
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  onSelectBankAccount: (String?) -> Unit,
  onSelectDatePreset: (DateFilterPreset) -> Unit,
  onCustomDateRange: (String?, String?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onAddBankAccountClick: () -> Unit,
  onEditBankAccountClick: (BankAccount) -> Unit,
  onDeleteBankAccount: (BankAccount) -> Unit,
  onNewBankTransferClick: (BankTransferType) -> Unit,
  onDeleteTransaction: (CashTransaction) -> Unit,
  onExportBankBookExcel: () -> Unit,
  onExportBankBookPdf: () -> Unit,
  onCreateBusinessClick: () -> Unit,
) {
  val semantic = LocalCashBookColors.current
  if (activeBusiness == null || report == null) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
      EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
    }
    return
  }

  var deletingAccount by remember { mutableStateOf<BankAccount?>(null) }
  var deletingTransaction by remember { mutableStateOf<CashTransaction?>(null) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("bank_book_screen"),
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
          Text("Bank Book & Accounts", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "${bankAccounts.size} account(s) • Deposits, Withdrawals & Contra",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onAddBankAccountClick,
            modifier = Modifier.height(48.dp).testTag("add_bank_account_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Account")
          }
          Button(
            onClick = { onNewBankTransferClick(BankTransferType.BANK_DEPOSIT) },
            modifier = Modifier.height(48.dp).testTag("add_bank_entry_button"),
          ) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Transfer")
          }
        }
      }
    }

    // Quick Contra / Bank Operation Buttons
    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(onClick = { onNewBankTransferClick(BankTransferType.BANK_DEPOSIT) }) {
          Text("+ Deposit")
        }
        OutlinedButton(onClick = { onNewBankTransferClick(BankTransferType.BANK_WITHDRAWAL) }) {
          Text("- Withdrawal")
        }
        OutlinedButton(onClick = { onNewBankTransferClick(BankTransferType.CASH_TO_BANK) }) {
          Text("Cash -> Bank")
        }
        OutlinedButton(onClick = { onNewBankTransferClick(BankTransferType.BANK_TO_CASH) }) {
          Text("Bank -> Cash")
        }
        OutlinedButton(onClick = { onNewBankTransferClick(BankTransferType.BANK_TO_BANK) }) {
          Text("Bank -> Bank")
        }
      }
    }

    // Account Selector Chips + Manage Selected Account
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = selectedBankAccountId == null,
            onClick = { onSelectBankAccount(null) },
            label = { Text("All Accounts") },
            modifier = Modifier.testTag("bank_filter_all"),
          )
          bankAccounts.forEach { acct ->
            val summary = report.accountSummaries.firstOrNull { it.account.id == acct.id }
            val bal = summary?.closingBalancePaise ?: acct.openingBalancePaise
            FilterChip(
              selected = selectedBankAccountId == acct.id,
              onClick = { onSelectBankAccount(acct.id) },
              label = {
                Text("${acct.accountName} (${AccountingFormatters.formatCurrency(bal, currency)})")
              },
            )
          }
        }

        report.selectedAccount?.let { selected ->
          Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(selected.accountName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val meta = listOfNotNull(selected.bankName, selected.accountNumber).joinToString(" • ")
                if (meta.isNotBlank()) {
                  Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
              Row {
                IconButton(onClick = { onEditBankAccountClick(selected) }) {
                  Icon(Icons.Filled.Edit, contentDescription = "Edit bank account")
                }
                IconButton(onClick = { deletingAccount = selected }) {
                  Icon(Icons.Filled.Delete, contentDescription = "Delete bank account", tint = semantic.cashOut)
                }
              }
            }
          }
        }
      }
    }

    // Date filter + Search
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DateFilterBar(
          selectedPreset = datePreset,
          periodLabel = dateBounds.displayLabel,
          onSelectPreset = onSelectDatePreset,
          onCustomRangeSelected = onCustomDateRange,
        )
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text("Search account, ref no., ledger or narration...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear")
              }
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("bankbook_search_input"),
        )
      }
    }

    // Summary Strip + Export Bar
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, semantic.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BankStatCell("Opening", AccountingFormatters.formatCurrency(report.periodOpeningBalancePaise, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            BankStatCell("Deposits", AccountingFormatters.formatCurrency(report.totalDepositPaise, currency), semantic.cashIn, Modifier.weight(1f))
            BankStatCell("Withdrawals", AccountingFormatters.formatCurrency(report.totalWithdrawalPaise, currency), semantic.cashOut, Modifier.weight(1f))
            BankStatCell("Closing", AccountingFormatters.formatCurrency(report.closingBalancePaise, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExportBankBookExcel, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.TableChart, contentDescription = null, tint = semantic.cashIn, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Bank Book .xlsx")
            }
            OutlinedButton(onClick = onExportBankBookPdf, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Bank Book PDF")
            }
          }
        }
      }
    }

    // Bank Ledger Rows
    if (report.rowsDescending.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text("No bank transactions yet", style = MaterialTheme.typography.titleMedium)
            Text(
              text = if (bankAccounts.isEmpty()) "Tap '+ Account' to add your Bank Account, or record a Bank-mode entry from Cash Book/Trade." else "Use Deposit, Withdrawal, or Contra buttons above to record bank activity.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(report.rowsDescending, key = { it.transaction.id }) { row ->
        val txn = row.transaction
        val isDeposit = row.depositPaise > 0L
        val isWithdrawal = row.withdrawalPaise > 0L
        val displayAmt = when {
          isDeposit -> row.depositPaise
          isWithdrawal -> -row.withdrawalPaise
          else -> txn.amountPaise
        }
        val amtColor = when {
          isDeposit -> semantic.cashIn
          isWithdrawal -> semantic.cashOut
          else -> MaterialTheme.colorScheme.primary
        }

        Card(
          modifier = Modifier.fillMaxWidth(),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = when {
                  isDeposit -> semantic.cashInContainer
                  isWithdrawal -> semantic.cashOutContainer
                  else -> MaterialTheme.colorScheme.primaryContainer
                },
                shape = MaterialTheme.shapes.extraSmall,
              ) {
                Text(
                  text = "${row.directionLabel} • ${AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat)}",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              Text(
                text = AccountingFormatters.formatCurrency(displayAmt, currency, showPositiveSign = isDeposit),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
                color = amtColor,
              )
            }

            Text(txn.ledgerName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text = buildString {
                append(row.accountLabel)
                txn.referenceNumber?.takeIf { it.isNotBlank() }?.let { append(" • Ref: $it") }
                txn.narration?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Bal: ${AccountingFormatters.formatCurrency(row.runningBalancePaise, currency)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.SemiBold),
              )
              IconButton(onClick = { deletingTransaction = txn }) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete entry", tint = semantic.cashOut, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
  }

  deletingAccount?.let { acct ->
    ConfirmationDialog(
      title = "Delete Bank Account?",
      message = "Delete \"${acct.accountName}\"? Accounts referenced by existing transactions cannot be deleted until those entries are removed.",
      onConfirm = {
        onDeleteBankAccount(acct)
        deletingAccount = null
      },
      onDismiss = { deletingAccount = null },
    )
  }

  deletingTransaction?.let { txn ->
    ConfirmationDialog(
      title = "Delete Bank Entry?",
      message = "Delete ${txn.ledgerName} (${AccountingFormatters.formatCurrency(txn.amountPaise, currency)})? Bank and Cash balances will recalculate automatically.",
      onConfirm = {
        onDeleteTransaction(txn)
        deletingTransaction = null
      },
      onDismiss = { deletingTransaction = null },
    )
  }
}

@Composable
private fun BankStatCell(
  label: String,
  amount: String,
  color: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(2.dp))
    Text(
      text = amount,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = TabularMonoFontFamily, fontWeight = FontWeight.Bold),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
