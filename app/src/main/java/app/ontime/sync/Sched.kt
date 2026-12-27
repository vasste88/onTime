package app.ontime.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import app.ontime.RefreshWorker

/** Schedules background syncs. Android limits periodic work to 15-minute intervals. */
object Sched {
    private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun start(c: Context) {
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(
            "refresh", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).setConstraints(net).build(),
        )
    }

    /** Synchronizes all cards immediately, replacing a running sync. */
    fun now(c: Context) = once(c, force = true, ExistingWorkPolicy.REPLACE)

    /** Synchronizes the cards that are due, unless a sync is running. */
    fun tick(c: Context) = once(c, force = false, ExistingWorkPolicy.KEEP)

    private fun once(c: Context, force: Boolean, policy: ExistingWorkPolicy) {
        WorkManager.getInstance(c).enqueueUniqueWork(
            "refresh-now", policy,
            OneTimeWorkRequestBuilder<RefreshWorker>().setInputData(workDataOf("force" to force)).build(),
        )
    }

    fun stop(c: Context) {
        WorkManager.getInstance(c).cancelUniqueWork("refresh")
    }
}
