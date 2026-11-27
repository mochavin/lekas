package app.lekas.domain

import app.lekas.data.Repeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class QuickParserTest {
    // Jumat, 27 Nov 2026, 17:19
    private val now = LocalDateTime.of(2026, 11, 27, 17, 19)
    private fun p(s: String) = QuickParser.parse(s, now)
    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test fun tomorrowShort() = p("beli susu tom").run {
        assertEquals("beli susu", title); assertEquals(d(11, 28), date); assertNull(time)
    }

    @Test fun indonesianTimeOfDay() = p("rapat besok jam 3 sore").run {
        assertEquals("rapat", title); assertEquals(d(11, 28), date); assertEquals(t(15), time)
    }

    @Test fun everyWeekday() = p("gym every mon 6:30").run {
        assertEquals("gym", title); assertEquals(d(11, 30), date); assertEquals(t(6, 30), time)
        assertEquals(Repeat.Weekly(DayOfWeek.MONDAY), repeat)
    }

    @Test fun dayNameTodayCounts() = p("bayar listrik jumat 19.00").run {
        assertEquals("bayar listrik", title); assertEquals(d(11, 27), date); assertEquals(t(19), time)
    }

    @Test fun dayMonthName() = p("laporan 25 des").run {
        assertEquals("laporan", title); assertEquals(d(12, 25), date)
    }

    @Test fun monthNameDay() = assertEquals(d(12, 25), p("laporan dec 25").date)

    @Test fun relativeHours() = p("telpon ibu in 2h").run {
        assertEquals("telpon ibu", title); assertEquals(d(11, 27), date); assertEquals(t(19, 19), time)
    }

    @Test fun relativeIndonesian() = p("rapat 3 jam lagi").run {
        assertEquals("rapat", title); assertEquals(t(20, 19), time)
    }

    @Test fun relativeDays() = assertEquals(d(11, 29), p("cek email in 2d").date)

    @Test fun daily() = p("olahraga setiap hari 06:00").run {
        assertEquals("olahraga", title); assertEquals(Repeat.Daily, repeat); assertEquals(d(11, 27), date); assertEquals(t(6), time)
    }

    @Test fun everyWeekUsesDate() = assertEquals(Repeat.Weekly(DayOfWeek.FRIDAY), p("review tiap minggu").repeat)

    @Test fun nextWeek() = p("meeting next week 10am").run {
        assertEquals("meeting", title); assertEquals(d(11, 30), date); assertEquals(t(10), time)
    }

    @Test fun dayNameDepan() = assertEquals(d(11, 30), p("makan senin depan").date)

    @Test fun nextSameWeekPushesToNextWeek() {
        val monday = LocalDateTime.of(2026, 11, 23, 9, 0)
        assertEquals(d(12, 4), QuickParser.parse("demo jumat depan", monday).date)
    }

    @Test fun ampmAndToday() = p("tes 3pm tod").run {
        assertEquals("tes", title); assertEquals(d(11, 27), date); assertEquals(t(15), time)
    }

    @Test fun numericDateWithYear() = assertEquals(d(12, 25, 2027), p("x 25/12/2027").date)

    @Test fun pastNumericDateRollsToNextYear() = assertEquals(d(1, 1, 2027), p("tahun baru 1/1").date)

    @Test fun timeOnlyMeansToday() = p("standup 09:15").run {
        assertEquals(d(11, 27), date); assertEquals(t(9, 15), time)
    }

    @Test fun malam() = assertEquals(t(20), p("nonton jam 8 malam").time)

    @Test fun lusa() = assertEquals(d(11, 29), p("servis motor lusa").date)

    @Test fun wordInsideWordIsIgnored() = p("beli tomat").run {
        assertEquals("beli tomat", title); assertNull(date); assertNull(time)
    }

    @Test fun keepsOriginalCase() = assertEquals("Kirim Laporan PAMA", p("Kirim Laporan PAMA Besok").title)

    @Test fun rangesForHighlight() {
        val r = p("rapat besok jam 3 sore").ranges
        assertEquals(listOf(6..10, 12..21), r)
    }
}
