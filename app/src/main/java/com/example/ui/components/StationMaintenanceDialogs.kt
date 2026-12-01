package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.SupraViewModel

@Composable
fun FilterChangeDialog(
    defaultReminderDays: Int?,
    onDismiss: () -> Unit,
    onConfirm: (reminderDays: Int?, notes: String) -> Unit
) {
    var reminderStr by remember { mutableStateOf(defaultReminderDays?.toString() ?: "") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.FilterAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تسجيل تبديل فلاتر", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "سيتم حفظ التاريخ والوقت الحاليين تلقائياً في السجل المحلي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reminderStr,
                    onValueChange = { reminderStr = it.filter(Char::isDigit) },
                    label = { Text("فترة التنبيه كل X يوم (اختياري)") },
                    placeholder = { Text("مثلاً: 30") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("filter_reminder_days_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (نوع الفلتر، المرحلة، إلخ)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("filter_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = reminderStr.toIntOrNull()?.takeIf { it > 0 }
                    onConfirm(days, notes)
                },
                modifier = Modifier.testTag("confirm_filter_change_button")
            ) {
                Text("حفظ التسجيل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun ChemicalWashDialog(
    defaultReminderDays: Int?,
    onDismiss: () -> Unit,
    onConfirm: (reminderDays: Int?, notes: String) -> Unit
) {
    var reminderStr by remember { mutableStateOf(defaultReminderDays?.toString() ?: "") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("تسجيل غسيل كيميائي", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "سيتم حفظ تاريخ ووقت الغسيل الكيميائي في السجل المحلي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reminderStr,
                    onValueChange = { reminderStr = it.filter(Char::isDigit) },
                    label = { Text("فترة التنبيه كل X يوم (اختياري)") },
                    placeholder = { Text("مثلاً: 14") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chemical_wash_reminder_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات الغسيل الكيميائي") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chemical_wash_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = reminderStr.toIntOrNull()?.takeIf { it > 0 }
                    onConfirm(days, notes)
                },
                modifier = Modifier.testTag("confirm_chemical_wash_button")
            ) {
                Text("حفظ التسجيل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun TdsCheckDialog(
    onDismiss: () -> Unit,
    onConfirm: (tdsPpm: Double, notes: String) -> Unit
) {
    var ppmStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedPpm = ppmStr.toDoubleOrNull()
    val liveEvaluation = parsedPpm?.let { SupraViewModel.evaluateTdsQualityLabel(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text("فحص جودة الماء (TDS)", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ppmStr,
                    onValueChange = {
                        ppmStr = it.filter { ch -> ch.isDigit() || ch == '.' }
                        errorMsg = null
                    },
                    label = { Text("قراءة TDS (ppm) *") },
                    placeholder = { Text("مثلاً: 85") },
                    suffix = { Text("ppm") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tds_ppm_input")
                )
                if (liveEvaluation != null && parsedPpm != null && parsedPpm >= 0.0) {
                    val isGood = parsedPpm <= 150.0
                    val isMedium = parsedPpm in 150.01..300.0
                    Surface(
                        color = when {
                            isGood -> MaterialTheme.colorScheme.tertiaryContainer
                            isMedium -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.errorContainer
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "تقييم الحالة: $liveEvaluation",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isGood -> MaterialTheme.colorScheme.onTertiaryContainer
                                isMedium -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات الفحص (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tds_notes_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = ppmStr.toDoubleOrNull()
                    if (value == null || value < 0.0) {
                        errorMsg = "يرجى إدخال قراءة TDS صحيحة بوحدة ppm"
                        return@Button
                    }
                    onConfirm(value, notes)
                },
                modifier = Modifier.testTag("confirm_tds_button")
            ) {
                Text("حفظ الفحص")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun StationMaintenanceDialog(
    onDismiss: () -> Unit,
    onConfirm: (maintenanceKind: String, notes: String) -> Unit
) {
    val kinds = listOf("صيانة دورية", "صيانة طارئة")
    var selectedKind by remember { mutableStateOf(kinds.first()) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تسجيل صيانة محطة", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("نوع الصيانة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    kinds.forEach { kind ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = { selectedKind = kind },
                            label = { Text(kind) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("تفاصيل الصيانة والملاحظات") },
                    placeholder = { Text("مثلاً: فحص المضخات، تغيير زيت، صيانة خطوط...") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maintenance_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedKind, notes) },
                modifier = Modifier.testTag("confirm_maintenance_button")
            ) {
                Text("حفظ الصيانة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
