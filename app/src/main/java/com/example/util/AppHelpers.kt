package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.location.Location
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import com.example.data.model.MaintenanceRecord
import com.example.data.model.OrderSummaryItem
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

object WhatsAppHelper {
  const val DEFAULT_ADMIN_WA_INTERNATIONAL = "6281364796931"
  const val DEFAULT_AUTO_MESSAGE = " apakah saya bisa mendapatkan info lebih lanjut tentang produk jasa ini?"

  fun openAdminLiveChat(
    context: Context,
    extraContext: String? = null,
    adminPhoneOverride: String? = null,
    defaultMessageOverride: String? = null,
  ) {
    val cleanDigits = PhoneNumberHelper.formatWithPlus62(adminPhoneOverride.orEmpty())
      .removePrefix("+")
      .takeIf { it.length >= 10 }
      ?: DEFAULT_ADMIN_WA_INTERNATIONAL
    val baseMessage = defaultMessageOverride?.trim().takeIf { !it.isNullOrBlank() }
      ?: DEFAULT_AUTO_MESSAGE
    val fullMessage = if (extraContext.isNullOrBlank()) {
      baseMessage
    } else {
      "$baseMessage ($extraContext)"
    }
    val encoded = Uri.encode(fullMessage)
    val uri = Uri.parse("https://wa.me/$cleanDigits?text=$encoded")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
      context.startActivity(intent)
    }.onFailure {
      Toast.makeText(
        context,
        "Tidak dapat membuka WhatsApp. Pastikan WhatsApp atau browser terpasang.",
        Toast.LENGTH_LONG,
      ).show()
    }
  }

  fun openChatWithNumber(context: Context, rawPhone: String, message: String? = null) {
    val intlDigits = PhoneNumberHelper.formatWithPlus62(rawPhone).removePrefix("+")
    if (intlDigits.length < 10) {
      Toast.makeText(context, "Nomor WhatsApp tidak valid.", Toast.LENGTH_SHORT).show()
      return
    }
    val url = if (message.isNullOrBlank()) {
      "https://wa.me/$intlDigits"
    } else {
      "https://wa.me/$intlDigits?text=${Uri.encode(message)}"
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
      context.startActivity(intent)
    }.onFailure {
      Toast.makeText(
        context,
        "Tidak dapat membuka WhatsApp. Pastikan WhatsApp atau browser terpasang.",
        Toast.LENGTH_LONG,
      ).show()
    }
  }
}

object MapsHelper {
  fun openCoordinates(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String = "Lokasi Order",
  ) {
    if (latitude == 0.0 && longitude == 0.0) {
      Toast.makeText(context, "Titik koordinat belum tersedia.", Toast.LENGTH_SHORT).show()
      return
    }
    val coords = String.format(Locale.US, "%.6f,%.6f", latitude, longitude)
    val encodedLabel = Uri.encode(label.ifBlank { "Lokasi Order" })
    val geoUri = Uri.parse("geo:$coords?q=$coords($encodedLabel)")
    val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
      setPackage("com.google.android.apps.maps")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val genericGeoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$coords")
    val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    runCatching {
      context.startActivity(mapsIntent)
    }.recoverCatching {
      context.startActivity(genericGeoIntent)
    }.recoverCatching {
      context.startActivity(webIntent)
    }.onFailure {
      Toast.makeText(
        context,
        "Tidak dapat membuka aplikasi Google Maps.",
        Toast.LENGTH_LONG,
      ).show()
    }
  }
}

object NotificationHelper {
  private const val CHANNEL_ID = "halo_client_nusa_admin_orders"
  private const val GROUP_KEY = "com.aistudio.haloclientnusa.NOTIFICATIONS"
  private const val SUMMARY_ID = 900_001
  const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"

  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    }
    return true
  }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel = NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.notification_channel_admin),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = context.getString(R.string.notification_channel_desc)
        enableVibration(true)
        enableLights(true)
        setShowBadge(true)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildOpenAppIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, com.example.MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
    }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  fun showOrderNotification(
    context: Context,
    id: Int,
    title: String,
    message: String,
    postSummary: Boolean = true,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannel(context)
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val largeIcon = runCatching {
      BitmapFactory.decodeResource(context.resources, R.drawable.ic_app_logo_clean)
    }.getOrNull()
    val pendingIntent = buildOpenAppIntent(context, id)

    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_app_logo)
      .setColor(0xFFFF6D00.toInt())
      .setContentTitle(title)
      .setContentText(message)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_MESSAGE)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setDefaults(NotificationCompat.DEFAULT_ALL)
      .setGroup(GROUP_KEY)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)
    if (largeIcon != null) {
      builder.setLargeIcon(largeIcon)
    }
    manager.notify(id, builder.build())

    if (postSummary && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val activeCount = runCatching {
        manager.activeNotifications.count {
          it.id != SUMMARY_ID && it.notification.group == GROUP_KEY
        }
      }.getOrDefault(0)
      if (activeCount >= 2) {
        val summary = NotificationCompat.Builder(context, CHANNEL_ID)
          .setSmallIcon(R.drawable.ic_stat_app_logo)
          .setColor(0xFFFF6D00.toInt())
          .setContentTitle(context.getString(R.string.app_name))
          .setContentText("$activeCount notifikasi baru")
          .setStyle(
            NotificationCompat.InboxStyle()
              .setSummaryText("$activeCount notifikasi")
          )
          .setGroup(GROUP_KEY)
          .setGroupSummary(true)
          .setContentIntent(buildOpenAppIntent(context, SUMMARY_ID))
          .setAutoCancel(true)
          .build()
        manager.notify(SUMMARY_ID, summary)
      }
    }
  }

  fun cancelNotification(context: Context, id: Int) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.cancel(id)
  }

  fun cancelAll(context: Context) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.cancelAll()
  }
}

object ImageUrlHelper {
  private val driveFilePathRegex = Regex("""drive\.google\.com/file/d/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
  private val driveQueryIdRegex = Regex("""[?&]id=([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

  fun normalizeImageUrl(raw: String?): String {
    val cleaned = raw.orEmpty().trim().removePrefix("'").trim()
    if (cleaned.isBlank()) return ""
    if (!cleaned.startsWith("http://", ignoreCase = true) &&
      !cleaned.startsWith("https://", ignoreCase = true)
    ) {
      return ""
    }

    if (cleaned.contains("drive.google.com", ignoreCase = true)) {
      val pathMatch = driveFilePathRegex.find(cleaned)?.groupValues?.getOrNull(1)
      val queryMatch = driveQueryIdRegex.find(cleaned)?.groupValues?.getOrNull(1)
      val fileId = pathMatch ?: queryMatch
      if (!fileId.isNullOrBlank()) {
        return "https://lh3.googleusercontent.com/d/$fileId"
      }
    }

    if (cleaned.contains("dropbox.com", ignoreCase = true)) {
      return when {
        cleaned.contains("dl=0") -> cleaned.replace("dl=0", "raw=1")
        !cleaned.contains("raw=1") && !cleaned.contains("dl=1") -> {
          val sep = if (cleaned.contains("?")) "&" else "?"
          "${cleaned}${sep}raw=1"
        }
        else -> cleaned
      }
    }

    return cleaned
  }
}

object PhoneNumberHelper {

  fun stripToLocalDigits(raw: String): String {
    val cleaned = raw.trim().removePrefix("'").trim()
    val plain = when {
      cleaned.contains('E', ignoreCase = true) ->
        runCatching { BigDecimal(cleaned).toPlainString() }.getOrDefault(cleaned)
      cleaned.endsWith(".0") -> cleaned.removeSuffix(".0")
      else -> cleaned
    }
    val digits = plain.filter { it.isDigit() }
    val stripped = when {
      plain.startsWith("+62") -> digits.removePrefix("62")
      digits.startsWith("62") && digits.length > 2 -> digits.removePrefix("62")
      digits.startsWith("0") -> digits.dropWhile { it == '0' }
      else -> digits
    }
    return stripped.take(13)
  }

  fun formatWithPlus62(raw: String): String {
    val local = stripToLocalDigits(raw)
    return if (local.isEmpty()) "" else "+62$local"
  }

  fun isValidIndonesiaNumber(raw: String): Boolean = stripToLocalDigits(raw).length >= 8
}

object DateTimeFormatterHelper {
  private val indonesianLocale = Locale("id", "ID")

  fun formatLocalDateTime(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val parsed = parseToDate(trimmed) ?: return trimmed.take(16).replace("T", " ")
    val out = SimpleDateFormat("dd MMM yyyy • HH:mm", indonesianLocale).apply {
      timeZone = TimeZone.getDefault()
    }
    return out.format(parsed)
  }

  fun formatDateOnly(date: Date): String {
    val out = SimpleDateFormat("dd MMM yyyy", indonesianLocale).apply {
      timeZone = TimeZone.getDefault()
    }
    return out.format(date)
  }

  internal fun parseToDate(value: String): Date? {
    // 1. ISO-8601 UTC (e.g., 2026-12-16T05:00:00.123Z or 2026-12-16T05:00:00Z)
    val utcPatterns = listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss'Z'",
      "yyyy-MM-dd'T'HH:mm'Z'",
    )
    for (pattern in utcPatterns) {
      val parsed = runCatching {
        SimpleDateFormat(pattern, Locale.US).apply {
          timeZone = TimeZone.getTimeZone("UTC")
          isLenient = false
        }.parse(value)
      }.getOrNull()
      if (parsed != null) return parsed
    }

    // 2. ISO-8601 with numeric timezone offset (e.g., +08:00 or +0800)
    val normalizedOffset = Regex("([+-]\\d{2}):(\\d{2})$").replace(value, "$1$2")
    val offsetPatterns = listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
      "yyyy-MM-dd'T'HH:mm:ssZ",
      "yyyy-MM-dd'T'HH:mmZ",
    )
    for (pattern in offsetPatterns) {
      val parsed = runCatching {
        SimpleDateFormat(pattern, Locale.US).apply {
          isLenient = false
        }.parse(normalizedOffset)
      }.getOrNull()
      if (parsed != null) return parsed
    }

    // 3. Google Sheets / JS Date string fallback
    val jsPatterns = listOf(
      "EEE MMM dd yyyy HH:mm:ss 'GMT'Z",
      "EEE MMM dd HH:mm:ss zzz yyyy",
    )
    val beforeParen = value.substringBefore(" (").trim()
    for (pattern in jsPatterns) {
      val parsed = runCatching {
        SimpleDateFormat(pattern, Locale.US).parse(beforeParen)
      }.getOrNull()
      if (parsed != null) return parsed
    }

    // 4. Local datetime or date-only strings
    val localPatterns = listOf(
      "yyyy-MM-dd HH:mm:ss",
      "yyyy-MM-dd HH:mm",
      "yyyy-MM-dd'T'HH:mm:ss.SSS",
      "yyyy-MM-dd'T'HH:mm:ss",
      "yyyy-MM-dd'T'HH:mm",
      "yyyy-MM-dd",
    )
    for (pattern in localPatterns) {
      val parsed = runCatching {
        SimpleDateFormat(pattern, Locale.US).apply {
          timeZone = TimeZone.getDefault()
          isLenient = false
        }.parse(value)
      }.getOrNull()
      if (parsed != null) return parsed
    }

    return null
  }
}

object MaintenanceScheduleHelper {
  const val CLEANING_INTERVAL_MONTHS = 3

  private data class ParsedCleaningDetail(
    val serviceType: String,
    val brand: String,
    val capacity: String,
  )

  fun deriveFromCompletedCleaningOrders(orders: List<OrderSummaryItem>): List<MaintenanceRecord> =
    orders
      .filter {
        it.orderType.equals("CLEANING", ignoreCase = true) &&
          it.status.equals("SELESAI", ignoreCase = true)
      }
      .mapNotNull { order ->
        val rawDate = order.updatedAt.ifBlank { order.createdAt }
        val baseDate = DateTimeFormatterHelper.parseToDate(rawDate) ?: return@mapNotNull null
        val nextDate = addMonthsClamped(baseDate, CLEANING_INTERVAL_MONTHS)
        val parsed = parseCleaningSummary(order.detailSummary)
        baseDate.time to MaintenanceRecord(
          recordId = "MNT-${order.orderId}",
          userId = "",
          username = order.clientName,
          unitLabel = "${order.clientName.ifBlank { "Client" }} (${order.orderId})",
          brand = parsed.brand,
          capacityPkBtu = parsed.capacity,
          serviceType = parsed.serviceType,
          lastServiceDate = DateTimeFormatterHelper.formatDateOnly(baseDate),
          nextScheduleDate = DateTimeFormatterHelper.formatDateOnly(nextDate),
          technician = "Tim Teknis Nusa",
          notes = "Otomatis dari order Jasa Cleaning AC (${order.orderId}) berstatus SELESAI (+3 bulan).",
          status = "SELESAI",
        )
      }
      .sortedByDescending { it.first }
      .map { it.second }

  fun deriveForOrder(order: OrderSummaryItem): MaintenanceRecord? =
    deriveFromCompletedCleaningOrders(listOf(order)).firstOrNull()

  fun addMonthsClamped(baseDate: Date, months: Int): Date {
    val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
      time = baseDate
      val originalDay = get(Calendar.DAY_OF_MONTH)
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, months)
      val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
      set(Calendar.DAY_OF_MONTH, minOf(originalDay, maxDay))
    }
    return cal.time
  }

  private fun parseCleaningSummary(summary: String): ParsedCleaningDetail {
    val cleaned = summary.trim().removePrefix("Cuci AC:").trim()
    val parts = cleaned.split("•").map { it.trim() }
    val serviceType = parts.getOrNull(0).orEmpty().ifBlank { "Jasa Cleaning AC" }
    val brandAndCap = parts.getOrNull(1).orEmpty()
    val brand = brandAndCap.substringBefore("(").trim().ifBlank { "AC" }
    val capacity = if (brandAndCap.contains("(")) {
      brandAndCap.substringAfter("(").removeSuffix(")").trim()
    } else {
      ""
    }
    return ParsedCleaningDetail(
      serviceType = serviceType,
      brand = brand,
      capacity = capacity,
    )
  }
}

object ProfilePhotoHelper {

  suspend fun saveProfilePhoto(context: Context, userId: String, uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
          ?: throw IllegalStateException("Tidak dapat membaca foto profil.")
        if (bytes.isEmpty()) throw IllegalStateException("File gambar kosong.")
        if (bytes.size > 10 * 1024 * 1024) {
          throw IllegalStateException("Ukuran foto profil maksimal 10 MB.")
        }
        val safeUser = userId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val dir = File(context.filesDir, "profile_photos").apply { mkdirs() }
        dir.listFiles()?.filter { it.name.startsWith("avatar_${safeUser}_") }?.forEach { it.delete() }
        val file = File(dir, "avatar_${safeUser}_${System.currentTimeMillis()}.jpg")
        file.writeBytes(bytes)
        file.absolutePath
      }
    }

  suspend fun encodeCompressedJpegBase64(localPath: String): Pair<String, String>? =
    withContext(Dispatchers.IO) {
      val file = localPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.canRead() }
        ?: return@withContext null
      runCatching {
        val rawBytes = file.readBytes()
        if (rawBytes.isEmpty() || rawBytes.size > 10 * 1024 * 1024) return@runCatching null
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
        val uploadBytes = if (decoded != null) {
          val maxDim = 1024
          val longest = maxOf(decoded.width, decoded.height)
          val scaled = if (longest > maxDim) {
            val ratio = maxDim.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
              decoded,
              (decoded.width * ratio).toInt().coerceAtLeast(1),
              (decoded.height * ratio).toInt().coerceAtLeast(1),
              true,
            )
          } else {
            decoded
          }
          val out = ByteArrayOutputStream()
          scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
          if (scaled !== decoded) scaled.recycle()
          decoded.recycle()
          out.toByteArray()
        } else {
          rawBytes
        }
        file.name to Base64.encodeToString(uploadBytes, Base64.NO_WRAP)
      }.getOrNull()
    }
}

data class ResolvedLocation(
  val latitude: Double,
  val longitude: Double,
  val addressText: String,
  val accuracyMeters: Float = 0f,
  val provider: String = "",
)

object LocationHelper {

  fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun hasFineLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

  fun isLocationEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
      ?: return false
    return runCatching {
      lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
        lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
    }.getOrDefault(false)
  }

  @SuppressLint("MissingPermission")
  suspend fun getHighAccuracyLocation(context: Context): Result<ResolvedLocation> {
    if (!hasLocationPermission(context)) {
      return Result.failure(SecurityException("Izin lokasi belum diberikan."))
    }
    if (!isLocationEnabled(context)) {
      return Result.failure(IllegalStateException("GPS belum aktif. Aktifkan Lokasi/GPS pada perangkat Anda."))
    }

    val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    val cts = CancellationTokenSource()

    val request = com.google.android.gms.location.CurrentLocationRequest.Builder()
      .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
      .setGranularity(com.google.android.gms.location.Granularity.GRANULARITY_FINE)
      .setMaxUpdateAgeMillis(0L)
      .setDurationMillis(12_000L)
      .build()

    var bestLocation: Location? = suspendCancellableCoroutine { cont ->
      fusedClient.getCurrentLocation(request, cts.token)
        .addOnSuccessListener { loc ->
          if (cont.isActive) cont.resume(loc)
        }
        .addOnFailureListener {
          if (cont.isActive) cont.resume(null)
        }
      cont.invokeOnCancellation { cts.cancel() }
    }

    // Fallback: request a few high-accuracy updates if getCurrentLocation returned null
    if (bestLocation == null || (bestLocation.hasAccuracy() && bestLocation.accuracy > 50f)) {
      val refined = requestBestFix(fusedClient, bestLocation)
      if (refined != null) {
        bestLocation = refined
      }
    }

    // Final fallback to lastLocation so map pinning still completes when indoors
    if (bestLocation == null) {
      bestLocation = suspendCancellableCoroutine { cont ->
        fusedClient.lastLocation
          .addOnSuccessListener { loc ->
            if (cont.isActive) cont.resume(loc)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      }
    }

    val location = bestLocation
      ?: return Result.failure(IllegalStateException("GPS belum mendapatkan sinyal. Pastikan GPS aktif dan coba lagi."))

    val address = reverseGeocode(context, location.latitude, location.longitude)
    return Result.success(
      ResolvedLocation(
        latitude = location.latitude,
        longitude = location.longitude,
        addressText = address,
        accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
        provider = location.provider.orEmpty(),
      )
    )
  }

  @SuppressLint("MissingPermission")
  private suspend fun requestBestFix(
    fusedClient: com.google.android.gms.location.FusedLocationProviderClient,
    initialBest: Location?,
  ): Location? = suspendCancellableCoroutine { cont ->
    var best: Location? = initialBest
    val locRequest = com.google.android.gms.location.LocationRequest.Builder(
      Priority.PRIORITY_HIGH_ACCURACY,
      1_000L,
    )
      .setMinUpdateIntervalMillis(500L)
      .setMaxUpdates(5)
      .setDurationMillis(8_000L)
      .build()

    val callback = object : com.google.android.gms.location.LocationCallback() {
      override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
        for (loc in result.locations) {
          val currentBest = best
          if (currentBest == null || (loc.hasAccuracy() && (!currentBest.hasAccuracy() || loc.accuracy < currentBest.accuracy))) {
            best = loc
          }
        }
        val b = best
        if (b != null && b.hasAccuracy() && b.accuracy <= 20f && cont.isActive) {
          fusedClient.removeLocationUpdates(this)
          cont.resume(b)
        }
      }

      override fun onLocationAvailability(availability: com.google.android.gms.location.LocationAvailability) {
        if (!availability.isLocationAvailable && cont.isActive) {
          fusedClient.removeLocationUpdates(this)
          cont.resume(best)
        }
      }
    }

    fusedClient.requestLocationUpdates(locRequest, callback, android.os.Looper.getMainLooper())
      .addOnFailureListener {
        if (cont.isActive) cont.resume(best)
      }

    val handler = android.os.Handler(android.os.Looper.getMainLooper())
    val timeoutRunnable = Runnable {
      fusedClient.removeLocationUpdates(callback)
      if (cont.isActive) cont.resume(best)
    }
    handler.postDelayed(timeoutRunnable, 8_500L)

    cont.invokeOnCancellation {
      handler.removeCallbacks(timeoutRunnable)
      fusedClient.removeLocationUpdates(callback)
    }
  }

  suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String =
    withContext(Dispatchers.IO) {
      val geocoderResult = runCatching {
        @Suppress("DEPRECATION")
        val list = Geocoder(context, Locale("id", "ID")).getFromLocation(lat, lng, 1)
        list?.firstOrNull()?.getAddressLine(0).orEmpty().trim()
      }.getOrDefault("")
      if (geocoderResult.isNotBlank()) return@withContext geocoderResult

      val nominatimResult = runCatching {
        val urlStr = String.format(
          Locale.US,
          "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&accept-language=id",
          lat,
          lng,
        )
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
          connectTimeout = 5000
          readTimeout = 5000
          requestMethod = "GET"
          setRequestProperty("User-Agent", "HalosahabatNusa/1.0 (Android)")
        }
        try {
          if (conn.responseCode in 200..299) {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            org.json.JSONObject(body).optString("display_name", "").trim()
          } else {
            ""
          }
        } finally {
          conn.disconnect()
        }
      }.getOrDefault("")
      if (nominatimResult.isNotBlank()) return@withContext nominatimResult

      String.format(Locale.US, "Titik Lokasi Maps (%.6f, %.6f)", lat, lng)
    }
}

object CurrencyFormatter {
  private val idrFormat = NumberFormat.getCurrencyInstance(Locale("id", "ID")).apply {
    maximumFractionDigits = 0
  }

  fun formatIdr(amount: Double): String =
    if (amount <= 0.0) "Hubungi Admin" else idrFormat.format(amount)
}

object NetworkMonitor {

  fun isCurrentlyOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return hasValidatedInternet(caps)
  }

  private fun hasValidatedInternet(caps: NetworkCapabilities): Boolean =
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

  suspend fun checkInternetReachability(
    context: Context,
    forceProbe: Boolean = false,
  ): Boolean = withContext(Dispatchers.IO) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return@withContext false
    val active = cm.activeNetwork ?: return@withContext false
    val caps = cm.getNetworkCapabilities(active) ?: return@withContext false
    if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
      return@withContext false
    }
    if (!forceProbe && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
      return@withContext true
    }
    probeInternetEndpoint()
  }

  private fun probeInternetEndpoint(): Boolean = runCatching {
    val conn = (URL("https://clients3.google.com/generate_204").openConnection() as HttpURLConnection).apply {
      connectTimeout = 2500
      readTimeout = 2500
      instanceFollowRedirects = false
      useCaches = false
      requestMethod = "HEAD"
    }
    try {
      conn.responseCode in 200..399
    } finally {
      conn.disconnect()
    }
  }.getOrDefault(false)

  fun observeOnlineStatus(context: Context): Flow<Boolean> = callbackFlow {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    if (cm == null) {
      trySend(false)
      close()
      return@callbackFlow
    }

    var activeNetworkRef: Network? = cm.activeNetwork
    var probeJob: Job? = null

    val emitVerifiedStatus = {
      probeJob?.cancel()
      val immediate = isCurrentlyOnline(context)
      trySend(immediate)
      probeJob = launch {
        trySend(checkInternetReachability(context))
      }
    }

    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        activeNetworkRef = network
        emitVerifiedStatus()
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        activeNetworkRef = network
        val validated = hasValidatedInternet(networkCapabilities)
        probeJob?.cancel()
        trySend(validated)
        if (!validated && networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
          probeJob = launch {
            trySend(checkInternetReachability(context))
          }
        }
      }

      override fun onLost(network: Network) {
        probeJob?.cancel()
        val currentActive = cm.activeNetwork
        if (currentActive == null || currentActive == network || activeNetworkRef == network) {
          activeNetworkRef = if (currentActive == network) null else currentActive
          val stillOnline = if (activeNetworkRef != null) {
            isCurrentlyOnline(context)
          } else {
            false
          }
          trySend(stillOnline)
        } else {
          trySend(isCurrentlyOnline(context))
        }
      }

      override fun onUnavailable() {
        probeJob?.cancel()
        activeNetworkRef = null
        trySend(false)
      }
    }

    emitVerifiedStatus()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      runCatching { cm.registerDefaultNetworkCallback(callback) }
    } else {
      val request = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
      runCatching { cm.registerNetworkCallback(request, callback) }
    }

    awaitClose {
      probeJob?.cancel()
      runCatching { cm.unregisterNetworkCallback(callback) }
    }
  }.distinctUntilChanged()
}

data class PickedPdfFile(
  val fileName: String,
  val bytes: ByteArray,
)

object PdfFileHelper {

  suspend fun readPdfFromUri(context: Context, uri: Uri): Result<PickedPdfFile> =
    withContext(Dispatchers.IO) {
      runCatching {
        var displayName = "Laporan_AC.pdf"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0 && cursor.moveToFirst()) {
            displayName = cursor.getString(idx) ?: displayName
          }
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
          ?: throw IllegalStateException("Tidak dapat membaca file PDF.")
        if (bytes.isEmpty()) throw IllegalStateException("File PDF kosong.")
        if (bytes.size > 15 * 1024 * 1024) {
          throw IllegalStateException("Ukuran file PDF maksimal 15 MB.")
        }
        PickedPdfFile(fileName = displayName, bytes = bytes)
      }
    }

  suspend fun writeCachePdf(context: Context, reportId: String, bytes: ByteArray): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.cacheDir, "ac_reports_pdf").apply { mkdirs() }
        val file = File(dir, "$reportId.pdf")
        file.writeBytes(bytes)
        file
      }
    }

  suspend fun saveToDownloads(
    context: Context,
    fileName: String,
    bytes: ByteArray,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, safeName)
          put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
          put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HaloClientNusa")
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
          ?: throw IllegalStateException("Gagal membuat file di folder Download.")
        resolver.openOutputStream(uri)?.use { out ->
          out.write(bytes)
        } ?: throw IllegalStateException("Gagal menulis file PDF.")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        "Tersimpan di Download/HaloClientNusa/$safeName"
      } else {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, safeName)
        outFile.writeBytes(bytes)
        "Tersimpan di ${outFile.absolutePath}"
      }
    }
  }
}
