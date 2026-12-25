package com.joe.week14.logic

import com.joe.week14.time.*

/** Fri 8 Jan */
fun dateText(date: LocalDate): String {
    val month = date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return "${date.dayOfWeek.shortName} ${date.day} $month"
}

/** Fri 8 Jan 2027 */
fun dateWithYearText(date: LocalDate): String = "${dateText(date)} ${date.year}"

/** 11:59 PM */
fun timeText(time: LocalTime): String {
    val hour = if (time.hour % 12 == 0) 12 else time.hour % 12
    val half = if (time.hour < 12) "AM" else "PM"
    return "$hour:${time.minute.toString().padStart(2, '0')} $half"
}

/** 1 -> "1 day", 3 -> "3 days" */
fun countText(count: Long, word: String): String = if (count == 1L) "1 $word" else "$count ${word}s"

/** A short countdown for the list, such as "3 days", "Tomorrow", "5 hours" or "Overdue". */
fun countdownText(now: LocalDateTime, dueAt: LocalDateTime, isExam: Boolean = false): String {
    if (dueAt <= now) return if (isExam) "Ended" else "Overdue"
    val days = daysBetween(now.toLocalDate(), dueAt.toLocalDate())
    if (days >= 2) return countText(days, "day")
    if (days == 1L) return "Tomorrow"
    val minutes = minutesBetween(now, dueAt)
    if (minutes >= 60) return countText(minutes / 60, "hour")
    return "${minutes.coerceAtLeast(1)} min"
}

/** The exact wait for a bus, such as "1 h 29 min", because "1 hour" is not exact enough to catch it. */
fun busCountdownText(now: LocalDateTime, leavesAt: LocalDateTime): String {
    if (leavesAt.toLocalDate() != now.toLocalDate()) return countdownText(now, leavesAt)
    val minutes = minutesBetween(now, leavesAt).coerceAtLeast(1)
    return when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

/** A sentence for classes and buses, such as "Starts in 30 minutes, 9:00 AM". [action] is "Starts" or "Leaves". */
fun soonSentence(action: String, now: LocalDateTime, time: LocalDateTime): String {
    // Round up, because the alarm rings a moment after the exact minute
    val minutes = (secondsBetween(now, time) + 59) / 60
    val wait = if (minutes == 60L) "1 hour" else countText(minutes, "minute")
    return "$action in $wait, ${timeText(time.toLocalTime())}"
}

/** A sentence for notifications, such as "Due tomorrow, 11:59 PM". */
fun dueSentence(now: LocalDateTime, dueAt: LocalDateTime, isExam: Boolean): String {
    val time = timeText(dueAt.toLocalTime())
    if (dueAt <= now) {
        val start = if (isExam) "Started" else "Was due"
        return "$start ${dateText(dueAt.toLocalDate())}, $time"
    }
    val start = if (isExam) "Starts" else "Due"
    val days = daysBetween(now.toLocalDate(), dueAt.toLocalDate())
    return when (days) {
        0L -> "$start today, $time"
        1L -> "$start tomorrow, $time"
        else -> "$start in $days days: ${dateText(dueAt.toLocalDate())}, $time"
    }
}

/** How late a reminder was, such as "Last reminder: Tue 22 Dec, 7:00 AM, on time". */
fun ringText(planned: LocalDateTime, rang: LocalDateTime): String {
    val minutesLate = minutesBetween(planned, rang)
    val late = if (minutesLate < 2) "on time" else "${countText(minutesLate, "minute")} late"
    return "Last reminder: ${dateText(planned.toLocalDate())}, ${timeText(planned.toLocalTime())}, $late"
}
