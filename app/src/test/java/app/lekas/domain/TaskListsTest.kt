package app.lekas.domain

import app.lekas.data.Repeat
import app.lekas.data.Task
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class TaskListsTest {
    private val today = LocalDate.of(2026, 12, 1) // Tuesday

    @Test fun upcomingProjectsRecurringOccurrencesWithinWindow() {
        val t = Task(
            id = 1,
            title = "Weekly sync",
            date = today,
            repeat = Repeat.Weekly(DayOfWeek.TUESDAY),
        )
        val sections = TaskLists.sections(ListView.Upcoming, listOf(t), emptyList(), today, days = 14)
        val dates = sections.flatMap { it.tasks }.map { it.date }
        assertEquals(listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8)), dates)
    }

    @Test fun upcomingRespectsSkipDatesAndRepeatUntil() {
        val t = Task(
            id = 2,
            title = "Standup",
            date = today,
            repeat = Repeat.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)),
            repeatUntil = LocalDate.of(2026, 12, 10),
            skipDates = setOf(LocalDate.of(2026, 12, 3)),
        )
        val sections = TaskLists.sections(ListView.Upcoming, listOf(t), emptyList(), today, days = 14)
        val dates = sections.flatMap { it.tasks }.map { it.date }
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 10)),
            dates,
        )
    }
}
