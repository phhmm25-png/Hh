package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StationSettings
import com.example.data.local.SubscriptionPlanEntity
import com.example.ui.ActiveOperatorState

@Composable
fun PlansManagerDialog(
    plans: List<SubscriptionPlanEntity>,
    settings: StationSettings,
    canEdit: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSavePlan: (
        existingId: Long?,
        name: String,
        capacity: Int,
        isExternalTank: Boolean,
        tankTypeLabel: String,
        price: Double,
        intervalDays: Int,
        description: String,
        active: Boolean,
        applyToLinked: Boolean
    ) -> Unit,
    onDeletePlan: (SubscriptionPlanEntity) -> Unit
) {
    var editingPlan by remember { mutableStateOf<Pair<Boolean, SubscriptionPlanEntity?>>(false to null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("باقات وأنواع الخزانات", fontWeight = FontWeight.Bold)
                }
                if (canEdit) {
                    OutlinedButton(
                        onClick = { editingPlan = true to null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("add_plan_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة باقة")
                    }
                }
            }
        },
        text = {
            if (plans.isEmpty()) {
                Text(
                    "لا توجد باقات بعد. أضف باقات مثل: خزان 500 لتر أو خزان خارجي 250 لتر، لتسهيل التعيين للمشتركين.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(plans, key = { it.id }) { plan ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (plan.isExternalTank) {
                                            StatusPill(
                                                text = "خارجي",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        if (!plan.active) {
                                            StatusPill(
                                                text = "معطلة",
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val typeStr = plan.tankTypeLabel.ifBlank {
                                        if (plan.isExternalTank) "خزان خارجي" else "خزان عادي"
                                    }
                                    Text(
                                        "$typeStr • ${plan.capacityLiters} لتر • ${formatAmount(plan.price, settings.currencyLabel)} • كل ${plan.supplyIntervalDays} أيام",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (plan.description.isNotBlank()) {
                                        Text(
                                            plan.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row {
                                    if (canEdit) {
                                        IconButton(onClick = { editingPlan = true to plan }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل الباقة", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (canDelete) {
                                        IconButton(onClick = { onDeletePlan(plan) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "حذف الباقة", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )

    if (editingPlan.first) {
        PlanEditorDialog(
            target = editingPlan.second,
            settings = settings,
            onDismiss = { editingPlan = false to null },
            onSave = { existingId, name, capacity, isExternal, typeLabel, price, interval, desc, active, applyToLinked ->
                onSavePlan(existingId, name, capacity, isExternal, typeLabel, price, interval, desc, active, applyToLinked)
                editingPlan = false to null
            }
        )
    }
}

@Composable
fun PlanEditorDialog(
    target: SubscriptionPlanEntity?,
    settings: StationSettings,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        name: String,
        capacity: Int,
        isExternalTank: Boolean,
        tankTypeLabel: String,
        price: Double,
        intervalDays: Int,
        description: String,
        active: Boolean,
        applyToLinked: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(target?.name ?: "") }
    var isExternalTank by remember { mutableStateOf(target?.isExternalTank ?: settings.defaultIsExternalTank) }
    var tankTypeLabel by remember {
        mutableStateOf(
            target?.tankTypeLabel?.ifBlank {
                if (target.isExternalTank) "خزان خارجي" else "خزان عادي"
            } ?: if (settings.defaultIsExternalTank) "خزان خارجي" else "خزان عادي"
        )
    }
    var capStr by remember { mutableStateOf((target?.capacityLiters ?: settings.defaultCapacityLiters).toString()) }
    var priceStr by remember {
        val p = target?.price ?: settings.defaultMonthlyFee
        mutableStateOf(if (p > 0.0) p.toInt().toString() else "")
    }
    var intStr by remember { mutableStateOf((target?.supplyIntervalDays ?: settings.defaultIntervalDays).toString()) }
    var desc by remember { mutableStateOf(target?.description ?: "") }
    var active by remember { mutableStateOf(target?.active ?: true) }
    var applyToLinked by remember { mutableStateOf(target != null) }
    var err by remember { mutableStateOf<String?>(null) }

    val typePresets = listOf("خزان عادي", "خزان خارجي", "خزان أرضي", "تجاري / محل")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (target == null) "إضافة باقة / نوع خزان جديد" else "تعديل الباقة ونوع الخزان", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الباقة * (مثلاً: خارجي 500 لتر)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("plan_name_input")
                )

                Text("نوع الخزان:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(typePresets) { preset ->
                        FilterChip(
                            selected = tankTypeLabel == preset,
                            onClick = {
                                tankTypeLabel = preset
                                isExternalTank = preset.contains("خارجي")
                            },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = tankTypeLabel,
                    onValueChange = {
                        tankTypeLabel = it
                        if (it.contains("خارجي")) isExternalTank = true
                    },
                    label = { Text("تسمية نوع الخزان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("سعة سريعة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                val parsedCap = capStr.toIntOrNull()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = parsedCap == 250 && !isExternalTank,
                            onClick = {
                                capStr = "250"; isExternalTank = false
                                if (tankTypeLabel == "خزان خارجي") tankTypeLabel = "خزان عادي"
                            },
                            label = { Text("250 لتر") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = parsedCap == 500 && !isExternalTank,
                            onClick = {
                                capStr = "500"; isExternalTank = false
                                if (tankTypeLabel == "خزان خارجي") tankTypeLabel = "خزان عادي"
                            },
                            label = { Text("500 لتر") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = parsedCap == 250 && isExternalTank,
                            onClick = {
                                capStr = "250"; isExternalTank = true; tankTypeLabel = "خزان خارجي"
                            },
                            label = { Text("خارجي 250 لتر") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = parsedCap == 500 && isExternalTank,
                            onClick = {
                                capStr = "500"; isExternalTank = true; tankTypeLabel = "خزان خارجي"
                            },
                            label = { Text("خارجي 500 لتر") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = parsedCap == 1000 && !isExternalTank,
                            onClick = {
                                capStr = "1000"; isExternalTank = false
                            },
                            label = { Text("1000 لتر") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = capStr,
                        onValueChange = { capStr = it.filter(Char::isDigit) },
                        label = { Text("السعة (لتر)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { priceStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("السعر (${settings.currencyLabel})") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = intStr,
                    onValueChange = { intStr = it.filter(Char::isDigit) },
                    label = { Text("فترة التجهيز (كل كم يوم)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تحديد كخزان خارجي", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isExternalTank,
                        onCheckedChange = { checked ->
                            isExternalTank = checked
                            if (checked && tankTypeLabel == "خزان عادي") {
                                tankTypeLabel = "خزان خارجي"
                            } else if (!checked && tankTypeLabel == "خزان خارجي") {
                                tankTypeLabel = "خزان عادي"
                            }
                        }
                    )
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("وصف مختصر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الباقة مفعّلة", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (target != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { applyToLinked = !applyToLinked },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = applyToLinked, onCheckedChange = { applyToLinked = it })
                        Text("تحديث السعر والسعة والجدولة للمشتركين المرتبطين بهذه الباقة", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        err = "يرجى إدخال اسم الباقة"
                        return@Button
                    }
                    onSave(
                        target?.id,
                        name,
                        capStr.toIntOrNull() ?: settings.defaultCapacityLiters,
                        isExternalTank,
                        tankTypeLabel,
                        priceStr.toDoubleOrNull() ?: 0.0,
                        (intStr.toIntOrNull() ?: settings.defaultIntervalDays).coerceAtLeast(1),
                        desc,
                        active,
                        applyToLinked
                    )
                },
                modifier = Modifier.testTag("save_plan_button")
            ) { Text("حفظ الباقة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun StaffManagerDialog(
    staffList: List<StaffMemberEntity>,
    activeOperator: ActiveOperatorState,
    onDismiss: () -> Unit,
    onSaveStaff: (
        existingId: Long?,
        fullName: String,
        phone: String,
        roleTitle: String,
        pinCode: String,
        isManager: Boolean,
        active: Boolean,
        canManageSubscribers: Boolean,
        canRecordPayments: Boolean,
        canExecuteSupply: Boolean,
        canViewReportsBackup: Boolean,
        canDeleteRecords: Boolean,
        canEditSettingsAndStaff: Boolean
    ) -> Unit,
    onToggleActive: (StaffMemberEntity) -> Unit,
    onDeleteStaff: (StaffMemberEntity) -> Unit
) {
    var editingStaff by remember { mutableStateOf<Pair<Boolean, StaffMemberEntity?>>(false to null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("الموظفون والصلاحيات", fontWeight = FontWeight.Bold)
                }
                if (activeOperator.canEditSettingsAndStaff) {
                    OutlinedButton(
                        onClick = { editingStaff = true to null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("add_staff_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة موظف")
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "المشغل الحالي: ${activeOperator.displayName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (staffList.isEmpty()) {
                    Text(
                        "لم تتم إضافة ملفات موظفين بعد. حالياً يعمل التطبيق بصلاحيات المدير الكاملة. أضف موظفين وحدد صلاحيات كل موظف بدقة.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(staffList, key = { it.id }) { member ->
                            val permsList = buildList {
                                if (member.isManager) {
                                    add("مدير كامل")
                                } else {
                                    if (member.canManageSubscribers) add("المشتركون")
                                    if (member.canRecordPayments) add("الدفعات")
                                    if (member.canExecuteSupply) add("التجهيز")
                                    if (member.canViewReportsBackup) add("التقارير والنسخ")
                                    if (member.canDeleteRecords) add("الحذف")
                                    if (member.canEditSettingsAndStaff) add("الإعدادات")
                                }
                            }.joinToString(" • ").ifBlank { "عرض فقط" }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(member.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                StatusPill(
                                                    text = if (member.active) member.roleTitle else "معطّل",
                                                    containerColor = if (member.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                                    contentColor = if (member.active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            Text(permsList, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (activeOperator.canEditSettingsAndStaff) {
                                            Row {
                                                IconButton(onClick = { editingStaff = true to member }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { onToggleActive(member) }) {
                                                    Icon(
                                                        if (member.active) Icons.Rounded.PersonOff else Icons.Rounded.CheckCircle,
                                                        contentDescription = if (member.active) "تعطيل" else "تفعيل",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                if (activeOperator.canDeleteRecords) {
                                                    IconButton(onClick = { onDeleteStaff(member) }) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )

    if (editingStaff.first) {
        val target = editingStaff.second
        var fullName by remember { mutableStateOf(target?.fullName ?: "") }
        var phone by remember { mutableStateOf(target?.phone ?: "") }
        var roleTitle by remember { mutableStateOf(target?.roleTitle ?: "مجهز / محصل") }
        var pinCode by remember { mutableStateOf(target?.pinCode ?: "") }
        var isManager by remember { mutableStateOf(target?.isManager ?: false) }
        var active by remember { mutableStateOf(target?.active ?: true) }
        var canManageSubscribers by remember { mutableStateOf(target?.canManageSubscribers ?: true) }
        var canRecordPayments by remember { mutableStateOf(target?.canRecordPayments ?: true) }
        var canExecuteSupply by remember { mutableStateOf(target?.canExecuteSupply ?: true) }
        var canViewReportsBackup by remember { mutableStateOf(target?.canViewReportsBackup ?: false) }
        var canDeleteRecords by remember { mutableStateOf(target?.canDeleteRecords ?: false) }
        var canEditSettingsAndStaff by remember { mutableStateOf(target?.canEditSettingsAndStaff ?: false) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingStaff = false to null },
            title = { Text(if (target == null) "إضافة موظف جديد" else "تعديل ملف ${target.fullName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("اسم الموظف *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = roleTitle,
                            onValueChange = { roleTitle = it },
                            label = { Text("المسمى الوظيفي") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pinCode,
                            onValueChange = { pinCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("رمز PIN (اختياري)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الهاتف") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("حساب مفعّل", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("صلاحيات مدير كاملة", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Switch(checked = isManager, onCheckedChange = { isManager = it })
                    }

                    if (!isManager) {
                        HorizontalDivider()
                        Text("الصلاحيات المحددة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        PermissionCheckboxRow("إضافة وتعديل المشتركين والباقات", canManageSubscribers) { canManageSubscribers = it }
                        PermissionCheckboxRow("تسجيل الدفعات وترحيل الاشتراكات", canRecordPayments) { canRecordPayments = it }
                        PermissionCheckboxRow("تنفيذ التجهيز والجدولة", canExecuteSupply) { canExecuteSupply = it }
                        PermissionCheckboxRow("عرض التقارير والنسخ الاحتياطي", canViewReportsBackup) { canViewReportsBackup = it }
                        PermissionCheckboxRow("السماح بالحذف (مشتركين / دفعات / باقات)", canDeleteRecords) { canDeleteRecords = it }
                        PermissionCheckboxRow("تعديل الإعدادات وإدارة الموظفين", canEditSettingsAndStaff) { canEditSettingsAndStaff = it }
                    }

                    if (err != null) {
                        Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (fullName.isBlank()) {
                            err = "يرجى إدخال اسم الموظف"
                            return@Button
                        }
                        onSaveStaff(
                            target?.id,
                            fullName,
                            phone,
                            roleTitle,
                            pinCode,
                            isManager,
                            active,
                            canManageSubscribers,
                            canRecordPayments,
                            canExecuteSupply,
                            canViewReportsBackup,
                            canDeleteRecords,
                            canEditSettingsAndStaff
                        )
                        editingStaff = false to null
                    },
                    modifier = Modifier.testTag("save_staff_button")
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { editingStaff = false to null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun PermissionCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun OperatorSwitcherDialog(
    staffList: List<StaffMemberEntity>,
    activeOperator: ActiveOperatorState,
    onDismiss: () -> Unit,
    onSelectOperator: (staffId: Long, label: String) -> Unit
) {
    var pinPromptTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var expectedPin by remember { mutableStateOf("") }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val activeStaff = staffList.filter { it.active }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تبديل المشغل / الصلاحيات", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    val isSelected = activeOperator.activeStaff == null
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val managerPins = activeStaff.filter { it.isManager && it.pinCode.isNotBlank() }
                                if (managerPins.isNotEmpty() && !activeOperator.isFullManager) {
                                    expectedPin = managerPins.first().pinCode
                                    enteredPin = ""
                                    pinError = null
                                    pinPromptTarget = 0L to "المدير (صلاحيات كاملة)"
                                } else {
                                    onSelectOperator(0L, "المدير (صلاحيات كاملة)")
                                    onDismiss()
                                }
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("المدير (صلاحيات كاملة)", fontWeight = FontWeight.Bold)
                                Text("كافة الصلاحيات مفتوحة", style = MaterialTheme.typography.bodySmall)
                            }
                            if (isSelected) Icon(Icons.Rounded.CheckCircle, contentDescription = "نشط", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                items(activeStaff, key = { it.id }) { member ->
                    val isSelected = activeOperator.activeStaff?.id == member.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (member.pinCode.isNotBlank()) {
                                    expectedPin = member.pinCode
                                    enteredPin = ""
                                    pinError = null
                                    pinPromptTarget = member.id to member.fullName
                                } else {
                                    onSelectOperator(member.id, member.fullName)
                                    onDismiss()
                                }
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${member.fullName} (${member.roleTitle})", fontWeight = FontWeight.Bold)
                                Text(
                                    if (member.isManager) "صلاحيات مدير كاملة" else "صلاحيات مخصصة",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (member.pinCode.isNotBlank()) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "محمي برمز PIN", modifier = Modifier.size(16.dp))
                                }
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "نشط", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )

    pinPromptTarget?.let { (targetId, targetName) ->
        AlertDialog(
            onDismissRequest = { pinPromptTarget = null },
            title = { Text("أدخل رمز PIN — $targetName", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { enteredPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("رمز PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (enteredPin == expectedPin) {
                        onSelectOperator(targetId, targetName)
                        pinPromptTarget = null
                        onDismiss()
                    } else {
                        pinError = "رمز PIN غير صحيح"
                    }
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { pinPromptTarget = null }) { Text("إلغاء") }
            }
        )
    }
}
