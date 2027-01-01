package com.busyledger.app.data.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

enum class BackupFrequency(val days: Long?, val label: String) {
    OFF(null, "Off (Manual Only)"),
    DAILY(1, "Daily"),
    WEEKLY(7, "Weekly"),
    MONTHLY(30, "Monthly")
}

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val backupRepository: BackupRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // In production, retrieve stored Drive OAuth token & encrypted recovery key from Keystore-backed prefs
        val token = inputData.getString("drive_token")
        val email = inputData.getString("drive_email")
        val passphrase = inputData.getString("backup_passphrase")

        if (token.isNullOrBlank() || email.isNullOrBlank() || passphrase.isNullOrBlank()) {
            return Result.success()
        }

        val res = backupRepository.uploadToGoogleDriveAppData(token, email, passphrase)
        return if (res.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "busy_ledger_auto_backup"

        fun schedule(context: Context, frequency: BackupFrequency, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context)
            val days = frequency.days
            if (days == null) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(days, TimeUnit.DAYS)
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
