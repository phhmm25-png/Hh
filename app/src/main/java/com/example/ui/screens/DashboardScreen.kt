package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StationSettings
import com.example.ui.ActiveOperatorState
import com.example.ui.AuthUiState
import com.example.ui.DashboardMetrics
import com.example.ui.OfflineDailyBriefing
import com.example.ui.StationMaintenanceSummary
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KpiSummaryCard
import com.example.ui.components.StationHeroBackgroundImage
import com.example.ui.components.StationLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatArabicDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    settings: StationSettings,
    metrics: DashboardMetrics,
    authUiState: AuthUiState,
    activeOperator: ActiveOperatorState,
    maintenanceSummary: StationMaintenanceSummary,
    dailyBriefing: OfflineDailyBriefing,
    plansCount: Int,
    staffCount: Int,
    onAddSubscriberClick: () -> Unit,
    onOpenSmartAssistantClick: () -> Unit,
    onOpenMaintenanceClick: () -> Unit,
    onOpenPlansClick: () -> Unit,
    onOpenStaffClick: () -> Unit,
    onSwitchOperatorClick: () -> Unit,
    onNavigateToSubscribers: () -> Unit,
    onNavigateToBackupAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSignedIn = authUiState.firebaseUser != null || authUiState.cachedSession.hasSession
    val emailOrName = authUiState.firebaseUser?.email?.ifBlank { null }
        ?: authUiState.firebaseUser?.displayName
        ?: authUiState.cachedSession.email.takeIf { it.isNotBlank() }
        ?: authUiState.cachedSession.displayName.takeIf { it.isNotBlank() }
        ?: "ربط الإيميل للمزامنة"
    val accountLabel = when {
        authUiState.isCloudBusy -> "جاري المزامنة..."
        authUiState.firebaseUser != null && settings.pendingCloudSync -> "$emailOrName • بانتظار المزامنة"
        else -> emailOrName
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val heroMinHeight = if (isWide) 232.dp else 206.dp
        val heroLogoSize = if (isWide) 62.dp else 54.dp
        val heroShadow = Shadow(
            color = Color.Black.copy(alpha = 0.72f),
            offset = Offset(0f, 2f),
            blurRadius = 5f
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(if (isWide) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Station Hero Card with HD photo, Station Logo, and sharp dark scrim
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_hero_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = heroMinHeight)
                    ) {
                        StationHeroBackgroundImage(
                            heroPath = settings.stationHeroPath,
                            stationName = settings.stationName,
                            modifier = Modifier.matchParentSize()
                        )
                        // Elegant dark multi-stop scrim so white typography pops with 100% clarity
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color(0xFF061018).copy(alpha = 0.44f),
                                        0.38f to Color(0xFF050D14).copy(alpha = 0.62f),
                                        0.72f to Color(0xFF040A10).copy(alpha = 0.86f),
                                        1.0f to Color(0xFF03070C).copy(alpha = 0.94f)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = heroMinHeight)
                                .padding(if (isWide) 20.dp else 16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = Color(0xFF0C2E2A).copy(alpha = 0.86f),
                                    contentColor = Color(0xFFE0FFF9),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color(0xFF5CE1C9).copy(alpha = 0.42f))
                                ) {
                                    Text(
                                        text = "يعمل أوفلاين بالكامل",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.48f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onNavigateToBackupAccount)
                                        .testTag("hero_account_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                            contentDescription = "حالة الحساب",
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = accountLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.size(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StationLogoBadge(
                                        logoPath = settings.stationLogoPath,
                                        fallbackHeroPath = settings.stationHeroPath,
                                        stationName = settings.stationName,
                                        size = heroLogoSize,
                                        cornerRadius = 14.dp,
                                        borderColor = Color.White.copy(alpha = 0.82f),
                                        modifier = Modifier.testTag("hero_station_logo")
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "سوبرا — ${settings.stationName}",
                                            style = (if (isWide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall)
                                                .copy(shadow = heroShadow),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "إدارة المشتركين والاشتراكات وصيانة المحطة (${metrics.totalSubscribers} خزان مسجل)",
                                            style = MaterialTheme.typography.bodySmall.copy(shadow = heroShadow),
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.96f)
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.50f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onSwitchOperatorClick)
                                        .testTag("hero_operator_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = "تبديل المشغل",
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "المشغل: ${activeOperator.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

        // 2. KPI 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiSummaryCard(
                        title = "المشتركون / الخزانات",
                        value = "${metrics.totalSubscribers}",
                        subtitle = "النشطون: ${metrics.activeSubscribers}",
                        icon = Icons.Rounded.People,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToSubscribers)
                    )
                    KpiSummaryCard(
                        title = "اشتراكات تحتاج متابعة",
                        value = "${dailyBriefing.expiredSubCount + dailyBriefing.expiringSubCount}",
                        subtitle = "منتهية: ${dailyBriefing.expiredSubCount} • قريبة: ${dailyBriefing.expiringSubCount}",
                        icon = Icons.Rounded.NotificationsActive,
                        accentColor = if (dailyBriefing.expiredSubCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        containerColor = if (dailyBriefing.expiredSubCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToSubscribers)
                    )
                }
            }
        }

        // 3. Quick Actions Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "إجراءات سريعة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        QuickActionPill(
                            label = "المساعد الذكي",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = onOpenSmartAssistantClick,
                            testTag = "dash_smart_assistant"
                        )
                    }
                    if (activeOperator.canManageSubscribers) {
                        item {
                            QuickActionPill(
                                label = "إضافة مشترك",
                                icon = Icons.Rounded.Add,
                                onClick = onAddSubscriberClick,
                                testTag = "dash_add_subscriber"
                            )
                        }
                    }
                    item {
                        QuickActionPill(
                            label = "صيانة المحطة وTDS",
                            icon = Icons.Rounded.Build,
                            onClick = onOpenMaintenanceClick,
                            testTag = "dash_maintenance"
                        )
                    }
                    item {
                        QuickActionPill(
                            label = "الباقات ($plansCount)",
                            icon = Icons.Rounded.Inventory2,
                            onClick = onOpenPlansClick,
                            testTag = "dash_plans"
                        )
                    }
                    item {
                        QuickActionPill(
                            label = "الموظفون ($staffCount)",
                            icon = Icons.Rounded.Badge,
                            onClick = onOpenStaffClick,
                            testTag = "dash_staff"
                        )
                    }
                    item {
                        QuickActionPill(
                            label = "نسخ احتياطي وحساب",
                            icon = Icons.Rounded.Backup,
                            onClick = onNavigateToBackupAccount,
                            testTag = "dash_backup"
                        )
                    }
                }
            }
        }

        // 3a. Smart AI Assistant & Proactive Alerts Banner
        item {
            val hasUrgent = dailyBriefing.urgentCount > 0
            val hasWarning = dailyBriefing.warningCount > 0
            val borderColor = when {
                hasUrgent -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                hasWarning -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            }
            val iconBg = when {
                hasUrgent -> MaterialTheme.colorScheme.errorContainer
                hasWarning -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.tertiaryContainer
            }
            val iconTint = when {
                hasUrgent -> MaterialTheme.colorScheme.error
                hasWarning -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.tertiary
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSmartAssistantClick)
                    .testTag("dash_smart_assistant_card")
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "المساعد الذكي",
                            tint = iconTint
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "المساعد والتنبيهات الذكية",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (dailyBriefing.urgentCount + dailyBriefing.warningCount > 0) {
                                StatusPill(
                                    text = "${dailyBriefing.urgentCount + dailyBriefing.warningCount} تنبيه",
                                    containerColor = iconBg,
                                    contentColor = iconTint
                                )
                            }
                        }
                        Text(
                            text = dailyBriefing.headline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3b. Station Maintenance, Filters, Chemical Wash & TDS Card
        item {
            val tdsOp = maintenanceSummary.latestTdsCheck
            val tdsText = tdsOp?.tdsPpm?.let { ppm ->
                val v = if (ppm % 1.0 == 0.0) ppm.toInt().toString() else ppm.toString()
                "TDS: $v ppm"
            } ?: "TDS: غير مسجل"
            val filterText = maintenanceSummary.latestFilterChange?.let {
                "فلاتر: ${formatArabicDate(it.recordedAtMillis)}"
            } ?: "فلاتر: غير مسجل"
            val washText = maintenanceSummary.latestChemicalWash?.let {
                "غسيل: ${formatArabicDate(it.recordedAtMillis)}"
            } ?: "غسيل: غير مسجل"

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMaintenanceClick)
                    .testTag("dash_maintenance_card")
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "صيانة المحطة",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "صيانة المحطة والفلاتر والغسيل الكيميائي وفحص TDS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$tdsText • $filterText • $washText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (metrics.totalSubscribers == 0) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.People,
                    title = "ابدأ بإضافة المشتركين الحقيقيين",
                    description = "اضغط على إضافة مشترك لإدخال بيانات المشتركين الحقيقيين والعمل فوراً بدون إنترنت.",
                    actionLabel = if (activeOperator.canManageSubscribers) "إضافة مشترك" else null,
                    onAction = if (activeOperator.canManageSubscribers) onAddSubscriberClick else null
                )
            }
        }
    }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}
