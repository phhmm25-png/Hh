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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AiAssistantMessage
import com.example.data.firebase.StationAiAssistantRepository
import com.example.ui.AiSummaryUiState
import com.example.ui.OfflineDailyBriefing
import com.example.ui.SmartAlertCategory
import com.example.ui.SmartAlertItem
import com.example.ui.SmartAlertSeverity
import com.example.ui.components.StatusPill
import com.example.ui.theme.DarkStatusExpiredRed
import com.example.ui.theme.DarkStatusExpiredRedBg
import com.example.ui.theme.DarkStatusExpiredRedText
import com.example.ui.theme.DarkStatusWarningYellow
import com.example.ui.theme.DarkStatusWarningYellowBg
import com.example.ui.theme.DarkStatusWarningYellowText
import com.example.ui.theme.StatusExpiredRed
import com.example.ui.theme.StatusExpiredRedBg
import com.example.ui.theme.StatusExpiredRedText
import com.example.ui.theme.StatusWarningYellow
import com.example.ui.theme.StatusWarningYellowBg
import com.example.ui.theme.StatusWarningYellowText

@Composable
fun SmartAssistantScreen(
    briefing: OfflineDailyBriefing,
    aiSummaryState: AiSummaryUiState,
    chatMessages: List<AiAssistantMessage>,
    isChatBusy: Boolean,
    chatError: String?,
    onGenerateAiSummary: () -> Unit,
    onAskQuestion: (String) -> Unit,
    onClearChat: () -> Unit,
    onNavigateToSubscribers: () -> Unit,
    onNavigateToMaintenance: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val isOnline = remember(aiSummaryState, chatMessages.size, chatError) {
        StationAiAssistantRepository.isNetworkAvailable(context)
    }
    var questionText by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "رتّب أولويات الشغل اليوم",
        "منو يحتاج تجديد اشتراك؟",
        "قيّم حالة الفلاتر وفحص TDS",
        "ملخص حالة المشتركين والمحطة"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Offline-First Daily Work Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "ملخص الشغل اليومي الذكي",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = briefing.headline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            text = "يعمل أوفلاين",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        briefing.prioritySteps.forEachIndexed { idx, step ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Gemini AI Summary button & live output
                    Button(
                        onClick = onGenerateAiSummary,
                        enabled = aiSummaryState !is AiSummaryUiState.Loading &&
                            aiSummaryState !is AiSummaryUiState.Streaming,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_generate_summary_button")
                    ) {
                        if (aiSummaryState is AiSummaryUiState.Loading ||
                            aiSummaryState is AiSummaryUiState.Streaming
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جاري التلخيص بالذكاء الاصطناعي...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("تحليل وتلخيص ذكي عبر Gemini (عند توفر الإنترنت)")
                        }
                    }

                    when (aiSummaryState) {
                        is AiSummaryUiState.Idle -> Unit
                        is AiSummaryUiState.Loading -> {
                            Text(
                                text = "يتم قراءة حالة المحطة وتجهيز التوصيات...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is AiSummaryUiState.Streaming -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = aiSummaryState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AiSummaryUiState.Success -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_summary_result")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "توصية المساعد الذكي (Gemini)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(
                                            onClick = onGenerateAiSummary,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = "تحديث التلخيص", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(
                                        text = aiSummaryState.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        is AiSummaryUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = aiSummaryState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Automatic Smart Alerts Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "التنبيهات الذكية التلقائية (${briefing.alerts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (briefing.urgentCount > 0) {
                    StatusPill(
                        text = "${briefing.urgentCount} عاجل",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        if (briefing.alerts.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = "كل الاشتراكات والفلاتر وفحوصات TDS في حالة ممتازة ولا توجد تنبيهات عاجلة.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(briefing.alerts, key = { it.id }) { alert ->
                SmartAlertCard(
                    alert = alert,
                    onActionClick = {
                        when (alert.category) {
                            SmartAlertCategory.SUBSCRIPTION_EXPIRED,
                            SmartAlertCategory.SUBSCRIPTION_EXPIRING -> onNavigateToSubscribers()
                            SmartAlertCategory.FILTER_CHANGE,
                            SmartAlertCategory.CHEMICAL_WASH,
                            SmartAlertCategory.TDS_WATER,
                            SmartAlertCategory.STATION_MAINTENANCE -> onNavigateToMaintenance()
                        }
                    }
                )
            }
        }

        // 3. Interactive AI Q&A Section (Online Gemini + Offline Notice)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (isOnline) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text(
                                    text = "اسأل المساعد الذكي",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isOnline) "متصل بالإنترنت — استفسر عن أي تفصيل بالمحطة" else "أوفلاين — الاستفسار السحابي يتطلب إنترنت بينما التنبيهات والملخص تعمل محلياً",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (chatMessages.isNotEmpty()) {
                            IconButton(onClick = onClearChat) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "مسح المحادثة")
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickPrompts) { prompt ->
                            FilterChip(
                                selected = false,
                                onClick = { onAskQuestion(prompt) },
                                enabled = !isChatBusy,
                                label = { Text(prompt) }
                            )
                        }
                    }

                    chatMessages.forEach { msg ->
                        Surface(
                            color = if (msg.isUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (msg.isUser) "أنت" else "المساعد الذكي",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (msg.isUser) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    if (chatError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = chatError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = questionText,
                            onValueChange = { questionText = it },
                            placeholder = { Text("اكتب سؤالك للمساعد الذكي...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_question_input")
                        )
                        Button(
                            onClick = {
                                val q = questionText.trim()
                                if (q.isNotEmpty()) {
                                    onAskQuestion(q)
                                    questionText = ""
                                }
                            },
                            enabled = !isChatBusy && questionText.isNotBlank(),
                            contentPadding = PaddingValues(14.dp),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("ai_send_button")
                        ) {
                            if (isChatBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال السؤال")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartAlertCard(
    alert: SmartAlertItem,
    onActionClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val (bg, content, border) = when (alert.severity) {
        SmartAlertSeverity.URGENT -> if (isDark) {
            Triple(DarkStatusExpiredRedBg, DarkStatusExpiredRedText, DarkStatusExpiredRed.copy(alpha = 0.65f))
        } else {
            Triple(StatusExpiredRedBg, StatusExpiredRedText, StatusExpiredRed.copy(alpha = 0.55f))
        }
        SmartAlertSeverity.WARNING -> if (isDark) {
            Triple(DarkStatusWarningYellowBg, DarkStatusWarningYellowText, DarkStatusWarningYellow.copy(alpha = 0.65f))
        } else {
            Triple(StatusWarningYellowBg, StatusWarningYellowText, StatusWarningYellow.copy(alpha = 0.65f))
        }
        SmartAlertSeverity.INFO -> Triple(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    }

    val icon = when (alert.category) {
        SmartAlertCategory.SUBSCRIPTION_EXPIRED,
        SmartAlertCategory.SUBSCRIPTION_EXPIRING -> Icons.Rounded.People
        SmartAlertCategory.FILTER_CHANGE,
        SmartAlertCategory.CHEMICAL_WASH,
        SmartAlertCategory.TDS_WATER,
        SmartAlertCategory.STATION_MAINTENANCE -> Icons.Rounded.Build
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when (alert.severity) {
                    SmartAlertSeverity.URGENT -> Icons.Rounded.ErrorOutline
                    SmartAlertSeverity.WARNING -> Icons.Rounded.WarningAmber
                    SmartAlertSeverity.INFO -> Icons.Rounded.Info
                },
                contentDescription = alert.severity.arabicLabel,
                tint = content
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = content
                )
                Text(
                    text = alert.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.9f)
                )
            }
            OutlinedButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(alert.actionLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
