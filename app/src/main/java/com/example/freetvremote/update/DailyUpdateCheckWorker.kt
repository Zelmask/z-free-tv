package com.example.freetvremote.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.freetvremote.data.AppUpdateRepository
import java.io.IOException
import java.util.concurrent.TimeUnit

class DailyUpdateCheckWorker(
    context: Context,
    workerParameters: WorkerParameters
) : CoroutineWorker(context, workerParameters) {
    override suspend fun doWork(): Result {
        return try {
            AppUpdateRepository(applicationContext).checkForUpdates()
            Result.success()
        } catch (exception: IOException) {
            Result.retry()
        }
    }
}

object AppUpdateScheduler {
    private const val UNIQUE_WORK_NAME = "daily_github_update_check"
    private const val INITIAL_WORK_NAME = "initial_github_update_check"

    fun setEnabled(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            workManager.cancelUniqueWork(INITIAL_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val initialRequest = OneTimeWorkRequestBuilder<DailyUpdateCheckWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(
            INITIAL_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            initialRequest
        )

        val request = PeriodicWorkRequestBuilder<DailyUpdateCheckWorker>(
            1,
            TimeUnit.DAYS
        )
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
