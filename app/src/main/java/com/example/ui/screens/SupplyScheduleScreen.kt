package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.example.data.local.SupplyRecordEntity
import com.example.data.local.SupplyStatus
import com.example.ui.ActiveOperatorState
import com.example.ui.ScheduleTab
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatArabicDate
import com.example.ui.components.formatArabicDateTime

@Composable
fun SupplyScheduleScreen(
    records: List<SupplyRecordEntity>,
    selectedTab: ScheduleTab,
    selectedZone: String,
    availableZones: List<String>,
    activeOperator: ActiveOperatorState,
    onTabChange: (ScheduleTab) -> Unit,
    onZoneChange: (String) -> Unit,
    onCompleteSupplyClick: (SupplyRecordEntity) -> Unit,
    onSkipSupplyClick: (Long) -> Unit,
    onRescheduleSubscriber: (subscriberId: Long, daysFromNow: Int, notes: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var rescheduleRecord by remember { mutableStateOf<SupplyRecordEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = ScheduleTab.entries.indexOf(selectedTab)) {
            ScheduleTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { onTabChange(tab) },
                    text = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }

        if (availableZones.size > 2) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableZones) { z ->
                    FilterChip(
                        selected = selectedZone == z,
                        onClick = { onZoneChange(z) },
                        label = { Text(z) }
                    )
                }
            }
        }

        if (records.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStatePanel(
                    icon = Icons.Rounded.LocalShipping,
                    title = "لا توجد مواعيد في هذا القسم",
                    description = when (selectedTab) {
                        ScheduleTab.DUE_NOW -> "لا توجد خزانات مستحقة التجهيز اليوم أو متأخرة."
                        ScheduleTab.UPCOMING -> "المواعيد القادمة ستظهر تلقائياً بعد تسجيل التجهيزات أو إضافة مشتركين."
                        ScheduleTab.COMPLETED -> "سيظهر هنا سجل عمليات التجهيز المكتملة والمؤجلة."
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    val status = SupplyStatus.fromRaw(record.status)
                    val isOverdue = status == SupplyStatus.PENDING &&
                        record.scheduledDateEpochMillis < System.currentTimeMillis() - 86_400_000L

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                status == SupplyStatus.COMPLETED -> MaterialTheme.colorScheme.tertiaryContainer
                                                isOverdue -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.primaryContainer
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#${record.tankNumberSnapshot}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = record.subscriberNameSnapshot,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${record.zoneSnapshot.takeUnless { it == "القطاع الأول" || it.isBlank() } ?: "بدون نقطة دالة"} • ${record.quantityLiters} لتر",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = if (isOverdue) "متأخر" else status.arabicLabel,
                                    containerColor = when {
                                        status == SupplyStatus.COMPLETED -> MaterialTheme.colorScheme.tertiaryContainer
                                        status == SupplyStatus.SKIPPED -> MaterialTheme.colorScheme.surfaceVariant
                                        isOverdue -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = when {
                                        status == SupplyStatus.COMPLETED -> MaterialTheme.colorScheme.onTertiaryContainer
                                        status == SupplyStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isOverdue -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (status == SupplyStatus.COMPLETED)
                                        "نُفّذ: ${formatArabicDateTime(record.completedDateEpochMillis)}"
                                    else
                                        "الموعد: ${formatArabicDate(record.scheduledDateEpochMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (record.driverOrOperator.isNotBlank()) {
                                    Text(
                                        text = "المجهز: ${record.driverOrOperator}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (status == SupplyStatus.PENDING) {
                                if (activeOperator.canExecuteSupply) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onCompleteSupplyClick(record) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("complete_supply_${record.tankNumberSnapshot}")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("تأكيد التجهيز")
                                        }
                                        OutlinedButton(
                                            onClick = { rescheduleRecord = record }
                                        ) {
                                            Icon(Icons.Rounded.EventRepeat, contentDescription = "إعادة جدولة", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onSkipSupplyClick(record.id) }) {
                                            Icon(Icons.Rounded.Schedule, contentDescription = "تأجيل")
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "وضع العرض فقط — يتطلب صلاحية تنفيذ التجهيز",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rescheduleRecord?.let { target ->
        var daysStr by remember { mutableStateOf("1") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rescheduleRecord = null },
            title = { Text("إعادة جدولة خزان #${target.tankNumberSnapshot}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تحديد موعد التجهيز الجديد بعد عدد من الأيام:")
                    OutlinedTextField(
                        value = daysStr,
                        onValueChange = { daysStr = it.filter(Char::isDigit) },
                        label = { Text("بعد كم يوم؟ (0 = اليوم)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("سبب التغيير / ملاحظة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRescheduleSubscriber(target.subscriberId, daysStr.toIntOrNull() ?: 1, note)
                    rescheduleRecord = null
                }) { Text("حفظ الموعد") }
            },
            dismissButton = {
                TextButton(onClick = { rescheduleRecord = null }) { Text("إلغاء") }
            }
        )
    }
}
