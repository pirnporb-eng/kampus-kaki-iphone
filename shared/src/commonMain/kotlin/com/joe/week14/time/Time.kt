package com.joe.week14.time

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

// The Android app uses java.time, which does not exist on the iPhone. This file gives
// Kotlin's own dates the same function names, so the rest of the code looks the same in both apps.

typealias LocalDate = kotlinx.datetime.LocalDate
typealias LocalTime = kotlinx.datetime.LocalTime
typealias LocalDateTime = kotlinx.datetime.LocalDateTime
typealias DayOfWeek = kotlinx.datetime.DayOfWeek

fun kotlinx.datetime.LocalDateTime.Companion.now(): LocalDateTime =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

fun kotlinx.datetime.LocalDate.Companion.now(): LocalDate = LocalDateTime.now().date

fun LocalDateTime.toLocalDate(): LocalDate = date
fun LocalDateTime.toLocalTime(): LocalTime = time
fun LocalDate.atTime(time: LocalTime): LocalDateTime = LocalDateTime(this, time)
fun LocalDate.atTime(hour: Int, minute: Int): LocalDateTime = LocalDateTime(this, LocalTime(hour, minute))

fun LocalDate.plusDays(count: Long): LocalDate = plus(DatePeriod(days = count.toInt()))
fun LocalDate.minusDays(count: Long): LocalDate = plusDays(-count)
fun LocalDate.plusWeeks(count: Long): LocalDate = plusDays(count * 7)

/** This day if it is a [day], otherwise the next one. */
fun LocalDate.nextOrSame(day: DayOfWeek): LocalDate = plusDays(((day.ordinal - dayOfWeek.ordinal + 7) % 7).toLong())

/** This day if it is a [day], otherwise the last one. */
fun LocalDate.previousOrSame(day: DayOfWeek): LocalDate = minusDays(((dayOfWeek.ordinal - day.ordinal + 7) % 7).toLong())

// Adding hours to a clock time is simple when every day has 24 hours. UTC has that, so count in UTC.
private fun LocalDateTime.inUtc(): Instant = toInstant(UtcOffset.ZERO)
private fun LocalDateTime.move(by: Duration): LocalDateTime = (inUtc() + by).toLocalDateTime(TimeZone.UTC)

fun LocalDateTime.plusSeconds(count: Long): LocalDateTime = move(count.seconds)
fun LocalDateTime.plusMinutes(count: Long): LocalDateTime = move(count.minutes)
fun LocalDateTime.plusHours(count: Long): LocalDateTime = move(count.hours)
fun LocalDateTime.plusDays(count: Long): LocalDateTime = move(count.days)
fun LocalDateTime.plusWeeks(count: Long): LocalDateTime = plusDays(count * 7)
fun LocalDateTime.minusSeconds(count: Long): LocalDateTime = plusSeconds(-count)
fun LocalDateTime.minusMinutes(count: Long): LocalDateTime = plusMinutes(-count)
fun LocalDateTime.minusHours(count: Long): LocalDateTime = plusHours(-count)
fun LocalDateTime.minusDays(count: Long): LocalDateTime = plusDays(-count)

fun daysBetween(start: LocalDate, end: LocalDate): Long = start.daysUntil(end).toLong()
fun secondsBetween(start: LocalDateTime, end: LocalDateTime): Long = (end.inUtc() - start.inUtc()).inWholeSeconds
fun minutesBetween(start: LocalDateTime, end: LocalDateTime): Long = (end.inUtc() - start.inUtc()).inWholeMinutes
fun hoursBetween(start: LocalDateTime, end: LocalDateTime): Long = (end.inUtc() - start.inUtc()).inWholeHours

/** "Monday" */
val DayOfWeek.fullName: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** "Mon" */
val DayOfWeek.shortName: String get() = fullName.take(3)
