package com.example

import android.app.Application
import com.example.data.preferences.AppPreferences
import com.example.sync.BackgroundSyncScheduler
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HaloClientNusaApp : Application() {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    NotificationHelper.ensureChannel(this)
    appScope.launch {
      val settings = AppPreferences(applicationContext).settingsFlow.first()
      val isLoggedIn = settings.sessionToken.isNotBlank() && settings.user.username.isNotBlank()
      if (isLoggedIn) {
        BackgroundSyncScheduler.schedulePeriodicSync(applicationContext)
      }
    }
  }
}
