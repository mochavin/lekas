package app.lekas.domain

import app.lekas.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Kategori titik indikator di sel kalender, berurutan sesuai prioritas tampilan. */
sealed interface CalendarDot {
    data object Overdue : CalendarDot
    data object Regular : CalendarDot

    /**
     * Satu titik gabungan untuk semua tugas berulang pada tanggal tersebut.
     * [completed] jumlah kejadian berulang yang selesai, [total] totalnya (selesai + belum selesai).
     */
    data class Recurring(val completed: Int = 0, val total: Int = 1) : CalendarDot {
        init {
            require(completed >= 0 && total >= 1 && completed <= total)
        }

        val progress: Float get() = completed.toFloat() / total.toFloat()
        val isPartial: Boolean get() = completed in 1 until total
    }
}

/** Satu sel tanggal di grid kalender bulanan. */
data class CalendarCell(
    val date: LocalDate,
    val inMonth: Boolean,
    val dots: List<CalendarDot>,
)

/** Perhitungan grid kalender bulanan dan daftar tugas per tanggal untuk widget kalender. */
object CalendarGrid {
    /** Hari dalam seminggu mulai dari Senin hingga Minggu. */
    val WEEKDAYS: List<DayOfWeek> = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY,
    )

    /**
     * Menghasilkan baris-baris minggu (5 atau 6 minggu × 7 hari, mulai Senin) untuk [month].
     * Hanya tanggal dalam [month] yang menampilkan indikator dot (maksimal [maxDots],
     * diurutkan: Overdue -> Regular -> Recurring). Semua tugas berulang non-terlambat
     * pada satu tanggal diringkas menjadi 1 titik [CalendarDot.Recurring] dengan progres
     * parsial jika sebagian sudah diselesaikan di [done].
     */
    fun monthWeeks(
        month: YearMonth,
        open: List<Task>,
        today: LocalDate,
        now: LocalTime,
        maxDots: Int = 3,
        done: List<Task> = emptyList(),
    ): List<List<CalendarCell>> {
        val firstOfMonth = month.atDay(1)
        val lastOfMonth = month.atEndOfMonth()
        val gridStart = firstOfMonth.minusDays((firstOfMonth.dayOfWeek.value - 1).toLong())
        val gridEnd = lastOfMonth.plusDays((7 - lastOfMonth.dayOfWeek.value).toLong())

        val byDay = occurrencesInRange(open, firstOfMonth, lastOfMonth, today)
        val doneRecurringByDay = done
            .asSequence()
            .filter { it.done && it.fromId != null }
            .mapNotNull { it.date }
            .filter { !it.isBefore(firstOfMonth) && !it.isAfter(lastOfMonth) }
            .groupingBy { it }
            .eachCount()

        val cells = mutableListOf<CalendarCell>()
        var d = gridStart
        while (!d.isAfter(gridEnd)) {
            val inMonth = d.year == month.year && d.month == month.month
            val dots = if (inMonth) {
                dotsForDay(
                    tasks = byDay[d].orEmpty(),
                    doneRecurring = doneRecurringByDay[d] ?: 0,
                    today = today,
                    now = now,
                    maxDots = maxDots,
                )
            } else {
                emptyList()
            }
            cells += CalendarCell(date = d, inMonth = inMonth, dots = dots)
            d = d.plusDays(1)
        }
        return cells.chunked(7)
    }

    /** Daftar tugas belum selesai pada [date], diurutkan mengikuti [taskOrder]. */
    fun tasksForDate(
        date: LocalDate,
        open: List<Task>,
        today: LocalDate,
        taskOrder: List<TaskGroup> = TaskGroup.DEFAULT,
    ): List<Task> = occurrencesInRange(open, date, date, today)[date]
        .orEmpty()
        .sortedWith(TaskLists.comparator(taskOrder))

    private fun dotsForDay(
        tasks: List<Task>,
        doneRecurring: Int,
        today: LocalDate,
        now: LocalTime,
        maxDots: Int,
    ): List<CalendarDot> {
        var overdueCount = 0
        var regularCount = 0
        var openRecurringCount = 0
        for (task in tasks) {
            when {
                TaskLists.isOverdue(task, today, now) -> overdueCount++
                task.repeat != null -> openRecurringCount++
                else -> regularCount++
            }
        }
        return buildList {
            repeat(overdueCount) { add(CalendarDot.Overdue) }
            repeat(regularCount) { add(CalendarDot.Regular) }
            if (openRecurringCount > 0) {
                add(CalendarDot.Recurring(completed = doneRecurring, total = openRecurringCount + doneRecurring))
            }
        }.take(maxDots)
    }

    private fun occurrencesInRange(
        open: List<Task>,
        start: LocalDate,
        end: LocalDate,
        today: LocalDate,
    ): Map<LocalDate, List<Task>> {
        val byDay = mutableMapOf<LocalDate, MutableList<Task>>()
        for (t in open) {
            val due = t.date ?: t.deadlineDate ?: continue
            if (t.repeat == null) {
                if (!due.isBefore(start) && !due.isAfter(end)) {
                    byDay.getOrPut(due) { mutableListOf() } += t
                }
            } else {
                if (due.isBefore(today) && !due.isBefore(start) && !due.isAfter(end)) {
                    byDay.getOrPut(due) { mutableListOf() } += t
                }
                if (!end.isBefore(today)) {
                    for (occ in t.occurrencesUpTo(end)) {
                        if (!occ.isBefore(today) && !occ.isBefore(start)) {
                            byDay.getOrPut(occ) { mutableListOf() } += if (occ == due) t else t.copy(date = occ)
                        }
                    }
                }
            }
        }
        return byDay
    }
}
