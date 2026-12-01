package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DeviceMediaLocationHelper
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.data.local.SupplyRecordEntity
import com.example.data.local.SupplyStatus
import com.example.ui.ActiveOperatorState
import com.example.ui.SubscriberFilter
import com.example.ui.SubscriberSort
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.SubscriberAvatar
import com.example.ui.components.SubscriptionCountdownCircle
import com.example.ui.components.SubscriptionDetailsDialog
import com.example.ui.components.computeSubscriptionCountdown
import com.example.ui.components.formatAmount
import com.example.ui.components.formatArabicDate
import com.example.ui.components.formatArabicFullTarsaStamp
import com.example.ui.components.formatArabicTimeOnly
import com.example.ui.components.formatArabicWeekday
import com.example.ui.components.parsePhoneNumbers
import com.example.ui.components.rememberCurrentDayMillis
import com.example.ui.components.rememberSubscriptionStatusColors
import kotlinx.coroutines.flow.Flow
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscribersScreen(
    subscribers: List<SubscriberEntity>,
    totalCount: Int,
    query: String,
    selectedFilter: SubscriberFilter,
    selectedZone: String,
    availableZones: List<String>,
    selectedSort: SubscriberSort,
    settings: StationSettings,
    activeOperator: ActiveOperatorState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SubscriberFilter) -> Unit,
    onZoneChange: (String) -> Unit,
    onSortChange: (SubscriberSort) -> Unit,
    onAddClick: () -> Unit,
    onOpenPlansClick: () -> Unit,
    onEditSubscriber: (SubscriberEntity) -> Unit,
    onDeleteSubscriber: (SubscriberEntity) -> Unit,
    onUpdateSubscription: (subscriberId: Long, intervalDays: Int, renewFromToday: Boolean) -> Unit,
    onMessage: (String) -> Unit,
    observeSupplyFor: (Long) -> Flow<List<SupplyRecordEntity>>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentDayMillis = rememberCurrentDayMillis()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedDetailSub by remember { mutableStateOf<SubscriberEntity?>(null) }
    var subscriptionTargetSub by remember { mutableStateOf<SubscriberEntity?>(null) }
    var navigationChooserSub by remember { mutableStateOf<SubscriberEntity?>(null) }
    var deleteConfirmSub by remember { mutableStateOf<SubscriberEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (activeOperator.canManageSubscribers) {
                FloatingActionButton(
                    onClick = onAddClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_subscriber_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة مشترك جديد")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search + Sort + Bulk button header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = { Text("بحث برقم الخزان، الاسم، الموقع، الباقة...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("subscriber_search_input")
                    )
                    Box {
                        OutlinedButton(
                            onClick = { sortMenuExpanded = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Sort, contentDescription = "ترتيب", modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            SubscriberSort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = sort.label,
                                            fontWeight = if (sort == selectedSort) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSortChange(sort)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Status filter chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SubscriberFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }

                // Zone chips + count summary + plans/bulk actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "النتائج: ${subscribers.size} من $totalCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onOpenPlansClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("subscribers_plans_button")
                        ) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("الباقات")
                        }
                    }
                }

                if (availableZones.size > 2) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableZones) { z ->
                            FilterChip(
                                selected = selectedZone == z,
                                onClick = { onZoneChange(z) },
                                label = { Text(z) }
                            )
                        }
                    }
                }
            }

            if (subscribers.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.People,
                        title = if (totalCount == 0) "لا يوجد مشتركون مسجلون بعد" else "لا توجد نتائج مطابقة",
                        description = if (totalCount == 0)
                            "اضغط على زر (+) لإضافة مشتركين حقيقيين وربطهم بالباقات والعمل فوراً بدون إنترنت."
                        else
                            "جرّب تغيير كلمة البحث أو الفلاتر لعرض المشتركين.",
                        actionLabel = if (totalCount == 0 && activeOperator.canManageSubscribers) "إضافة مشترك" else null,
                        onAction = if (totalCount == 0 && activeOperator.canManageSubscribers) onAddClick else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(subscribers, key = { it.id }) { sub ->
                        SubscriberCard(
                            subscriber = sub,
                            nowMillis = currentDayMillis,
                            onClick = { selectedDetailSub = sub },
                            onCountdownClick = { subscriptionTargetSub = sub }
                        )
                    }
                }
            }
        }
    }

    // Detail Bottom Sheet
    selectedDetailSub?.let { detailSub ->
        val currentSub = subscribers.firstOrNull { it.id == detailSub.id } ?: detailSub
        val supplies by observeSupplyFor(currentSub.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val completedTarsas = remember(supplies) {
            supplies
                .filter { it.status == SupplyStatus.COMPLETED.name }
                .sortedByDescending { it.completedDateEpochMillis ?: it.scheduledDateEpochMillis }
        }
        val latestTarsaMillis = listOfNotNull(
            currentSub.lastSupplyEpochMillis?.takeIf { it > 0L },
            completedTarsas.firstOrNull()?.let { it.completedDateEpochMillis ?: it.scheduledDateEpochMillis }?.takeIf { it > 0L }
        ).maxOrNull()

        ModalBottomSheet(onDismissRequest = { selectedDetailSub = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubscriberAvatar(
                        photoPath = currentSub.photoPath,
                        tankNumber = currentSub.tankNumber,
                        active = currentSub.active,
                        size = 66.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "خزان #${currentSub.tankNumber} — ${currentSub.fullName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val landmarkDisplay = currentSub.zone.takeUnless { it == "القطاع الأول" || it.isBlank() } ?: "بدون نقطة دالة"
                        val phonesList = parsePhoneNumbers(currentSub.phone)
                        Text(
                            text = "$landmarkDisplay • ${if (phonesList.isEmpty()) "بدون هاتف" else phonesList.joinToString(" • ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            if (currentSub.isExternalTank) {
                                StatusPill(
                                    text = "خزان خارجي ${currentSub.tankCapacityLiters} لتر",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (currentSub.planNameSnapshot.isNotBlank()) {
                                StatusPill(
                                    text = "الباقة: ${currentSub.planNameSnapshot}",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    Row {
                        if (activeOperator.canManageSubscribers) {
                            IconButton(onClick = {
                                selectedDetailSub = null
                                onEditSubscriber(currentSub)
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل")
                            }
                        }
                        if (activeOperator.canDeleteRecords) {
                            IconButton(onClick = {
                                deleteConfirmSub = currentSub
                                selectedDetailSub = null
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Subscription Remaining Days & Status Card in Details Sheet
                val detailCountdown = computeSubscriptionCountdown(currentSub, currentDayMillis)
                val detailStatusColors = rememberSubscriptionStatusColors(detailCountdown.statusLevel)
                Card(
                    colors = CardDefaults.cardColors(containerColor = detailStatusColors.containerColor.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, detailStatusColors.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SubscriptionCountdownCircle(
                            info = detailCountdown,
                            size = 60.dp,
                            onClick = { subscriptionTargetSub = currentSub },
                            modifier = Modifier.testTag("detail_sub_countdown_${currentSub.tankNumber}")
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "حالة الاشتراك: ${detailCountdown.shortStatusLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = detailStatusColors.contentColor
                            )
                            Text(
                                text = detailCountdown.detailedStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = detailStatusColors.contentColor.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "المدة: ${detailCountdown.intervalDays} يوم • ينتهي: ${formatArabicDate(detailCountdown.expiryMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = detailStatusColors.contentColor.copy(alpha = 0.85f)
                            )
                        }
                        if (activeOperator.canManageSubscribers || activeOperator.canExecuteSupply) {
                            OutlinedButton(
                                onClick = { subscriptionTargetSub = currentSub },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("detail_update_subscription_button")
                            ) {
                                Text("تجديد / تعديل", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Location & "اذهب الى المنزل" Card (near subscriber info)
                val hasCoords = currentSub.latitude != null && currentSub.longitude != null
                val fallbackNavQuery = DeviceMediaLocationHelper.buildSubscriberNavigationQuery(
                    address = currentSub.locationAddress,
                    landmark = currentSub.zone
                )
                val hasAnyLocationData = hasCoords || fallbackNavQuery.isNotBlank()

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "موقع المشترك",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "الموقع والتوجيه إلى المنزل",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        currentSub.locationAddress.isNotBlank() && fallbackNavQuery.isNotBlank() ->
                                            fallbackNavQuery
                                        fallbackNavQuery.isNotBlank() ->
                                            "أقرب نقطة دالة: $fallbackNavQuery"
                                        hasCoords ->
                                            "إحداثيات GPS محفوظة"
                                        else ->
                                            "لم يتم تسجيل إحداثيات GPS أو عنوان أو نقطة دالة بعد"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasCoords) {
                                    Text(
                                        text = "GPS: ${String.format(Locale.US, "%.5f, %.5f", currentSub.latitude, currentSub.longitude)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    if (!hasAnyLocationData) {
                                        onMessage("لا توجد إحداثيات أو عنوان أو نقطة دالة لهذا المشترك — اضغط تعديل لإضافة الموقع")
                                    } else {
                                        navigationChooserSub = currentSub
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("go_to_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Directions,
                                    contentDescription = "اذهب الى المنزل",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "اذهب الى المنزل",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (!hasAnyLocationData && activeOperator.canManageSubscribers) {
                                OutlinedButton(
                                    onClick = {
                                        selectedDetailSub = null
                                        onEditSubscriber(currentSub)
                                    },
                                    modifier = Modifier.testTag("add_location_from_detail_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة موقع")
                                }
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الاشتراك:")
                            Text(formatAmount(currentSub.monthlyFee, settings.currencyLabel), fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("السعة والفترة:")
                            val capLabel = if (currentSub.isExternalTank) "خارجي ${currentSub.tankCapacityLiters} لتر" else "${currentSub.tankCapacityLiters} لتر"
                            Text("$capLabel • كل ${currentSub.supplyIntervalDays} يوم")
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("آخر ترسة:")
                            Text(
                                text = formatArabicFullTarsaStamp(latestTarsaMillis),
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).padding(start = 8.dp)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("انتهاء الاشتراك:")
                            Text(formatArabicDate(currentSub.nextSupplyEpochMillis))
                        }
                    }
                }

                HorizontalDivider()

                // Highlighted Last Tarsa Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("last_tarsa_summary_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (latestTarsaMillis != null) {
                                    "آخر ترسة: ترس بيوم ${formatArabicWeekday(latestTarsaMillis)}"
                                } else {
                                    "آخر ترسة: لم تُسجّل ترسة بعد"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (latestTarsaMillis != null) {
                            Text(
                                text = "اليوم: ${formatArabicWeekday(latestTarsaMillis)}  •  التاريخ: ${formatArabicDate(latestTarsaMillis)}  •  الوقت: ${formatArabicTimeOnly(latestTarsaMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val latestRecord = completedTarsas.firstOrNull()
                            if (latestRecord != null) {
                                val extraNote = latestRecord.notes.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                                Text(
                                    text = "الكمية: ${latestRecord.quantityLiters} لتر$extraNote",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = "عند تسجيل تجديد أو ترسة سيظهر هنا اليوم والتاريخ والوقت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Subscriber Permanent Log Header ("سجل المشترك")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سجل المشترك",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("subscriber_history_header")
                    )
                    StatusPill(
                        text = "${completedTarsas.size} ترسة",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (completedTarsas.isEmpty()) {
                    Text(
                        text = "لا توجد ترسات مسجلة في سجل المشترك حتى الآن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val totalTarsas = completedTarsas.size
                        completedTarsas.forEachIndexed { idx, rec ->
                            val stamp = rec.completedDateEpochMillis ?: rec.scheduledDateEpochMillis
                            val sequenceNumber = totalTarsas - idx
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "ترسة #$sequenceNumber • ترس بيوم ${formatArabicWeekday(stamp)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (sequenceNumber == totalTarsas) {
                                                StatusPill(
                                                    text = "الأحدث",
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = "التاريخ: ${formatArabicDate(stamp)} • الوقت: ${formatArabicTimeOnly(stamp)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val detailsLine = buildList {
                                            if (rec.notes.isNotBlank()) add(rec.notes)
                                            if (rec.driverOrOperator.isNotBlank()) add("المجهز: ${rec.driverOrOperator}")
                                        }.joinToString(" • ")
                                        if (detailsLine.isNotBlank()) {
                                            Text(
                                                text = detailsLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    StatusPill(
                                        text = "${rec.quantityLiters} لتر",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    subscriptionTargetSub?.let { targetSub ->
        val liveSub = subscribers.firstOrNull { it.id == targetSub.id } ?: targetSub
        val countdown = computeSubscriptionCountdown(liveSub, currentDayMillis)
        SubscriptionDetailsDialog(
            subscriber = liveSub,
            countdown = countdown,
            currency = settings.currencyLabel,
            canManage = activeOperator.canManageSubscribers || activeOperator.canExecuteSupply,
            onDismiss = { subscriptionTargetSub = null },
            onRenewFromToday = { days ->
                onUpdateSubscription(liveSub.id, days, true)
                subscriptionTargetSub = null
            },
            onUpdateIntervalOnly = { days ->
                onUpdateSubscription(liveSub.id, days, false)
                subscriptionTargetSub = null
            }
        )
    }

    navigationChooserSub?.let { navSub ->
        val hasCoords = navSub.latitude != null && navSub.longitude != null
        val navQuery = DeviceMediaLocationHelper.buildSubscriberNavigationQuery(
            address = navSub.locationAddress,
            landmark = navSub.zone
        )
        val hasGoogleMaps = remember(context) {
            DeviceMediaLocationHelper.isPackageInstalled(context, "com.google.android.apps.maps")
        }
        val hasWaze = remember(context) {
            DeviceMediaLocationHelper.isPackageInstalled(context, "com.waze")
        }
        val label = "خزان #${navSub.tankNumber} - ${navSub.fullName}"

        AlertDialog(
            onDismissRequest = { navigationChooserSub = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Directions,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("اذهب الى المنزل", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (hasCoords) {
                            "التوجيه المباشر إلى إحداثيات GPS المسجلة لـ (${navSub.fullName}):\n${String.format(Locale.US, "%.5f, %.5f", navSub.latitude, navSub.longitude)}"
                        } else {
                            "البحث في الخريطة باستخدام العنوان / أقرب نقطة دالة:\n$navQuery"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            navigationChooserSub = null
                            DeviceMediaLocationHelper.navigateToSubscriberHome(
                                context = context,
                                latitude = navSub.latitude,
                                longitude = navSub.longitude,
                                address = navSub.locationAddress,
                                landmark = navSub.zone,
                                label = label,
                                preferredApp = DeviceMediaLocationHelper.NavigationAppOption.GOOGLE_MAPS
                            ).onFailure { onMessage(it.message ?: "تعذر فتح Google Maps") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_home_google_maps")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (hasGoogleMaps) "Google Maps (مثبّت)" else "Google Maps",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            navigationChooserSub = null
                            DeviceMediaLocationHelper.navigateToSubscriberHome(
                                context = context,
                                latitude = navSub.latitude,
                                longitude = navSub.longitude,
                                address = navSub.locationAddress,
                                landmark = navSub.zone,
                                label = label,
                                preferredApp = DeviceMediaLocationHelper.NavigationAppOption.WAZE
                            ).onFailure { onMessage(it.message ?: "تعذر فتح Waze") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_home_waze")
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (hasWaze) "Waze (مثبّت)" else "Waze",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = {
                            navigationChooserSub = null
                            DeviceMediaLocationHelper.navigateToSubscriberHome(
                                context = context,
                                latitude = navSub.latitude,
                                longitude = navSub.longitude,
                                address = navSub.locationAddress,
                                landmark = navSub.zone,
                                label = label,
                                preferredApp = DeviceMediaLocationHelper.NavigationAppOption.SYSTEM_DEFAULT
                            ).onFailure { onMessage(it.message ?: "تعذر فتح تطبيق الخرائط") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_home_system_chooser")
                    ) {
                        Text("اختيار تطبيق خرائط آخر على الجهاز")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { navigationChooserSub = null }) { Text("إغلاق") }
            }
        )
    }

    deleteConfirmSub?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmSub = null },
            title = { Text("تأكيد حذف المشترك", fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف الخزان #${target.tankNumber} (${target.fullName}) وجميع دفعاته وسجلاته؟") },
            confirmButton = {
                Button(onClick = {
                    onDeleteSubscriber(target)
                    deleteConfirmSub = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmSub = null }) { Text("إلغاء") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriberCard(
    subscriber: SubscriberEntity,
    nowMillis: Long,
    onClick: () -> Unit,
    onCountdownClick: () -> Unit
) {
    val countdown = computeSubscriptionCountdown(subscriber, nowMillis)
    val statusColors = rememberSubscriptionStatusColors(countdown.statusLevel)
    val phonesList = parsePhoneNumbers(subscriber.phone)
    val phoneDisplay = if (phonesList.isEmpty()) "بدون رقم" else phonesList.joinToString(" • ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("subscriber_card_${subscriber.tankNumber}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, statusColors.borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SubscriberAvatar(
                    photoPath = subscriber.photoPath,
                    tankNumber = subscriber.tankNumber,
                    active = subscriber.active,
                    size = 50.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = subscriber.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!subscriber.active) {
                            StatusPill(
                                text = "متوقف",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Phone,
                            contentDescription = "رقم الهاتف",
                            tint = if (phonesList.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = phoneDisplay,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (phonesList.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                            color = if (phonesList.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("subscriber_phone_text_${subscriber.tankNumber}")
                        )
                    }

                    val cardLandmark = subscriber.zone.takeUnless { it == "القطاع الأول" || it.isBlank() } ?: "بدون نقطة دالة"
                    val cardCapacity = if (subscriber.isExternalTank) "خارجي ${subscriber.tankCapacityLiters} لتر" else "${subscriber.tankCapacityLiters} لتر"
                    Text(
                        text = "$cardLandmark • $cardCapacity • كل ${subscriber.supplyIntervalDays} يوم",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val locationSnippet = when {
                        subscriber.locationAddress.isNotBlank() -> subscriber.locationAddress
                        subscriber.latitude != null && subscriber.longitude != null ->
                            String.format(Locale.US, "%.4f, %.4f", subscriber.latitude, subscriber.longitude)
                        else -> ""
                    }
                    if (locationSnippet.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = "الموقع",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = locationSnippet,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                SubscriptionCountdownCircle(
                    info = countdown,
                    size = 54.dp,
                    onClick = onCountdownClick,
                    modifier = Modifier.testTag("sub_countdown_${subscriber.tankNumber}")
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusPill(
                    text = countdown.shortStatusLabel,
                    containerColor = statusColors.containerColor,
                    contentColor = statusColors.contentColor
                )
                if (subscriber.isExternalTank) {
                    StatusPill(
                        text = "خارجي",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (subscriber.planNameSnapshot.isNotBlank()) {
                    StatusPill(
                        text = subscriber.planNameSnapshot,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
