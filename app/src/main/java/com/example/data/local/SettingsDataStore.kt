package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.supraDataStore: DataStore<Preferences> by preferencesDataStore(name = "supra_settings")

data class StationSettings(
    val stationName: String = "محطة سجاد آرو",
    val currencyLabel: String = "د.ع",
    val defaultMonthlyFee: Double = 0.0,
    val defaultCapacityLiters: Int = 500,
    val defaultIsExternalTank: Boolean = false,
    val defaultIntervalDays: Int = 30,
    val defaultLandmark: String = "",
    val defaultAreaAddress: String = "",
    val defaultPlanId: Long = 0L,
    val stationLogoPath: String = "",
    val stationHeroPath: String = "",
    val autoSyncEnabled: Boolean = true,
    val pendingCloudSync: Boolean = false,
    val lastSyncedEmail: String = "",
    val lastLocalBackupMillis: Long = 0L,
    val lastCloudSyncMillis: Long = 0L,
    val activeStaffId: Long = 0L
)

data class CachedGoogleSession(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val lastSignedInMillis: Long = 0L
) {
    val hasSession: Boolean get() = uid.isNotBlank()
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val STATION_NAME = stringPreferencesKey("station_name")
        val CURRENCY_LABEL = stringPreferencesKey("currency_label")
        val DEFAULT_MONTHLY_FEE = doublePreferencesKey("default_monthly_fee")
        val DEFAULT_CAPACITY_LITERS = intPreferencesKey("default_capacity_liters")
        val DEFAULT_IS_EXTERNAL_TANK = booleanPreferencesKey("default_is_external_tank")
        val DEFAULT_INTERVAL_DAYS = intPreferencesKey("default_interval_days")
        val DEFAULT_LANDMARK = stringPreferencesKey("default_landmark")
        val LEGACY_DEFAULT_ZONE = stringPreferencesKey("default_zone")
        val DEFAULT_AREA_ADDRESS = stringPreferencesKey("default_area_address")
        val DEFAULT_PLAN_ID = longPreferencesKey("default_plan_id")
        val STATION_LOGO_PATH = stringPreferencesKey("station_logo_path")
        val STATION_HERO_PATH = stringPreferencesKey("station_hero_path")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val PENDING_CLOUD_SYNC = booleanPreferencesKey("pending_cloud_sync")
        val LAST_SYNCED_EMAIL = stringPreferencesKey("last_synced_email")
        val LAST_LOCAL_BACKUP_MILLIS = longPreferencesKey("last_local_backup_millis")
        val LAST_CLOUD_SYNC_MILLIS = longPreferencesKey("last_cloud_sync_millis")
        val ACTIVE_STAFF_ID = longPreferencesKey("active_staff_id")

        val CACHED_UID = stringPreferencesKey("cached_uid")
        val CACHED_DISPLAY_NAME = stringPreferencesKey("cached_display_name")
        val CACHED_EMAIL = stringPreferencesKey("cached_email")
        val CACHED_SIGNED_IN_MILLIS = longPreferencesKey("cached_signed_in_millis")
    }

    val stationSettingsFlow: Flow<StationSettings> = context.supraDataStore.data.map { prefs ->
        val rawLandmark = prefs[Keys.DEFAULT_LANDMARK] ?: prefs[Keys.LEGACY_DEFAULT_ZONE] ?: ""
        val cleanLandmark = if (rawLandmark == "القطاع الأول") "" else rawLandmark
        StationSettings(
            stationName = prefs[Keys.STATION_NAME] ?: "محطة سجاد آرو",
            currencyLabel = prefs[Keys.CURRENCY_LABEL] ?: "د.ع",
            defaultMonthlyFee = prefs[Keys.DEFAULT_MONTHLY_FEE] ?: 0.0,
            defaultCapacityLiters = prefs[Keys.DEFAULT_CAPACITY_LITERS] ?: 500,
            defaultIsExternalTank = prefs[Keys.DEFAULT_IS_EXTERNAL_TANK] ?: false,
            defaultIntervalDays = prefs[Keys.DEFAULT_INTERVAL_DAYS] ?: 30,
            defaultLandmark = cleanLandmark,
            defaultAreaAddress = prefs[Keys.DEFAULT_AREA_ADDRESS] ?: "",
            defaultPlanId = prefs[Keys.DEFAULT_PLAN_ID] ?: 0L,
            stationLogoPath = prefs[Keys.STATION_LOGO_PATH] ?: "",
            stationHeroPath = prefs[Keys.STATION_HERO_PATH] ?: "",
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            pendingCloudSync = prefs[Keys.PENDING_CLOUD_SYNC] ?: false,
            lastSyncedEmail = prefs[Keys.LAST_SYNCED_EMAIL] ?: "",
            lastLocalBackupMillis = prefs[Keys.LAST_LOCAL_BACKUP_MILLIS] ?: 0L,
            lastCloudSyncMillis = prefs[Keys.LAST_CLOUD_SYNC_MILLIS] ?: 0L,
            activeStaffId = prefs[Keys.ACTIVE_STAFF_ID] ?: 0L
        )
    }

    val cachedGoogleSessionFlow: Flow<CachedGoogleSession> = context.supraDataStore.data.map { prefs ->
        CachedGoogleSession(
            uid = prefs[Keys.CACHED_UID] ?: "",
            displayName = prefs[Keys.CACHED_DISPLAY_NAME] ?: "",
            email = prefs[Keys.CACHED_EMAIL] ?: "",
            lastSignedInMillis = prefs[Keys.CACHED_SIGNED_IN_MILLIS] ?: 0L
        )
    }

    suspend fun updateStationSettings(
        stationName: String,
        currencyLabel: String,
        defaultMonthlyFee: Double,
        defaultCapacityLiters: Int,
        defaultIsExternalTank: Boolean,
        defaultIntervalDays: Int,
        defaultLandmark: String,
        defaultAreaAddress: String,
        defaultPlanId: Long,
        stationLogoPath: String? = null,
        stationHeroPath: String? = null
    ) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.STATION_NAME] = stationName.trim().ifBlank { "محطة سجاد آرو" }
            prefs[Keys.CURRENCY_LABEL] = currencyLabel.trim().ifBlank { "د.ع" }
            prefs[Keys.DEFAULT_MONTHLY_FEE] = defaultMonthlyFee.coerceAtLeast(0.0)
            prefs[Keys.DEFAULT_CAPACITY_LITERS] = defaultCapacityLiters.coerceAtLeast(50)
            prefs[Keys.DEFAULT_IS_EXTERNAL_TANK] = defaultIsExternalTank
            prefs[Keys.DEFAULT_INTERVAL_DAYS] = defaultIntervalDays.coerceAtLeast(1)
            val cleanLandmark = defaultLandmark.trim().let { if (it == "القطاع الأول") "" else it }
            prefs[Keys.DEFAULT_LANDMARK] = cleanLandmark
            prefs.remove(Keys.LEGACY_DEFAULT_ZONE)
            prefs[Keys.DEFAULT_AREA_ADDRESS] = defaultAreaAddress.trim()
            prefs[Keys.DEFAULT_PLAN_ID] = defaultPlanId.coerceAtLeast(0L)
            if (stationLogoPath != null) {
                prefs[Keys.STATION_LOGO_PATH] = stationLogoPath.trim()
            }
            if (stationHeroPath != null) {
                prefs[Keys.STATION_HERO_PATH] = stationHeroPath.trim()
            }
        }
    }

    suspend fun updateStationBranding(
        stationName: String? = null,
        stationLogoPath: String? = null,
        stationHeroPath: String? = null
    ) {
        context.supraDataStore.edit { prefs ->
            if (stationName != null) {
                prefs[Keys.STATION_NAME] = stationName.trim().ifBlank { "محطة سجاد آرو" }
            }
            if (stationLogoPath != null) {
                prefs[Keys.STATION_LOGO_PATH] = stationLogoPath.trim()
            }
            if (stationHeroPath != null) {
                prefs[Keys.STATION_HERO_PATH] = stationHeroPath.trim()
            }
        }
    }

    suspend fun setDefaultPlanSelection(
        planId: Long,
        capacityLiters: Int? = null,
        isExternalTank: Boolean? = null,
        price: Double? = null,
        intervalDays: Int? = null
    ) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_PLAN_ID] = planId.coerceAtLeast(0L)
            if (capacityLiters != null) {
                prefs[Keys.DEFAULT_CAPACITY_LITERS] = capacityLiters.coerceAtLeast(50)
            }
            if (isExternalTank != null) {
                prefs[Keys.DEFAULT_IS_EXTERNAL_TANK] = isExternalTank
            }
            if (price != null) {
                prefs[Keys.DEFAULT_MONTHLY_FEE] = price.coerceAtLeast(0.0)
            }
            if (intervalDays != null) {
                prefs[Keys.DEFAULT_INTERVAL_DAYS] = intervalDays.coerceAtLeast(1)
            }
        }
    }

    suspend fun setActiveStaffId(staffId: Long) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_STAFF_ID] = staffId
        }
    }

    suspend fun recordLocalBackupTimestamp(millis: Long = System.currentTimeMillis()) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.LAST_LOCAL_BACKUP_MILLIS] = millis
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC_ENABLED] = enabled
        }
    }

    suspend fun markPendingCloudSync(pending: Boolean) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.PENDING_CLOUD_SYNC] = pending
        }
    }

    suspend fun recordCloudSyncTimestamp(
        millis: Long = System.currentTimeMillis(),
        email: String = ""
    ) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_SYNC_MILLIS] = millis
            prefs[Keys.PENDING_CLOUD_SYNC] = false
            if (email.isNotBlank()) {
                prefs[Keys.LAST_SYNCED_EMAIL] = email.trim()
            }
        }
    }

    suspend fun applyRestoredSettingsFromCloud(
        cloudSettings: StationSettings,
        syncedMillis: Long = System.currentTimeMillis(),
        email: String = ""
    ) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.STATION_NAME] = cloudSettings.stationName.trim().ifBlank { "محطة سجاد آرو" }
            prefs[Keys.CURRENCY_LABEL] = cloudSettings.currencyLabel.trim().ifBlank { "د.ع" }
            prefs[Keys.DEFAULT_MONTHLY_FEE] = cloudSettings.defaultMonthlyFee.coerceAtLeast(0.0)
            prefs[Keys.DEFAULT_CAPACITY_LITERS] = cloudSettings.defaultCapacityLiters.coerceAtLeast(50)
            prefs[Keys.DEFAULT_IS_EXTERNAL_TANK] = cloudSettings.defaultIsExternalTank
            prefs[Keys.DEFAULT_INTERVAL_DAYS] = cloudSettings.defaultIntervalDays.coerceAtLeast(1)
            val cleanLandmark = cloudSettings.defaultLandmark.trim().let { if (it == "القطاع الأول") "" else it }
            prefs[Keys.DEFAULT_LANDMARK] = cleanLandmark
            prefs.remove(Keys.LEGACY_DEFAULT_ZONE)
            prefs[Keys.DEFAULT_AREA_ADDRESS] = cloudSettings.defaultAreaAddress.trim()
            prefs[Keys.DEFAULT_PLAN_ID] = cloudSettings.defaultPlanId.coerceAtLeast(0L)
            prefs[Keys.LAST_CLOUD_SYNC_MILLIS] = syncedMillis
            prefs[Keys.PENDING_CLOUD_SYNC] = false
            if (email.isNotBlank()) {
                prefs[Keys.LAST_SYNCED_EMAIL] = email.trim()
            }
        }
    }

    suspend fun saveCachedGoogleSession(uid: String, displayName: String, email: String) {
        context.supraDataStore.edit { prefs ->
            prefs[Keys.CACHED_UID] = uid
            prefs[Keys.CACHED_DISPLAY_NAME] = displayName
            prefs[Keys.CACHED_EMAIL] = email
            prefs[Keys.CACHED_SIGNED_IN_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun clearCachedGoogleSession() {
        context.supraDataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_UID)
            prefs.remove(Keys.CACHED_DISPLAY_NAME)
            prefs.remove(Keys.CACHED_EMAIL)
            prefs.remove(Keys.CACHED_SIGNED_IN_MILLIS)
        }
    }
}
