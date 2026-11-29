package app.lekas.domain

import app.lekas.data.Repeat
import app.lekas.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Tanggal kejadian pertama pada atau setelah [from]. */
fun Repeat.firstOnOrAfter(from: LocalDate): LocalDate = when (this) {
    Repeat.Daily -> from
    Repeat.Weekdays -> {
        var d = from
        while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) d = d.plusDays(1)
        d
    }
    is Repeat.Weekly -> {
        var d = from
        while (d.dayOfWeek !in days) d = d.plusDays(1)
        d
    }
    is Repeat.Monthly -> {
        val target = dayOfMonth ?: return from
        val clampedThisMonth = minOf(target, from.lengthOfMonth())
        if (clampedThisMonth >= from.dayOfMonth) {
            from.withDayOfMonth(clampedThisMonth)
        } else {
            val nextYm = YearMonth.from(from).plusMonths(1)
            nextYm.atDay(minOf(target, nextYm.lengthOfMonth()))
        }
    }
}

/** Tanggal kejadian berikutnya setelah [from]. */
fun Repeat.next(from: LocalDate): LocalDate = when (this) {
    Repeat.Daily -> from.plusDays(1)
    Repeat.Weekdays -> {
        var d = from.plusDays(1)
        while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) d = d.plusDays(1)
        d
    }
    is Repeat.Weekly -> {
        var d = from.plusDays(1)
        while (d.dayOfWeek !in days) d = d.plusDays(1)
        d
    }
    is Repeat.Monthly -> {
        val target = dayOfMonth ?: from.dayOfMonth
        val clampedThisMonth = minOf(target, from.lengthOfMonth())
        if (from.dayOfMonth < clampedThisMonth) {
            from.withDayOfMonth(clampedThisMonth)
        } else {
            val nextYm = YearMonth.from(from).plusMonths(1)
            nextYm.atDay(minOf(target, nextYm.lengthOfMonth()))
        }
    }
}

/**
 * Jadwal berikutnya saat tugas berulang dicentang: selalu setelah hari ini,
 * jadi tugas yang terlambat beberapa kali tidak menumpuk.
 */
fun Repeat.nextAfterCompletion(date: LocalDate, today: LocalDate): LocalDate {
    var d = next(date)
    while (!d.isAfter(today)) d = next(d)
    return d
}

/**
 * Kejadian aktif berikutnya setelah [after], melewati [Task.skipDates] dan menghormati [Task.repeatUntil].
 * Mengembalikan null jika seri sudah berakhir.
 */
fun Task.nextActiveOccurrence(after: LocalDate, mustBeAfter: LocalDate? = null): LocalDate? {
    val r = repeat ?: return null
    var d = r.next(after)
    while (d in skipDates || (mustBeAfter != null && !d.isAfter(mustBeAfter))) {
        if (repeatUntil != null && d.isAfter(repeatUntil)) return null
        d = r.next(d)
    }
    return if (repeatUntil != null && d.isAfter(repeatUntil)) null else d
}

/**
 * Semua tanggal kejadian aktif dari tugas ini hingga [endDate] (inklusif).
 * Tugas biasa hanya mengembalikan [Task.date] jika ada.
 */
fun Task.occurrencesUpTo(endDate: LocalDate): List<LocalDate> {
    val start = date ?: return emptyList()
    val r = repeat ?: return if (!start.isAfter(endDate)) listOf(start) else emptyList()
    val limit = if (repeatUntil != null && repeatUntil.isBefore(endDate)) repeatUntil else endDate
    if (start.isAfter(limit)) return emptyList()
    val result = mutableListOf<LocalDate>()
    var d = start
    while (!d.isAfter(limit)) {
        if (d !in skipDates) result += d
        d = r.next(d)
    }
    return result
}
