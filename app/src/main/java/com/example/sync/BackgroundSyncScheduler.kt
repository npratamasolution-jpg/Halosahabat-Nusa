package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object BackgroundSyncScheduler {
  private const val UNIQUE_PERIODIC_WORK = "halo_nusa_periodic_background_sync"
  private const val UNIQUE_IMMEDIATE_WORK = "halo_nusa_immediate_background_sync"

  private fun connectedConstraints(): Constraints =
    Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

  fun schedulePeriodicSync(context: Context) {
    val request = PeriodicWorkRequestBuilder<BackgroundSyncWorker>(
      15L,
      TimeUnit.MINUTES,
    )
      .setConstraints(connectedConstraints())
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1L, TimeUnit.MINUTES)
      .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
      UNIQUE_PERIODIC_WORK,
      ExistingPeriodicWorkPolicy.KEEP,
      request,
    )
  }

  fun enqueueImmediateSync(
    context: Context,
    initialDelaySeconds: Long = 0L,
  ) {
    val builder = OneTimeWorkRequestBuilder<BackgroundSyncWorker>()
      .setConstraints(connectedConstraints())
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)

    if (initialDelaySeconds > 0L) {
      builder.setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
    }

    WorkManager.getInstance(context).enqueueUniqueWork(
      UNIQUE_IMMEDIATE_WORK,
      ExistingWorkPolicy.REPLACE,
      builder.build(),
    )
  }

  fun cancelAllSync(context: Context) {
    val wm = WorkManager.getInstance(context)
    wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    wm.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
  }
}
