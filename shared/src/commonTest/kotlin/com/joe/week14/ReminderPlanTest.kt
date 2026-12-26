package com.joe.week14

import com.joe.week14.data.AppData
import com.joe.week14.data.ClassSession
import com.joe.week14.data.Deadline
import com.joe.week14.data.DeadlineType
import com.joe.week14.data.LeadTime
import com.joe.week14.data.ReminderSettings
import com.joe.week14.data.Semester
import com.joe.week14.logic.startBuses
import com.joe.week14.reminders.MAX_PLANNED
import com.joe.week14.reminders.ReminderKind
import com.joe.week14.reminders.planReminders
import com.joe.week14.reminders.testReminders
import com.joe.week14.time.DayOfWeek
import com.joe.week14.time.LocalDate
import com.joe.week14.time.LocalDateTime
import com.joe.week14.time.LocalTime
import com.joe.week14.time.atTime
import com.joe.week14.time.plusDays
import com.joe.week14.time.plusWeeks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The iPhone keeps only 64 reminders, so these check what goes in and what waits. */
class ReminderPlanTest {

    private val monday = LocalDate(2027, 1, 4) // W1 starts
    private val now = monday.atTime(6, 0)
    private val farQuiz = Deadline(1, "Quiz 1", "MAT102", DeadlineType.QUIZ, monday.plusWeeks(10).atTime(10, 0))

    private val busyWeek = AppData(
        semester = Semester(monday),
        deadlines = listOf(farQuiz),
        classes = DayOfWeek.entries.map { ClassSession(it.ordinal + 1, "MAT102", it, LocalTime(9, 0), LocalTime(11, 0), "DK1") },
        buses = startBuses(),
    )

    @Test
    fun neverPlansMoreThanFits() {
        val plan = planReminders(busyWeek, now)
        assertEquals(MAX_PLANNED, plan.size)
        assertEquals(plan.sortedBy { it.at }, plan)
        assertEquals(plan.size, plan.map { it.id }.toSet().size, "every reminder has its own id")
        assertTrue(plan.all { it.at > now })
    }

    @Test
    fun farDeadlinesAlwaysGetAPlace() {
        val quizTimes = planReminders(busyWeek, now).filter { it.kind == ReminderKind.DEADLINE }.map { it.at }
        assertEquals(listOf(3L, 1L).map { farQuiz.dueAt.plusDays(-it) } + farQuiz.dueAt.date.atTime(7, 0), quizTimes)
    }

    @Test
    fun manyDeadlinesLeaveRoomForClasses() {
        val many = (1..40).map { farQuiz.copy(id = it, dueAt = monday.plusDays(it.toLong() + 5).atTime(23, 59)) }
        val plan = planReminders(busyWeek.copy(deadlines = many), now)
        assertEquals(MAX_PLANNED, plan.size)
        assertEquals(30, plan.count { it.kind == ReminderKind.DEADLINE })
        assertTrue(plan.any { it.kind == ReminderKind.CLASS })
    }

    @Test
    fun asksToOpenTheAppBeforeTheRemindersRunOut() {
        val plan = planReminders(busyWeek, now)
        val lastDaily = plan.last { it.kind in listOf(ReminderKind.CLASS, ReminderKind.BUS, ReminderKind.CHECK_IN) }
        assertEquals(lastDaily.at, plan.single { it.kind == ReminderKind.OPEN_APP }.at)
        // Opening the app every few days must be enough
        assertTrue(lastDaily.at > now.plusDays(4), "ran out at ${lastDaily.at}")
    }

    @Test
    fun aShortPlanHasEverythingAndNothingExtra() {
        val quiet = AppData(
            semester = Semester(monday),
            deadlines = listOf(farQuiz.copy(isDone = true)),
            reminders = ReminderSettings(checkIns = emptyList()),
        )
        val plan = planReminders(quiet, now)
        assertEquals(14, plan.size) // the weekly reminder of 14 Sundays
        assertTrue(plan.all { it.kind == ReminderKind.WEEKLY })
        assertTrue(planReminders(AppData(), now).isEmpty())
    }

    @Test
    fun wordsAreWrittenForTheMomentTheyShow() {
        val data = busyWeek.copy(reminders = ReminderSettings(isFunny = false, leadTimes = setOf(LeadTime.ONE_DAY)))
        val plan = planReminders(data, now)
        assertEquals("Due tomorrow, 10:00 AM".replace("Due", "Starts"), plan.single { it.kind == ReminderKind.DEADLINE }.text)
        val firstClass = plan.first { it.kind == ReminderKind.CLASS }
        assertEquals("MAT102 at DK1", firstClass.title)
        assertEquals("Starts in 1 hour, 9:00 AM", firstClass.text)
        assertEquals(LocalDateTime(monday, LocalTime(8, 0)), firstClass.at)
    }

    @Test
    fun lateWorkRingsOnceADayUntilItIsTicked() {
        val essay = Deadline(9, "Essay", "MAT102", DeadlineType.ASSIGNMENT, now.plusDays(-1))
        val data = AppData(Semester(monday), listOf(essay), reminders = ReminderSettings(checkIns = emptyList()))
        val late = planReminders(data, now).filter { it.kind == ReminderKind.OVERDUE }
        assertEquals(listOf(0L, 1L, 2L).map { monday.plusDays(it).atTime(18, 0) }, late.take(3).map { it.at })
        assertEquals(listOf("Essay is 1 day late", "Essay is 2 days late"), late.take(2).map { it.title })
        val done = data.copy(deadlines = listOf(essay.copy(isDone = true)))
        assertFalse(planReminders(done, now).any { it.kind == ReminderKind.OVERDUE })
    }

    @Test
    fun testButtonUsesTheRealWords() {
        val test = testReminders(busyWeek, now)
        assertEquals(
            setOf(ReminderKind.DEADLINE, ReminderKind.CLASS, ReminderKind.BUS, ReminderKind.CHECK_IN),
            test.map { it.kind }.toSet(),
        )
        assertFalse(testReminders(AppData(), now).isEmpty())
    }

    @Test
    fun deadlinesAndACheckInAtTheSameTimeShareOneNotification() {
        val midnight = monday.plusDays(4).atTime(0, 0)
        val data = AppData(
            semester = Semester(monday),
            deadlines = listOf(farQuiz.copy(id = 1, dueAt = midnight), farQuiz.copy(id = 2, title = "Quiz 2", dueAt = midnight)),
            reminders = ReminderSettings(leadTimes = setOf(LeadTime.ONE_DAY)),
        )
        val tenPm = monday.plusDays(2).atTime(22, 0) // the check-in time, and where a midnight reminder moves to
        val reminder = planReminders(data, now).single { it.at == tenPm }
        assertEquals("2 deadlines coming up", reminder.title)
        assertTrue(reminder.text.lines().last().startsWith("No classes tomorrow"), reminder.text)
    }
}
