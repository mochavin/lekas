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

    @Test fun ordersByPriorityWithinSameDay() {
        val recurringNoTimeLate = Task(id = 1, title = "rec-notime-2", date = today, repeat = Repeat.Daily, createdAt = 200)
        val recurringNoTimeEarly = Task(id = 2, title = "rec-notime-1", date = today, repeat = Repeat.Daily, createdAt = 100)
        val recurringWithTimeLate = Task(id = 3, title = "rec-time-15", date = today, time = LocalTime.of(15, 0), repeat = Repeat.Daily, createdAt = 50)
        val recurringWithTimeEarly = Task(id = 4, title = "rec-time-08", date = today, time = LocalTime.of(8, 0), repeat = Repeat.Daily, createdAt = 300)
        val plainNoTimeLate = Task(id = 5, title = "plain-notime-2", date = today, createdAt = 400)
        val plainNoTimeEarly = Task(id = 6, title = "plain-notime-1", date = today, createdAt = 150)
        val plainWithTimeLate = Task(id = 7, title = "plain-time-14", date = today, time = LocalTime.of(14, 0), createdAt = 20)
        val plainWithTimeEarly = Task(id = 8, title = "plain-time-09", date = today, time = LocalTime.of(9, 0), createdAt = 500)

        val input = listOf(
            recurringNoTimeLate,
            recurringWithTimeLate,
            plainNoTimeLate,
            plainWithTimeLate,
            recurringNoTimeEarly,
            recurringWithTimeEarly,
            plainNoTimeEarly,
            plainWithTimeEarly,
        )

        val expected = listOf(
            "plain-time-09",
            "plain-time-14",
            "plain-notime-1",
            "plain-notime-2",
            "rec-time-08",
            "rec-time-15",
            "rec-notime-1",
            "rec-notime-2",
        )

        val todayTitles = TaskLists.sections(ListView.Today, input, emptyList(), today)
            .flatMap { it.tasks }.map { it.title }
        assertEquals(expected, todayTitles)

        val upcomingTodayTitles = TaskLists.sections(ListView.Upcoming, input, emptyList(), today, days = 7)
            .first { it.key == "day-$today" }.tasks.map { it.title }
        assertEquals(expected, upcomingTodayTitles)
    }

    @Test fun ordersByDateThenPriorityAcrossDays() {
        val tomorrow = today.plusDays(1)
        val input = listOf(
            Task(id = 1, title = "tomorrow-plain-time", date = tomorrow, time = LocalTime.of(8, 0)),
            Task(id = 2, title = "today-rec-notime", date = today, repeat = Repeat.Daily),
            Task(id = 3, title = "today-plain-notime", date = today),
        )
        val sorted = input.sortedWith(TaskLists.order).map { it.title }
        assertEquals(
            listOf("today-plain-notime", "today-rec-notime", "tomorrow-plain-time"),
            sorted,
        )
    }

    @Test fun respectsCustomTaskOrder() {
        val customOrder = listOf(
            TaskGroup.RecurringTimed,
            TaskGroup.Timed,
            TaskGroup.RecurringUntimed,
            TaskGroup.Untimed,
        )
        val input = listOf(
            Task(id = 1, title = "plain-notime", date = today),
            Task(id = 2, title = "plain-time", date = today, time = LocalTime.of(9, 0)),
            Task(id = 3, title = "rec-notime", date = today, repeat = Repeat.Daily),
            Task(id = 4, title = "rec-time", date = today, time = LocalTime.of(10, 0), repeat = Repeat.Daily),
        )
        val expected = listOf("rec-time", "plain-time", "rec-notime", "plain-notime")

        val todayTitles = TaskLists.sections(ListView.Today, input, emptyList(), today, taskOrder = customOrder)
            .flatMap { it.tasks }.map { it.title }
        assertEquals(expected, todayTitles)

        val upcomingTitles = TaskLists.sections(ListView.Upcoming, input, emptyList(), today, days = 7, taskOrder = customOrder)
            .first { it.key == "day-$today" }.tasks.map { it.title }
        assertEquals(expected, upcomingTitles)
    }

    @Test fun taskGroupEncodeDecodeAndNormalize() {
        val custom = listOf(
            TaskGroup.RecurringUntimed,
            TaskGroup.Timed,
            TaskGroup.RecurringTimed,
            TaskGroup.Untimed,
        )
        assertEquals(custom, TaskGroup.decode(TaskGroup.encode(custom)))
        assertEquals(TaskGroup.DEFAULT, TaskGroup.decode(null))
        assertEquals(TaskGroup.DEFAULT, TaskGroup.decode(""))
        assertEquals(
            listOf(TaskGroup.RecurringTimed, TaskGroup.Timed, TaskGroup.Untimed, TaskGroup.RecurringUntimed),
            TaskGroup.decode("RecurringTimed,invalid,RecurringTimed"),
        )
    }

    @Test fun deadlineDateOnlySurfacesInTodayAtMinusOneDay() {
        val dlToday = Task(id = 1, title = "dl-today", deadlineDate = today)
        val dlTomorrow = Task(id = 2, title = "dl-tomorrow", deadlineDate = today.plusDays(1))
        val dlInTwoDays = Task(id = 3, title = "dl-in-2d", deadlineDate = today.plusDays(2))

        val titles = TaskLists.sections(ListView.Today, listOf(dlToday, dlTomorrow, dlInTwoDays), emptyList(), today)
            .flatMap { it.tasks }.map { it.title }
        assertEquals(listOf("dl-today", "dl-tomorrow"), titles)
    }

    @Test fun deadlineWithTimeSurfacesInTodayOnlyOnDueDate() {
        val dlToday = Task(id = 1, title = "dl-today-timed", deadlineDate = today, deadlineTime = LocalTime.of(17, 0))
        val dlTomorrow = Task(id = 2, title = "dl-tomorrow-timed", deadlineDate = today.plusDays(1), deadlineTime = LocalTime.of(17, 0))

        val titles = TaskLists.sections(ListView.Today, listOf(dlToday, dlTomorrow), emptyList(), today)
            .flatMap { it.tasks }.map { it.title }
        assertEquals(listOf("dl-today-timed"), titles)
    }

    @Test fun deadlineOverdueAndDatePastDeadlineDetection() {
        val now = LocalTime.of(14, 0)
        val overdueTimed = Task(id = 1, title = "a", deadlineDate = today, deadlineTime = LocalTime.of(13, 0))
        val upcomingTimed = Task(id = 2, title = "b", deadlineDate = today, deadlineTime = LocalTime.of(15, 0))
        val pastDeadlineDate = Task(id = 3, title = "c", date = today.plusDays(2), deadlineDate = today.plusDays(1))

        assertTrue(TaskLists.isDeadlineOverdue(overdueTimed, today, now))
        assertTrue(TaskLists.isOverdue(overdueTimed, today, now))
        assertFalse(TaskLists.isDeadlineOverdue(upcomingTimed, today, now))
        assertTrue(TaskLists.isDatePastDeadline(pastDeadlineDate))
    }

    @Test fun deadlineOnlyTaskAppearsInUpcomingOnDeadlineDateAndInInbox() {
        val dlOnly = Task(id = 1, title = "bayar pajak", deadlineDate = today.plusDays(3))
        val upcoming = TaskLists.sections(ListView.Upcoming, listOf(dlOnly), emptyList(), today, days = 7)
        val dayTasks = upcoming.first { it.key == "day-${today.plusDays(3)}" }.tasks
        assertEquals(listOf("bayar pajak"), dayTasks.map { it.title })

        val inbox = TaskLists.sections(ListView.Inbox, listOf(dlOnly), emptyList(), today)
        assertEquals(listOf("bayar pajak"), inbox.flatMap { it.tasks }.map { it.title })
    }
}
