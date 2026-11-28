package com.example.managerproject.ui.components

import com.example.managerproject.data.local.entity.Priority
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Small text helpers shared by several screens. */
object Formatters {

    /** 1700000000000 -> "22 Nov". */
    fun shortDate(millis: Long): String =
        SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))

    /** 1700000000000 -> "22 Nov 2026". */
    fun longDate(millis: Long): String =
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

    /** True if the due date was before today (a deadline today is not overdue yet). */
    fun isOverdue(dueDate: Long, now: Long = System.currentTimeMillis()): Boolean {
        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return dueDate < startOfToday
    }

    /** Priority number stored in Room -> label shown to the user. */
    fun priorityLabel(priority: Int): String = when (priority) {
        Priority.HIGH -> "High"
        Priority.LOW -> "Low"
        else -> "Medium"
    }
}
