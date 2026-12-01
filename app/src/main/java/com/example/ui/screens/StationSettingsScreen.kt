package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DeviceMediaLocationHelper
import com.example.data.local.StationSettings
import com.example.data.local.SubscriptionPlanEntity
import com.example.ui.ActiveOperatorState
import com.example.ui.components.PlanEditorDialog
import com.example.ui.components.StationHeroBackgroundImage
import com.example.ui.components.StationLogoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatAmount
import kotlinx.coroutines.launch

/**
 * Extensible registry of Station Settings sections.
 * New sections or sub-screens can be added here cleanly without modifying Room schema.
 */
enum class SettingsSectionId(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    GENERAL_STATION(
        title = "هوية المحطة واللوغو والصورة",
        subtitle = "اسم المحطة، لوغو الشريط العلوي، صورة البطاقة الرئيسية، العملة، ونقطة الدلالة",
        icon = Icons.Rounded.Storefront
    ),
    PLANS_AND_TANKS(
        title = "أنواع الخزانات والباقات",
        subtitle = "إضافة وتعديل وحذف الباقات (250 / 500 لتر أو خارجي) واختيار الباقة",
        icon = Icons.Rounded.Inventory2
    ),
    NEW_TANK_DEFAULTS(
        title = "الافتراضيات السريعة للخزان",
        subtitle = "السعة الافتراضية، نوع الخزان، السعر، وفترة التجهيز",
        icon = Icons.Rounded.Tune
    ),
    EXTENSIBLE_MODULES(
        title = "أقسام وإعدادات إضافية",
        subtitle = "واجهات فرعية قابلة للتوسع والعمل أوفلاين بالكامل",
        icon = Icons.Rounded.Extension
    )
}

private data class SettingsSubModuleItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun StationSettingsScreen(
    settings: StationSettings,
    plans: List<SubscriptionPlanEntity>,
    staffCount: Int,
    activeOperator: ActiveOperatorState,
    onSaveStationSettings: (
        stationName: String,
        currencyLabel: String,
        defaultMonthlyFee: Double,
        defaultCapacityLiters: Int,
        defaultIsExternalTank: Boolean,
        defaultIntervalDays: Int,
        defaultLandmark: String,
        defaultAreaAddress: String,
        defaultPlanId: Long,
        stationLogoPath: String?,
        stationHeroPath: String?
    ) -> Unit,
    onUpdateBranding: (
        stationName: String?,
        stationLogoPath: String?,
        stationHeroPath: String?,
        feedbackMessage: String
    ) -> Unit,
    onSelectDefaultPlan: (SubscriptionPlanEntity?) -> Unit,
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
    onDeletePlan: (SubscriptionPlanEntity) -> Unit,
    onOpenStaffManager: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenBackupAndReports: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canEditSettings = activeOperator.canEditSettingsAndStaff
    val canManagePlans = activeOperator.canManageSubscribers || activeOperator.canEditSettingsAndStaff

    var selectedSectionFilter by remember { mutableStateOf<SettingsSectionId?>(null) }
    var stationName by remember(settings.stationName) { mutableStateOf(settings.stationName) }
    var stationLogoPath by remember(settings.stationLogoPath) { mutableStateOf(settings.stationLogoPath) }
    var stationHeroPath by remember(settings.stationHeroPath) { mutableStateOf(settings.stationHeroPath) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var currency by remember(settings.currencyLabel) { mutableStateOf(settings.currencyLabel) }
    var defaultLandmark by remember(settings.defaultLandmark) { mutableStateOf(settings.defaultLandmark) }
    var defaultAreaAddress by remember(settings.defaultAreaAddress) { mutableStateOf(settings.defaultAreaAddress) }
    var defaultCapacityStr by remember(settings.defaultCapacityLiters) { mutableStateOf(settings.defaultCapacityLiters.toString()) }
    var defaultIsExternal by remember(settings.defaultIsExternalTank) { mutableStateOf(settings.defaultIsExternalTank) }
    var defaultFeeStr by remember(settings.defaultMonthlyFee) {
        mutableStateOf(if (settings.defaultMonthlyFee > 0.0) settings.defaultMonthlyFee.toInt().toString() else "")
    }
    var defaultIntervalStr by remember(settings.defaultIntervalDays) { mutableStateOf(settings.defaultIntervalDays.toString()) }
    var selectedPlanId by remember(settings.defaultPlanId) { mutableStateOf(settings.defaultPlanId) }

    LaunchedEffect(
        settings.defaultPlanId,
        settings.defaultCapacityLiters,
        settings.defaultIsExternalTank,
        settings.defaultMonthlyFee,
        settings.defaultIntervalDays,
        settings.stationLogoPath,
        settings.stationHeroPath
    ) {
        selectedPlanId = settings.defaultPlanId
        defaultCapacityStr = settings.defaultCapacityLiters.toString()
        defaultIsExternal = settings.defaultIsExternalTank
        defaultFeeStr = if (settings.defaultMonthlyFee > 0.0) settings.defaultMonthlyFee.toInt().toString() else ""
        defaultIntervalStr = settings.defaultIntervalDays.toString()
        stationLogoPath = settings.stationLogoPath
        stationHeroPath = settings.stationHeroPath
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                DeviceMediaLocationHelper.saveStationLogoToInternalStorage(context, uri)
                    .onSuccess { savedPath ->
                        mediaError = null
                        stationLogoPath = savedPath
                        onUpdateBranding(
                            stationName,
                            savedPath,
                            null,
                            "تم حفظ لوغو المحطة محلياً بأعلى جودة"
                        )
                    }
                    .onFailure {
                        mediaError = it.message ?: "تعذر حفظ لوغو المحطة"
                    }
            }
        }
    }

    val heroPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                DeviceMediaLocationHelper.saveStationHeroToInternalStorage(context, uri)
                    .onSuccess { savedPath ->
                        mediaError = null
                        stationHeroPath = savedPath
                        onUpdateBranding(
                            stationName,
                            null,
                            savedPath,
                            "تم حفظ صورة المحطة محلياً بأعلى جودة"
                        )
                    }
                    .onFailure {
                        mediaError = it.message ?: "تعذر حفظ صورة المحطة"
                    }
            }
        }
    }

    var editingPlanTarget by remember { mutableStateOf<Pair<Boolean, SubscriptionPlanEntity?>>(false to null) }
    var deletePlanConfirm by remember { mutableStateOf<SubscriptionPlanEntity?>(null) }

    val subModules = remember(staffCount) {
        listOf(
            SettingsSubModuleItem(
                id = "staff",
                title = "إدارة الموظفين والصلاحيات ($staffCount)",
                subtitle = "إضافة وتعديل الموظفين وتحديد صلاحيات الوصول لكل مستخدم",
                icon = Icons.Rounded.Badge,
                onClick = onOpenStaffManager
            ),
            SettingsSubModuleItem(
                id = "maintenance",
                title = "صيانة المحطة والفلاتر وTDS",
                subtitle = "متابعة تبديل الفلاتر، الغسيل الكيميائي، وفحص جودة المياه",
                icon = Icons.Rounded.Build,
                onClick = onOpenMaintenance
            ),
            SettingsSubModuleItem(
                id = "backup",
                title = "النسخ الاحتياطي والتقارير (JSON / CSV)",
                subtitle = "حفظ واستيراد البيانات محلياً وتصدير الجداول لـ Excel",
                icon = Icons.Rounded.Backup,
                onClick = onOpenBackupAndReports
            )
        )
    }

    fun showSection(section: SettingsSectionId): Boolean =
        selectedSectionFilter == null || selectedSectionFilter == section

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Extensible Section Filter Pills
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "أقسام إعدادات المحطة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSectionFilter == null,
                            onClick = { selectedSectionFilter = null },
                            label = { Text("الكل") }
                        )
                    }
                    items(SettingsSectionId.entries) { section ->
                        FilterChip(
                            selected = selectedSectionFilter == section,
                            onClick = { selectedSectionFilter = section },
                            leadingIcon = { Icon(section.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(section.title) }
                        )
                    }
                }
                if (!canEditSettings) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "وضع العرض فقط — تعديل الإعدادات متاح للمدير أو من لديه صلاحية الإعدادات.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Section 1: General Station Info, Logo, Cover Photo & Nearest Landmark
        if (showSection(SettingsSectionId.GENERAL_STATION)) {
            item {
                SettingsSectionCard(section = SettingsSectionId.GENERAL_STATION) {
                    // Live HD Branding Preview (Logo + Cover Image + Dark Scrim)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        ) {
                            StationHeroBackgroundImage(
                                heroPath = stationHeroPath,
                                stationName = stationName.ifBlank { "محطة سجاد آرو" },
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color(0xFF061018).copy(alpha = 0.38f),
                                            0.65f to Color(0xFF040A10).copy(alpha = 0.80f),
                                            1.0f to Color(0xFF03070C).copy(alpha = 0.92f)
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StationLogoBadge(
                                    logoPath = stationLogoPath,
                                    fallbackHeroPath = stationHeroPath,
                                    stationName = stationName.ifBlank { "محطة سجاد آرو" },
                                    size = 52.dp,
                                    cornerRadius = 12.dp,
                                    borderColor = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.testTag("settings_logo_preview")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "سوبرا — ${stationName.ifBlank { "محطة سجاد آرو" }}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = 0.7f),
                                                offset = Offset(0f, 2f),
                                                blurRadius = 4f
                                            )
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "معاينة حية للشريط العلوي والبطاقة الترحيبية",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.90f)
                                    )
                                }
                            }
                        }
                    }

                    if (canEditSettings) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pick_station_logo_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (stationLogoPath.isNotBlank()) "تغيير اللوغو" else "اختيار لوغو المحطة",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        heroPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pick_station_hero_button")
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (stationHeroPath.isNotBlank()) "تغيير صورة المحطة" else "صورة خلفية المحطة",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (stationLogoPath.isNotBlank() || stationHeroPath.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (stationLogoPath.isNotBlank()) {
                                        TextButton(
                                            onClick = {
                                                DeviceMediaLocationHelper.deleteBrandingFileIfLocal(context, stationLogoPath)
                                                stationLogoPath = ""
                                                onUpdateBranding(
                                                    stationName,
                                                    "",
                                                    null,
                                                    "تم استعادة اللوغو الافتراضي للمحطة"
                                                )
                                            },
                                            modifier = Modifier.weight(1f).testTag("reset_station_logo_button")
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(4.dp))
                                            Text("حذف اللوغو", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    if (stationHeroPath.isNotBlank()) {
                                        TextButton(
                                            onClick = {
                                                DeviceMediaLocationHelper.deleteBrandingFileIfLocal(context, stationHeroPath)
                                                stationHeroPath = ""
                                                onUpdateBranding(
                                                    stationName,
                                                    null,
                                                    "",
                                                    "تم استعادة صورة المحطة الافتراضية"
                                                )
                                            },
                                            modifier = Modifier.weight(1f).testTag("reset_station_hero_button")
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(4.dp))
                                            Text("حذف الصورة", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }

                            mediaError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = stationName,
                        onValueChange = { stationName = it },
                        enabled = canEditSettings,
                        label = { Text("اسم المحطة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_station_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { currency = it },
                            enabled = canEditSettings,
                            label = { Text("العملة") },
                            singleLine = true,
                            modifier = Modifier.weight(0.38f)
                        )
                        OutlinedTextField(
                            value = defaultLandmark,
                            onValueChange = { defaultLandmark = it },
                            enabled = canEditSettings,
                            label = { Text("أقرب نقطة دالة (افتراضي)") },
                            placeholder = { Text("مثلاً: قرب جامع / مدرسة...") },
                            singleLine = true,
                            modifier = Modifier.weight(0.62f).testTag("settings_landmark_input")
                        )
                    }
                    OutlinedTextField(
                        value = defaultAreaAddress,
                        onValueChange = { defaultAreaAddress = it },
                        enabled = canEditSettings,
                        label = { Text("المنطقة / العنوان الافتراضي (اختياري)") },
                        placeholder = { Text("يُعبأ تلقائياً في عنوان المشترك إذا احتجته") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_area_address_input")
                    )
                    if (canEditSettings) {
                        Button(
                            onClick = {
                                onSaveStationSettings(
                                    stationName,
                                    currency,
                                    defaultFeeStr.toDoubleOrNull() ?: 0.0,
                                    defaultCapacityStr.toIntOrNull() ?: settings.defaultCapacityLiters,
                                    defaultIsExternal,
                                    defaultIntervalStr.toIntOrNull() ?: settings.defaultIntervalDays,
                                    defaultLandmark,
                                    defaultAreaAddress,
                                    selectedPlanId,
                                    stationLogoPath,
                                    stationHeroPath
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_station_branding_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حفظ اسم وهوية المحطة")
                        }
                    }
                }
            }
        }

        // Section 2: Plans & Tank Types Manager + Free Selection
        if (showSection(SettingsSectionId.PLANS_AND_TANKS)) {
            item {
                SettingsSectionCard(
                    section = SettingsSectionId.PLANS_AND_TANKS,
                    headerAction = if (canManagePlans) {
                        {
                            OutlinedButton(
                                onClick = { editingPlanTarget = true to null },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("settings_add_plan_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة باقة/نوع")
                            }
                        }
                    } else null
                ) {
                    FilterChip(
                        selected = selectedPlanId == 0L,
                        onClick = {
                            if (canEditSettings) {
                                selectedPlanId = 0L
                                onSelectDefaultPlan(null)
                            }
                        },
                        enabled = canEditSettings,
                        leadingIcon = {
                            Icon(
                                if (selectedPlanId == 0L) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("حر / مخصص (عدم التقييد بباقة محددة)") }
                    )

                    if (plans.isEmpty()) {
                        Text(
                            text = "لا توجد باقات مضافة بعد. اضغط «إضافة باقة/نوع» لإضافة باقات 250 أو 500 لتر أو خزانات خارجية حسب شغلك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        plans.forEach { plan ->
                            val isSelected = selectedPlanId == plan.id
                            val typeLabel = plan.tankTypeLabel.ifBlank {
                                if (plan.isExternalTank) "خزان خارجي" else "خزان عادي"
                            }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected)
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                if (plan.isExternalTank) {
                                                    StatusPill("خارجي", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                                }
                                                if (!plan.active) {
                                                    StatusPill("معطلة", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Text(
                                                text = "$typeLabel • ${plan.capacityLiters} لتر • ${formatAmount(plan.price, currency)} • كل ${plan.supplyIntervalDays} أيام",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (canManagePlans) {
                                                IconButton(onClick = { editingPlanTarget = true to plan }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل ${plan.name}", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            if (activeOperator.canDeleteRecords) {
                                                IconButton(onClick = { deletePlanConfirm = plan }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف ${plan.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                    if (plan.description.isNotBlank()) {
                                        Text(
                                            text = plan.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        FilterChip(
                                            selected = isSelected,
                                            enabled = canEditSettings && plan.active,
                                            onClick = {
                                                selectedPlanId = plan.id
                                                defaultCapacityStr = plan.capacityLiters.toString()
                                                defaultIsExternal = plan.isExternalTank
                                                defaultFeeStr = if (plan.price > 0.0) plan.price.toInt().toString() else ""
                                                defaultIntervalStr = plan.supplyIntervalDays.toString()
                                                onSelectDefaultPlan(plan)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text(if (isSelected) "الباقة المختارة" else "اختيار هذه الباقة") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Quick Defaults for New Subscribers / Tanks
        if (showSection(SettingsSectionId.NEW_TANK_DEFAULTS)) {
            item {
                SettingsSectionCard(section = SettingsSectionId.NEW_TANK_DEFAULTS) {
                    fun applyQuickTankDefaults(capacityLiters: Int, externalTank: Boolean) {
                        defaultCapacityStr = capacityLiters.toString()
                        defaultIsExternal = externalTank
                        when (capacityLiters) {
                            500 -> {
                                defaultIntervalStr = "30"
                                defaultFeeStr = "10000"
                            }
                            250 -> {
                                defaultIntervalStr = "15"
                                defaultFeeStr = "5000"
                            }
                        }
                    }

                    val parsedCap = defaultCapacityStr.toIntOrNull()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = parsedCap == 250 && !defaultIsExternal,
                                enabled = canEditSettings,
                                onClick = { applyQuickTankDefaults(capacityLiters = 250, externalTank = false) },
                                label = { Text("250 لتر") },
                                modifier = Modifier.testTag("settings_cap_250")
                            )
                        }
                        item {
                            FilterChip(
                                selected = parsedCap == 500 && !defaultIsExternal,
                                enabled = canEditSettings,
                                onClick = { applyQuickTankDefaults(capacityLiters = 500, externalTank = false) },
                                label = { Text("500 لتر") },
                                modifier = Modifier.testTag("settings_cap_500")
                            )
                        }
                        item {
                            FilterChip(
                                selected = parsedCap == 250 && defaultIsExternal,
                                enabled = canEditSettings,
                                onClick = { applyQuickTankDefaults(capacityLiters = 250, externalTank = true) },
                                label = { Text("خارجي 250 لتر") },
                                modifier = Modifier.testTag("settings_cap_ext_250")
                            )
                        }
                        item {
                            FilterChip(
                                selected = parsedCap == 500 && defaultIsExternal,
                                enabled = canEditSettings,
                                onClick = { applyQuickTankDefaults(capacityLiters = 500, externalTank = true) },
                                label = { Text("خارجي 500 لتر") },
                                modifier = Modifier.testTag("settings_cap_ext_500")
                            )
                        }
                        item {
                            FilterChip(
                                selected = parsedCap == 1000 && !defaultIsExternal,
                                enabled = canEditSettings,
                                onClick = { applyQuickTankDefaults(capacityLiters = 1000, externalTank = false) },
                                label = { Text("1000 لتر") },
                                modifier = Modifier.testTag("settings_cap_1000")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = defaultCapacityStr,
                            onValueChange = { rawInput ->
                                val filtered = rawInput.filter(Char::isDigit)
                                val prevCap = defaultCapacityStr.toIntOrNull()
                                val newCap = filtered.toIntOrNull()
                                defaultCapacityStr = filtered
                                if (newCap != prevCap) {
                                    when (newCap) {
                                        500 -> {
                                            defaultIntervalStr = "30"
                                            defaultFeeStr = "10000"
                                        }
                                        250 -> {
                                            defaultIntervalStr = "15"
                                            defaultFeeStr = "5000"
                                        }
                                    }
                                }
                            },
                            enabled = canEditSettings,
                            label = { Text("السعة الافتراضية (لتر)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_capacity_input")
                        )
                        OutlinedTextField(
                            value = defaultIntervalStr,
                            onValueChange = { defaultIntervalStr = it.filter(Char::isDigit) },
                            enabled = canEditSettings,
                            label = { Text("كل (يوم)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_interval_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (defaultIsExternal)
                                "نوع الخزان الافتراضي: خزان خارجي (${defaultCapacityStr.ifBlank { "500" }} لتر)"
                            else
                                "نوع الخزان الافتراضي: خزان عادي (${defaultCapacityStr.ifBlank { "500" }} لتر)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = defaultIsExternal,
                            enabled = canEditSettings,
                            onCheckedChange = { defaultIsExternal = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = defaultFeeStr,
                            onValueChange = { defaultFeeStr = it.filter { c -> c.isDigit() || c == '.' } },
                            enabled = canEditSettings,
                            label = { Text("الاشتراك الافتراضي ($currency)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_fee_input")
                        )
                        TextButton(
                            onClick = { defaultFeeStr = "" },
                            enabled = canEditSettings && defaultFeeStr.isNotEmpty()
                        ) {
                            Text("تصفير (0)")
                        }
                    }

                    if (canEditSettings) {
                        Button(
                            onClick = {
                                onSaveStationSettings(
                                    stationName,
                                    currency,
                                    defaultFeeStr.toDoubleOrNull() ?: 0.0,
                                    defaultCapacityStr.toIntOrNull() ?: settings.defaultCapacityLiters,
                                    defaultIsExternal,
                                    defaultIntervalStr.toIntOrNull() ?: settings.defaultIntervalDays,
                                    defaultLandmark,
                                    defaultAreaAddress,
                                    selectedPlanId,
                                    stationLogoPath,
                                    stationHeroPath
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_station_settings_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حفظ إعدادات المحطة")
                        }
                    }
                }
            }
        }

        // Section 4: Extensible Sub-Modules & Offline Guarantees
        if (showSection(SettingsSectionId.EXTENSIBLE_MODULES)) {
            item {
                SettingsSectionCard(section = SettingsSectionId.EXTENSIBLE_MODULES) {
                    subModules.forEachIndexed { idx, module ->
                        if (idx > 0) HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = module.onClick)
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(module.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(module.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(module.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "فتح ${module.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (editingPlanTarget.first) {
        PlanEditorDialog(
            target = editingPlanTarget.second,
            settings = settings,
            onDismiss = { editingPlanTarget = false to null },
            onSave = { existingId, name, capacity, isExternal, typeLabel, price, interval, desc, active, applyToLinked ->
                onSavePlan(existingId, name, capacity, isExternal, typeLabel, price, interval, desc, active, applyToLinked)
                editingPlanTarget = false to null
            }
        )
    }

    deletePlanConfirm?.let { target ->
        AlertDialog(
            onDismissRequest = { deletePlanConfirm = null },
            title = { Text("حذف الباقة", fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف باقة «${target.name}»؟ سيبقى المشتركون المرتبطون بها دون حذف بياناتهم.") },
            confirmButton = {
                Button(onClick = {
                    onDeletePlan(target)
                    deletePlanConfirm = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deletePlanConfirm = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    section: SettingsSectionId,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                    Icon(section.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(section.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                headerAction?.invoke()
            }
            content()
        }
    }
}
