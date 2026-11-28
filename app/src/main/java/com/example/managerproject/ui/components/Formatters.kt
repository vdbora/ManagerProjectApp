package com.example.managerproject.ui.components

import com.example.managerproject.data.local.entity.Priority
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

    /**
     * The Material 3 DatePicker works with UTC midnight. The app stores the due date as
     * 12:00 local time on the chosen day, so the day never shifts because of the time zone.
     */
    fun pickerUtcToLocalNoon(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0)
        }.timeInMillis
    }

    /** Opposite of [pickerUtcToLocalNoon]: stored date -> value the DatePicker expects. */
    fun localToPickerUtc(localMillis: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = localMillis }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** Priority number stored in Room -> label shown to the user. */
    fun priorityLabel(priority: Int): String = when (priority) {
        Priority.HIGH -> "High"
        Priority.LOW -> "Low"
        else -> "Medium"
    }
}
