package app.lekas.domain

import app.lekas.data.Repeat
import app.lekas.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class CalendarGridTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val now = LocalTime.of(12, 0)

    @Test fun alignsWeeksStartingMondayAndHidesOutOfMonthDots() {
        val month = YearMonth.of(2026, 12) // Dec 1 is Tuesday, Dec 31 is Thursday -> 5 weeks
        val novTask = Task(id = 1, title = "Nov task", date = LocalDate.of(2026, 11, 30))
        val janTask = Task(id = 2, title = "Jan task", date = LocalDate.of(2027, 1, 1))
        val decTask = Task(id = 3, title = "Dec task", date = LocalDate.of(2026, 12, 15))

        val weeks = CalendarGrid.monthWeeks(month, listOf(novTask, janTask, decTask), today, now)

        assertEquals(5, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(DayOfWeek.MONDAY, weeks.first().first().date.dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 30), weeks.first().first().date)
        assertFalse(weeks.first().first().inMonth)
        assertEquals(emptyList<CalendarDot>(), weeks.first().first().dots)

        assertEquals(DayOfWeek.SUNDAY, weeks.last().last().date.dayOfWeek)
        assertEquals(LocalDate.of(2027, 1, 3), weeks.last().last().date)
        assertFalse(weeks.last().last().inMonth)
        val jan1 = weeks.flatten().first { it.date == LocalDate.of(2027, 1, 1) }
        assertEquals(emptyList<CalendarDot>(), jan1.dots)

        val dec15 = weeks.flatten().first { it.date == LocalDate.of(2026, 12, 15) }
        assertTrue(dec15.inMonth)
        assertEquals(listOf(CalendarDot.Regular), dec15.dots)
    }

    @Test fun usesSixWeeksWhenMonthSpansSixRows() {
        val month = YearMonth.of(2026, 11) // Nov 1 is Sunday -> 6 weeks
        val weeks = CalendarGrid.monthWeeks(month, emptyList(), today, now)
        assertEquals(6, weeks.size)
        assertEquals(LocalDate.of(2026, 10, 26), weeks.first().first().date)
        assertEquals(LocalDate.of(2026, 12, 6), weeks.last().last().date)
    }

    @Test fun prioritizesOverdueThenRegularThenRecurringAndCapsAtThree() {
        val month = YearMonth.of(2026, 12)
        val tasks = listOf(
            Task(id = 1, title = "Rec 1", date = today, repeat = Repeat.Daily),
            Task(id = 2, title = "Rec 2", date = today, repeat = Repeat.Daily),
            Task(id = 3, title = "Plain", date = today, time = LocalTime.of(15, 0)),
            Task(id = 4, title = "Overdue today", date = today, time = LocalTime.of(9, 0)),
        )
        val weeks = CalendarGrid.monthWeeks(month, tasks, today, now)
        val cell = weeks.flatten().first { it.date == today }
        assertEquals(
            listOf(CalendarDot.Overdue, CalendarDot.Regular, CalendarDot.Recurring(completed = 0, total = 2)),
            cell.dots,
        )
    }

    @Test fun collapsesMultipleRecurringTasksIntoSingleDotWithPartialProgress() {
        val month = YearMonth.of(2026, 12)
        val open = listOf(
            Task(id = 1, title = "Habit 1", date = today, repeat = Repeat.Daily),
            Task(id = 2, title = "Habit 2", date = today, repeat = Repeat.Daily),
            Task(id = 3, title = "Habit 3", date = today.plusDays(1), repeat = Repeat.Daily),
        )
        val done = listOf(
            // Habit 3 completed today
            Task(id = 10, title = "Habit 3", date = today, done = true, fromId = 3),
            // Regular completed task today (must not affect recurring progress)
            Task(id = 11, title = "Errand", date = today, done = true, fromId = null),
            // All recurring tasks completed yesterday
            Task(id = 12, title = "Habit 1", date = today.minusDays(1), done = true, fromId = 1),
        )

        val cells = CalendarGrid.monthWeeks(month, open, today, now, done = done).flatten().associateBy { it.date }

        // Today: 2 open recurring + 1 done recurring -> single partial dot (1/3)
        val todayDots = cells.getValue(today).dots
        assertEquals(listOf(CalendarDot.Recurring(completed = 1, total = 3)), todayDots)
        val partialDot = todayDots.single() as CalendarDot.Recurring
        assertTrue(partialDot.isPartial)
        assertEquals(1f / 3f, partialDot.progress, 0.0001f)

        // Tomorrow: 3 open recurring + 0 done -> single unstarted recurring dot (0/3)
        val tomorrowDots = cells.getValue(today.plusDays(1)).dots
        assertEquals(listOf(CalendarDot.Recurring(completed = 0, total = 3)), tomorrowDots)
        assertFalse((tomorrowDots.single() as CalendarDot.Recurring).isPartial)

        // Yesterday: 0 open recurring + 1 done -> no dot
        assertEquals(emptyList<CalendarDot>(), cells.getValue(today.minusDays(1)).dots)
    }

    @Test fun recurringOverdueShowsSingleOverdueDotAndProjectsFromToday() {
        val month = YearMonth.of(2026, 12)
        val task = Task(
            id = 1,
            title = "Daily habit",
            date = LocalDate.of(2026, 12, 7),
            repeat = Repeat.Daily,
            skipDates = setOf(LocalDate.of(2026, 12, 11)),
            repeatUntil = LocalDate.of(2026, 12, 12),
        )
        val cells = CalendarGrid.monthWeeks(month, listOf(task), today, now).flatten().associateBy { it.date }

        // Due date in the past shows as Overdue; missed intermediate days stay clean
        assertEquals(listOf(CalendarDot.Overdue), cells.getValue(LocalDate.of(2026, 12, 7)).dots)
        assertEquals(emptyList<CalendarDot>(), cells.getValue(LocalDate.of(2026, 12, 8)).dots)
        assertEquals(emptyList<CalendarDot>(), cells.getValue(LocalDate.of(2026, 12, 9)).dots)

        // Today and future occurrences show as Recurring, respecting skipDates and repeatUntil
        assertEquals(listOf(CalendarDot.Recurring(completed = 0, total = 1)), cells.getValue(LocalDate.of(2026, 12, 10)).dots)
        assertEquals(emptyList<CalendarDot>(), cells.getValue(LocalDate.of(2026, 12, 11)).dots)
        assertEquals(listOf(CalendarDot.Recurring(completed = 0, total = 1)), cells.getValue(LocalDate.of(2026, 12, 12)).dots)
        assertEquals(emptyList<CalendarDot>(), cells.getValue(LocalDate.of(2026, 12, 13)).dots)
    }

    @Test fun tasksForDateProjectsRecurringAndAppliesTaskOrder() {
        val target = LocalDate.of(2026, 12, 17) // Thursday
        val recurring = Task(id = 1, title = "Standup", date = today, repeat = Repeat.Weekly(DayOfWeek.THURSDAY))
        val plain = Task(id = 2, title = "Dentist", date = target, time = LocalTime.of(10, 0))
        val inbox = Task(id = 3, title = "No date", date = null)

        val result = CalendarGrid.tasksForDate(target, listOf(recurring, plain, inbox), today)
        assertEquals(listOf("Dentist", "Standup"), result.map { it.title })
        assertEquals(target, result[1].date)

        val customOrder = listOf(
            TaskGroup.RecurringUntimed,
            TaskGroup.Timed,
            TaskGroup.Untimed,
            TaskGroup.RecurringTimed,
        )
        val reordered = CalendarGrid.tasksForDate(target, listOf(recurring, plain, inbox), today, customOrder)
        assertEquals(listOf("Standup", "Dentist"), reordered.map { it.title })
    }
}
