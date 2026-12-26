package com.joe.week14

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import com.joe.week14.data.AppData
import com.joe.week14.data.Background
import com.joe.week14.data.ClassSession
import com.joe.week14.data.Deadline
import com.joe.week14.data.DeadlineType
import com.joe.week14.data.Semester
import com.joe.week14.data.SubjectPlan
import com.joe.week14.data.appDataToJson
import com.joe.week14.logic.startBuses
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.time.DayOfWeek
import com.joe.week14.time.LocalDate
import com.joe.week14.time.LocalDateTime
import com.joe.week14.time.LocalTime
import com.joe.week14.time.minusDays
import com.joe.week14.time.now
import com.joe.week14.time.plusDays
import com.joe.week14.time.plusHours
import com.joe.week14.time.previousOrSame
import com.joe.week14.ui.Week14App
import com.joe.week14.ui.Week14Theme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Uses the app like a student and saves a picture of every screen in shared/build/pictures. */
@OptIn(ExperimentalTestApi::class)
class ScreenPicturesTest {

    private val folder = File("build/pictures").apply { mkdirs() }
    private val now = LocalDateTime.now()
    private val example = AppData(
        userName = "Joe",
        semester = Semester(LocalDate.now().previousOrSame(DayOfWeek.MONDAY).minusDays(35), breakWeeks = 1),
        deadlines = listOf(
            Deadline(1, "Lab report 2", "DEKC 1023", DeadlineType.LAB_REPORT, now.plusDays(1), weight = 10.0),
            Deadline(2, "Quiz 3", "DMAT 1013", DeadlineType.QUIZ, now.plusDays(4), "DK2", weight = 5.0),
            Deadline(3, "Group project proposal and slides", "DITP 1113", DeadlineType.PROJECT, now.plusDays(12), weight = 20.0),
            Deadline(4, "Final exam", "DMAT 1013", DeadlineType.FINAL_PAPER, now.plusDays(70), weight = 40.0),
            Deadline(
                5, "Test 1", "DMAT 1013", DeadlineType.TEST, now.minusDays(9), isDone = true,
                weight = 20.0, marksGot = 17.0, marksTotal = 20.0, doneAt = now.minusDays(9),
            ),
        ),
        classes = listOf(
            ClassSession(1, "DMAT 1013", DayOfWeek.MONDAY, LocalTime(9, 0), LocalTime(11, 0), "DK2"),
            ClassSession(2, "DITP 1113", DayOfWeek.WEDNESDAY, LocalTime(14, 0), LocalTime(16, 0), "Lab 3"),
        ),
        subjects = listOf(SubjectPlan("DMAT1013", DeadlineType.FINAL_PAPER, 40.0)),
        buses = startBuses(),
    )

    private fun SkikoComposeUiTest.picture(name: String) {
        waitForIdle()
        ImageIO.write(captureToImage().toAwtImage(), "png", File(folder, "$name.png"))
    }

    private fun use(
        data: AppData?, name: String, dark: Boolean = false, fontScale: Float = 1f, firebase: FirebaseProject? = null,
        steps: SkikoComposeUiTest.(PretendPhone) -> Unit,
    ) = runSkikoComposeUiTest(size = Size(786f, 1704f), density = Density(2f, fontScale)) {
        val pretend = PretendPhone(firebase)
        if (data != null) pretend.saved["week14.json"] = appDataToJson(data)
        if (dark) pretend.saved["background.txt"] = Background.DARK.name
        val model = AppModel(pretend.phone, CoroutineScope(Dispatchers.Unconfined))
        mainClock.autoAdvance = false
        setContent { Week14Theme(model.data.look, model.background) { Week14App(model, onOpenNotificationSettings = {}) } }
        settle()
        steps(pretend)
        assertTrue(folder.listFiles().orEmpty().any { it.name.startsWith(name) })
    }

    /** The app always has something moving, so give it a fixed time to finish. */
    private fun SkikoComposeUiTest.settle(ms: Long = 1500) = mainClock.advanceTimeBy(ms)

    /** Scrolling only works while the clock runs. */
    private fun SkikoComposeUiTest.scrollTo(text: String): SemanticsNodeInteraction {
        mainClock.autoAdvance = true
        val node = onNodeWithText(text).performScrollTo()
        mainClock.autoAdvance = false
        return node
    }

    private fun SkikoComposeUiTest.allTabs(name: String) {
        picture("$name-1-home")
        for ((number, tab) in listOf("Timetable", "Bus", "Marks").withIndex()) {
            onAllNodesWithText(tab).fetchSemanticsNodes()
            onNodeWithText(tab).performClick()
            settle()
            picture("$name-${number + 2}-${tab.lowercase()}")
        }
    }

    @Test
    fun lightTabs() = use(example, "light") { allTabs("light") }

    @Test
    fun darkTabs() = use(example, "dark", dark = true) { allTabs("dark") }

    @Test
    fun overdueWork() = use(
        example.copy(deadlines = example.deadlines + Deadline(6, "Tutorial 4", "DITP 1113", DeadlineType.ASSIGNMENT, now.minusDays(2))),
        "overdue",
    ) { pretend ->
        onNodeWithText("Tutorial 4").performClick()
        settle()
        picture("overdue-1-list")
        onNodeWithText("Missed it").performClick()
        settle()
        picture("overdue-2-question")
        assertTrue("\"isMissed\":true" !in pretend.saved["week14.json"]!!, "it asks first")
    }

    @Test
    fun largeText() = use(example, "large", fontScale = 1.5f) { allTabs("large") }

    @Test
    fun settings() = use(example, "settings") {
        onNodeWithContentDescription("Settings").performClick()
        settle()
        picture("settings-1-top")
        scrollTo("Will reminders ring?")
        settle()
        picture("settings-2-ring")
        scrollTo("Dark").performClick()
        settle()
        assertEquals("DARK", it.saved["background.txt"])
        picture("settings-3-dark")
    }

    @Test
    fun addsADeadline() = use(example.copy(deadlines = emptyList()), "add") { pretend ->
        val before = pretend.planned.size
        onNodeWithContentDescription("Add deadline").performClick()
        settle()
        onNode(hasText("Title") and hasSetTextAction()).performTextInput("Essay")
        onNode(hasText("Assignment")).performClick()
        settle()
        picture("add-1-types")
        onNodeWithText("Lab report").performClick()
        settle()
        onNodeWithText("Date").performClick()
        settle()
        picture("add-2-date")
        onNodeWithText("Choose").performClick()
        settle()
        onNodeWithText("Time").performClick()
        settle()
        picture("add-3-time")
        onNodeWithText("Choose").performClick()
        settle()
        picture("add-4-filled")
        scrollTo("Save deadline").performClick()
        settle()
        picture("add-5-saved")
        onNodeWithText("Essay").assertExists()
        assertTrue("\"Essay\"" in pretend.saved["week14.json"]!!)
        assertTrue(pretend.planned.any { "Essay" in it.title }, "no reminder planned, before $before")
    }

    @Test
    fun startsWithoutAnAccount() = use(null, "start", firebase = FirebaseProject("p", "k", "c", "s", "b")) { pretend ->
        picture("start-1-welcome")
        onNodeWithText("Use without an account").performClick()
        settle()
        picture("start-2-setup")
        scrollTo("Start my semester").performClick()
        settle()
        picture("start-3-home")
        assertTrue("firstDay" in pretend.saved["week14.json"]!!)
    }
}
