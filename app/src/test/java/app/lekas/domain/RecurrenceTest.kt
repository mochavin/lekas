package app.lekas.domain

import app.lekas.data.Repeat
import app.lekas.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RecurrenceTest {
    private val fri = LocalDate.of(2026, 11, 27)

    @Test fun dailyFromToday() = assertEquals(fri.plusDays(1), Repeat.Daily.nextAfterCompletion(fri, fri))

    @Test fun overdueDailySkipsToTomorrow() =
        assertEquals(fri.plusDays(1), Repeat.Daily.nextAfterCompletion(fri.minusDays(5), fri))

    @Test fun weekdaysSkipWeekend() = assertEquals(LocalDate.of(2026, 11, 30), Repeat.Weekdays.next(fri))

    @Test fun weeklySingleDay() = assertEquals(LocalDate.of(2026, 12, 4), Repeat.Weekly(DayOfWeek.FRIDAY).next(fri))

    @Test fun weeklyMultiDay() {
        val tueThu = Repeat.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
        val tue = LocalDate.of(2026, 12, 1)
        assertEquals(LocalDate.of(2026, 12, 3), tueThu.next(tue))
        assertEquals(LocalDate.of(2026, 12, 8), tueThu.next(LocalDate.of(2026, 12, 3)))
    }

    @Test fun monthlyLegacy() = assertEquals(LocalDate.of(2026, 12, 27), Repeat.Monthly().next(fri))

    @Test fun monthlySpecificDayClampsShortMonthsWithoutDrift() {
        val r = Repeat.Monthly(31)
        val jan31 = LocalDate.of(2026, 1, 31)
        val feb28 = r.next(jan31)
        assertEquals(LocalDate.of(2026, 2, 28), feb28)
        assertEquals(LocalDate.of(2026, 3, 31), r.next(feb28))
        assertEquals(LocalDate.of(2026, 4, 30), r.next(LocalDate.of(2026, 3, 31)))
        assertEquals(LocalDate.of(2026, 5, 31), r.next(LocalDate.of(2026, 4, 30)))
    }

    @Test fun monthlyFirstOnOrAfter() {
        val r = Repeat.Monthly(25)
        assertEquals(LocalDate.of(2026, 11, 25), r.firstOnOrAfter(LocalDate.of(2026, 11, 10)))
        assertEquals(LocalDate.of(2026, 11, 25), r.firstOnOrAfter(LocalDate.of(2026, 11, 25)))
        assertEquals(LocalDate.of(2026, 12, 25), r.firstOnOrAfter(LocalDate.of(2026, 11, 27)))
    }

    @Test fun occurrencesRespectUntilAndSkipDates() {
        val t = Task(
            id = 1,
            title = "Standup",
            date = LocalDate.of(2026, 12, 1), // Tuesday
            repeat = Repeat.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)),
            repeatUntil = LocalDate.of(2026, 12, 10),
            skipDates = setOf(LocalDate.of(2026, 12, 3)),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 10)),
            t.occurrencesUpTo(LocalDate.of(2026, 12, 20)),
        )
        assertNull(t.nextActiveOccurrence(LocalDate.of(2026, 12, 10)))
    }

    @Test fun encodeRoundTripAndBackwardCompat() {
        listOf(
            Repeat.Daily,
            Repeat.Weekdays,
            Repeat.Weekly(DayOfWeek.SUNDAY),
            Repeat.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)),
            Repeat.Monthly(),
            Repeat.Monthly(25),
        ).forEach { assertEquals(it, Repeat.decode(it.encode())) }

        assertEquals(Repeat.Weekly(DayOfWeek.TUESDAY), Repeat.decode("week:2"))
        assertEquals(Repeat.Monthly(null), Repeat.decode("month"))
    }
}
