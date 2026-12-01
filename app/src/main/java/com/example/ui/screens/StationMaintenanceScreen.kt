package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StationOperationEntity
import com.example.data.local.StationOperationType
import com.example.ui.ActiveOperatorState
import com.example.ui.StationMaintenanceSummary
import com.example.ui.components.ChemicalWashDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FilterChangeDialog
import com.example.ui.components.StationMaintenanceDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TdsCheckDialog
import com.example.ui.components.formatArabicDateTime
import kotlin.math.ceil

@Composable
fun StationMaintenanceScreen(
    operations: List<StationOperationEntity>,
    summary: StationMaintenanceSummary,
    activeOperator: ActiveOperatorState,
    onRecordFilterChange: (reminderDays: Int?, notes: String) -> Unit,
    onRecordChemicalWash: (reminderDays: Int?, notes: String) -> Unit,
    onRecordTdsCheck: (tdsPpm: Double, notes: String) -> Unit,
    onRecordStationMaintenance: (kind: String, notes: String) -> Unit,
    onDeleteOperation: (StationOperationEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showFilterDialog by remember { mutableStateOf(false) }
    var showChemicalWashDialog by remember { mutableStateOf(false) }
    var showTdsDialog by remember { mutableStateOf(false) }
    var showMaintenanceDialog by remember { mutableStateOf(false) }
    var selectedTypeFilter by remember { mutableStateOf<StationOperationType?>(null) }
    var deleteConfirmOp by remember { mutableStateOf<StationOperationEntity?>(null) }

    val canRecord = activeOperator.isFullManager ||
        activeOperator.canExecuteSupply ||
        activeOperator.canEditSettingsAndStaff ||
        activeOperator.canManageSubscribers

    val filteredOperations = remember(operations, selectedTypeFilter) {
        if (selectedTypeFilter == null) operations
        else operations.filter { it.operationType == selectedTypeFilter!!.name }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section Header
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "صيانة المحطة والفلاتر والغسيل الكيميائي وفحص TDS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "متابعة جودة المياه وأعمال المحطة وحفظها محلياً بدون إنترنت",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 1. Quick Action Buttons at the Top (exact order requested)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "تسجيل سريع",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MaintenanceQuickButton(
                        label = "تبديل فلاتر",
                        icon = Icons.Rounded.FilterAlt,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        enabled = canRecord,
                        onClick = { showFilterDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_change_button")
                    )
                    MaintenanceQuickButton(
                        label = "غسيل كيميائي",
                        icon = Icons.Rounded.CleaningServices,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        enabled = canRecord,
                        onClick = { showChemicalWashDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_chemical_wash_button")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MaintenanceQuickButton(
                        label = "فحص TDS",
                        icon = Icons.Rounded.Science,
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                        enabled = canRecord,
                        onClick = { showTdsDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_tds_check_button")
                    )
                    MaintenanceQuickButton(
                        label = "صيانة محطة",
                        icon = Icons.Rounded.Build,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        enabled = canRecord,
                        onClick = { showMaintenanceDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_station_maintenance_button")
                    )
                }
            }
        }

        // 2. Tracking Summary Cards (exact 4 cards requested)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "بطاقات المتابعة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                // Card 1: Filter Change
                val lastFilter = summary.latestFilterChange
                TrackingStatusCard(
                    title = "تبديل الفلاتر",
                    icon = Icons.Rounded.FilterAlt,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    primaryText = if (lastFilter != null)
                        "آخر تبديل: ${formatArabicDateTime(lastFilter.recordedAtMillis)}"
                    else
                        "لم يتم تسجيل تبديل فلاتر بعد",
                    secondaryText = buildReminderText(lastFilter),
                    badgeText = buildReminderBadge(lastFilter),
                    badgeIsUrgent = isReminderDueOrOverdue(lastFilter)
                )

                // Card 2: Chemical Wash
                val lastWash = summary.latestChemicalWash
                TrackingStatusCard(
                    title = "الغسيل الكيميائي",
                    icon = Icons.Rounded.CleaningServices,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    primaryText = if (lastWash != null)
                        "آخر غسيل: ${formatArabicDateTime(lastWash.recordedAtMillis)}"
                    else
                        "لم يتم تسجيل غسيل كيميائي بعد",
                    secondaryText = buildReminderText(lastWash),
                    badgeText = buildReminderBadge(lastWash),
                    badgeIsUrgent = isReminderDueOrOverdue(lastWash)
                )

                // Card 3: Last TDS Water Quality Check
                val lastTds = summary.latestTdsCheck
                val tdsPpm = lastTds?.tdsPpm
                TrackingStatusCard(
                    title = "آخر فحص جودة ماء (TDS)",
                    icon = Icons.Rounded.Science,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    primaryText = if (lastTds != null && tdsPpm != null) {
                        val ppmDisplay = if (tdsPpm % 1.0 == 0.0) tdsPpm.toInt().toString() else tdsPpm.toString()
                        "$ppmDisplay ppm — ${lastTds.tdsQualityLabel}"
                    } else {
                        "لم يتم تسجيل فحص TDS بعد"
                    },
                    secondaryText = if (lastTds != null)
                        "التاريخ والوقت: ${formatArabicDateTime(lastTds.recordedAtMillis)}"
                    else
                        "اضغط «فحص TDS» بالأعلى لتسجيل قراءة ppm وتقييم جودة الماء",
                    badgeText = if (tdsPpm != null) {
                        val ppmDisplay = if (tdsPpm % 1.0 == 0.0) tdsPpm.toInt().toString() else tdsPpm.toString()
                        "$ppmDisplay ppm"
                    } else null,
                    badgeIsUrgent = (tdsPpm ?: 0.0) > 300.0
                )

                // Card 4: Last Station Maintenance
                val lastMaint = summary.latestMaintenance
                TrackingStatusCard(
                    title = "آخر صيانة للمحطة",
                    icon = Icons.Rounded.Build,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    primaryText = if (lastMaint != null)
                        "${lastMaint.maintenanceKind.ifBlank { "صيانة محطة" }} • ${formatArabicDateTime(lastMaint.recordedAtMillis)}"
                    else
                        "لم يتم تسجيل صيانة للمحطة بعد",
                    secondaryText = if (lastMaint != null)
                        lastMaint.notes.ifBlank { "بواسطة: ${lastMaint.operatorName.ifBlank { "الإدارة" }}" }
                    else
                        "اضغط «صيانة محطة» لتسجيل الصيانة الدورية أو الطارئة",
                    badgeText = lastMaint?.maintenanceKind?.takeIf { it.isNotBlank() },
                    badgeIsUrgent = lastMaint?.maintenanceKind == "صيانة طارئة"
                )
            }
        }

        // 3. Operations Log Header + Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سجل العمليات (${filteredOperations.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedTypeFilter == null,
                            onClick = { selectedTypeFilter = null },
                            label = { Text("الكل") }
                        )
                    }
                    items(StationOperationType.entries) { type ->
                        FilterChip(
                            selected = selectedTypeFilter == type,
                            onClick = { selectedTypeFilter = type },
                            label = { Text(type.arabicLabel) }
                        )
                    }
                }
            }
        }

        if (filteredOperations.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.History,
                    title = "لا توجد عمليات مسجلة بعد",
                    description = "استخدم الأزرار السريعة بالأعلى لتسجيل تبديل الفلاتر أو الغسيل الكيميائي أو فحص TDS أو صيانة المحطة."
                )
            }
        } else {
            items(filteredOperations, key = { it.id }) { op ->
                OperationLogRowCard(
                    operation = op,
                    canDelete = activeOperator.canDeleteRecords,
                    onDeleteClick = { deleteConfirmOp = op }
                )
            }
        }
    }

    if (showFilterDialog) {
        FilterChangeDialog(
            defaultReminderDays = summary.latestFilterChange?.reminderIntervalDays,
            onDismiss = { showFilterDialog = false },
            onConfirm = { days, notes ->
                onRecordFilterChange(days, notes)
                showFilterDialog = false
            }
        )
    }

    if (showChemicalWashDialog) {
        ChemicalWashDialog(
            defaultReminderDays = summary.latestChemicalWash?.reminderIntervalDays,
            onDismiss = { showChemicalWashDialog = false },
            onConfirm = { days, notes ->
                onRecordChemicalWash(days, notes)
                showChemicalWashDialog = false
            }
        )
    }

    if (showTdsDialog) {
        TdsCheckDialog(
            onDismiss = { showTdsDialog = false },
            onConfirm = { ppm, notes ->
                onRecordTdsCheck(ppm, notes)
                showTdsDialog = false
            }
        )
    }

    if (showMaintenanceDialog) {
        StationMaintenanceDialog(
            onDismiss = { showMaintenanceDialog = false },
            onConfirm = { kind, notes ->
                onRecordStationMaintenance(kind, notes)
                showMaintenanceDialog = false
            }
        )
    }

    deleteConfirmOp?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmOp = null },
            title = { Text("تأكيد حذف السجل", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "هل تريد حذف سجل (${StationOperationType.fromRaw(target.operationType).arabicLabel}) بتاريخ ${formatArabicDateTime(target.recordedAtMillis)}؟"
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDeleteOperation(target)
                    deleteConfirmOp = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmOp = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun MaintenanceQuickButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        modifier = modifier.height(52.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrackingStatusCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    primaryText: String,
    secondaryText: String,
    badgeText: String?,
    badgeIsUrgent: Boolean
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (badgeIsUrgent) MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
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
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (!badgeText.isNullOrBlank()) {
                        StatusPill(
                            text = badgeText,
                            containerColor = if (badgeIsUrgent) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (badgeIsUrgent) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OperationLogRowCard(
    operation: StationOperationEntity,
    canDelete: Boolean,
    onDeleteClick: () -> Unit
) {
    val opType = StationOperationType.fromRaw(operation.operationType)
    val (icon, tint, container) = when (opType) {
        StationOperationType.FILTER_CHANGE -> Triple(
            Icons.Rounded.FilterAlt,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        StationOperationType.CHEMICAL_WASH -> Triple(
            Icons.Rounded.CleaningServices,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer
        )
        StationOperationType.TDS_CHECK -> Triple(
            Icons.Rounded.Science,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer
        )
        StationOperationType.STATION_MAINTENANCE -> Triple(
            Icons.Rounded.Build,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.surfaceVariant
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = opType.arabicLabel, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = opType.arabicLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (opType == StationOperationType.TDS_CHECK && operation.tdsPpm != null) {
                        val ppmStr = if (operation.tdsPpm % 1.0 == 0.0) operation.tdsPpm.toInt().toString() else operation.tdsPpm.toString()
                        StatusPill(
                            text = "$ppmStr ppm",
                            containerColor = if (operation.tdsPpm > 300.0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = if (operation.tdsPpm > 300.0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    } else if (operation.maintenanceKind.isNotBlank()) {
                        StatusPill(
                            text = operation.maintenanceKind,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Text(
                    text = formatArabicDateTime(operation.recordedAtMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val details = buildList {
                    if (operation.tdsQualityLabel.isNotBlank()) add("التقييم: ${operation.tdsQualityLabel}")
                    if (operation.reminderIntervalDays != null) add("التنبيه: كل ${operation.reminderIntervalDays} يوم")
                    if (operation.notes.isNotBlank()) add(operation.notes)
                    if (operation.operatorName.isNotBlank()) add("بواسطة: ${operation.operatorName}")
                }.joinToString(" • ")
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (canDelete) {
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "حذف السجل",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun buildReminderText(op: StationOperationEntity?): String {
    if (op == null) return "اضغط على الزر بالأعلى للتسجيل وتحديد فترة تنبيه اختيارية"
    val days = op.reminderIntervalDays
    val notesPart = op.notes.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
    return if (days != null && days > 0) {
        "فترة التنبيه: كل $days يوم$notesPart"
    } else {
        "فترة التنبيه: غير محددة$notesPart"
    }
}

private fun buildReminderBadge(op: StationOperationEntity?): String? {
    val days = op?.reminderIntervalDays ?: return null
    if (days <= 0) return null
    val dueMillis = op.recordedAtMillis + (days * 86_400_000L)
    val diffDays = ceil((dueMillis - System.currentTimeMillis()).toDouble() / 86_400_000.0).toInt()
    return when {
        diffDays < 0 -> "متأخر ${-diffDays} يوم"
        diffDays == 0 -> "مستحق اليوم"
        else -> "بعد $diffDays يوم"
    }
}

private fun isReminderDueOrOverdue(op: StationOperationEntity?): Boolean {
    val days = op?.reminderIntervalDays ?: return false
    if (days <= 0) return false
    val dueMillis = op.recordedAtMillis + (days * 86_400_000L)
    return System.currentTimeMillis() >= dueMillis
}
