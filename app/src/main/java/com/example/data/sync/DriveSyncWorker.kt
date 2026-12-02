package com.example.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MusyawarahApp
import com.example.data.repository.SyncOutcome

class DriveSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MusyawarahApp ?: return Result.failure()
        val repository = app.container.repository
        val settings = app.container.syncPreferences.getSnapshot()

        if (!settings.isDriveConnected || !settings.autoSyncEnabled) {
            return Result.success()
        }

        return when (val outcome = repository.syncPendingToDrive(explicitAccessToken = null)) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.NeedsInteractiveAuth -> Result.failure()
            is SyncOutcome.NotConnected -> Result.success()
            is SyncOutcome.Offline -> Result.retry()
            is SyncOutcome.Error -> {
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        }
    }
}
