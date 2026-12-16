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

    @Test fun monthlySpecificDateIndonesian() = p("bayar kost tiap tgl 5").run {
        assertEquals("bayar kost", title)
        assertEquals(Repeat.Monthly(5), repeat)
        assertEquals(d(12, 5), date)
    }

    @Test fun monthlySpecificDateIndonesianFull() = p("gajian setiap tanggal 28").run {
        assertEquals("gajian", title)
        assertEquals(Repeat.Monthly(28), repeat)
        assertEquals(d(11, 28), date)
    }

    @Test fun monthlySpecificDateEnglish() = p("pay rent every 1st of the month").run {
        assertEquals("pay rent", title)
        assertEquals(Repeat.Monthly(1), repeat)
        assertEquals(d(12, 1), date)
    }

    @Test fun monthlySpecificDateOrdinalShort() = p("invoice every 25th 09:00").run {
        assertEquals("invoice", title)
        assertEquals(Repeat.Monthly(25), repeat)
        assertEquals(d(12, 25), date)
        assertEquals(t(9), time)
    }

    @Test fun weeklyMultiDayIndonesian() = p("olahraga setiap selasa dan kamis 07:00").run {
        assertEquals("olahraga", title)
        assertEquals(Repeat.Weekly(setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)), repeat)
        assertEquals(d(12, 1), date) // Tuesday Dec 1
        assertEquals(t(7), time)
    }

    @Test fun weeklyMultiDayEnglishCommas() = p("standup every mon, wed, fri").run {
        assertEquals("standup", title)
        assertEquals(Repeat.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), repeat)
        assertEquals(d(11, 27), date) // Friday today counts
    }

    @Test fun genericMonthlyUsesDateDayOfMonth() = p("tagihan wifi bulanan").run {
        assertEquals("tagihan wifi", title)
        assertEquals(Repeat.Monthly(27), repeat)
        assertEquals(d(11, 27), date)
    }

    @Test fun ignoredKeywordStaysInTitle() {
        val initial = p("review today")
        assertEquals(listOf(7..11), initial.ranges)
        val dismissed = QuickParser.parse("review today", now, ignored = initial.ranges)
        assertEquals("review today", dismissed.title)
        assertNull(dismissed.date)
        assertEquals(emptyList<IntRange>(), dismissed.ranges)
    }

    @Test fun ignoredKeywordAllowsOtherKeyword() {
        val text = "review today besok"
        val dismissed = QuickParser.parse(text, now, ignored = listOf(7..11))
        assertEquals("review today", dismissed.title)
        assertEquals(d(11, 28), dismissed.date)
        assertEquals(listOf(13..17), dismissed.ranges)
    }

    @Test fun adjustIgnoredShiftsAndDropsCorrectly() {
        // Edit after ignored range keeps it intact
        assertEquals(listOf(7..11), QuickParser.adjustIgnored("review today", "review today report", listOf(7..11)))
        // Edit before ignored range shifts it
        assertEquals(listOf(14..18), QuickParser.adjustIgnored("review today", "urgent review today", listOf(7..11)))
        // Deleting before ignored range shifts left
        assertEquals(listOf(0..4), QuickParser.adjustIgnored("review today", "today", listOf(7..11)))
        // Editing inside ignored range drops it
        assertEquals(emptyList<IntRange>(), QuickParser.adjustIgnored("review today", "review toda", listOf(7..11)))
        assertEquals(emptyList<IntRange>(), QuickParser.adjustIgnored("review today", "", listOf(7..11)))
    }

    @Test fun backspaceDismissDetectsEndOfHighlight() {
        val ranges = listOf(7..11)
        assertEquals(7..11, QuickParser.backspaceDismissRange("review today", 12, "review toda", 11, ranges))
        // Backspace elsewhere does not trigger dismiss
        assertNull(QuickParser.backspaceDismissRange("review today ", 13, "review today", 12, ranges))
        assertNull(QuickParser.backspaceDismissRange("review today", 6, "revie today", 5, ranges))
    }

    @Test fun deadlineOnlyDateIndonesian() = p("bayar pajak sebelum 25 des").run {
        assertEquals("bayar pajak", title)
        assertNull(date)
        assertNull(time)
        assertEquals(d(12, 25), deadlineDate)
        assertNull(deadlineTime)
    }

    @Test fun scheduledDateAndDeadlineWithTime() = p("revisi laporan besok dl senin 17:00").run {
        assertEquals("revisi laporan", title)
        assertEquals(d(11, 28), date)
        assertNull(time)
        assertEquals(d(11, 30), deadlineDate)
        assertEquals(t(17, 0), deadlineTime)
    }

    @Test fun deadlineEnglishDueWithAmPm() = p("submit essay due tomorrow 5pm").run {
        assertEquals("submit essay", title)
        assertNull(date)
        assertEquals(d(11, 28), deadlineDate)
        assertEquals(t(17, 0), deadlineTime)
    }

    @Test fun deadlineTimeOnlyDefaultsToToday() = p("kumpul tugas dl 18:30").run {
        assertEquals("kumpul tugas", title)
        assertNull(date)
        assertEquals(d(11, 27), deadlineDate)
        assertEquals(t(18, 30), deadlineTime)
    }

    @Test fun deadlineTimeBeforeDate() = p("kirim berkas dl 17:00 besok").run {
        assertEquals("kirim berkas", title)
        assertNull(date)
        assertEquals(d(11, 28), deadlineDate)
        assertEquals(t(17, 0), deadlineTime)
    }

    @Test fun deadlineKeywordWithoutDateStaysInTitle() = p("beli kue by chef juna besok").run {
        assertEquals("beli kue by chef juna", title)
        assertEquals(d(11, 28), date)
        assertNull(deadlineDate)
        assertNull(deadlineTime)
    }

    @Test fun recurringTaskIgnoresDeadline() = p("gym every mon dl fri").run {
        assertEquals(Repeat.Weekly(DayOfWeek.MONDAY), repeat)
        assertNull(deadlineDate)
        assertNull(deadlineTime)
    }

    @Test fun editModeTimeOnlyDoesNotOverwriteDate() {
        val res = QuickParser.parse("rapat jam 3 sore", now, baseDate = d(12, 25), inferDate = false)
        assertEquals("rapat", res.title)
        assertNull(res.date)
        assertEquals(t(15), res.time)
    }

    @Test fun editModeGenericWeeklyUsesBaseDate() {
        // 2026-12-01 adalah Selasa
        val res = QuickParser.parse("review mingguan", now, baseDate = d(12, 1), inferDate = false)
        assertEquals("review", res.title)
        assertNull(res.date)
        assertEquals(Repeat.Weekly(DayOfWeek.TUESDAY), res.repeat)
    }

    @Test fun editModeGenericMonthlyUsesBaseDate() {
        val res = QuickParser.parse("bayar wifi bulanan", now, baseDate = d(12, 15), inferDate = false)
        assertEquals("bayar wifi", res.title)
        assertNull(res.date)
        assertEquals(Repeat.Monthly(15), res.repeat)
    }

    @Test fun editModeSpecificRepeatSetsDate() {
        val res = QuickParser.parse("gym setiap senin", now, baseDate = d(12, 15), inferDate = false)
        assertEquals("gym", res.title)
        assertEquals(d(11, 30), res.date)
        assertEquals(Repeat.Weekly(DayOfWeek.MONDAY), res.repeat)
    }

    @Test fun editModeInitialTitleKeywordsIgnoredUntilEdited() {
        val initialTitle = "Meeting Jumat"
        val initialIgnored = QuickParser.parse(initialTitle, now, baseDate = d(12, 1), inferDate = false).ranges
        val unchanged = QuickParser.parse(initialTitle, now, ignored = initialIgnored, baseDate = d(12, 1), inferDate = false)
        assertEquals("Meeting Jumat", unchanged.title)
        assertNull(unchanged.date)
        assertEquals(emptyList<IntRange>(), unchanged.ranges)

        val appended = "$initialTitle besok jam 3 sore"
        val adjusted = QuickParser.adjustIgnored(initialTitle, appended, initialIgnored)
        val edited = QuickParser.parse(appended, now, ignored = adjusted, baseDate = d(12, 1), inferDate = false)
        assertEquals("Meeting Jumat", edited.title)
        assertEquals(d(11, 28), edited.date)
        assertEquals(t(15), edited.time)
    }
}
