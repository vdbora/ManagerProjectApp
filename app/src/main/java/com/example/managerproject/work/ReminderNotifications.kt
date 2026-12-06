package com.example.managerproject.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.managerproject.MainActivity
import com.example.managerproject.R
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.ui.components.Formatters
import com.example.managerproject.ui.navigation.AppDestinations

/** Builds and shows the "card due soon" notifications. */
object ReminderNotifications {

    const val CHANNEL_ID = "due_reminders"

    /**
     * Android 8+ needs a channel before any notification is shown. The user can
     * turn this channel off separately in the system settings. Safe to call many times.
     */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Due date reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Cards that are due today or tomorrow" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** POST_NOTIFICATIONS is a runtime permission since Android 13; before that it is always granted. */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun canNotify(context: Context): Boolean =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** One notification per card. Tapping it opens that card (deep link). */
    fun showDueCard(context: Context, card: CardEntity, now: Long = System.currentTimeMillis()) {
        if (!canNotify(context)) return
        val due = card.dueDate ?: return

        val whenText = when {
            Formatters.isOverdue(due, now) -> "Overdue since ${Formatters.shortDate(due)}"
            isSameDay(due, now) -> "Due today"
            else -> "Due tomorrow"
        }

        // Explicit intent to MainActivity with a deep link URI; Navigation Compose reads it
        // and opens the Card detail screen (with Boards behind it, so Back works).
        val intent = Intent(Intent.ACTION_VIEW, AppDestinations.cardDeepLink(card.id).toUri(), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val pendingIntent = PendingIntent.getActivity(
            context,
            card.id.toInt(), // different request code per card, so each notification opens its own card
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(card.title)
            .setContentText(if (card.description.isBlank()) whenText else "$whenText · ${card.description}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOf(whenText, card.description).filter { it.isNotBlank() }.joinToString("\n")))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true) // disappears after it is tapped
            .build()

        try {
            NotificationManagerCompat.from(context).notify(card.id.toInt(), notification)
        } catch (e: SecurityException) {
            // Permission was revoked between the check and notify(): nothing to show
        }
    }

    private fun isSameDay(a: Long, b: Long): Boolean {
        val ca = java.util.Calendar.getInstance().apply { timeInMillis = a }
        val cb = java.util.Calendar.getInstance().apply { timeInMillis = b }
        return ca.get(java.util.Calendar.YEAR) == cb.get(java.util.Calendar.YEAR) &&
            ca.get(java.util.Calendar.DAY_OF_YEAR) == cb.get(java.util.Calendar.DAY_OF_YEAR)
    }
}
