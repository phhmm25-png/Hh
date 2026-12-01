package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentEntity
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.ui.ActiveOperatorState
import com.example.ui.DashboardMetrics
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatAmount
import com.example.ui.components.formatArabicDateTime

@Composable
fun PaymentsScreen(
    payments: List<PaymentEntity>,
    allSubscribers: List<SubscriberEntity>,
    metrics: DashboardMetrics,
    query: String,
    settings: StationSettings,
    activeOperator: ActiveOperatorState,
    onQueryChange: (String) -> Unit,
    onPickSubscriberForPayment: (SubscriberEntity) -> Unit,
    onApplyMonthlyFeeToAll: () -> Unit,
    onDeletePayment: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSubscriberPicker by remember { mutableStateOf(false) }
    var showMonthlyBillingConfirm by remember { mutableStateOf(false) }
    var deleteConfirmPayment by remember { mutableStateOf<PaymentEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (activeOperator.canRecordPayments) {
                FloatingActionButton(
                    onClick = { showSubscriberPicker = true },
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.testTag("add_payment_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "تسجيل دفعة جديدة")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top collection summary + Monthly billing button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("تحصيل الشهر الحالي", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = formatAmount(metrics.collectedThisMonth, settings.currencyLabel),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("إجمالي المستحقات", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = formatAmount(metrics.totalDebtDue, settings.currencyLabel),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (activeOperator.canRecordPayments) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showMonthlyBillingConfirm = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_monthly_fee_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ترحيل اشتراك الشهر للنشطين", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("بحث بالاسم، رقم الخزان، الوصل، طريقة الدفع...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "مسح")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (payments.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Payments,
                        title = "لا توجد دفعات مسجلة",
                        description = "اضغط على زر (+) لاختيار مشترك وتسجيل دفعته، وسيتم تحديث رصيده تلقائياً.",
                        actionLabel = if (allSubscribers.isNotEmpty() && activeOperator.canRecordPayments) "تسجيل دفعة" else null,
                        onAction = if (allSubscribers.isNotEmpty() && activeOperator.canRecordPayments) { { showSubscriberPicker = true } } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(payments, key = { it.id }) { pay ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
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
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#${pay.tankNumberSnapshot}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pay.subscriberNameSnapshot,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pay.paymentMethod} • ${formatArabicDateTime(pay.paymentDateEpochMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (pay.receiptNumber.isNotBlank() || pay.notes.isNotBlank()) {
                                        Text(
                                            text = listOfNotNull(
                                                pay.receiptNumber.takeIf { it.isNotBlank() }?.let { "وصل: $it" },
                                                pay.notes.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatAmount(pay.amount, settings.currencyLabel),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    if (activeOperator.canDeleteRecords) {
                                        IconButton(onClick = { deleteConfirmPayment = pay }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "إلغاء الدفعة",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Subscriber picker dialog for recording payment
    if (showSubscriberPicker) {
        var pickerQuery by remember { mutableStateOf("") }
        val matches = remember(pickerQuery, allSubscribers) {
            val q = pickerQuery.trim()
            if (q.isEmpty()) allSubscribers.take(60)
            else allSubscribers.filter {
                it.tankNumber.toString().contains(q) ||
                    it.fullName.contains(q, ignoreCase = true) ||
                    it.phone.contains(q)
            }.take(60)
        }
        AlertDialog(
            onDismissRequest = { showSubscriberPicker = false },
            title = { Text("اختر المشترك لتسجيل الدفعة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("ابحث برقم الخزان أو الاسم...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (matches.isEmpty()) {
                        Text("لا يوجد مشتركون مطابقون", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(matches, key = { it.id }) { sub ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showSubscriberPicker = false
                                            onPickSubscriberForPayment(sub)
                                        },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${sub.tankNumber} • ${sub.fullName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatAmount(sub.currentBalanceDue, settings.currencyLabel),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (sub.currentBalanceDue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubscriberPicker = false }) { Text("إغلاق") }
            }
        )
    }

    if (showMonthlyBillingConfirm) {
        AlertDialog(
            onDismissRequest = { showMonthlyBillingConfirm = false },
            title = { Text("ترحيل اشتراك الشهر", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم إضافة مبلغ الاشتراك الشهري المحدد لكل مشترك نشط (${metrics.activeSubscribers} مشترك) إلى رصيده المستحق. هل تريد المتابعة؟") },
            confirmButton = {
                Button(onClick = {
                    onApplyMonthlyFeeToAll()
                    showMonthlyBillingConfirm = false
                }) { Text("تأكيد الترحيل") }
            },
            dismissButton = {
                TextButton(onClick = { showMonthlyBillingConfirm = false }) { Text("إلغاء") }
            }
        )
    }

    deleteConfirmPayment?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPayment = null },
            title = { Text("إلغاء الدفعة", fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف هذه الدفعة (${formatAmount(target.amount, settings.currencyLabel)}) وإرجاع المبلغ إلى رصيد خزان #${target.tankNumberSnapshot}؟") },
            confirmButton = {
                Button(onClick = {
                    onDeletePayment(target.id)
                    deleteConfirmPayment = null
                }) { Text("تأكيد الإلغاء") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPayment = null }) { Text("تراجع") }
            }
        )
    }
}
