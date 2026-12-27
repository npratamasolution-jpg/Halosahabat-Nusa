package com.example.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.AppPreferences
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
      return
    }

    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        NotificationHelper.ensureChannel(context)
        val settings = AppPreferences(context.applicationContext).settingsFlow.first()
        val isLoggedIn = settings.sessionToken.isNotBlank() && settings.user.username.isNotBlank()
        if (isLoggedIn) {
          BackgroundSyncScheduler.schedulePeriodicSync(context.applicationContext)
          BackgroundSyncScheduler.enqueueImmediateSync(context.applicationContext, initialDelaySeconds = 10L)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
