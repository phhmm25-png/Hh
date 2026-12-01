package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.SubscriberEntity
import com.example.ui.theme.DarkStatusExpiredRed
import com.example.ui.theme.DarkStatusExpiredRedBg
import com.example.ui.theme.DarkStatusExpiredRedText
import com.example.ui.theme.DarkStatusSafeGreen
import com.example.ui.theme.DarkStatusSafeGreenBg
import com.example.ui.theme.DarkStatusSafeGreenText
import com.example.ui.theme.DarkStatusWarningYellow
import com.example.ui.theme.DarkStatusWarningYellowBg
import com.example.ui.theme.DarkStatusWarningYellowText
import com.example.ui.theme.StatusExpiredRed
import com.example.ui.theme.StatusExpiredRedBg
import com.example.ui.theme.StatusExpiredRedText
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusSafeGreenBg
import com.example.ui.theme.StatusSafeGreenText
import com.example.ui.theme.StatusWarningYellow
import com.example.ui.theme.StatusWarningYellowBg
import com.example.ui.theme.StatusWarningYellowText
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

private const val MILLIS_PER_DAY = 86_400_000L
private const val WARNING_THRESHOLD_DAYS = 3

enum class SubscriptionStatusLevel(val label: String) {
    SAFE_GREEN("ساري"),
    EXPIRING_YELLOW("قرب الانتهاء"),
    EXPIRED_RED("منتهي"),
    INACTIVE("متوقف")
}

data class SubscriptionCountdownInfo(
    val daysRemaining: Int,
    val intervalDays: Int,
    val lastRenewalMillis: Long?,
    val expiryMillis: Long,
    val statusLevel: SubscriptionStatusLevel,
    val circleMainText: String,
    val circleSubText: String?,
    val shortStatusLabel: String,
    val detailedStatusText: String,
    val progressFraction: Float
)

data class SubscriptionStatusColors(
    val ringColor: Color,
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color
)

@Composable
fun rememberCurrentDayMillis(): Long {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(nowMillis) {
        val nextMidnight = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }
        val waitMillis = (nextMidnight.timeInMillis - nowMillis).coerceAtLeast(1_000L)
        delay(waitMillis)
        nowMillis = System.currentTimeMillis()
    }

    return nowMillis
}

private fun toLocalCalendarDayNumber(epochMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val year = localCal.get(Calendar.YEAR)
    val month = localCal.get(Calendar.MONTH)
    val day = localCal.get(Calendar.DAY_OF_MONTH)
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(year, month, day, 0, 0, 0)
    }
    return utcCal.timeInMillis / MILLIS_PER_DAY
}

fun computeSubscriptionCountdown(
    subscriber: SubscriberEntity,
    nowMillis: Long = System.currentTimeMillis()
): SubscriptionCountdownInfo {
    val interval = subscriber.supplyIntervalDays.coerceAtLeast(1)
    val lastRenewal = subscriber.lastSupplyEpochMillis?.takeIf { it > 0L }
    val expiryMillis = when {
        subscriber.nextSupplyEpochMillis != null && subscriber.nextSupplyEpochMillis > 0L ->
            subscriber.nextSupplyEpochMillis
        lastRenewal != null ->
            lastRenewal + (interval * MILLIS_PER_DAY)
        else ->
            subscriber.createdAt + (interval * MILLIS_PER_DAY)
    }

    val diffDays = (toLocalCalendarDayNumber(expiryMillis) - toLocalCalendarDayNumber(nowMillis)).toInt()

    val statusLevel = when {
        !subscriber.active -> SubscriptionStatusLevel.INACTIVE
        diffDays > WARNING_THRESHOLD_DAYS -> SubscriptionStatusLevel.SAFE_GREEN
        diffDays in 0..WARNING_THRESHOLD_DAYS -> SubscriptionStatusLevel.EXPIRING_YELLOW
        else -> SubscriptionStatusLevel.EXPIRED_RED
    }

    val circleMainText: String
    val circleSubText: String?
    val shortStatusLabel: String
    val detailedStatusText: String

    when {
        !subscriber.active -> {
            circleMainText = "متوقف"
            circleSubText = null
            shortStatusLabel = "اشتراك متوقف"
            detailedStatusText = "الحساب متوقف حالياً ولا يتم احتساب مدة الاشتراك."
        }
        diffDays > WARNING_THRESHOLD_DAYS -> {
            circleMainText = "$diffDays"
            circleSubText = "يوم"
            shortStatusLabel = "متبقي $diffDays يوم"
            detailedStatusText = "الاشتراك ساري ومتبقي $diffDays يوم على الانتهاء."
        }
        diffDays in 1..WARNING_THRESHOLD_DAYS -> {
            circleMainText = "$diffDays"
            circleSubText = "يوم"
            shortStatusLabel = if (diffDays == 1) "باقي يوم واحد" else "باقي $diffDays أيام"
            detailedStatusText = "اقترب موعد انتهاء الاشتراك ($shortStatusLabel)."
        }
        diffDays == 0 -> {
            circleMainText = "اليوم"
            circleSubText = null
            shortStatusLabel = "ينتهي اليوم"
            detailedStatusText = "موعد انتهاء وتجديد الاشتراك اليوم."
        }
        else -> {
            val overdue = abs(diffDays)
            circleMainText = "-${overdue}ي"
            circleSubText = "منتهي"
            shortStatusLabel = "منتهي منذ $overdue يوم"
            detailedStatusText = "انتهى الاشتراك وتجاوز الموعد منذ $overdue يوم."
        }
    }

    val progressFraction = when (statusLevel) {
        SubscriptionStatusLevel.INACTIVE -> 0f
        SubscriptionStatusLevel.EXPIRED_RED -> 1f
        SubscriptionStatusLevel.SAFE_GREEN,
        SubscriptionStatusLevel.EXPIRING_YELLOW -> {
            (diffDays.toFloat() / interval.toFloat()).coerceIn(0.08f, 1f)
        }
    }

    return SubscriptionCountdownInfo(
        daysRemaining = diffDays,
        intervalDays = interval,
        lastRenewalMillis = lastRenewal,
        expiryMillis = expiryMillis,
        statusLevel = statusLevel,
        circleMainText = circleMainText,
        circleSubText = circleSubText,
        shortStatusLabel = shortStatusLabel,
        detailedStatusText = detailedStatusText,
        progressFraction = progressFraction
    )
}

@Composable
fun rememberSubscriptionStatusColors(level: SubscriptionStatusLevel): SubscriptionStatusColors {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val outline = MaterialTheme.colorScheme.outline
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    return when (level) {
        SubscriptionStatusLevel.SAFE_GREEN -> if (isDark) {
            SubscriptionStatusColors(
                ringColor = DarkStatusSafeGreen,
                containerColor = DarkStatusSafeGreenBg,
                contentColor = DarkStatusSafeGreenText,
                borderColor = DarkStatusSafeGreen.copy(alpha = 0.55f)
            )
        } else {
            SubscriptionStatusColors(
                ringColor = StatusSafeGreen,
                containerColor = StatusSafeGreenBg,
                contentColor = StatusSafeGreenText,
                borderColor = StatusSafeGreen.copy(alpha = 0.45f)
            )
        }

        SubscriptionStatusLevel.EXPIRING_YELLOW -> if (isDark) {
            SubscriptionStatusColors(
                ringColor = DarkStatusWarningYellow,
                containerColor = DarkStatusWarningYellowBg,
                contentColor = DarkStatusWarningYellowText,
                borderColor = DarkStatusWarningYellow.copy(alpha = 0.65f)
            )
        } else {
            SubscriptionStatusColors(
                ringColor = StatusWarningYellow,
                containerColor = StatusWarningYellowBg,
                contentColor = StatusWarningYellowText,
                borderColor = StatusWarningYellow.copy(alpha = 0.7f)
            )
        }

        SubscriptionStatusLevel.EXPIRED_RED -> if (isDark) {
            SubscriptionStatusColors(
                ringColor = DarkStatusExpiredRed,
                containerColor = DarkStatusExpiredRedBg,
                contentColor = DarkStatusExpiredRedText,
                borderColor = DarkStatusExpiredRed.copy(alpha = 0.7f)
            )
        } else {
            SubscriptionStatusColors(
                ringColor = StatusExpiredRed,
                containerColor = StatusExpiredRedBg,
                contentColor = StatusExpiredRedText,
                borderColor = StatusExpiredRed.copy(alpha = 0.6f)
            )
        }

        SubscriptionStatusLevel.INACTIVE -> SubscriptionStatusColors(
            ringColor = outline,
            containerColor = surfaceVariant,
            contentColor = onSurfaceVariant,
            borderColor = outline.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun SubscriptionCountdownCircle(
    info: SubscriptionCountdownInfo,
    size: Dp = 54.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = rememberSubscriptionStatusColors(info.statusLevel)
    val trackColor = colors.ringColor.copy(alpha = 0.22f)
    val clickModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
    } else {
        Modifier.clip(CircleShape)
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier)
            .semantics { contentDescription = info.shortStatusLabel },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 3.5.dp.toPx()
            val inset = strokePx / 2f
            drawCircle(
                color = colors.containerColor,
                radius = (this.size.minDimension / 2f) - strokePx
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(
                    this.size.width - strokePx,
                    this.size.height - strokePx
                ),
                style = Stroke(width = strokePx)
            )
            if (info.progressFraction > 0f) {
                drawArc(
                    color = colors.ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * info.progressFraction,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        this.size.width - strokePx,
                        this.size.height - strokePx
                    ),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = info.circleMainText,
                fontSize = when {
                    info.circleSubText == null -> 11.sp
                    info.circleMainText.length >= 4 -> 12.sp
                    else -> 14.sp
                },
                lineHeight = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            if (info.circleSubText != null) {
                Text(
                    text = info.circleSubText,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.contentColor.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SubscriptionDetailsDialog(
    subscriber: SubscriberEntity,
    countdown: SubscriptionCountdownInfo,
    currency: String,
    canManage: Boolean,
    onDismiss: () -> Unit,
    onRenewFromToday: (intervalDays: Int) -> Unit,
    onUpdateIntervalOnly: (intervalDays: Int) -> Unit
) {
    val colors = rememberSubscriptionStatusColors(countdown.statusLevel)
    var intervalStr by remember(subscriber.id, subscriber.supplyIntervalDays) {
        mutableStateOf(
            if (subscriber.supplyIntervalDays > 0) subscriber.supplyIntervalDays.toString() else "30"
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingRenewDays by remember { mutableStateOf<Int?>(null) }
    val parsedInterval = intervalStr.toIntOrNull()?.takeIf { it > 0 }
    val previewNowMillis = rememberCurrentDayMillis()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SubscriptionCountdownCircle(
                    info = countdown,
                    size = 64.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "خزان #${subscriber.tankNumber} • ${subscriber.fullName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = countdown.shortStatusLabel,
                        containerColor = colors.containerColor,
                        contentColor = colors.contentColor,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.containerColor.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, colors.borderColor)
                ) {
                    Text(
                        text = countdown.detailedStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.contentColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val capLabel = if (subscriber.isExternalTank) {
                            "خارجي ${subscriber.tankCapacityLiters} لتر"
                        } else {
                            "${subscriber.tankCapacityLiters} لتر"
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("النوع / السعة:", style = MaterialTheme.typography.bodySmall)
                            Text(capLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        if (subscriber.planNameSnapshot.isNotBlank()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("الباقة:", style = MaterialTheme.typography.bodySmall)
                                Text(subscriber.planNameSnapshot, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("مدة الاشتراك:", style = MaterialTheme.typography.bodySmall)
                            Text("${countdown.intervalDays} يوم", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("آخر ترسة:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = formatArabicFullTarsaStamp(countdown.lastRenewalMillis),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).padding(start = 8.dp)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("تاريخ الانتهاء القادم:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = formatArabicDate(countdown.expiryMillis),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.contentColor
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("قيمة الاشتراك:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = formatAmount(subscriber.monthlyFee, currency),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (canManage) {
                    HorizontalDivider()
                    Text(
                        text = "تحديث أو تجديد مدة الاشتراك:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30).forEach { presetDays ->
                            item(key = presetDays) {
                                FilterChip(
                                    selected = parsedInterval == presetDays,
                                    onClick = {
                                        intervalStr = presetDays.toString()
                                        errorMsg = null
                                    },
                                    label = { Text("$presetDays يوم") },
                                    modifier = Modifier.testTag("interval_preset_$presetDays")
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = intervalStr,
                        onValueChange = {
                            intervalStr = it.filter(Char::isDigit)
                            errorMsg = null
                        },
                        label = { Text("مدة الاشتراك (بالأيام)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subscription_interval_days_input")
                    )

                    if (parsedInterval != null) {
                        val previewRenewExpiry = previewNowMillis + (parsedInterval * MILLIS_PER_DAY)
                        val baseExistingMillis = countdown.lastRenewalMillis ?: previewNowMillis
                        val previewAdjustedExpiry = baseExistingMillis + (parsedInterval * MILLIS_PER_DAY)
                        val adjustedRemainingDays =
                            (toLocalCalendarDayNumber(previewAdjustedExpiry) - toLocalCalendarDayNumber(previewNowMillis)).toInt()
                        val adjustedStatusText = when {
                            adjustedRemainingDays > 0 -> "متبقي $adjustedRemainingDays يوم"
                            adjustedRemainingDays == 0 -> "ينتهي اليوم"
                            else -> "منتهي منذ ${abs(adjustedRemainingDays)} يوم"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "عند التجديد من اليوم ($parsedInterval يوم): متبقي $parsedInterval يوم • ينتهي بتاريخ ${formatArabicDate(previewRenewExpiry)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "عند تعديل المدة فقط ($parsedInterval يوم): $adjustedStatusText • ينتهي بتاريخ ${formatArabicDate(previewAdjustedExpiry)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (errorMsg != null) {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            val days = parsedInterval
                            if (days == null) {
                                errorMsg = "يرجى إدخال عدد أيام صحيح أكبر من صفر"
                                return@Button
                            }
                            pendingRenewDays = days
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.ringColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("renew_subscription_now_button")
                    ) {
                        Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تجديد الاشتراك من اليوم (${parsedInterval ?: countdown.intervalDays} يوم)")
                    }

                    OutlinedButton(
                        onClick = {
                            val days = parsedInterval
                            if (days == null) {
                                errorMsg = "يرجى إدخال عدد أيام صحيح أكبر من صفر"
                                return@OutlinedButton
                            }
                            onUpdateIntervalOnly(days)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_subscription_interval_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ تعديل المدة فقط")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )

    pendingRenewDays?.let { confirmDays ->
        val newExpiryMillis = previewNowMillis + (confirmDays * MILLIS_PER_DAY)
        AlertDialog(
            onDismissRequest = { pendingRenewDays = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = "تأكيد تجديد الاشتراك",
                        tint = colors.ringColor
                    )
                    Text(
                        text = "تأكيد تجديد الاشتراك",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "سيتم تجديد الاشتراك من اليوم وإضافة ترسة جديدة في سجل المشترك وتحديث تاريخ الانتهاء وفق التفاصيل التالية:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("المشترك / الخزان:", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "خزان #${subscriber.tankNumber} • ${subscriber.fullName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("مدة التجديد:", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "$confirmDays يوم",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("تاريخ التجديد:", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${formatArabicWeekday(previewNowMillis)} • ${formatArabicDate(previewNowMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("تاريخ الانتهاء الجديد:", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = formatArabicDate(newExpiryMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (subscriber.monthlyFee > 0.0) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("قيمة الاشتراك:", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = formatAmount(subscriber.monthlyFee, currency),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRenewDays = null
                        onRenewFromToday(confirmDays)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.ringColor),
                    modifier = Modifier.testTag("confirm_renew_subscription_button")
                ) {
                    Text("تأكيد التجديد")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRenewDays = null },
                    modifier = Modifier.testTag("cancel_renew_subscription_button")
                ) {
                    Text("إلغاء / تراجع")
                }
            }
        )
    }
}
