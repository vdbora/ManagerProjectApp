package com.example.managerproject.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.managerproject.ManagerApplication
import kotlinx.coroutines.flow.first
import java.util.Calendar

/**
 * Background job (WorkManager): finds cards that are due today or tomorrow, or are
 * overdue since today, and shows a notification for each one.
 *
 * CoroutineWorker runs doWork() on a background thread, so Room can be queried directly.
 * WorkManager runs it even if the app is closed or the phone was restarted.
 */
class DueDateReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as ManagerApplication).container
        val preferences = container.userPreferencesRepository.preferences.first()
        if (!preferences.remindersEnabled) return Result.success(workDataOf(KEY_DUE_COUNT to 0))

        return try {
            val now = System.currentTimeMillis()
            // Not done, not archived, due between the start of today and 24 h from now
            val cards = container.taskRepository.getCardsDueBetween(startOfDay(now), now + DAY_MS)
            cards.forEach { ReminderNotifications.showDueCard(applicationContext, it, now) }
            // Output data: shown in Settings ("2 cards due")
            Result.success(workDataOf(KEY_DUE_COUNT to cards.size))
        } catch (e: Exception) {
            // e.g. the database is busy: WorkManager tries again later with back-off
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_DUE_COUNT = "due_count"
        const val DAY_MS = 24 * 60 * 60 * 1000L

        fun startOfDay(time: Long): Long = Calendar.getInstance().apply {
            timeInMillis = time
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
