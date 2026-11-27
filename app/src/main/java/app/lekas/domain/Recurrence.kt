package app.lekas.domain

import app.lekas.data.Repeat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Tanggal kejadian berikutnya setelah [from]. */
fun Repeat.next(from: LocalDate): LocalDate = when (this) {
    Repeat.Daily -> from.plusDays(1)
    Repeat.Weekdays -> {
        var d = from.plusDays(1)
        while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) d = d.plusDays(1)
        d
    }
    is Repeat.Weekly -> from.with(TemporalAdjusters.next(day))
    Repeat.Monthly -> from.plusMonths(1)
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
