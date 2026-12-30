package com.jmail.android

import com.jmail.android.mail.formatFullDate
import com.jmail.android.mail.formatListDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class MessageDatesTest {
    private val zone = ZoneId.of("America/Chicago")
    private val today = LocalDate.of(2026, 12, 29)
    private val savedLocale = Locale.getDefault()

    @Before fun setLocale() = Locale.setDefault(Locale.US)

    @After fun restoreLocale() = Locale.setDefault(savedLocale)

    private fun list(raw: String, use24Hour: Boolean = false) = formatListDate(raw, use24Hour, today, zone)

    @Test fun todayShowsTheTime() {
        assertEquals("3:05 PM", list("2026-12-29T21:05:00.000Z"))
        assertEquals("15:05", list("2026-12-29T21:05:00.000Z", use24Hour = true))
    }

    @Test fun lastSixDaysShowTheWeekday() {
        assertEquals("Mon", list("2026-12-28T13:11:19.000Z"))
        assertEquals("Wed", list("2026-12-23T13:00:00.000Z"))
    }

    @Test fun olderShowsMonthAndDayThenYear() {
        assertEquals("Dec 22", list("2026-12-22T13:00:00.000Z"))
        assertEquals("Dec 30", list("2025-12-30T13:00:00.000Z"))
        assertEquals("Dec 29, 2025", list("2025-12-29T13:00:00.000Z"))
    }

    @Test fun openedMessageShowsDateAndTime() {
        assertEquals("Mon, Dec 28, 2026 · 7:11 AM", formatFullDate("2026-12-28T13:11:19.000Z", false, zone))
        assertEquals("not a date", formatFullDate("not a date", false, zone))
    }
}
