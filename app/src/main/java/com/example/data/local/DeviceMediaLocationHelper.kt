package com.example.data.local

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

data class GpsCoordinates(
    val latitude: Double,
    val longitude: Double
)

object DeviceMediaLocationHelper {

    private fun photosDir(context: Context): File =
        File(context.filesDir, "subscriber_photos").apply { mkdirs() }

    private fun brandingDir(context: Context): File =
        File(context.filesDir, "station_branding").apply { mkdirs() }

    fun createCameraPhotoTarget(context: Context): Pair<File, Uri> {
        val file = File(photosDir(context), "sub_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun copyPickedPhotoToInternalStorage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val targetFile = File(photosDir(context), "sub_gal_${System.currentTimeMillis()}.jpg")
                val bitmap = decodeUriAtMaxDimension(context, sourceUri, maxDimPx = 1280)
                if (bitmap != null) {
                    FileOutputStream(targetFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    bitmap.recycle()
                } else {
                    val inputStream = context.contentResolver.openInputStream(sourceUri)
                        ?: return@withContext Result.failure(IllegalStateException("تعذر فتح الصورة المختارة"))
                    targetFile.writeBytes(inputStream.use { it.readBytes() })
                }
                Result.success(targetFile.absolutePath)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveStationLogoToInternalStorage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val dir = brandingDir(context)
                val targetFile = File(dir, "station_logo_${System.currentTimeMillis()}.png")
                val bitmap = decodeUriAtMaxDimension(context, sourceUri, maxDimPx = 1024)
                    ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة ملف اللوغو المختار"))
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bitmap.recycle()
                dir.listFiles()?.forEach { old ->
                    if (old.name.startsWith("station_logo_") && old.absolutePath != targetFile.absolutePath) {
                        runCatching { old.delete() }
                    }
                }
                Result.success(targetFile.absolutePath)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveStationHeroToInternalStorage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val dir = brandingDir(context)
                val bitmap = decodeUriAtMaxDimension(context, sourceUri, maxDimPx = 2400)
                    ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة صورة المحطة المختارة"))
                val usePng = bitmap.hasAlpha()
                val ext = if (usePng) "png" else "jpg"
                val targetFile = File(dir, "station_hero_${System.currentTimeMillis()}.$ext")
                FileOutputStream(targetFile).use { out ->
                    if (usePng) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } else {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
                    }
                }
                bitmap.recycle()
                dir.listFiles()?.forEach { old ->
                    if (old.name.startsWith("station_hero_") && old.absolutePath != targetFile.absolutePath) {
                        runCatching { old.delete() }
                    }
                }
                Result.success(targetFile.absolutePath)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun deleteBrandingFileIfLocal(context: Context, path: String) {
        if (path.isBlank()) return
        val dir = brandingDir(context).canonicalPath
        val file = File(path)
        runCatching {
            if (file.exists() && file.canonicalPath.startsWith(dir)) {
                file.delete()
            }
        }
    }

    private fun decodeUriAtMaxDimension(context: Context, sourceUri: Uri, maxDimPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val w = info.size.width
                val h = info.size.height
                val largest = max(w, h)
                if (largest > maxDimPx && largest > 0) {
                    val scale = maxDimPx.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
            return decoded
        }

        val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return null
        val rawBytes = inputStream.use { it.readBytes() }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
        val largest = max(decoded.width, decoded.height)
        return if (largest > maxDimPx && largest > 0) {
            val scale = maxDimPx.toFloat() / largest.toFloat()
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }

    private fun calculateInSampleSize(outWidth: Int, outHeight: Int, targetMaxPx: Int): Int {
        var sample = 1
        while (
            (outWidth / (sample * 2)) >= targetMaxPx ||
            (outHeight / (sample * 2)) >= targetMaxPx
        ) {
            sample *= 2
        }
        return sample
    }

    fun loadScaledBitmapFromFile(path: String, maxSizePx: Int = 512): Bitmap? =
        loadHighQualityBitmapFromFile(path, maxSizePx)

    fun loadHighQualityBitmapFromFile(path: String, maxSizePx: Int = 2400): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentGpsLocation(context: Context): Result<GpsCoordinates> =
        withContext(Dispatchers.Main) {
            try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    ?: return@withContext Result.failure(IllegalStateException("خدمة الموقع غير متوفرة"))

                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

                if (providers.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("يرجى تفعيل خدمة الموقع (GPS) على الجهاز"))
                }

                // Try live fix with short timeout first, fall back to best lastKnownLocation
                val primaryProvider = if (LocationManager.GPS_PROVIDER in providers) {
                    LocationManager.GPS_PROVIDER
                } else {
                    providers.first()
                }

                val liveLocation: Location? = withTimeoutOrNull(7000L) {
                    suspendCancellableCoroutine { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        try {
                            LocationManagerCompat.getCurrentLocation(
                                lm,
                                primaryProvider,
                                signal,
                                ContextCompat.getMainExecutor(context)
                            ) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }

                val resolved = liveLocation ?: providers.firstNotNullOfOrNull { p ->
                    runCatching { lm.getLastKnownLocation(p) }.getOrNull()
                }

                if (resolved != null) {
                    Result.success(GpsCoordinates(resolved.latitude, resolved.longitude))
                } else {
                    Result.failure(IllegalStateException("تعذر التقاط إشارة GPS حالياً — يمكنك إدخال الإحداثيات يدوياً"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    enum class NavigationAppOption(val arabicTitle: String, val packageName: String?) {
        GOOGLE_MAPS("Google Maps", "com.google.android.apps.maps"),
        WAZE("Waze", "com.waze"),
        SYSTEM_DEFAULT("تطبيق الخرائط المتوفر على الجهاز", null)
    }

    fun buildSubscriberNavigationQuery(address: String, landmark: String): String {
        val cleanAddress = address.trim()
        val cleanLandmark = landmark.trim().takeUnless { it == "القطاع الأول" } ?: ""
        return when {
            cleanAddress.isNotBlank() && cleanLandmark.isNotBlank() &&
                !cleanAddress.contains(cleanLandmark, ignoreCase = true) -> "$cleanAddress، $cleanLandmark"
            cleanAddress.isNotBlank() -> cleanAddress
            cleanLandmark.isNotBlank() -> cleanLandmark
            else -> ""
        }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    fun navigateToSubscriberHome(
        context: Context,
        latitude: Double?,
        longitude: Double?,
        address: String,
        landmark: String,
        label: String,
        preferredApp: NavigationAppOption
    ): Result<Unit> {
        val hasCoords = latitude != null && longitude != null
        val searchQuery = buildSubscriberNavigationQuery(address, landmark)
        if (!hasCoords && searchQuery.isBlank()) {
            return Result.failure(
                IllegalStateException("لا توجد إحداثيات GPS أو عنوان أو نقطة دالة لهذا المشترك")
            )
        }

        val encodedLabel = Uri.encode(label.ifBlank { "منزل المشترك" })
        val candidateIntents = buildList {
            when (preferredApp) {
                NavigationAppOption.GOOGLE_MAPS -> {
                    if (hasCoords) {
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("google.navigation:q=$latitude,$longitude")
                            ).setPackage("com.google.android.apps.maps")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
                            ).setPackage("com.google.android.apps.maps")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
                            )
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
                            )
                        )
                    } else {
                        val encodedQ = Uri.encode(searchQuery)
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:0,0?q=$encodedQ")
                            ).setPackage("com.google.android.apps.maps")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedQ")
                            )
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:0,0?q=$encodedQ")
                            )
                        )
                    }
                }

                NavigationAppOption.WAZE -> {
                    if (hasCoords) {
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("waze://?ll=$latitude,$longitude&navigate=yes")
                            ).setPackage("com.waze")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://waze.com/ul?ll=$latitude,$longitude&navigate=yes")
                            ).setPackage("com.waze")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://waze.com/ul?ll=$latitude,$longitude&navigate=yes")
                            )
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
                            )
                        )
                    } else {
                        val encodedQ = Uri.encode(searchQuery)
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("waze://?q=$encodedQ&navigate=yes")
                            ).setPackage("com.waze")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://waze.com/ul?q=$encodedQ&navigate=yes")
                            ).setPackage("com.waze")
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://waze.com/ul?q=$encodedQ&navigate=yes")
                            )
                        )
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:0,0?q=$encodedQ")
                            )
                        )
                    }
                }

                NavigationAppOption.SYSTEM_DEFAULT -> {
                    if (hasCoords) {
                        val geoIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
                        )
                        add(Intent.createChooser(geoIntent, "اذهب الى المنزل"))
                        add(geoIntent)
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
                            )
                        )
                    } else {
                        val encodedQ = Uri.encode(searchQuery)
                        val geoIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("geo:0,0?q=$encodedQ")
                        )
                        add(Intent.createChooser(geoIntent, "اذهب الى المنزل"))
                        add(geoIntent)
                        add(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedQ")
                            )
                        )
                    }
                }
            }
        }

        for (intent in candidateIntents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return Result.success(Unit)
        }

        return Result.failure(IllegalStateException("تعذر فتح تطبيق الخرائط أو المتصفح على هذا الجهاز"))
    }

    fun openLocationInMaps(
        context: Context,
        latitude: Double?,
        longitude: Double?,
        address: String,
        label: String
    ): Result<Unit> = navigateToSubscriberHome(
        context = context,
        latitude = latitude,
        longitude = longitude,
        address = address,
        landmark = "",
        label = label,
        preferredApp = NavigationAppOption.SYSTEM_DEFAULT
    )
}
