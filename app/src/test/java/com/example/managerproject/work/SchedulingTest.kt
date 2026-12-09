package com.example.managerproject.work

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** Time maths of the WorkManager jobs (first run at 9:00, "today" for the reminder query). */
class SchedulingTest {

    private val originalZone = TimeZone.getDefault()
    private val hourMs = 60 * 60 * 1000L

    @Before
    fun useUtc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC")) // no daylight-saving surprises

    @After
    fun restoreZone() = TimeZone.setDefault(originalZone)

    private fun at(hour: Int, minute: Int = 0): Long = Calendar.getInstance().apply {
        clear(); set(2026, Calendar.DECEMBER, 10, hour, minute)
    }.timeInMillis

    @Test
    fun before9_firstRunIsToday() {
        assertEquals(hourMs, WorkScheduler.delayUntilNext(hour = 9, now = at(8)))
    }

    @Test
    fun after9_firstRunIsTomorrow() {
        assertEquals(23 * hourMs, WorkScheduler.delayUntilNext(hour = 9, now = at(10)))
    }

    @Test
    fun exactly9_waitsAFullDay() {
        assertEquals(24 * hourMs, WorkScheduler.delayUntilNext(hour = 9, now = at(9)))
    }

    @Test
    fun startOfDay_isMidnight() {
        assertEquals(at(0), DueDateReminderWorker.startOfDay(at(17, 45)))
    }
}
