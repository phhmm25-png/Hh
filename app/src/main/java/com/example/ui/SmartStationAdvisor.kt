package com.example.ui

import com.example.data.local.StationOperationEntity
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import com.example.data.local.SupplyRecordEntity
import com.example.data.local.SupplyStatus
import com.example.ui.components.SubscriptionStatusLevel
import com.example.ui.components.computeSubscriptionCountdown
import com.example.ui.components.formatAmount
import com.example.ui.components.formatArabicDate
import java.util.Calendar
import kotlin.math.abs

enum class SmartAlertSeverity(val arabicLabel: String) {
    URGENT("عاجل"),
    WARNING("تنبيه"),
    INFO("معلومة")
}

enum class SmartAlertCategory {
    SUBSCRIPTION_EXPIRED,
    SUBSCRIPTION_EXPIRING,
    FILTER_CHANGE,
    CHEMICAL_WASH,
    TDS_WATER,
    STATION_MAINTENANCE
}

data class SmartAlertItem(
    val id: String,
    val title: String,
    val detail: String,
    val actionLabel: String,
    val severity: SmartAlertSeverity,
    val category: SmartAlertCategory
)

data class OfflineDailyBriefing(
    val headline: String,
    val prioritySteps: List<String>,
    val alerts: List<SmartAlertItem>,
    val urgentCount: Int,
    val warningCount: Int,
    val expiredSubCount: Int,
    val expiringSubCount: Int,
    val dueSupplyCount: Int,
    val stationContextPrompt: String
)

object SmartStationAdvisor {

    private const val MILLIS_PER_DAY = 86_400_000L

    fun analyze(
        subscribers: List<SubscriberEntity>,
        operations: List<StationOperationEntity>,
        supplyRecords: List<SupplyRecordEntity>,
        maintenanceSummary: StationMaintenanceSummary,
        settings: StationSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): OfflineDailyBriefing {
        val alerts = mutableListOf<SmartAlertItem>()
        val priorities = mutableListOf<String>()

        val activeSubs = subscribers.filter { it.active }
        val countdowns = activeSubs.map { sub -> sub to computeSubscriptionCountdown(sub, nowMillis) }

        val expiredSubs = countdowns.filter { it.second.statusLevel == SubscriptionStatusLevel.EXPIRED_RED }
            .sortedBy { it.second.daysRemaining }
        val expiringSubs = countdowns.filter { it.second.statusLevel == SubscriptionStatusLevel.EXPIRING_YELLOW }
            .sortedBy { it.second.daysRemaining }

        if (expiredSubs.isNotEmpty()) {
            val preview = expiredSubs.take(4).joinToString("، ") { (sub, info) ->
                "خزان #${sub.tankNumber} (${sub.fullName} - منذ ${abs(info.daysRemaining)}ي)"
            }
            val extra = if (expiredSubs.size > 4) " و${expiredSubs.size - 4} آخرين" else ""
            alerts.add(
                SmartAlertItem(
                    id = "alert_expired_subs",
                    title = "اشتراكات منتهية (${expiredSubs.size})",
                    detail = "$preview$extra",
                    actionLabel = "عرض المشتركين",
                    severity = SmartAlertSeverity.URGENT,
                    category = SmartAlertCategory.SUBSCRIPTION_EXPIRED
                )
            )
            priorities.add("عاجل: مراجعة وتجديد ${expiredSubs.size} اشتراك منتهي (أولها خزان #${expiredSubs.first().first.tankNumber} - ${expiredSubs.first().first.fullName}).")
        }

        if (expiringSubs.isNotEmpty()) {
            val preview = expiringSubs.take(4).joinToString("، ") { (sub, info) ->
                val dayDesc = if (info.daysRemaining == 0) "اليوم" else "متبقي ${info.daysRemaining}ي"
                "خزان #${sub.tankNumber} ($dayDesc)"
            }
            val extra = if (expiringSubs.size > 4) " و${expiringSubs.size - 4} آخرين" else ""
            alerts.add(
                SmartAlertItem(
                    id = "alert_expiring_subs",
                    title = "اشتراكات قرب الانتهاء (${expiringSubs.size})",
                    detail = "$preview$extra",
                    actionLabel = "مراجعة الاشتراكات",
                    severity = SmartAlertSeverity.WARNING,
                    category = SmartAlertCategory.SUBSCRIPTION_EXPIRING
                )
            )
            priorities.add("قريباً: ${expiringSubs.size} اشتراك باقي عليها 3 أيام أو أقل ($preview).")
        }

        val endOfToday = endOfTodayMillis(nowMillis)
        val dueSupplies = supplyRecords.filter {
            SupplyStatus.fromRaw(it.status) == SupplyStatus.PENDING &&
                it.scheduledDateEpochMillis <= endOfToday
        }.sortedBy { it.scheduledDateEpochMillis }

        // TDS check alert
        val tds = maintenanceSummary.latestTdsCheck
        if (tds == null) {
            alerts.add(
                SmartAlertItem(
                    id = "alert_tds_missing",
                    title = "فحص جودة الماء (TDS) غير مسجل",
                    detail = "سجّل قراءة TDS الحالية لمتابعة نقاوة الماء وكفاءة الفلاتر.",
                    actionLabel = "فحص TDS",
                    severity = SmartAlertSeverity.INFO,
                    category = SmartAlertCategory.TDS_WATER
                )
            )
        } else {
            val ppm = tds.tdsPpm ?: 0.0
            val ppmText = if (ppm % 1.0 == 0.0) ppm.toInt().toString() else ppm.toString()
            when {
                ppm > 300.0 -> {
                    alerts.add(
                        SmartAlertItem(
                            id = "alert_tds_high",
                            title = "ارتفاع قراءة TDS ($ppmText ppm)",
                            detail = "التقييم: ${tds.tdsQualityLabel} • بتاريخ ${formatArabicDate(tds.recordedAtMillis)}. يُنصح بفحص الفلاتر والغسيل فوراً.",
                            actionLabel = "صيانة المحطة",
                            severity = SmartAlertSeverity.URGENT,
                            category = SmartAlertCategory.TDS_WATER
                        )
                    )
                    priorities.add("عاجل: قراءة TDS مرتفعة ($ppmText ppm) وتحتاج فحص الفلاتر وتبديلها أو الغسيل.")
                }
                ppm > 150.0 -> {
                    alerts.add(
                        SmartAlertItem(
                            id = "alert_tds_moderate",
                            title = "تنبيه قراءة TDS ($ppmText ppm)",
                            detail = "التقييم: ${tds.tdsQualityLabel} • يُفضّل مراقبة الفلاتر وإجراء فحص قريب.",
                            actionLabel = "فحص الصيانة",
                            severity = SmartAlertSeverity.WARNING,
                            category = SmartAlertCategory.TDS_WATER
                        )
                    )
                    priorities.add("انتباه: قراءة TDS متوسطة ($ppmText ppm) — يفضّل متابعة الفلاتر.")
                }
            }
        }

        // Filter change reminder
        val filterOp = maintenanceSummary.latestFilterChange
        if (filterOp == null) {
            alerts.add(
                SmartAlertItem(
                    id = "alert_filter_missing",
                    title = "تبديل الفلاتر غير مسجل",
                    detail = "لم يتم تسجيل أي عملية تبديل فلاتر بعد في سجل المحطة.",
                    actionLabel = "تسجيل تبديل",
                    severity = SmartAlertSeverity.INFO,
                    category = SmartAlertCategory.FILTER_CHANGE
                )
            )
        } else {
            val interval = filterOp.reminderIntervalDays
            if (interval != null && interval > 0) {
                val daysElapsed = ((nowMillis - filterOp.recordedAtMillis) / MILLIS_PER_DAY).toInt()
                val daysLeft = interval - daysElapsed
                when {
                    daysLeft < 0 -> {
                        alerts.add(
                            SmartAlertItem(
                                id = "alert_filter_overdue",
                                title = "تأخر موعد تبديل الفلاتر (منذ ${abs(daysLeft)} يوم)",
                                detail = "آخر تبديل: ${formatArabicDate(filterOp.recordedAtMillis)} • التنبيه كل $interval يوم.",
                                actionLabel = "تبديل فلاتر",
                                severity = SmartAlertSeverity.URGENT,
                                category = SmartAlertCategory.FILTER_CHANGE
                            )
                        )
                        priorities.add("عاجل: موعد تبديل الفلاتر متأخر منذ ${abs(daysLeft)} يوم.")
                    }
                    daysLeft <= 3 -> {
                        alerts.add(
                            SmartAlertItem(
                                id = "alert_filter_soon",
                                title = if (daysLeft == 0) "موعد تبديل الفلاتر اليوم" else "اقترب موعد تبديل الفلاتر (باقي $daysLeft يوم)",
                                detail = "آخر تبديل: ${formatArabicDate(filterOp.recordedAtMillis)} • كل $interval يوم.",
                                actionLabel = "تبديل فلاتر",
                                severity = SmartAlertSeverity.WARNING,
                                category = SmartAlertCategory.FILTER_CHANGE
                            )
                        )
                        priorities.add("صيانة: تبديل الفلاتر مستحق خلال $daysLeft يوم.")
                    }
                }
            }
        }

        // Chemical wash reminder
        val washOp = maintenanceSummary.latestChemicalWash
        if (washOp == null) {
            alerts.add(
                SmartAlertItem(
                    id = "alert_wash_missing",
                    title = "الغسيل الكيميائي غير مسجل",
                    detail = "سجّل آخر غسيل كيميائي مع فترة التنبيه لتصلك تذكيرات تلقائية.",
                    actionLabel = "غسيل كيميائي",
                    severity = SmartAlertSeverity.INFO,
                    category = SmartAlertCategory.CHEMICAL_WASH
                )
            )
        } else {
            val interval = washOp.reminderIntervalDays
            if (interval != null && interval > 0) {
                val daysElapsed = ((nowMillis - washOp.recordedAtMillis) / MILLIS_PER_DAY).toInt()
                val daysLeft = interval - daysElapsed
                when {
                    daysLeft < 0 -> {
                        alerts.add(
                            SmartAlertItem(
                                id = "alert_wash_overdue",
                                title = "تأخر الغسيل الكيميائي (منذ ${abs(daysLeft)} يوم)",
                                detail = "آخر غسيل: ${formatArabicDate(washOp.recordedAtMillis)} • التنبيه كل $interval يوم.",
                                actionLabel = "تسجيل غسيل",
                                severity = SmartAlertSeverity.URGENT,
                                category = SmartAlertCategory.CHEMICAL_WASH
                            )
                        )
                        priorities.add("عاجل: موعد الغسيل الكيميائي متأخر منذ ${abs(daysLeft)} يوم.")
                    }
                    daysLeft <= 3 -> {
                        alerts.add(
                            SmartAlertItem(
                                id = "alert_wash_soon",
                                title = if (daysLeft == 0) "موعد الغسيل الكيميائي اليوم" else "اقترب الغسيل الكيميائي (باقي $daysLeft يوم)",
                                detail = "آخر غسيل: ${formatArabicDate(washOp.recordedAtMillis)} • كل $interval يوم.",
                                actionLabel = "تسجيل غسيل",
                                severity = SmartAlertSeverity.WARNING,
                                category = SmartAlertCategory.CHEMICAL_WASH
                            )
                        )
                        priorities.add("صيانة: الغسيل الكيميائي مستحق خلال $daysLeft يوم.")
                    }
                }
            }
        }

        // General maintenance age alert
        val maintOp = maintenanceSummary.latestMaintenance
        if (maintOp != null) {
            val daysSince = ((nowMillis - maintOp.recordedAtMillis) / MILLIS_PER_DAY).toInt()
            if (daysSince >= 30) {
                alerts.add(
                    SmartAlertItem(
                        id = "alert_maint_age",
                        title = "مر $daysSince يوم على آخر صيانة عامة",
                        detail = "آخر صيانة (${maintOp.maintenanceKind}) بتاريخ ${formatArabicDate(maintOp.recordedAtMillis)}.",
                        actionLabel = "تسجيل صيانة",
                        severity = SmartAlertSeverity.INFO,
                        category = SmartAlertCategory.STATION_MAINTENANCE
                    )
                )
            }
        }

        val sortedAlerts = alerts.sortedBy { it.severity.ordinal }
        val urgentCount = sortedAlerts.count { it.severity == SmartAlertSeverity.URGENT }
        val warningCount = sortedAlerts.count { it.severity == SmartAlertSeverity.WARNING }

        if (priorities.isEmpty()) {
            priorities.add("وضع المحطة ممتاز اليوم: لا توجد اشتراكات منتهية أو أعطال صيانة عاجلة.")
            if (subscribers.isEmpty()) {
                priorities.add("ابدأ بإضافة المشتركين الحقيقيين من زر (+) لتفعيل المتابعة اليومية.")
            }
        }

        val headline = when {
            urgentCount > 0 -> "لديك $urgentCount تنبيهات عاجلة و$warningCount تنبيهات قريبة تحتاج انتباهك اليوم."
            warningCount > 0 -> "لديك $warningCount مهام وتنبيهات قريبة لمتابعة اليوم."
            else -> "أمور المحطة مستقرة وممتازة اليوم."
        }

        val contextPrompt = buildString {
            appendLine("اسم المحطة: ${settings.stationName}")
            appendLine("إجمالي المشتركين: ${subscribers.size} (النشطون: ${activeSubs.size})")
            appendLine("اشتراكات منتهية: ${expiredSubs.size}")
            if (expiredSubs.isNotEmpty()) {
                appendLine(
                    "أمثلة المنتهية: " + expiredSubs.take(6).joinToString("، ") { (s, c) ->
                        "#${s.tankNumber} ${s.fullName} (متأخر ${abs(c.daysRemaining)} يوم، سعة ${s.tankCapacityLiters}ل)"
                    }
                )
            }
            appendLine("اشتراكات تنتهي خلال 3 أيام أو اليوم: ${expiringSubs.size}")
            if (expiringSubs.isNotEmpty()) {
                appendLine(
                    "أمثلة القريبة: " + expiringSubs.take(6).joinToString("، ") { (s, c) ->
                        "#${s.tankNumber} ${s.fullName} (باقي ${c.daysRemaining} يوم)"
                    }
                )
            }
            appendLine("آخر قراءة TDS: ${tds?.let { "${it.tdsPpm} ppm (${it.tdsQualityLabel}) بتاريخ ${formatArabicDate(it.recordedAtMillis)}" } ?: "غير مسجل"}")
            appendLine("آخر تبديل فلاتر: ${filterOp?.let { "${formatArabicDate(it.recordedAtMillis)} (كل ${it.reminderIntervalDays ?: 0} يوم)" } ?: "غير مسجل"}")
            appendLine("آخر غسيل كيميائي: ${washOp?.let { "${formatArabicDate(it.recordedAtMillis)} (كل ${it.reminderIntervalDays ?: 0} يوم)" } ?: "غير مسجل"}")
            appendLine("آخر صيانة محطة: ${maintOp?.let { "${it.maintenanceKind} بتاريخ ${formatArabicDate(it.recordedAtMillis)}" } ?: "غير مسجل"}")
        }

        return OfflineDailyBriefing(
            headline = headline,
            prioritySteps = priorities,
            alerts = sortedAlerts,
            urgentCount = urgentCount,
            warningCount = warningCount,
            expiredSubCount = expiredSubs.size,
            expiringSubCount = expiringSubs.size,
            dueSupplyCount = dueSupplies.size,
            stationContextPrompt = contextPrompt
        )
    }

    private fun endOfTodayMillis(nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }
}
