package com.commera.mobile.core.support

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

/**
 * Parses Frappe date/timestamp strings (`YYYY-MM-DD`, `YYYY-MM-DD HH:MM:SS(.ffffff)`, ISO-8601)
 * and formats day group / time labels matching the iOS `CommeraDateParser`.
 */
object CommeraDateParser {
    private val spaceDateTimeFormatter = DateTimeFormatterBuilder()
        .appendPattern("yyyy-MM-dd HH:mm:ss")
        .optionalStart()
        .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
        .optionalEnd()
        .toFormatter(Locale.US)

    private val isoLocalDateTimeFormatter = DateTimeFormatterBuilder()
        .appendPattern("yyyy-MM-dd'T'HH:mm:ss")
        .optionalStart()
        .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
        .optionalEnd()
        .toFormatter(Locale.US)

    private val monthDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    private val monthDayYearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun parse(rawValue: String?, zoneId: ZoneId = ZoneId.systemDefault()): LocalDateTime? {
        val trimmed = rawValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        runCatching { Instant.parse(trimmed) }.getOrNull()?.let { instant ->
            return LocalDateTime.ofInstant(instant, zoneId)
        }
        runCatching { LocalDateTime.parse(trimmed, DateTimeFormatter.ISO_OFFSET_DATE_TIME) }.getOrNull()?.let {
            return it
        }
        runCatching { LocalDateTime.parse(trimmed, spaceDateTimeFormatter) }.getOrNull()?.let {
            return it
        }
        runCatching { LocalDateTime.parse(trimmed, isoLocalDateTimeFormatter) }.getOrNull()?.let {
            return it
        }
        runCatching { LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()?.let { date ->
            return date.atStartOfDay()
        }
        return null
    }

    fun dayGroupLabel(
        dateTime: LocalDateTime?,
        now: LocalDate = LocalDate.now(),
    ): String {
        if (dateTime == null) return "Earlier"
        val date = dateTime.toLocalDate()
        return when {
            date == now -> "Today"
            date == now.minusDays(1) -> "Yesterday"
            date.year == now.year -> date.format(monthDayFormatter)
            else -> date.format(monthDayYearFormatter)
        }
    }

    fun timeLabel(dateTime: LocalDateTime?): String {
        if (dateTime == null) return ""
        return dateTime.format(timeFormatter)
    }

    fun placedDateLabel(dateTime: LocalDateTime?, now: LocalDate = LocalDate.now()): String {
        if (dateTime == null) return ""
        val day = dayGroupLabel(dateTime, now)
        val hasTime = dateTime.hour != 0 || dateTime.minute != 0 || dateTime.second != 0
        return if (hasTime) "$day, ${timeLabel(dateTime)}" else day
    }

    fun formatAbbreviatedDateTime(dateTime: LocalDateTime?): String {
        if (dateTime == null) return ""
        val datePart = dateTime.toLocalDate().format(monthDayYearFormatter)
        return "$datePart at ${timeLabel(dateTime)}"
    }
}
