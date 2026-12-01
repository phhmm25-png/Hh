package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.DeviceMediaLocationHelper
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.data.local.SubscriptionPlanEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatAmount(amount: Double, currency: String): String {
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    }
    return "${nf.format(amount)} $currency"
}

fun formatArabicDate(millis: Long?): String {
    if (millis == null || millis <= 0L) return "غير محدد"
    val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US)
    return fmt.format(Date(millis))
}

fun formatArabicDateTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "غير محدد"
    val fmt = SimpleDateFormat("yyyy/MM/dd  hh:mm a", Locale.US)
    return fmt.format(Date(millis))
}

fun formatArabicWeekday(millis: Long?): String {
    if (millis == null || millis <= 0L) return "غير محدد"
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> "الأحد"
        Calendar.MONDAY -> "الإثنين"
        Calendar.TUESDAY -> "الثلاثاء"
        Calendar.WEDNESDAY -> "الأربعاء"
        Calendar.THURSDAY -> "الخميس"
        Calendar.FRIDAY -> "الجمعة"
        Calendar.SATURDAY -> "السبت"
        else -> "غير محدد"
    }
}

fun formatArabicTimeOnly(millis: Long?): String {
    if (millis == null || millis <= 0L) return "غير محدد"
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val hour12 = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    val minute = cal.get(Calendar.MINUTE)
    val period = if (cal.get(Calendar.AM_PM) == Calendar.AM) "صباحاً" else "مساءً"
    return String.format(Locale.US, "%02d:%02d %s", hour12, minute, period)
}

fun formatArabicFullTarsaStamp(millis: Long?): String {
    if (millis == null || millis <= 0L) return "لم تُسجّل ترسة بعد"
    return "ترس بيوم ${formatArabicWeekday(millis)} • ${formatArabicDate(millis)} • ${formatArabicTimeOnly(millis)}"
}

fun parsePhoneNumbers(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("|", ",", "،", ";", "\n", "/")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}

fun joinPhoneNumbers(phones: List<String>): String {
    return phones.map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(" | ")
}

@Composable
fun SubscriberAvatar(
    photoPath: String,
    tankNumber: Int,
    active: Boolean,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = photoPath) {
        value = if (photoPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                DeviceMediaLocationHelper.loadScaledBitmapFromFile(photoPath, 384)
            }
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "صورة المشترك خزان #$tankNumber",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                contentColor = Color.White,
                shape = RoundedCornerShape(topStart = 8.dp),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = "#$tankNumber",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        } else {
            Text(
                text = "#$tankNumber",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StationLogoBadge(
    logoPath: String,
    fallbackHeroPath: String = "",
    stationName: String,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedPath = remember(logoPath, fallbackHeroPath) {
        when {
            logoPath.isNotBlank() && File(logoPath).exists() -> logoPath
            fallbackHeroPath.isNotBlank() && File(fallbackHeroPath).exists() -> fallbackHeroPath
            else -> ""
        }
    }
    val customBitmap by produceState<Bitmap?>(initialValue = null, key1 = resolvedPath) {
        value = if (resolvedPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                DeviceMediaLocationHelper.loadHighQualityBitmapFromFile(resolvedPath, maxSizePx = 768)
            }
        } else {
            null
        }
    }
    val defaultLogoBitmap = remember(context) {
        ImageBitmap.imageResource(context.resources, R.drawable.ic_supra_foreground)
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = modifier.size(size)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap!!.asImageBitmap(),
                contentDescription = "لوغو $stationName",
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                bitmap = defaultLogoBitmap,
                contentDescription = "لوغو $stationName",
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                    }
            )
        }
    }
}

@Composable
fun StationHeroBackgroundImage(
    heroPath: String,
    stationName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedHeroPath = remember(heroPath) {
        heroPath.takeIf { it.isNotBlank() && File(it).exists() } ?: ""
    }
    val customHeroBitmap by produceState<Bitmap?>(initialValue = null, key1 = resolvedHeroPath) {
        value = if (resolvedHeroPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                DeviceMediaLocationHelper.loadHighQualityBitmapFromFile(resolvedHeroPath, maxSizePx = 2400)
            }
        } else {
            null
        }
    }
    val defaultHeroBitmap = remember(context) {
        ImageBitmap.imageResource(context.resources, R.drawable.img_station_hero)
    }

    Image(
        bitmap = customHeroBitmap?.asImageBitmap() ?: defaultHeroBitmap,
        contentDescription = "صورة $stationName",
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.High,
        modifier = modifier
    )
}

@Composable
fun KpiSummaryCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = onAction) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun SubscriberFormDialog(
    initial: SubscriberEntity?,
    suggestedTankNumber: Int,
    defaults: StationSettings,
    plans: List<SubscriptionPlanEntity>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        tankNumber: Int,
        fullName: String,
        phone: String,
        zone: String,
        capacity: Int,
        isExternalTank: Boolean,
        monthlyFee: Double,
        balanceDue: Double,
        intervalDays: Int,
        active: Boolean,
        notes: String,
        photoPath: String,
        locationAddress: String,
        latitude: Double?,
        longitude: Double?,
        planId: Long?,
        planNameSnapshot: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tankStr by remember { mutableStateOf((initial?.tankNumber ?: suggestedTankNumber).toString()) }
    var name by remember { mutableStateOf(initial?.fullName ?: "") }
    val phoneEntries = remember {
        mutableStateListOf<String>().apply {
            val parsed = parsePhoneNumbers(initial?.phone)
            if (parsed.isEmpty()) add("") else addAll(parsed)
        }
    }
    var nearestLandmark by remember {
        mutableStateOf(initial?.zone?.takeUnless { it == "القطاع الأول" } ?: defaults.defaultLandmark)
    }
    val initialSelectedPlan = remember(initial, plans, defaults.defaultPlanId) {
        if (initial == null && defaults.defaultPlanId > 0L) {
            plans.firstOrNull { it.id == defaults.defaultPlanId && it.active }
        } else null
    }
    fun defaultFeeAndIntervalForCapacity(capacityLiters: Int): Pair<String, String>? {
        return when (capacityLiters) {
            500 -> "10000" to "30"
            250 -> "5000" to "15"
            else -> null
        }
    }

    val initialCapacity = initial?.tankCapacityLiters
        ?: initialSelectedPlan?.capacityLiters
        ?: defaults.defaultCapacityLiters
    val initialPresetPair = remember(initial, initialSelectedPlan, defaults.defaultCapacityLiters, defaults.defaultMonthlyFee) {
        if (initial == null && initialSelectedPlan == null && defaults.defaultMonthlyFee <= 0.0) {
            defaultFeeAndIntervalForCapacity(initialCapacity)
        } else {
            null
        }
    }

    var selectedPlanId by remember { mutableStateOf(initial?.planId ?: initialSelectedPlan?.id) }
    var selectedPlanName by remember { mutableStateOf(initial?.planNameSnapshot ?: initialSelectedPlan?.name ?: "") }
    var capacityStr by remember { mutableStateOf(initialCapacity.toString()) }
    var isExternalTank by remember {
        mutableStateOf(
            initial?.isExternalTank ?: initialSelectedPlan?.isExternalTank ?: defaults.defaultIsExternalTank
        )
    }
    var feeStr by remember {
        val initialFee = initial?.monthlyFee ?: initialSelectedPlan?.price ?: defaults.defaultMonthlyFee
        val initialFeeText = when {
            initial != null || initialSelectedPlan != null ->
                if (initialFee > 0.0) initialFee.toInt().toString() else ""
            initialFee > 0.0 -> initialFee.toInt().toString()
            initialPresetPair != null -> initialPresetPair.first
            else -> ""
        }
        mutableStateOf(initialFeeText)
    }
    var intervalStr by remember {
        val initialIntervalText = when {
            initial != null -> initial.supplyIntervalDays.toString()
            initialSelectedPlan != null -> initialSelectedPlan.supplyIntervalDays.toString()
            initialPresetPair != null && (defaults.defaultIntervalDays == 30 || defaults.defaultIntervalDays == 7) -> initialPresetPair.second
            else -> defaults.defaultIntervalDays.toString()
        }
        mutableStateOf(initialIntervalText)
    }

    fun applyTankPreset(capacityLiters: Int, externalTank: Boolean) {
        capacityStr = capacityLiters.toString()
        isExternalTank = externalTank
        selectedPlanId = null
        selectedPlanName = ""
        defaultFeeAndIntervalForCapacity(capacityLiters)?.let { (presetFee, presetInterval) ->
            feeStr = presetFee
            intervalStr = presetInterval
        }
    }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var photoPath by remember { mutableStateOf(initial?.photoPath ?: "") }
    var locationAddress by remember {
        mutableStateOf(initial?.locationAddress ?: defaults.defaultAreaAddress)
    }
    var latStr by remember { mutableStateOf(initial?.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: "") }
    var lngStr by remember { mutableStateOf(initial?.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: "") }
    var isLocating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Camera capture pending file
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            photoPath = file.absolutePath
            errorMsg = null
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = DeviceMediaLocationHelper.createCameraPhotoTarget(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            errorMsg = "يرجى السماح بصلاحية الكاميرا لالتقاط صورة أو استخدم الاستوديو"
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                DeviceMediaLocationHelper.copyPickedPhotoToInternalStorage(context, uri)
                    .onSuccess { savedPath ->
                        photoPath = savedPath
                        errorMsg = null
                    }
                    .onFailure {
                        errorMsg = it.message ?: "تعذر حفظ الصورة"
                    }
            }
        }
    }

    fun fetchGps() {
        isLocating = true
        scope.launch {
            DeviceMediaLocationHelper.fetchCurrentGpsLocation(context)
                .onSuccess { coords ->
                    latStr = String.format(Locale.US, "%.6f", coords.latitude)
                    lngStr = String.format(Locale.US, "%.6f", coords.longitude)
                    errorMsg = null
                }
                .onFailure {
                    errorMsg = it.message ?: "تعذر تحديد الموقع"
                }
            isLocating = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchGps()
        } else {
            errorMsg = "يرجى السماح بصلاحية الموقع أو إدخال الإحداثيات يدوياً"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "إضافة مشترك / خزان جديد" else "تعديل بيانات الخزان #${initial.tankNumber}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Photo Picker / Camera Preview Section
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubscriberAvatar(
                            photoPath = photoPath,
                            tankNumber = tankStr.toIntOrNull() ?: suggestedTankNumber,
                            active = active,
                            size = 58.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "صورة المشترك / الخزان (اختياري)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val hasCam = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasCam) {
                                            val (file, uri) = DeviceMediaLocationHelper.createCameraPhotoTarget(context)
                                            pendingCameraFile = file
                                            takePictureLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("subscriber_camera_button")
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("كاميرا", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("subscriber_gallery_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("استوديو", style = MaterialTheme.typography.labelSmall)
                                }
                                if (photoPath.isNotBlank()) {
                                    IconButton(
                                        onClick = { photoPath = "" },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "حذف الصورة",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Basic Tank & Subscriber Info
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tankStr,
                        onValueChange = { tankStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("رقم الخزان *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("subscriber_tank_input")
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المشترك *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("subscriber_name_input")
                    )
                }
                OutlinedTextField(
                    value = nearestLandmark,
                    onValueChange = { nearestLandmark = it },
                    label = { Text("أقرب نقطة دالة") },
                    placeholder = { Text("مثلاً: قرب جامع / مدرسة / تقاطع...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subscriber_landmark_input")
                )

                // Multi-Phone Numbers Section
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "أرقام الهاتف (${phoneEntries.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { phoneEntries.add("") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("add_phone_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة رقم هاتف")
                            }
                        }

                        phoneEntries.forEachIndexed { index, phoneVal ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = phoneVal,
                                    onValueChange = { phoneEntries[index] = it },
                                    label = { Text("هاتف ${index + 1}") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("subscriber_phone_input_$index")
                                )
                                if (phoneEntries.size > 1) {
                                    IconButton(
                                        onClick = { phoneEntries.removeAt(index) },
                                        modifier = Modifier.testTag("remove_phone_button_$index")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "حذف رقم الهاتف ${index + 1}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Subscription Plan Selector
                val activePlans = plans.filter { it.active }
                if (activePlans.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "باقة الاشتراك (اختياري — تعبئة تلقائية):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedPlanId == null,
                                    onClick = {
                                        selectedPlanId = null
                                        selectedPlanName = ""
                                    },
                                    label = { Text("مخصص") }
                                )
                            }
                            items(activePlans, key = { it.id }) { plan ->
                                FilterChip(
                                    selected = selectedPlanId == plan.id,
                                    onClick = {
                                        selectedPlanId = plan.id
                                        selectedPlanName = plan.name
                                        capacityStr = plan.capacityLiters.toString()
                                        isExternalTank = plan.isExternalTank ||
                                            plan.tankTypeLabel.contains("خارجي") ||
                                            plan.name.contains("خارجي") ||
                                            plan.description.contains("خارجي")
                                        feeStr = if (plan.price > 0.0) plan.price.toInt().toString() else ""
                                        intervalStr = plan.supplyIntervalDays.toString()
                                    },
                                    label = { Text("${plan.name} (${plan.capacityLiters}ل)") }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = feeStr,
                    onValueChange = { feeStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("الاشتراك (${defaults.currencyLabel})") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subscriber_fee_input")
                )

                // Tank Capacity & External Tank Presets
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "سعة ونوع الخزان (اختيار سريع أو كتابة يدوية):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val parsedCap = capacityStr.toIntOrNull()
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = parsedCap == 250 && !isExternalTank,
                                    onClick = { applyTankPreset(capacityLiters = 250, externalTank = false) },
                                    label = { Text("250 لتر") },
                                    modifier = Modifier.testTag("cap_preset_250")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = parsedCap == 500 && !isExternalTank,
                                    onClick = { applyTankPreset(capacityLiters = 500, externalTank = false) },
                                    label = { Text("500 لتر") },
                                    modifier = Modifier.testTag("cap_preset_500")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = parsedCap == 250 && isExternalTank,
                                    onClick = { applyTankPreset(capacityLiters = 250, externalTank = true) },
                                    label = { Text("خارجي 250 لتر") },
                                    modifier = Modifier.testTag("cap_preset_ext_250")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = parsedCap == 500 && isExternalTank,
                                    onClick = { applyTankPreset(capacityLiters = 500, externalTank = true) },
                                    label = { Text("خارجي 500 لتر") },
                                    modifier = Modifier.testTag("cap_preset_ext_500")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = parsedCap == 1000 && !isExternalTank,
                                    onClick = { applyTankPreset(capacityLiters = 1000, externalTank = false) },
                                    label = { Text("1000 لتر") },
                                    modifier = Modifier.testTag("cap_preset_1000")
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = capacityStr,
                                onValueChange = { rawInput ->
                                    val filtered = rawInput.filter { ch -> ch.isDigit() }
                                    val prevCap = capacityStr.toIntOrNull()
                                    val newCap = filtered.toIntOrNull()
                                    capacityStr = filtered
                                    if (newCap != prevCap) {
                                        selectedPlanId = null
                                        selectedPlanName = ""
                                        if (newCap != null) {
                                            defaultFeeAndIntervalForCapacity(newCap)?.let { (presetFee, presetInterval) ->
                                                feeStr = presetFee
                                                intervalStr = presetInterval
                                            }
                                        }
                                    }
                                },
                                label = { Text("السعة (لتر)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("subscriber_capacity_input")
                            )
                            OutlinedTextField(
                                value = intervalStr,
                                onValueChange = { intervalStr = it.filter { ch -> ch.isDigit() } },
                                label = { Text("كل (يوم)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("subscriber_interval_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "خزان خارجي",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isExternalTank)
                                        "خزان خارجي (${capacityStr.ifBlank { "500" }} لتر)"
                                    else
                                        "خزان عادي (${capacityStr.ifBlank { "500" }} لتر)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isExternalTank,
                                onCheckedChange = { isExternalTank = it },
                                modifier = Modifier.testTag("external_tank_switch")
                            )
                        }
                    }
                }

                // 4. Location & GPS Coordinates Section
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("موقع المشترك 📍", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (fine || coarse) {
                                        fetchGps()
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                enabled = !isLocating,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("subscriber_gps_button")
                            ) {
                                if (isLocating) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("تحديد GPS", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        OutlinedTextField(
                            value = locationAddress,
                            onValueChange = { locationAddress = it },
                            label = { Text("العنوان التفصيلي / وصف الموقع") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subscriber_address_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = latStr,
                                onValueChange = { latStr = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                                label = { Text("خط العرض (Lat)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = lngStr,
                                onValueChange = { lngStr = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                                label = { Text("خط الطول (Lng)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if ((latStr.toDoubleOrNull() != null && lngStr.toDoubleOrNull() != null) ||
                            locationAddress.isNotBlank() ||
                            nearestLandmark.isNotBlank()
                        ) {
                            TextButton(
                                onClick = {
                                    DeviceMediaLocationHelper.openLocationInMaps(
                                        context = context,
                                        latitude = latStr.toDoubleOrNull(),
                                        longitude = lngStr.toDoubleOrNull(),
                                        address = locationAddress.ifBlank { nearestLandmark },
                                        label = name.ifBlank { "خزان #$tankStr" }
                                    ).onFailure { errorMsg = it.message }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("معاينة الموقع في الخرائط")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("حساب نشط ومجدول للتجهيز", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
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
                    val tankNum = tankStr.toIntOrNull()
                    if (tankNum == null || tankNum < 1) {
                        errorMsg = "يرجى إدخال رقم خزان صحيح"
                        return@Button
                    }
                    if (name.isBlank()) {
                        errorMsg = "يرجى إدخال اسم المشترك"
                        return@Button
                    }
                    onSave(
                        initial?.id,
                        tankNum,
                        name,
                        joinPhoneNumbers(phoneEntries),
                        nearestLandmark,
                        capacityStr.toIntOrNull() ?: defaults.defaultCapacityLiters,
                        isExternalTank,
                        feeStr.toDoubleOrNull() ?: 0.0,
                        initial?.currentBalanceDue ?: 0.0,
                        (intervalStr.toIntOrNull() ?: defaults.defaultIntervalDays).coerceAtLeast(1),
                        active,
                        notes,
                        photoPath,
                        locationAddress,
                        latStr.toDoubleOrNull(),
                        lngStr.toDoubleOrNull(),
                        selectedPlanId,
                        selectedPlanName
                    )
                },
                modifier = Modifier.testTag("save_subscriber_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun QuickPaymentDialog(
    subscriber: SubscriberEntity,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, method: String, receiptNumber: String, notes: String) -> Unit
) {
    val defaultAmount = if (subscriber.currentBalanceDue > 0) subscriber.currentBalanceDue else subscriber.monthlyFee
    var amountStr by remember { mutableStateOf(defaultAmount.toInt().toString()) }
    var method by remember { mutableStateOf("نقدي") }
    var receiptNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val methods = listOf("نقدي", "زين كاش", "تحويل مصرفي", "آجل مسدد")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text("تسجيل دفعة — خزان #${subscriber.tankNumber}", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${subscriber.fullName} • المستحق: ${formatAmount(subscriber.currentBalanceDue, currency)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("المبلغ المدفوع ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (subscriber.currentBalanceDue > 0) {
                        OutlinedButton(
                            onClick = { amountStr = subscriber.currentBalanceDue.toInt().toString() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("كامل المستحق", maxLines = 1)
                        }
                    }
                    if (subscriber.monthlyFee > 0) {
                        OutlinedButton(
                            onClick = { amountStr = subscriber.monthlyFee.toInt().toString() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("قسط شهري", maxLines = 1)
                        }
                    }
                }
                Text("طريقة الدفع", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    methods.take(3).forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("رقم الوصل (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        return@Button
                    }
                    onConfirm(amt, method, receiptNumber, notes)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("تأكيد القبض")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun CompleteSupplyDialog(
    tankNumber: Int,
    subscriberName: String,
    defaultLiters: Int,
    currency: String,
    defaultOperatorName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (quantityLiters: Int, chargeAmount: Double, operatorName: String, notes: String) -> Unit
) {
    var litersStr by remember { mutableStateOf(defaultLiters.toString()) }
    var chargeStr by remember { mutableStateOf("0") }
    var operatorName by remember { mutableStateOf(defaultOperatorName) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تأكيد تجهيز خزان #$tankNumber", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("المشترك: $subscriberName", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = litersStr,
                    onValueChange = { litersStr = it.filter(Char::isDigit) },
                    label = { Text("الكمية المجهزة (لتر)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = chargeStr,
                    onValueChange = { chargeStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("إضافة كلفة على الرصيد ($currency — اختياري)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = operatorName,
                    onValueChange = { operatorName = it },
                    label = { Text("اسم المجهز / السائق (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات التجهيز") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        litersStr.toIntOrNull() ?: defaultLiters,
                        chargeStr.toDoubleOrNull() ?: 0.0,
                        operatorName,
                        notes
                    )
                },
                modifier = Modifier.testTag("confirm_supply_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تم التجهيز")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
