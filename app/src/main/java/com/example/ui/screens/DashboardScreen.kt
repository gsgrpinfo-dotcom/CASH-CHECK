package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AccountingFormatters
import com.example.domain.DateRangeBounds
import com.example.model.Business
import com.example.model.CashTransaction
import com.example.model.CurrencyOption
import com.example.model.DashboardSummary
import com.example.model.DateFilterPreset
import com.example.model.DateFormatOption
import com.example.model.SettlementType
import com.example.model.TransactionType
import com.example.model.VoucherType
import com.example.ui.UiState
import com.example.ui.components.DateFilterBar
import com.example.ui.components.EmptyBusinessOnboardingCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.theme.LocalCashBookColors
import com.example.ui.theme.TabularMonoFontFamily

@Composable
fun DashboardScreen(
  businessesState: UiState<List<Business>>,
  activeBusiness: Business?,
  summary: DashboardSummary?,
  transactionsState: UiState<List<CashTransaction>>,
  urgentReminderCount: Int,
  datePreset: DateFilterPreset = DateFilterPreset.ALL_TIME,
  dateBounds: DateRangeBounds = DateRangeBounds(null, null, "All Time"),
  dateFormat: DateFormatOption,
  currency: CurrencyOption,
  onSelectDatePreset: (DateFilterPreset) -> Unit = {},
  onCustomDateRange: (String?, String?) -> Unit = { _, _ -> },
  onCreateBusinessClick: () -> Unit,
  onEditOpeningBalanceClick: (Business) -> Unit,
  onQuickCashInClick: () -> Unit,
  onQuickCashOutClick: () -> Unit,
  onQuickVoucherClick: (VoucherType) -> Unit,
  onQuickSettlementClick: (SettlementType) -> Unit,
  onOpenBankBookClick: () -> Unit = {},
  onOpenDebtorsClick: () -> Unit,
  onOpenCreditorsClick: () -> Unit,
  onOpenTradingTabClick: () -> Unit,
  onOpenRemindersClick: () -> Unit,
  onViewCashBookClick: () -> Unit,
  onTransactionClick: (CashTransaction) -> Unit,
) {
  val semantic = LocalCashBookColors.current

  when (businessesState) {
    is UiState.Loading -> {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }
    is UiState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
          text = businessesState.message,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodyLarge,
        )
      }
      return
    }
    is UiState.Success -> {
      if (businessesState.data.isEmpty() || activeBusiness == null) {
        Box(
          modifier = Modifier.fillMaxSize().padding(20.dp),
          contentAlignment = Alignment.Center,
        ) {
          EmptyBusinessOnboardingCard(onCreateBusinessClick = onCreateBusinessClick)
        }
        return
      }
    }
  }

  val recentTxns =
    ((transactionsState as? UiState.Success)?.data ?: emptyList())
      .sortedWith(compareByDescending<CashTransaction> { it.dateIso }.thenByDescending { it.sequenceOrder })
      .take(8)

  val dash =
    summary
      ?: DashboardSummary(
        openingBalancePaise = activeBusiness.openingBalancePaise,
        openingBankBalancePaise = activeBusiness.openingBankBalancePaise,
        totalCashInPaise = 0L,
        totalCashOutPaise = 0L,
        closingBalancePaise = activeBusiness.openingBalancePaise,
        cashHandBalancePaise = activeBusiness.openingBalancePaise,
        bankBalancePaise = activeBusiness.openingBankBalancePaise,
        todayCashInPaise = 0L,
        todayCashOutPaise = 0L,
        todayClosingBalancePaise = activeBusiness.openingBalancePaise,
        totalTransactionCount = 0,
      )

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("dashboard_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Urgent Overdue / Due Today Reminder Alert
    if (urgentReminderCount > 0 || dash.totalOverdueAmountPaise > 0L) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().clickable { onOpenRemindersClick() },
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = semantic.cashOutContainer.copy(alpha = 0.7f)),
          border = BorderStroke(1.dp, semantic.cashOut.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.NotificationsActive,
              contentDescription = null,
              tint = semantic.cashOut,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (urgentReminderCount > 0) "$urgentReminderCount payment reminder(s) overdue or due today"
                  else "Overdue invoices / bills pending",
                style = MaterialTheme.typography.titleSmall,
                color = semantic.onCashOutContainer,
              )
              if (dash.totalOverdueAmountPaise > 0L) {
                Text(
                  text = "Overdue: ${AccountingFormatters.formatCurrency(dash.totalOverdueAmountPaise, currency)} • Tap to review",
                  style = MaterialTheme.typography.bodySmall,
                  color = semantic.onCashOutContainer,
                )
              }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = semantic.cashOut)
          }
        }
      }
    }

    // Quick Cash In / Cash Out Entry Buttons
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Button(
            onClick = onQuickCashInClick,
            modifier = Modifier.weight(1f).height(50.dp).testTag("dashboard_cash_in_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = semantic.cashIn),
          ) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cash In", style = MaterialTheme.typography.labelLarge)
          }
          Button(
            onClick = onQuickCashOutClick,
            modifier = Modifier.weight(1f).height(50.dp).testTag("dashboard_cash_out_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = semantic.cashOut),
          ) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cash Out", style = MaterialTheme.typography.labelLarge)
          }
        }

        // Quick Module Shortcuts Row
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AssistChip(
            onClick = { onQuickVoucherClick(VoucherType.SALE) },
            leadingIcon = { Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("+ Sale") },
            modifier = Modifier.testTag("quick_sale_chip"),
          )
          AssistChip(
            onClick = { onQuickVoucherClick(VoucherType.PURCHASE) },
            leadingIcon = { Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("+ Purchase") },
            modifier = Modifier.testTag("quick_purchase_chip"),
          )
          AssistChip(
            onClick = { onQuickVoucherClick(VoucherType.EXPENSE) },
            leadingIcon = { Icon(Icons.Filled.Receipt, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("+ Expense") },
            modifier = Modifier.testTag("quick_expense_chip"),
          )
          AssistChip(
            onClick = { onQuickSettlementClick(SettlementType.RECEIPT) },
            leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("+ Receipt") },
            modifier = Modifier.testTag("quick_receipt_chip"),
          )
          AssistChip(
            onClick = { onQuickSettlementClick(SettlementType.PAYMENT) },
            leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("+ Payment") },
            modifier = Modifier.testTag("quick_payment_chip"),
          )
          AssistChip(
            onClick = onOpenBankBookClick,
            leadingIcon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("+ Bank") },
            modifier = Modifier.testTag("quick_bank_chip"),
          )
          AssistChip(
            onClick = onOpenRemindersClick,
            leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Reminders") },
          )
        }
      }
    }

    // Dashboard Period Date Filter
    item {
      DateFilterBar(
        selectedPreset = datePreset,
        periodLabel = dateBounds.displayLabel,
        onSelectPreset = onSelectDatePreset,
        onCustomRangeSelected = onCustomDateRange,
      )
    }

    // 4 Core Cash Summary KPI Cards
    item {
      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 700.dp
        val openingStr = AccountingFormatters.formatCurrency(dash.openingBalancePaise, currency)
        val cashInStr = AccountingFormatters.formatCurrency(dash.totalCashInPaise, currency)
        val cashOutStr = AccountingFormatters.formatCurrency(dash.totalCashOutPaise, currency)
        val closingStr = AccountingFormatters.formatCurrency(dash.closingBalancePaise, currency)
        val openingDateStr =
          AccountingFormatters.formatIsoDate(activeBusiness.openingBalanceDate, dateFormat)

        if (isWide) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            KpiMetricCard(
              title = "Opening Cash",
              amountText = openingStr,
              subtitle = "As of $openingDateStr • Tap to edit",
              icon = Icons.Filled.AccountBalance,
              accentColor = MaterialTheme.colorScheme.onSurface,
              containerTint = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.weight(1f).testTag("kpi_opening_balance"),
              onClick = { onEditOpeningBalanceClick(activeBusiness) },
            )
            KpiMetricCard(
              title = "Total Cash In",
              amountText = cashInStr,
              subtitle = "Cash & Bank receipts",
              icon = Icons.Filled.ArrowDownward,
              accentColor = semantic.cashIn,
              containerTint = semantic.cashInContainer,
              modifier = Modifier.weight(1f).testTag("kpi_total_cash_in"),
            )
            KpiMetricCard(
              title = "Total Cash Out",
              amountText = cashOutStr,
              subtitle = "Cash & Bank payments",
              icon = Icons.Filled.ArrowUpward,
              accentColor = semantic.cashOut,
              containerTint = semantic.cashOutContainer,
              modifier = Modifier.weight(1f).testTag("kpi_total_cash_out"),
            )
            KpiMetricCard(
              title = "Closing Balance",
              amountText = closingStr,
              subtitle = "Opening + In - Out",
              icon = Icons.Filled.AccountBalanceWallet,
              accentColor = MaterialTheme.colorScheme.primary,
              containerTint = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.weight(1f).testTag("kpi_closing_balance"),
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              KpiMetricCard(
                title = "Opening Cash",
                amountText = openingStr,
                subtitle = "$openingDateStr • Edit",
                icon = Icons.Filled.AccountBalance,
                accentColor = MaterialTheme.colorScheme.onSurface,
                containerTint = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f).testTag("kpi_opening_balance"),
                onClick = { onEditOpeningBalanceClick(activeBusiness) },
              )
              KpiMetricCard(
                title = "Closing Balance",
                amountText = closingStr,
                subtitle = "Net Cash + Flow",
                icon = Icons.Filled.AccountBalanceWallet,
                accentColor = MaterialTheme.colorScheme.primary,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f).testTag("kpi_closing_balance"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              KpiMetricCard(
                title = "Total Cash In",
                amountText = cashInStr,
                subtitle = "All receipts",
                icon = Icons.Filled.ArrowDownward,
                accentColor = semantic.cashIn,
                containerTint = semantic.cashInContainer,
                modifier = Modifier.weight(1f).testTag("kpi_total_cash_in"),
              )
              KpiMetricCard(
                title = "Total Cash Out",
                amountText = cashOutStr,
                subtitle = "All payments",
                icon = Icons.Filled.ArrowUpward,
                accentColor = semantic.cashOut,
                containerTint = semantic.cashOutContainer,
                modifier = Modifier.weight(1f).testTag("kpi_total_cash_out"),
              )
            }
          }
        }
      }
    }

    // 12 Extended Business Accounting KPIs
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Business Financial Position & Trading",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          KpiMetricCard(
            title = "Cash in Hand",
            amountText = AccountingFormatters.formatCurrency(dash.cashHandBalancePaise, currency),
            subtitle = "Physical cash",
            icon = Icons.Filled.AccountBalanceWallet,
            accentColor = MaterialTheme.colorScheme.primary,
            containerTint = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.weight(1f).testTag("kpi_cash_hand"),
            onClick = onViewCashBookClick,
          )
          KpiMetricCard(
            title = "Bank Balance",
            amountText = AccountingFormatters.formatCurrency(dash.bankBalancePaise, currency),
            subtitle = "Open: ${AccountingFormatters.formatCurrency(dash.openingBankBalancePaise, currency)} • Bank Book",
            icon = Icons.Filled.AccountBalance,
            accentColor = MaterialTheme.colorScheme.primary,
            containerTint = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.weight(1f).testTag("kpi_bank_balance"),
            onClick = onOpenBankBookClick,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          KpiMetricCard(
            title = "Sundry Debtors",
            amountText = AccountingFormatters.formatCurrency(dash.totalSundryDebtorsPaise, currency),
            subtitle = "Customer balance",
            icon = Icons.Filled.People,
            accentColor = semantic.cashIn,
            containerTint = semantic.cashInContainer,
            modifier = Modifier.weight(1f).testTag("kpi_sundry_debtors"),
            onClick = onOpenDebtorsClick,
          )
          KpiMetricCard(
            title = "Sundry Creditors",
            amountText = AccountingFormatters.formatCurrency(dash.totalSundryCreditorsPaise, currency),
            subtitle = "Supplier balance",
            icon = Icons.Filled.Storefront,
            accentColor = semantic.cashOut,
            containerTint = semantic.cashOutContainer,
            modifier = Modifier.weight(1f).testTag("kpi_sundry_creditors"),
            onClick = onOpenCreditorsClick,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          KpiMetricCard(
            title = "Outstanding Receivables",
            amountText = AccountingFormatters.formatCurrency(dash.totalOutstandingReceivablesPaise, currency),
            subtitle = "Pending collection",
            icon = Icons.Filled.ArrowDownward,
            accentColor = semantic.cashIn,
            containerTint = semantic.cashInContainer,
            modifier = Modifier.weight(1f).testTag("kpi_outstanding_receivables"),
            onClick = onOpenDebtorsClick,
          )
          KpiMetricCard(
            title = "Outstanding Payables",
            amountText = AccountingFormatters.formatCurrency(dash.totalOutstandingPayablesPaise, currency),
            subtitle = "Bills & expense dues",
            icon = Icons.Filled.ArrowUpward,
            accentColor = semantic.cashOut,
            containerTint = semantic.cashOutContainer,
            modifier = Modifier.weight(1f).testTag("kpi_outstanding_payables"),
            onClick = onOpenCreditorsClick,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          KpiMetricCard(
            title = "Total Sales",
            amountText = AccountingFormatters.formatCurrency(dash.totalSalesPaise, currency),
            subtitle = "All services & goods",
            icon = Icons.Filled.PointOfSale,
            accentColor = semantic.cashIn,
            containerTint = semantic.cashInContainer,
            modifier = Modifier.weight(1f).testTag("kpi_total_sales"),
            onClick = onOpenTradingTabClick,
          )
          KpiMetricCard(
            title = "Total Purchases",
            amountText = AccountingFormatters.formatCurrency(dash.totalPurchasesPaise, currency),
            subtitle = "Cash & credit bills",
            icon = Icons.Filled.ShoppingBag,
            accentColor = MaterialTheme.colorScheme.onSurface,
            containerTint = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f).testTag("kpi_total_purchases"),
            onClick = onOpenTradingTabClick,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          KpiMetricCard(
            title = "Total Expenses",
            amountText = AccountingFormatters.formatCurrency(dash.totalExpensesPaise, currency),
            subtitle = "Rent, bills, salaries...",
            icon = Icons.Filled.Receipt,
            accentColor = semantic.cashOut,
            containerTint = semantic.cashOutContainer,
            modifier = Modifier.weight(1f).testTag("kpi_total_expenses"),
            onClick = onOpenTradingTabClick,
          )
          KpiMetricCard(
            title = "Overdue Amounts",
            amountText = AccountingFormatters.formatCurrency(dash.totalOverdueAmountPaise, currency),
            subtitle = "Past due date",
            icon = Icons.Filled.Warning,
            accentColor = if (dash.totalOverdueAmountPaise > 0L) semantic.cashOut else MaterialTheme.colorScheme.onSurface,
            containerTint = if (dash.totalOverdueAmountPaise > 0L) semantic.cashOutContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f).testTag("kpi_overdue_amounts"),
            onClick = onOpenRemindersClick,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          KpiMetricCard(
            title = "Upcoming Receipts",
            amountText = AccountingFormatters.formatCurrency(dash.upcomingReceiptsPaise, currency),
            subtitle = "Not yet overdue",
            icon = Icons.Filled.Schedule,
            accentColor = semantic.cashIn,
            containerTint = semantic.cashInContainer,
            modifier = Modifier.weight(1f).testTag("kpi_upcoming_receipts"),
            onClick = onOpenRemindersClick,
          )
          KpiMetricCard(
            title = "Upcoming Payments",
            amountText = AccountingFormatters.formatCurrency(dash.upcomingPaymentsPaise, currency),
            subtitle = "Scheduled payables",
            icon = Icons.Filled.Schedule,
            accentColor = semantic.cashOut,
            containerTint = semantic.cashOutContainer,
            modifier = Modifier.weight(1f).testTag("kpi_upcoming_payments"),
            onClick = onOpenRemindersClick,
          )
        }
      }
    }

    // Today's Summary & Transaction Count Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Filled.Today,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "Today's Cash Summary",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "${dash.totalTransactionCount} total entries",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            TodayStatItem(
              label = "Today's Cash In",
              value = AccountingFormatters.formatCurrency(dash.todayCashInPaise, currency),
              valueColor = semantic.cashIn,
              modifier = Modifier.weight(1f),
            )
            TodayStatItem(
              label = "Today's Cash Out",
              value = AccountingFormatters.formatCurrency(dash.todayCashOutPaise, currency),
              valueColor = semantic.cashOut,
              modifier = Modifier.weight(1f),
            )
            TodayStatItem(
              label = "Today's Closing",
              value = AccountingFormatters.formatCurrency(dash.todayClosingBalancePaise, currency),
              valueColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
          }

          OutlinedButton(
            onClick = { onEditOpeningBalanceClick(activeBusiness) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              "Edit Opening Balances (Cash ${AccountingFormatters.formatCurrency(activeBusiness.openingBalancePaise, currency)} | Bank ${AccountingFormatters.formatCurrency(activeBusiness.openingBankBalancePaise, currency)})",
              style = MaterialTheme.typography.labelMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Recent Transactions Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Recent Cash & Bank Entries",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(onClick = onViewCashBookClick) {
          Text("Full Cash Book")
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    if (recentTxns.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.AutoMirrored.Filled.ReceiptLong,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "No cash transactions recorded for ${activeBusiness.name}",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "Tap Cash In, Cash Out, or Sale/Purchase/Expense shortcuts above.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(recentTxns, key = { it.id }) { txn ->
        val isCashIn = txn.transactionType == TransactionType.CASH_IN
        Card(
          modifier = Modifier.fillMaxWidth().clickable { onTransactionClick(txn) },
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (isCashIn) semantic.cashInContainer else semantic.cashOutContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (isCashIn) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                contentDescription = txn.transactionType.label,
                tint = if (isCashIn) semantic.cashIn else semantic.cashOut,
                modifier = Modifier.size(18.dp),
              )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = txn.ledgerName,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = MaterialTheme.shapes.extraSmall,
                ) {
                  Text(
                    text = txn.resolvedPaymentMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                  )
                }
              }
              val desc = buildString {
                append(AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat))
                if (!txn.narration.isNullOrBlank()) {
                  append(" • ")
                  append(txn.narration)
                }
              }
              Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Text(
              text =
                AccountingFormatters.formatCurrency(
                  paise = if (isCashIn) txn.amountPaise else -txn.amountPaise,
                  currency = currency,
                  showPositiveSign = true,
                ),
              style =
                MaterialTheme.typography.titleSmall.copy(
                  fontFamily = TabularMonoFontFamily,
                  fontWeight = FontWeight.Bold,
                ),
              color = if (isCashIn) semantic.cashIn else semantic.cashOut,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TodayStatItem(
  label: String,
  value: String,
  valueColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = value,
      style =
        MaterialTheme.typography.titleSmall.copy(
          fontFamily = TabularMonoFontFamily,
          fontWeight = FontWeight.Bold,
        ),
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
