package com.example.managerproject.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * All WorkManager scheduling in one place.
 *
 * Unique work names make sure there is never more than one copy of a job:
 * scheduling again with KEEP does nothing if the job already exists.
 */
class WorkScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context)

    /** Do not drain an almost empty battery for a reminder. */
    private val batteryFriendly = Constraints.Builder()
        .setRequiresBatteryNotLow(true)
        .build()

    /** Daily reminder check, first run at the next 9:00. */
    fun scheduleDailyReminders() {
        val request = PeriodicWorkRequestBuilder<DueDateReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntilNext(hour = 9), TimeUnit.MILLISECONDS)
            .setConstraints(batteryFriendly)
            .addTag(TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(DAILY_REMINDERS, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelDailyReminders() {
        workManager.cancelUniqueWork(DAILY_REMINDERS)
    }

    /** Weekly cleanup of old archived cards and unused photo files. */
    fun scheduleWeeklyCleanup() {
        val request = PeriodicWorkRequestBuilder<CleanupWorker>(7, TimeUnit.DAYS)
            .setConstraints(batteryFriendly)
            .addTag(TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(WEEKLY_CLEANUP, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** "Check now" in Settings: the same worker, once, straight away. */
    fun checkRemindersNow() {
        val request = OneTimeWorkRequestBuilder<DueDateReminderWorker>().addTag(TAG).build()
        workManager.enqueueUniqueWork(CHECK_NOW, ExistingWorkPolicy.REPLACE, request)
    }

    /** "Clean up now" in Settings. */
    fun cleanupNow() {
        val request = OneTimeWorkRequestBuilder<CleanupWorker>().addTag(TAG).build()
        workManager.enqueueUniqueWork(CLEANUP_NOW, ExistingWorkPolicy.REPLACE, request)
    }

    /** Status of the last "Check now" / "Clean up now" (null if never run), for the Settings screen. */
    fun observeCheckNow(): Flow<WorkInfo?> =
        workManager.getWorkInfosForUniqueWorkFlow(CHECK_NOW).map { it.firstOrNull() }

    fun observeCleanupNow(): Flow<WorkInfo?> =
        workManager.getWorkInfosForUniqueWorkFlow(CLEANUP_NOW).map { it.firstOrNull() }

    companion object {
        const val TAG = "manager_project_work"
        const val DAILY_REMINDERS = "daily_due_reminders"
        const val WEEKLY_CLEANUP = "weekly_cleanup"
        const val CHECK_NOW = "check_reminders_now"
        const val CLEANUP_NOW = "cleanup_now"

        /** Milliseconds from [now] until the next [hour]:00 (today if still ahead, else tomorrow). */
        fun delayUntilNext(hour: Int, now: Long = System.currentTimeMillis()): Long {
            val next = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
            }
            return next.timeInMillis - now
        }
    }
}
