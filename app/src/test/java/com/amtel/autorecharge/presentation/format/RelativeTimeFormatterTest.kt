package com.amtel.autorecharge.presentation.format

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class RelativeTimeFormatterTest {

    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun at(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Long = Calendar.getInstance().apply {
        clear()
        set(year, month - 1, day, hour, minute, 0)
    }.timeInMillis

    private val now = at(2026, 12, 16, 12, 0)

    @Test
    fun `today shows today and the time`() {
        assertEquals("Today · 09:59", formatRelativeTime(at(2026, 12, 16, 9, 59), now))
    }

    @Test
    fun `yesterday shows yesterday and the time`() {
        assertEquals("Yesterday · 18:04", formatRelativeTime(at(2026, 12, 15, 18, 4), now))
    }

    @Test
    fun `older shows short date and the time`() {
        assertEquals("14 Dec · 09:59", formatRelativeTime(at(2026, 12, 14, 9, 59), now))
    }

    @Test
    fun `day groups use device local boundaries`() {
        assertEquals(RelativeDayGroup.TODAY, relativeDayGroup(at(2026, 12, 16, 0, 1), now))
        assertEquals(RelativeDayGroup.YESTERDAY, relativeDayGroup(at(2026, 12, 15, 23, 59), now))
        assertEquals(RelativeDayGroup.EARLIER, relativeDayGroup(at(2026, 12, 14, 23, 59), now))
    }

    @Test
    fun `time ago shows short elapsed labels`() {
        assertEquals("just now", formatTimeAgo(now - 10_000, now))
        assertEquals("10 min ago", formatTimeAgo(now - 10 * 60_000, now))
        assertEquals("3 h ago", formatTimeAgo(now - 3 * 60 * 60_000, now))
    }

    @Test
    fun `time ago falls back to the short date after a day`() {
        assertEquals("14 Dec", formatTimeAgo(at(2026, 12, 14, 12, 0), now))
    }

    @Test
    fun `start of day is midnight of the same local day`() {
        val noon = at(2026, 12, 16, 12, 0)
        val midnight = at(2026, 12, 16, 0, 0)

        assertEquals(midnight, startOfDay(noon))
        assertEquals(midnight, startOfDay(at(2026, 12, 16, 23, 59)))
    }
}
