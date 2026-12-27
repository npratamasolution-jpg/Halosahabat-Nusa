package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.preferences.AppPreferences
import com.example.data.remote.GasApiClient
import com.example.data.repository.HaloNusaRepository
import com.example.util.NetworkMonitor
import com.example.util.NotificationHelper
import com.example.util.PhoneNumberHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first

class BackgroundSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  companion object {
    private const val PROFILE_INCOMPLETE_NOTIF_ID = "LOCAL-COMPLETE-PROFILE"
    private const val PROFILE_ALERT_COOLDOWN_MS = 12L * 60L * 60L * 1000L
  }

  override suspend fun doWork(): Result {
    val prefs = AppPreferences(applicationContext)
    val settings = prefs.settingsFlow.first()
    val userId = settings.user.userId
    val isLoggedIn = settings.sessionToken.isNotBlank() && settings.user.username.isNotBlank()
    if (!isLoggedIn || settings.gasWebAppUrl.isBlank()) {
      return Result.success()
    }

    val online = NetworkMonitor.checkInternetReachability(applicationContext, forceProbe = true)
    if (!online) {
      return Result.retry()
    }

    val repository = HaloNusaRepository(GasApiClient(), prefs)
    var hadNetworkError = false

    val notifsResult = repository.fetchNotifications()
    notifsResult.onSuccess { notifs ->
      val knownIds = prefs.getNotifiedIds(userId)
      val unreadNew = notifs.filter { !it.readFlag && it.notifId !in knownIds }

      if (settings.notificationsEnabled && unreadNew.isNotEmpty()) {
        unreadNew.asReversed().forEachIndexed { index, item ->
          NotificationHelper.showOrderNotification(
            context = applicationContext,
            id = item.notifId.hashCode(),
            title = item.title,
            message = item.message,
            postSummary = index == unreadNew.lastIndex,
          )
        }
      }

      val idsToRecord = unreadNew.map { it.notifId }.toSet()
      if (idsToRecord.isNotEmpty()) {
        prefs.addNotifiedIds(userId, idsToRecord)
      }

      val nowLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
      prefs.saveLastSyncLabel(userId, nowLabel)
    }.onFailure {
      hadNetworkError = true
    }

    // Periodic gentle reminder if profile fields are still incomplete (at most once every 12h)
    if (settings.notificationsEnabled) {
      val missing = buildList {
        val hasLocalPhoto = settings.profilePhotoPath.isNotBlank() && File(settings.profilePhotoPath).exists()
        val hasDrivePhoto = settings.user.photoUrl.isNotBlank()
        if (!hasLocalPhoto && !hasDrivePhoto) add("Foto Profil")
        if (!PhoneNumberHelper.isValidIndonesiaNumber(settings.user.whatsapp)) add("No WhatsApp (+62)")
        if (settings.user.defaultAddress.isBlank()) add("Alamat Default")
      }
      if (missing.isNotEmpty()) {
        val lastAlert = prefs.getLastProfileAlertTime(userId)
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastAlert >= PROFILE_ALERT_COOLDOWN_MS) {
          NotificationHelper.showOrderNotification(
            context = applicationContext,
            id = PROFILE_INCOMPLETE_NOTIF_ID.hashCode(),
            title = "Lengkapi Data Akun Saya",
            message = "Data berikut belum lengkap: ${missing.joinToString(", ")}. Buka menu Akun Saya untuk melengkapinya.",
          )
          prefs.setLastProfileAlertTime(userId, nowMs)
        }
      } else {
        NotificationHelper.cancelNotification(applicationContext, PROFILE_INCOMPLETE_NOTIF_ID.hashCode())
      }
    }

    return if (hadNetworkError) Result.retry() else Result.success()
  }
}
