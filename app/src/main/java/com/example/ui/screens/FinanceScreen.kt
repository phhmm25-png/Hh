package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DebtDirection
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.FinanceEntryType
import com.example.data.local.PaymentEntity
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.ui.ActiveOperatorState
import com.example.ui.components.StatusPill
import com.example.ui.components.formatAmount
import com.example.ui.components.formatArabicDate
import java.util.Calendar

private val EXPENSE_CATEGORIES = listOf(
    "صيانة",
    "فلاتر",
    "مواد كيميائية",
    "كهرباء",
    "وقود",
    "أخرى"
)

private enum class DebtFilterOption(val label: String) {
    ALL("الكل"),
    RECEIVABLE("لك"),
    PAYABLE("عليك"),
    UNSETTLED("غير مسدّد"),
    SETTLED("مسدّد")
}

private fun entryMatchesMonthYear(epochMillis: Long, month: Int, year: Int): Boolean {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return (cal.get(Calendar.MONTH) + 1) == month && cal.get(Calendar.YEAR) == year
}

private fun defaultMillisForSelectedMonthYear(month: Int, year: Int): Long {
    val now = Calendar.getInstance()
    val currentMonth = now.get(Calendar.MONTH) + 1
    val currentYear = now.get(Calendar.YEAR)
    if (month == currentMonth && year == currentYear) {
        return now.timeInMillis
    }
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@Composable
fun FinanceScreen(
    financeEntries: List<FinanceEntryEntity>,
    legacyPayments: List<PaymentEntity>,
    subscribers: List<SubscriberEntity>,
    selectedMonth: Int,
    selectedYear: Int,
    settings: StationSettings,
    activeOperator: ActiveOperatorState,
    onSelectMonth: (Int) -> Unit,
    onSelectYear: (Int) -> Unit,
    onSaveEntry: (
        existingId: Long?,
        entryType: FinanceEntryType,
        category: String,
        title: String,
        amount: Double,
        entryDateMillis: Long,
        subscriberId: Long?,
        subscriberNameSnapshot: String,
        debtDirection: DebtDirection,
        isSettled: Boolean,
        notes: String
    ) -> Unit,
    onToggleDebtSettled: (FinanceEntryEntity) -> Unit,
    onDeleteEntry: (FinanceEntryEntity) -> Unit,
    onAddFirstSubscriberClick: () -> Unit,
    onSavePdfClick: () -> Unit,
    onSharePdfClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(FinanceEntryType.REVENUE) }
    var selectedExpenseCategoryFilter by remember { mutableStateOf("الكل") }
    var selectedDebtFilter by remember { mutableStateOf(DebtFilterOption.ALL) }

    var showPdfDialog by remember { mutableStateOf(false) }
    var formDialogState by remember {
        mutableStateOf<FinanceFormState?>(null)
    }
    var pendingDeleteEntry by remember { mutableStateOf<FinanceEntryEntity?>(null) }

    val canEditFinance = activeOperator.isFullManager || activeOperator.canRecordPayments || activeOperator.canManageSubscribers

    // Filter entries & legacy payments to selected month & year
    val monthEntries = remember(financeEntries, selectedMonth, selectedYear) {
        financeEntries.filter { entryMatchesMonthYear(it.entryDateMillis, selectedMonth, selectedYear) }
    }
    val monthLegacyPayments = remember(legacyPayments, selectedMonth, selectedYear) {
        legacyPayments.filter { entryMatchesMonthYear(it.paymentDateEpochMillis, selectedMonth, selectedYear) }
    }

    val monthRevenues = remember(monthEntries) {
        monthEntries.filter { FinanceEntryType.fromRaw(it.entryType) == FinanceEntryType.REVENUE }
    }
    val monthExpenses = remember(monthEntries) {
        monthEntries.filter { FinanceEntryType.fromRaw(it.entryType) == FinanceEntryType.EXPENSE }
    }
    val monthDebts = remember(monthEntries) {
        monthEntries.filter { FinanceEntryType.fromRaw(it.entryType) == FinanceEntryType.DEBT }
    }

    val totalRevenues = remember(monthRevenues, monthLegacyPayments) {
        monthRevenues.sumOf { it.amount } + monthLegacyPayments.sumOf { it.amount }
    }
    val totalExpenses = remember(monthExpenses) {
        monthExpenses.sumOf { it.amount }
    }
    val totalDebtsAll = remember(monthDebts) {
        monthDebts.sumOf { it.amount }
    }
    val totalReceivableUnsettled = remember(monthDebts) {
        monthDebts.filter {
            DebtDirection.fromRaw(it.debtDirection) == DebtDirection.RECEIVABLE && !it.isSettled
        }.sumOf { it.amount }
    }
    val totalPayableUnsettled = remember(monthDebts) {
        monthDebts.filter {
            DebtDirection.fromRaw(it.debtDirection) == DebtDirection.PAYABLE && !it.isSettled
        }.sumOf { it.amount }
    }
    val expectedSubscribersRevenue = remember(subscribers) {
        subscribers.filter { it.active }.sumOf { it.monthlyFee }
    }

    val displayedSummaryTotal = when (activeTab) {
        FinanceEntryType.REVENUE -> totalRevenues
        FinanceEntryType.EXPENSE -> totalExpenses
        FinanceEntryType.DEBT -> totalDebtsAll
    }

    val displayedSummaryLabel = when (activeTab) {
        FinanceEntryType.REVENUE -> "إجمالي الإيرادات"
        FinanceEntryType.EXPENSE -> "إجمالي التكاليف"
        FinanceEntryType.DEBT -> "إجمالي الديون"
    }

    val filteredExpenses = remember(monthExpenses, selectedExpenseCategoryFilter) {
        if (selectedExpenseCategoryFilter == "الكل") monthExpenses
        else monthExpenses.filter { it.category == selectedExpenseCategoryFilter }
    }

    val filteredDebts = remember(monthDebts, selectedDebtFilter) {
        when (selectedDebtFilter) {
            DebtFilterOption.ALL -> monthDebts
            DebtFilterOption.RECEIVABLE -> monthDebts.filter {
                DebtDirection.fromRaw(it.debtDirection) == DebtDirection.RECEIVABLE
            }
            DebtFilterOption.PAYABLE -> monthDebts.filter {
                DebtDirection.fromRaw(it.debtDirection) == DebtDirection.PAYABLE
            }
            DebtFilterOption.UNSETTLED -> monthDebts.filter { !it.isSettled }
            DebtFilterOption.SETTLED -> monthDebts.filter { it.isSettled }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Top 3 Tabs ("الإيرادات"، "التكاليف"، "الديون") + "PDF" button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FinanceEntryType.entries.forEach { tab ->
                                val selected = activeTab == tab
                                val tag = when (tab) {
                                    FinanceEntryType.REVENUE -> "finance_tab_revenue"
                                    FinanceEntryType.EXPENSE -> "finance_tab_expense"
                                    FinanceEntryType.DEBT -> "finance_tab_debt"
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { activeTab = tab }
                                        .testTag(tag),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = if (selected) 2.dp else 0.dp
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tab.arabicLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { showPdfDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("finance_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "تصدير التقرير المالي PDF",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "PDF",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2. Monthly Summary Card + "حتى اليوم" + Month Dropdown + Month Number Strip
            item {
                MonthlyFinanceSummaryCard(
                    title = displayedSummaryLabel,
                    amountText = formatAmount(displayedSummaryTotal, settings.currencyLabel),
                    activeTab = activeTab,
                    selectedMonth = selectedMonth,
                    selectedYear = selectedYear,
                    currencyLabel = settings.currencyLabel,
                    totalRevenues = totalRevenues,
                    totalExpenses = totalExpenses,
                    receivableUnsettled = totalReceivableUnsettled,
                    payableUnsettled = totalPayableUnsettled,
                    expectedSubscribersRevenue = expectedSubscribersRevenue,
                    activeSubscribersCount = subscribers.count { it.active },
                    onSelectMonth = onSelectMonth,
                    onSelectYear = onSelectYear
                )
            }

            // 3. Active Tab Body
            when (activeTab) {
                FinanceEntryType.REVENUE -> {
                    // Action header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "سجل إيرادات شهر $selectedMonth",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${monthRevenues.size + monthLegacyPayments.size} عملية إيراد مسجلة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEditFinance) {
                                Button(
                                    onClick = {
                                        formDialogState = FinanceFormState(
                                            entryType = FinanceEntryType.REVENUE,
                                            existing = null
                                        )
                                    },
                                    modifier = Modifier.testTag("finance_add_revenue_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إضافة إيراد")
                                }
                            }
                        }
                    }

                    if (monthRevenues.isEmpty() && monthLegacyPayments.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.TrendingUp,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "لا توجد إيرادات مسجلة لشهر $selectedMonth",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "اضغط «إضافة إيراد» لتسجيل واردات المحطة أو اشتراكات المشتركين.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(monthRevenues, key = { "rev_${it.id}" }) { entry ->
                            RevenueEntryCard(
                                entry = entry,
                                currencyLabel = settings.currencyLabel,
                                canEdit = canEditFinance,
                                canDelete = activeOperator.canDeleteRecords,
                                onEdit = {
                                    formDialogState = FinanceFormState(
                                        entryType = FinanceEntryType.REVENUE,
                                        existing = entry
                                    )
                                },
                                onDelete = { pendingDeleteEntry = entry }
                            )
                        }
                        items(monthLegacyPayments, key = { "legpay_${it.id}" }) { payment ->
                            LegacyPaymentRevenueCard(
                                payment = payment,
                                currencyLabel = settings.currencyLabel
                            )
                        }
                    }

                    // Subscriber-linked revenue sources section
                    item {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "مصادر الإيرادات المرتبطة بالمشتركين",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (subscribers.isNotEmpty()) {
                                StatusPill(
                                    text = "${subscribers.count { it.active }} نشط",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    if (subscribers.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = "لا يوجد مشتركون بعد",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Text(
                                        text = "لا يوجد مشتركون بعد",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "أضف أول مشترك لربط الاشتراكات الشهرية ومتابعة مصادر الإيرادات تلقائياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = onAddFirstSubscriberClick,
                                        modifier = Modifier.testTag("finance_add_first_subscriber_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("إضافة أول مشترك")
                                    }
                                }
                            }
                        }
                    } else {
                        items(subscribers, key = { "sub_src_${it.id}" }) { sub ->
                            SubscriberRevenueSourceCard(
                                subscriber = sub,
                                currencyLabel = settings.currencyLabel,
                                canRecord = canEditFinance,
                                onQuickRecordRevenue = {
                                    formDialogState = FinanceFormState(
                                        entryType = FinanceEntryType.REVENUE,
                                        existing = null,
                                        prefillSubscriber = sub
                                    )
                                }
                            )
                        }
                    }
                }

                FinanceEntryType.EXPENSE -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تكاليف ومصاريف شهر $selectedMonth",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${filteredExpenses.size} بند مصروف • الإجمالي: ${formatAmount(filteredExpenses.sumOf { it.amount }, settings.currencyLabel)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEditFinance) {
                                Button(
                                    onClick = {
                                        formDialogState = FinanceFormState(
                                            entryType = FinanceEntryType.EXPENSE,
                                            existing = null
                                        )
                                    },
                                    modifier = Modifier.testTag("finance_add_expense_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إضافة تكلفة")
                                }
                            }
                        }
                    }

                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedExpenseCategoryFilter == "الكل",
                                    onClick = { selectedExpenseCategoryFilter = "الكل" },
                                    label = { Text("الكل") }
                                )
                            }
                            items(EXPENSE_CATEGORIES) { cat ->
                                FilterChip(
                                    selected = selectedExpenseCategoryFilter == cat,
                                    onClick = { selectedExpenseCategoryFilter = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }

                    if (filteredExpenses.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.TrendingDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "لا توجد تكاليف مسجلة لشهر $selectedMonth",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "سجّل مصاريف الصيانة، الفلاتر، المواد الكيميائية، الكهرباء أو الوقود.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredExpenses, key = { "exp_${it.id}" }) { entry ->
                            ExpenseEntryCard(
                                entry = entry,
                                currencyLabel = settings.currencyLabel,
                                canEdit = canEditFinance,
                                canDelete = activeOperator.canDeleteRecords,
                                onEdit = {
                                    formDialogState = FinanceFormState(
                                        entryType = FinanceEntryType.EXPENSE,
                                        existing = entry
                                    )
                                },
                                onDelete = { pendingDeleteEntry = entry }
                            )
                        }
                    }
                }

                FinanceEntryType.DEBT -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "سجل الديون لشهر $selectedMonth",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "لك غير مسدّد: ${formatAmount(totalReceivableUnsettled, settings.currencyLabel)} • عليك: ${formatAmount(totalPayableUnsettled, settings.currencyLabel)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEditFinance) {
                                Button(
                                    onClick = {
                                        formDialogState = FinanceFormState(
                                            entryType = FinanceEntryType.DEBT,
                                            existing = null
                                        )
                                    },
                                    modifier = Modifier.testTag("finance_add_debt_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إضافة دين")
                                }
                            }
                        }
                    }

                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(DebtFilterOption.entries) { option ->
                                FilterChip(
                                    selected = selectedDebtFilter == option,
                                    onClick = { selectedDebtFilter = option },
                                    label = { Text(option.label) }
                                )
                            }
                        }
                    }

                    if (filteredDebts.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "لا توجد ديون مطابقة لشهر $selectedMonth",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "أضف الديون (لك أو عليك) وتابع حالة تسديدها مع التاريخ والملاحظات.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredDebts, key = { "debt_${it.id}" }) { entry ->
                            DebtEntryCard(
                                entry = entry,
                                currencyLabel = settings.currencyLabel,
                                canEdit = canEditFinance,
                                canDelete = activeOperator.canDeleteRecords,
                                onToggleSettled = { onToggleDebtSettled(entry) },
                                onEdit = {
                                    formDialogState = FinanceFormState(
                                        entryType = FinanceEntryType.DEBT,
                                        existing = entry
                                    )
                                },
                                onDelete = { pendingDeleteEntry = entry }
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Finance Entry Dialog
    formDialogState?.let { dialogState ->
        FinanceEntryFormDialog(
            state = dialogState,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear,
            currencyLabel = settings.currencyLabel,
            subscribers = subscribers,
            onDismiss = { formDialogState = null },
            onSave = { existingId, type, category, title, amount, dateMillis, subId, subName, direction, settled, notes ->
                onSaveEntry(
                    existingId,
                    type,
                    category,
                    title,
                    amount,
                    dateMillis,
                    subId,
                    subName,
                    direction,
                    settled,
                    notes
                )
                formDialogState = null
            }
        )
    }

    // Monthly PDF Export Options Dialog
    if (showPdfDialog) {
        AlertDialog(
            onDismissRequest = { showPdfDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "تصدير التقرير المالي (PDF)",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "التقرير يشمل الإيرادات والتكاليف والديون ومصادر المشتركين لشهر $selectedMonth لسنة $selectedYear.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "• الإيرادات: ${formatAmount(totalRevenues, settings.currencyLabel)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "• التكاليف: ${formatAmount(totalExpenses, settings.currencyLabel)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "• الصافي: ${formatAmount(totalRevenues - totalExpenses, settings.currencyLabel)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "• الديون: ${formatAmount(totalDebtsAll, settings.currencyLabel)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Button(
                        onClick = {
                            showPdfDialog = false
                            onSavePdfClick()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("finance_pdf_save_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("حفظ ملف PDF على الجهاز")
                    }
                    OutlinedButton(
                        onClick = {
                            showPdfDialog = false
                            onSharePdfClick()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("finance_pdf_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("مشاركة التقرير (PDF)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPdfDialog = false }) { Text("إغلاق") }
            }
        )
    }

    // Delete Confirmation Dialog
    pendingDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            title = { Text("تأكيد حذف القيد المالي", fontWeight = FontWeight.Bold) },
            text = {
                Text("هل أنت متأكد من حذف «${entry.title}» (${formatAmount(entry.amount, settings.currencyLabel)})؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(entry)
                        pendingDeleteEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_finance_entry_button")
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun MonthlyFinanceSummaryCard(
    title: String,
    amountText: String,
    activeTab: FinanceEntryType,
    selectedMonth: Int,
    selectedYear: Int,
    currencyLabel: String,
    totalRevenues: Double,
    totalExpenses: Double,
    receivableUnsettled: Double,
    payableUnsettled: Double,
    expectedSubscribersRevenue: Double,
    activeSubscribersCount: Int,
    onSelectMonth: (Int) -> Unit,
    onSelectYear: (Int) -> Unit
) {
    var monthMenuExpanded by remember { mutableStateOf(false) }
    val monthListState = rememberLazyListState()

    LaunchedEffect(selectedMonth) {
        val targetIdx = (selectedMonth - 1).coerceIn(0, 11)
        val scrollIdx = (targetIdx - 3).coerceAtLeast(0)
        monthListState.animateScrollToItem(scrollIdx)
    }

    val cardGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.9f)
        )
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("finance_monthly_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Title + "حتى اليوم" badge | Month Dropdown + Year Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "حتى اليوم",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Month Dropdown ("شهر 12")
                Box {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { monthMenuExpanded = true }
                            .testTag("finance_month_dropdown_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "اختيار الشهر",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "شهر $selectedMonth",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = monthMenuExpanded,
                        onDismissRequest = { monthMenuExpanded = false }
                    ) {
                        // Year selector row inside dropdown
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { onSelectYear(selectedYear - 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "السنة السابقة")
                            }
                            Text(
                                text = "سنة $selectedYear",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { onSelectYear(selectedYear + 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "السنة التالية")
                            }
                        }
                        HorizontalDivider()
                        (1..12).forEach { m ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "شهر $m",
                                        fontWeight = if (m == selectedMonth) FontWeight.Bold else FontWeight.Normal,
                                        color = if (m == selectedMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSelectMonth(m)
                                    monthMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Main Amount in IQD ("د.ع")
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = amountText,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("finance_summary_total_amount")
                    )
                    val subSummary = when (activeTab) {
                        FinanceEntryType.REVENUE -> {
                            val net = totalRevenues - totalExpenses
                            val subsNote = if (activeSubscribersCount > 0) {
                                " • اشتراكات النشطين ($activeSubscribersCount): ${formatAmount(expectedSubscribersRevenue, currencyLabel)}"
                            } else ""
                            "صافي الشهر: ${formatAmount(net, currencyLabel)}$subsNote"
                        }
                        FinanceEntryType.EXPENSE ->
                            "المتبقي من الإيرادات: ${formatAmount(totalRevenues - totalExpenses, currencyLabel)}"
                        FinanceEntryType.DEBT ->
                            "لك غير مسدّد: ${formatAmount(receivableUnsettled, currencyLabel)} • عليك: ${formatAmount(payableUnsettled, currencyLabel)}"
                    }
                    Text(
                        text = subSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Year small chip + Quick Month Number Strip (1..12, shows 7 8 9 10 11 12 at end)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "التنقل السريع للأشهر ($selectedYear):",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectYear(selectedYear - 1) }
                        ) {
                            Text(
                                text = "−",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "$selectedYear",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectYear(selectedYear + 1) }
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                LazyRow(
                    state = monthListState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_month_strip")
                ) {
                    items((1..12).toList(), key = { it }) { m ->
                        val isSelected = m == selectedMonth
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.14f),
                            contentColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                            border = if (isSelected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .width(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectMonth(m) }
                                .testTag("finance_month_pill_$m")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$m",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevenueEntryCard(
    entry: FinanceEntryEntity,
    currencyLabel: String,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrendingUp,
                    contentDescription = "إيراد",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatArabicDate(entry.entryDateMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.subscriberNameSnapshot.isNotBlank()) {
                        StatusPill(
                            text = entry.subscriberNameSnapshot,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = formatAmount(entry.amount, currencyLabel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Row {
                    if (canEdit) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "تعديل الإيراد",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "حذف الإيراد",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyPaymentRevenueCard(
    payment: PaymentEntity,
    currencyLabel: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = "دفعة مشترك",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "دفعة مشترك #${payment.tankNumberSnapshot} — ${payment.subscriberNameSnapshot}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${formatArabicDate(payment.paymentDateEpochMillis)} • ${payment.paymentMethod}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatAmount(payment.amount, currencyLabel),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun SubscriberRevenueSourceCard(
    subscriber: SubscriberEntity,
    currencyLabel: String,
    canRecord: Boolean,
    onQuickRecordRevenue: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (subscriber.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (subscriber.active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "#${subscriber.tankNumber}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = subscriber.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "الاشتراك: ${formatAmount(subscriber.monthlyFee, currencyLabel)} • كل ${subscriber.supplyIntervalDays} يوم",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canRecord) {
                OutlinedButton(
                    onClick = onQuickRecordRevenue,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("finance_quick_rev_sub_${subscriber.id}")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تسجيل إيراد", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ExpenseEntryCard(
    entry: FinanceEntryEntity,
    currencyLabel: String,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrendingDown,
                    contentDescription = "تكلفة",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = entry.category.ifBlank { "أخرى" },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = formatArabicDate(entry.entryDateMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = formatAmount(entry.amount, currencyLabel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.error
                )
                Row {
                    if (canEdit) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "تعديل التكلفة",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "حذف التكلفة",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtEntryCard(
    entry: FinanceEntryEntity,
    currencyLabel: String,
    canEdit: Boolean,
    canDelete: Boolean,
    onToggleSettled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val direction = DebtDirection.fromRaw(entry.debtDirection)
    val isReceivable = direction == DebtDirection.RECEIVABLE
    val dirContainer = if (isReceivable) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
    val dirContent = if (isReceivable) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (entry.isSettled) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            else if (isReceivable) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        text = direction.arabicLabel,
                        containerColor = dirContainer,
                        contentColor = dirContent
                    )
                    StatusPill(
                        text = if (entry.isSettled) "مسدّد" else "غير مسدّد",
                        containerColor = if (entry.isSettled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (entry.isSettled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = formatAmount(entry.amount, currencyLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (entry.isSettled) MaterialTheme.colorScheme.onSurfaceVariant else if (isReceivable) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
            }

            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التاريخ: ${formatArabicDate(entry.entryDateMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.notes.isNotBlank()) {
                        Text(
                            text = entry.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canEdit) {
                        OutlinedButton(
                            onClick = onToggleSettled,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("finance_toggle_debt_${entry.id}")
                        ) {
                            Icon(
                                imageVector = if (entry.isSettled) Icons.Rounded.HourglassBottom else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (entry.isSettled) "إلغاء التسديد" else "تم التسديد",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = "تعديل الدين",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "حذف الدين",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class FinanceFormState(
    val entryType: FinanceEntryType,
    val existing: FinanceEntryEntity?,
    val prefillSubscriber: SubscriberEntity? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceEntryFormDialog(
    state: FinanceFormState,
    selectedMonth: Int,
    selectedYear: Int,
    currencyLabel: String,
    subscribers: List<SubscriberEntity>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        entryType: FinanceEntryType,
        category: String,
        title: String,
        amount: Double,
        entryDateMillis: Long,
        subscriberId: Long?,
        subscriberNameSnapshot: String,
        debtDirection: DebtDirection,
        isSettled: Boolean,
        notes: String
    ) -> Unit
) {
    val existing = state.existing
    val prefillSub = state.prefillSubscriber
    val type = state.entryType

    var category by remember {
        mutableStateOf(
            existing?.category?.takeIf { it.isNotBlank() }
                ?: if (type == FinanceEntryType.EXPENSE) EXPENSE_CATEGORIES.first() else ""
        )
    }
    var title by remember {
        mutableStateOf(
            when {
                existing != null -> existing.title
                prefillSub != null -> "اشتراك خزان #${prefillSub.tankNumber} (${prefillSub.fullName})"
                else -> ""
            }
        )
    }
    var amountStr by remember {
        mutableStateOf(
            when {
                existing != null -> if (existing.amount % 1.0 == 0.0) existing.amount.toInt().toString() else existing.amount.toString()
                prefillSub != null && prefillSub.monthlyFee > 0.0 ->
                    if (prefillSub.monthlyFee % 1.0 == 0.0) prefillSub.monthlyFee.toInt().toString() else prefillSub.monthlyFee.toString()
                else -> ""
            }
        )
    }
    var selectedSubscriberId by remember {
        mutableStateOf(existing?.subscriberId ?: prefillSub?.id)
    }
    var selectedSubscriberName by remember {
        mutableStateOf(existing?.subscriberNameSnapshot ?: prefillSub?.fullName ?: "")
    }
    var debtDirection by remember {
        mutableStateOf(existing?.let { DebtDirection.fromRaw(it.debtDirection) } ?: DebtDirection.RECEIVABLE)
    }
    var isSettled by remember {
        mutableStateOf(existing?.isSettled ?: false)
    }
    var entryDateMillis by remember {
        mutableStateOf(
            existing?.entryDateMillis ?: defaultMillisForSelectedMonthYear(selectedMonth, selectedYear)
        )
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val dialogTitle = when (type) {
        FinanceEntryType.REVENUE -> if (existing == null) "إضافة إيراد جديد" else "تعديل الإيراد"
        FinanceEntryType.EXPENSE -> if (existing == null) "إضافة تكلفة / مصروف" else "تعديل التكلفة"
        FinanceEntryType.DEBT -> if (existing == null) "إضافة دين جديد" else "تعديل بيانات الدين"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (type) {
                    FinanceEntryType.REVENUE -> {
                        if (subscribers.isNotEmpty()) {
                            Text(
                                text = "ربط بمشترك (اختياري):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedSubscriberId == null,
                                        onClick = {
                                            selectedSubscriberId = null
                                            selectedSubscriberName = ""
                                        },
                                        label = { Text("إيراد عام") }
                                    )
                                }
                                items(subscribers, key = { it.id }) { sub ->
                                    FilterChip(
                                        selected = selectedSubscriberId == sub.id,
                                        onClick = {
                                            selectedSubscriberId = sub.id
                                            selectedSubscriberName = sub.fullName
                                            if (title.isBlank()) {
                                                title = "اشتراك خزان #${sub.tankNumber} (${sub.fullName})"
                                            }
                                            if (amountStr.isBlank() && sub.monthlyFee > 0.0) {
                                                amountStr = if (sub.monthlyFee % 1.0 == 0.0) {
                                                    sub.monthlyFee.toInt().toString()
                                                } else {
                                                    sub.monthlyFee.toString()
                                                }
                                            }
                                        },
                                        label = { Text("#${sub.tankNumber} ${sub.fullName}") }
                                    )
                                }
                            }
                        }
                    }

                    FinanceEntryType.EXPENSE -> {
                        Text(
                            text = "فئة التكلفة:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(EXPENSE_CATEGORIES) { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }

                    FinanceEntryType.DEBT -> {
                        Text(
                            text = "نوع الدين:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DebtDirection.entries.forEach { dir ->
                                FilterChip(
                                    selected = debtDirection == dir,
                                    onClick = { debtDirection = dir },
                                    label = {
                                        Text(
                                            text = if (dir == DebtDirection.RECEIVABLE) "لك (مبلغ تطلبه)" else "عليك (مبلغ مطلوب منك)"
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            when (type) {
                                FinanceEntryType.REVENUE -> "بيان الإيراد أو المصدر *"
                                FinanceEntryType.EXPENSE -> "بيان التكلفة *"
                                FinanceEntryType.DEBT -> "اسم الشخص أو الجهة *"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_form_title_input")
                )

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("المبلغ ($currencyLabel) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_form_amount_input")
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_form_date_button")
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("التاريخ: ${formatArabicDate(entryDateMillis)}")
                }

                if (type == FinanceEntryType.DEBT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "حالة التسديد (تم الاستلام / الدفع)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = isSettled,
                            onCheckedChange = { isSettled = it },
                            modifier = Modifier.testTag("finance_form_settled_switch")
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_form_notes_input")
                )

                AnimatedVisibility(visible = errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val parsedAmount = amountStr.toDoubleOrNull()
                    when {
                        cleanTitle.isBlank() -> errorMsg = "يرجى إدخال البيان أو الاسم"
                        parsedAmount == null || parsedAmount <= 0.0 -> errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        else -> onSave(
                            existing?.id,
                            type,
                            if (type == FinanceEntryType.EXPENSE) category.ifBlank { "أخرى" } else "",
                            cleanTitle,
                            parsedAmount,
                            entryDateMillis,
                            selectedSubscriberId,
                            selectedSubscriberName,
                            debtDirection,
                            isSettled,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("finance_form_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = entryDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { chosenUtcMillis ->
                        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = chosenUtcMillis
                        }
                        val localCal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            set(Calendar.HOUR_OF_DAY, 12)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        entryDateMillis = localCal.timeInMillis
                    }
                    showDatePicker = false
                }) {
                    Text("اختيار")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
