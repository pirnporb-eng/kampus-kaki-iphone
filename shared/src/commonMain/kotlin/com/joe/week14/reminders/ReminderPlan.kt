package com.joe.week14.reminders

import com.joe.week14.data.AppData
import com.joe.week14.data.Deadline
import com.joe.week14.logic.BusType
import com.joe.week14.logic.UpcomingBus
import com.joe.week14.logic.UpcomingClass
import com.joe.week14.logic.busJoke
import com.joe.week14.logic.busSentence
import com.joe.week14.logic.busTypeOf
import com.joe.week14.logic.busesToRemind
import com.joe.week14.logic.checkInExtra
import com.joe.week14.logic.checkInJoke
import com.joe.week14.logic.checkInMessage
import com.joe.week14.logic.checkInTitle
import com.joe.week14.logic.classJoke
import com.joe.week14.logic.classesToRemind
import com.joe.week14.logic.deadlineJoke
import com.joe.week14.logic.deadlineMessage
import com.joe.week14.logic.deadlineTitle
import com.joe.week14.logic.deadlinesToRemind
import com.joe.week14.logic.nextCheckIn
import com.joe.week14.logic.nextOverdueReminder
import com.joe.week14.logic.nextReminders
import com.joe.week14.logic.nextWakeUp
import com.joe.week14.logic.nextWeeklyReminder
import com.joe.week14.logic.overdueMessage
import com.joe.week14.logic.overdueTitle
import com.joe.week14.logic.overdueWork
import com.joe.week14.logic.reminderTimes
import com.joe.week14.logic.routeName
import com.joe.week14.logic.soonSentence
import com.joe.week14.logic.weeklyJoke
import com.joe.week14.logic.weeklyMessage
import com.joe.week14.time.LocalDateTime
import com.joe.week14.time.minusSeconds

// An Android app can wake up at the right moment and then write its reminder. An iPhone app cannot.
// It must give the iPhone all the finished reminders before, and the iPhone keeps at most 64 of them.
// So every time something changes, this file writes the next reminders again.

enum class ReminderKind { DEADLINE, CLASS, BUS, CHECK_IN, OVERDUE, WEEKLY, OPEN_APP }

/** One finished notification, and when it must show. */
data class PlannedReminder(
    val id: String,
    val kind: ReminderKind,
    val at: LocalDateTime,
    val title: String,
    val text: String,
)

/** The iPhone keeps 64. Four are left free for the test in Settings. */
const val MAX_PLANNED = 60

/** Deadlines are the most important, so the nearest ones always get a place, even when they are weeks away. */
private const val PLACES_FOR_DEADLINES = 30

/** The next reminders, from the soonest to the latest. */
fun planReminders(data: AppData, now: LocalDateTime): List<PlannedReminder> {
    val deadlines = data.deadlines
        .flatMap { reminderTimes(it, data) }
        .filter { it > now }
        .distinct()
        .sorted()
        .flatMap { at -> remindersAt(data, at).filter { it.kind == ReminderKind.DEADLINE } }
        .take(PLACES_FOR_DEADLINES)

    // Fill the other places with everything else, one moment at a time
    val places = MAX_PLANNED - deadlines.size
    val others = mutableListOf<PlannedReminder>()
    var time = now
    while (others.size <= places) {
        time = nextWakeUp(data, after = time) ?: break
        others += remindersAt(data, time).filter { it.kind != ReminderKind.DEADLINE }
    }
    if (others.size <= places) return (deadlines + others).sortedBy { it.at }

    // There are more than fit. The last place asks the student to open the app, which plans the next ones.
    val fitting = others.take(places - 1)
    val openApp = PlannedReminder(
        id = "open-app",
        kind = ReminderKind.OPEN_APP,
        at = fitting.last().at,
        title = "Open Kampus Kaki for a moment",
        text = "Then your class, bus and check-in reminders for the next days are ready too.",
    )
    return (deadlines + fitting + openApp).sortedBy { it.at }
}

/** Everything that must ring at exactly this moment. */
private fun remindersAt(data: AppData, at: LocalDateTime): List<PlannedReminder> {
    val justBefore = at.minusSeconds(1)
    val reminders = mutableListOf<PlannedReminder>()

    // Deadlines at the same moment share one notification, and a check-in at that moment joins in
    val deadlines = deadlinesToRemind(data, justBefore, at)
    val isCheckIn = nextCheckIn(data, justBefore) == at
    if (deadlines.isNotEmpty()) {
        reminders += deadlineReminder(deadlines, at, data, withCheckIn = isCheckIn)
    } else if (isCheckIn) {
        reminders += checkInReminder(data, at)
    }

    for (upcoming in classesToRemind(data, justBefore, at)) reminders += classReminder(upcoming, at, data)
    for (upcoming in busesToRemind(data, justBefore, at)) reminders += busReminder(upcoming, at, data)
    if (nextWeeklyReminder(data, justBefore) == at) reminders += weeklyReminder(data, at)
    if (nextOverdueReminder(data, justBefore) == at) reminders += overdueReminder(data, at)
    return reminders
}

/** The student's own next deadline, class and bus reminder and check-in, for the test in Settings. */
fun testReminders(data: AppData, now: LocalDateTime): List<PlannedReminder> {
    val next = nextReminders(data, now)
    val checkInAt = nextCheckIn(data, now)
    val reminders = listOfNotNull(
        next.deadlines?.let { (deadlines, at) -> deadlineReminder(deadlines, at, data, withCheckIn = false) },
        next.classes?.let { (upcoming, at) -> classReminder(upcoming, at, data) },
        next.bus?.let { (upcoming, at) -> busReminder(upcoming, at, data) },
        checkInAt?.let { checkInReminder(data, it) },
        if (data.reminders.overdue.isOn && overdueWork(data, now).isNotEmpty()) overdueReminder(data, now) else null,
    )
    return reminders.ifEmpty { listOf(weeklyReminder(data, now)) }
}

fun simpleTestReminder(now: LocalDateTime) = PlannedReminder(
    "simple", ReminderKind.DEADLINE, now, "Reminders are working", "Your deadline reminders will look like this.",
)

/** One notification for all [deadlines] that ring together. [withCheckIn] adds what a check-in would say. */
private fun deadlineReminder(
    deadlines: List<Deadline>,
    at: LocalDateTime,
    data: AppData,
    withCheckIn: Boolean,
): PlannedReminder {
    val first = deadlines.minBy { it.dueAt }
    val facts = deadlineMessage(deadlines, at)
    val extra = if (withCheckIn) checkInExtra(data, at) else ""
    val text = when {
        deadlines.size > 1 -> listOf(facts, extra).filter { it.isNotEmpty() }.joinToString("\n")
        extra.isNotEmpty() -> "$facts. $extra"
        else -> withJoke(facts, if (data.reminders.isFunny) deadlineJoke(first, at) else "")
    }
    return PlannedReminder("${ReminderKind.DEADLINE}-${first.id}-$at", ReminderKind.DEADLINE, at, deadlineTitle(deadlines), text)
}

private fun classReminder(upcoming: UpcomingClass, at: LocalDateTime, data: AppData): PlannedReminder {
    val session = upcoming.session
    return reminder(
        kind = ReminderKind.CLASS,
        number = session.id,
        at = at,
        title = if (session.room.isBlank()) session.course else "${session.course} at ${session.room}",
        facts = soonSentence("Starts", at, upcoming.startsAt),
        joke = if (data.reminders.isFunny) classJoke(at) else "",
    )
}

private fun busReminder(upcoming: UpcomingBus, at: LocalDateTime, data: AppData): PlannedReminder {
    val bus = upcoming.bus
    val name = if (busTypeOf(routeName(bus)) == BusType.HOP_ON) "Hop On bus" else "Bus"
    return reminder(
        kind = ReminderKind.BUS,
        number = bus.id,
        at = at,
        title = if (bus.goingTo.isBlank()) "$name from ${bus.stop}" else "$name from ${bus.stop} to ${bus.goingTo}",
        facts = busSentence(upcoming, at),
        joke = if (data.reminders.isFunny) busJoke(at) else "",
    )
}

private fun weeklyReminder(data: AppData, at: LocalDateTime) = reminder(
    kind = ReminderKind.WEEKLY,
    number = 0,
    at = at,
    title = "Update your schedule",
    facts = weeklyMessage(data, at),
    joke = if (data.reminders.isFunny) weeklyJoke(at) else "",
)

private fun checkInReminder(data: AppData, at: LocalDateTime) = reminder(
    kind = ReminderKind.CHECK_IN,
    number = 0,
    at = at,
    title = checkInTitle(data, at),
    facts = checkInMessage(data, at),
    joke = if (data.reminders.isFunny) checkInJoke(at) else "",
)

/** One reminder for all late work together. It has no joke, because late work is not funny. */
private fun overdueReminder(data: AppData, at: LocalDateTime): PlannedReminder {
    val late = overdueWork(data, at)
    return reminder(ReminderKind.OVERDUE, number = 0, at, overdueTitle(late, at), overdueMessage(late, at), joke = "")
}

private fun reminder(kind: ReminderKind, number: Int, at: LocalDateTime, title: String, facts: String, joke: String) =
    PlannedReminder(
        id = "$kind-$number-$at",
        kind = kind,
        at = at,
        title = title,
        text = withJoke(facts, joke),
    )

/** The facts always come first, so a reminder is clear even when the joke is cut off. */
private fun withJoke(facts: String, joke: String): String =
    if (joke.isEmpty()) facts else "$facts. $joke".replace("..", ".")
