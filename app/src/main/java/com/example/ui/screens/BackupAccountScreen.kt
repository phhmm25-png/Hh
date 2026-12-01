package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.backup.ParsedBackupPayload
import com.example.data.local.StationSettings
import com.example.data.repository.ReportType
import com.example.ui.ActiveOperatorState
import com.example.ui.AuthUiState
import com.example.ui.DashboardMetrics
import com.example.ui.components.StatusPill
import com.example.ui.components.formatArabicDateTime

@Composable
fun BackupAccountScreen(
    settings: StationSettings,
    metrics: DashboardMetrics,
    authUiState: AuthUiState,
    activeOperator: ActiveOperatorState,
    plansCount: Int,
    staffCount: Int,
    pendingRestore: ParsedBackupPayload?,
    onGoogleSignInClick: (Activity) -> Unit,
    onSignOutClick: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSyncToCloudClick: () -> Unit,
    onRestoreFromCloudClick: () -> Unit,
    onOpenPlansClick: () -> Unit,
    onOpenStaffClick: () -> Unit,
    onSwitchOperatorClick: () -> Unit,
    onExportJsonBackupClick: () -> Unit,
    onShareJsonBackupClick: () -> Unit,
    onImportJsonBackupClick: () -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onDismissRestoreBackup: () -> Unit,
    onExportCsvClick: (ReportType) -> Unit,
    onShareCsvClick: (ReportType) -> Unit,
    onOpenStationSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val firebaseUser = authUiState.firebaseUser
    val isSignedIn = firebaseUser != null
    val hasCachedSession = authUiState.cachedSession.hasSession

    var showCloudRestoreConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Staff, Permissions & Plans Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("المشغل الحالي: ${activeOperator.displayName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(activeOperator.roleTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(
                            onClick = onSwitchOperatorClick,
                            modifier = Modifier.testTag("switch_operator_button")
                        ) {
                            Text("تبديل")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenStaffClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_staff_manager_button")
                        ) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("الموظفون ($staffCount)")
                        }
                        OutlinedButton(
                            onClick = onOpenPlansClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_plans_manager_button")
                        ) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("الباقات ($plansCount)")
                        }
                    }
                }
            }
        }

        // 1. Email & Cloud Sync Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Rounded.Email else Icons.Rounded.AccountCircle,
                                contentDescription = "حساب المزامنة عبر الإيميل",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الحساب والمزامنة عبر الإيميل",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    firebaseUser != null -> firebaseUser.email?.ifBlank { null }
                                        ?: firebaseUser.displayName
                                        ?: "إيميل مرتبط بالمزامنة"
                                    hasCachedSession -> authUiState.cachedSession.email.ifBlank {
                                        authUiState.cachedSession.displayName
                                    }
                                    else -> "وضع الأوفلاين المحلي — بدون إيميل مرتبط"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (firebaseUser != null && !firebaseUser.displayName.isNullOrBlank() &&
                                firebaseUser.displayName != firebaseUser.email
                            ) {
                                Text(
                                    text = firebaseUser.displayName ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val statusText = when {
                            authUiState.isCloudBusy -> "جاري المزامنة"
                            isSignedIn && !authUiState.isOnline -> "أوفلاين"
                            isSignedIn && settings.pendingCloudSync -> "بانتظار الرفع"
                            isSignedIn -> "متزامن"
                            hasCachedSession -> "جلسة محفوظة"
                            else -> "أوفلاين"
                        }
                        val statusContainer = when {
                            authUiState.isCloudBusy -> MaterialTheme.colorScheme.primaryContainer
                            isSignedIn && !authUiState.isOnline -> MaterialTheme.colorScheme.secondaryContainer
                            isSignedIn && settings.pendingCloudSync -> MaterialTheme.colorScheme.secondaryContainer
                            isSignedIn -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val statusContent = when {
                            authUiState.isCloudBusy -> MaterialTheme.colorScheme.onPrimaryContainer
                            isSignedIn && !authUiState.isOnline -> MaterialTheme.colorScheme.onSecondaryContainer
                            isSignedIn && settings.pendingCloudSync -> MaterialTheme.colorScheme.onSecondaryContainer
                            isSignedIn -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        StatusPill(
                            text = statusText,
                            containerColor = statusContainer,
                            contentColor = statusContent
                        )
                    }

                    Text(
                        text = "احفظ واستعد كافة بيانات المحطة (المشتركين، الخزانات، الأيام المتبقية، سجل المشترك والترسات، فحوصات TDS، تبديل الفلاتر، الغسيل الكيميائي، والإعدادات) عبر إيميلك من أي هاتف مع العمل الكامل أوفلاين.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!isSignedIn) {
                        Button(
                            onClick = { activity?.let { onGoogleSignInClick(it) } },
                            enabled = !authUiState.isSigningIn && activity != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_sign_in_button")
                        ) {
                            if (authUiState.isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جاري الربط بالإيميل...")
                            } else {
                                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("ربط / تسجيل الدخول بالإيميل (Google)")
                            }
                        }
                    } else {
                        // Auto-sync toggle
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudSync,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "المزامنة التلقائية عبر الإيميل",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "تُحفظ التعديلات محلياً فوراً وتُرفع سحابياً عند توفر الإنترنت",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = settings.autoSyncEnabled,
                                    onCheckedChange = onToggleAutoSync,
                                    modifier = Modifier.testTag("auto_sync_switch")
                                )
                            }
                        }

                        if (!authUiState.isOnline) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.WifiOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (settings.pendingCloudSync) {
                                            "أنت أوفلاين حالياً — توجد تغييرات محفوظة محلياً وسترتفع للإيميل فور عودة الإنترنت."
                                        } else {
                                            "أنت أوفلاين حالياً — التطبيق يعمل بكامل ميزاته على قاعدة البيانات المحلية."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        } else if (settings.pendingCloudSync && !authUiState.isCloudBusy) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "توجد تعديلات محلية بانتظار المزامنة — اضغط «مزامنة الآن» أو انتظر الرفع التلقائي.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (activeOperator.canViewReportsBackup) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onSyncToCloudClick,
                                    enabled = !authUiState.isCloudBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cloud_sync_button")
                                ) {
                                    if (authUiState.isCloudBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("مزامنة الآن")
                                }
                                OutlinedButton(
                                    onClick = { showCloudRestoreConfirm = true },
                                    enabled = !authUiState.isCloudBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cloud_restore_button")
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("استعادة من الإيميل")
                                }
                            }
                        }

                        authUiState.cloudMeta?.let { meta ->
                            val financePart = if (meta.financeCount > 0) " • ${meta.financeCount} قيد مالي" else ""
                            Text(
                                text = "المحفوظ في الإيميل: ${meta.subscriberCount} مشترك • ${meta.scheduleCount} سجل وترسة • ${meta.operationCount} صيانة وTDS • ${meta.planCount} باقة$financePart",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (settings.lastCloudSyncMillis > 0L) {
                            Text(
                                text = "آخر مزامنة ناجحة: ${formatArabicDateTime(settings.lastCloudSyncMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        authUiState.lastSyncError?.takeIf { it.isNotBlank() }?.let { err ->
                            Text(
                                text = "ملاحظة المزامنة: $err",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { activity?.let { onGoogleSignInClick(it) } },
                                enabled = !authUiState.isSigningIn && !authUiState.isCloudBusy && activity != null,
                                modifier = Modifier.testTag("switch_email_account_button")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تبديل الإيميل")
                            }
                            TextButton(
                                onClick = onSignOutClick,
                                enabled = !authUiState.isCloudBusy,
                                modifier = Modifier.testTag("google_sign_out_button")
                            ) {
                                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تسجيل الخروج")
                            }
                        }
                    }
                }
            }
        }

        // 2 & 3. Local Backup + Reports (Gated by canViewReportsBackup)
        if (!activeOperator.canViewReportsBackup) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "صلاحية عرض التقارير والنسخ الاحتياطي مقيدة لحساب (${activeOperator.displayName}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // 2. Local Device Full Backup & Restore (JSON)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("النسخ الاحتياطي على الجهاز (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "البيانات الحالية: ${metrics.totalSubscribers} مشترك • آخر نسخ: ${formatArabicDateTime(settings.lastLocalBackupMillis.takeIf { it > 0L })}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onExportJsonBackupClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_backup_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حفظ نسخة كاملة")
                            }
                            OutlinedButton(
                                onClick = onImportJsonBackupClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_json_backup_button")
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("استيراد نسخة")
                            }
                        }

                        OutlinedButton(
                            onClick = onShareJsonBackupClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_json_backup_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشاركة ملف النسخة الاحتياطية (واتساب / تيليغرام / بريد)")
                        }
                    }
                }
            }

            // 3. Reports Export (CSV / Excel compatible)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Column {
                                Text("تصدير واستخراج التقارير (CSV / Excel)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("ملفات عربية متوافقة مع Excel للحفظ على الجهاز أو المشاركة الفورية", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        ReportType.entries.forEachIndexed { idx, type ->
                            if (idx > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(type.arabicTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onExportCsvClick(type) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("export_csv_${type.name.lowercase()}")
                                    ) {
                                        Text("حفظ")
                                    }
                                    OutlinedButton(
                                        onClick = { onShareCsvClick(type) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("share_csv_${type.name.lowercase()}")
                                    ) {
                                        Text("مشاركة")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Station Settings Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text("إعدادات المحطة والباقات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val capDesc = "${if (settings.defaultIsExternalTank) "خارجي " else ""}${settings.defaultCapacityLiters} لتر"
                            val landmarkDesc = settings.defaultLandmark.ifBlank { "بدون نقطة دالة افتراضية" }
                            Text(
                                "${settings.stationName} • $capDesc • $landmarkDesc",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenStationSettingsClick,
                        modifier = Modifier.testTag("open_station_settings_button")
                    ) {
                        Text("فتح الإعدادات")
                    }
                }
            }
        }
    }

    // Restore JSON preview dialog
    pendingRestore?.let { payload ->
        AlertDialog(
            onDismissRequest = onDismissRestoreBackup,
            title = { Text("تأكيد استيراد النسخة الاحتياطية", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("المحطة: ${payload.stationName}")
                    Text("تاريخ التصدير: ${formatArabicDateTime(payload.exportedAtMillis)}")
                    Text("• عدد المشتركين: ${payload.subscribers.size}")
                    Text("• عدد الدفعات: ${payload.payments.size}")
                    Text("• سجلات التجهيز: ${payload.schedules.size}")
                    if (payload.plans.isNotEmpty() || payload.staff.isNotEmpty()) {
                        Text("• الباقات: ${payload.plans.size} • الموظفون: ${payload.staff.size}")
                    }
                    if (payload.stationOperations.isNotEmpty()) {
                        Text("• عمليات صيانة المحطة وTDS: ${payload.stationOperations.size}")
                    }
                    if (payload.financeEntries.isNotEmpty()) {
                        Text("• القيود المالية (إيرادات وتكاليف وديون): ${payload.financeEntries.size}")
                    }
                    Text(
                        "ملاحظة: سيتم استبدال البيانات المحلية الحالية بهذه النسخة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestoreBackup,
                    modifier = Modifier.testTag("confirm_import_backup_button")
                ) { Text("استعادة الآن") }
            },
            dismissButton = {
                TextButton(onClick = onDismissRestoreBackup) { Text("إلغاء") }
            }
        )
    }

    if (showCloudRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showCloudRestoreConfirm = false },
            title = { Text("استعادة البيانات من الإيميل", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("سيتم استبدال البيانات المحلية على هذا الجهاز بنسخة المحطة المحفوظة في إيميلك (${firebaseUser?.email ?: ""}):")
                    authUiState.cloudMeta?.let { meta ->
                        val financePart = if (meta.financeCount > 0) " • ${meta.financeCount} قيد مالي" else ""
                        Text(
                            text = "• ${meta.subscriberCount} مشترك • ${meta.scheduleCount} سجل وترسة\n• ${meta.operationCount} صيانة وTDS • ${meta.planCount} باقة • ${meta.staffCount} موظف$financePart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showCloudRestoreConfirm = false
                    onRestoreFromCloudClick()
                }) { Text("استعادة الآن") }
            },
            dismissButton = {
                TextButton(onClick = { showCloudRestoreConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}
