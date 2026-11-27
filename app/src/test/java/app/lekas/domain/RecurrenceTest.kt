package app.lekas.domain

import app.lekas.data.Repeat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RecurrenceTest {
    private val fri = LocalDate.of(2026, 11, 27)

    @Test fun dailyFromToday() = assertEquals(fri.plusDays(1), Repeat.Daily.nextAfterCompletion(fri, fri))

    @Test fun overdueDailySkipsToTomorrow() =
        assertEquals(fri.plusDays(1), Repeat.Daily.nextAfterCompletion(fri.minusDays(5), fri))

    @Test fun weekdaysSkipWeekend() = assertEquals(LocalDate.of(2026, 11, 30), Repeat.Weekdays.next(fri))

    @Test fun weekly() = assertEquals(LocalDate.of(2026, 12, 4), Repeat.Weekly(DayOfWeek.FRIDAY).next(fri))

    @Test fun monthly() = assertEquals(LocalDate.of(2026, 12, 27), Repeat.Monthly.next(fri))

    @Test fun encodeRoundTrip() = listOf(Repeat.Daily, Repeat.Weekdays, Repeat.Weekly(DayOfWeek.SUNDAY), Repeat.Monthly)
        .forEach { assertEquals(it, Repeat.decode(it.encode())) }
}
