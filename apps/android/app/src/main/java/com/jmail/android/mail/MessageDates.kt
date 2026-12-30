package com.jmail.android.mail

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Time-of-day pattern for the user's clock preference. */
fun timePattern(use24Hour: Boolean): String = if (use24Hour) "HH:mm" else "h:mm a"

private fun parseMessageDate(raw: String, zone: ZoneId): LocalDateTime? {
    val instant = runCatching { Instant.parse(raw) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
        ?: runCatching { ZonedDateTime.parse(raw).toInstant() }.getOrNull()
        ?: return null
    return LocalDateTime.ofInstant(instant, zone)
}

/**
 * Compact date for the message list: the time today, the weekday for the six
 * days before, then month and day, with the year once it's a year or more old.
 */
fun formatListDate(
    raw: String,
    use24Hour: Boolean,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val dateTime = parseMessageDate(raw, zone) ?: return raw
    val date = dateTime.toLocalDate()
    val pattern = when {
        date == today -> timePattern(use24Hour)
        ChronoUnit.DAYS.between(date, today) in 1..6 -> "EEE"
        date > today.minusYears(1) -> "MMM d"
        else -> "MMM d, yyyy"
    }
    return dateTime.format(DateTimeFormatter.ofPattern(pattern))
}

/** Full date and time for an opened message. */
fun formatFullDate(raw: String, use24Hour: Boolean, zone: ZoneId = ZoneId.systemDefault()): String =
    parseMessageDate(raw, zone)
        ?.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy · ${timePattern(use24Hour)}"))
        ?: raw
