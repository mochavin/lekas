package app.lekas.domain

import app.lekas.data.Repeat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

object Format {
    private val DAYS = mapOf(
        DayOfWeek.MONDAY to "Senin", DayOfWeek.TUESDAY to "Selasa", DayOfWeek.WEDNESDAY to "Rabu",
        DayOfWeek.THURSDAY to "Kamis", DayOfWeek.FRIDAY to "Jumat", DayOfWeek.SATURDAY to "Sabtu",
        DayOfWeek.SUNDAY to "Minggu",
    )
    private val MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    fun dayName(d: DayOfWeek): String = DAYS.getValue(d)

    fun hm(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

    fun shortDate(d: LocalDate, today: LocalDate): String =
        "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}" + if (d.year != today.year) " ${d.year}" else ""

    /** "Hari ini 17:30", "Besok", "Rabu", "12 Des". [timeOnly] menghilangkan tanggal untuk hari ini/ke depan. */
    fun dateLabel(date: LocalDate?, time: LocalTime?, today: LocalDate, timeOnly: Boolean = false): String {
        if (date == null) return ""
        val n = ChronoUnit.DAYS.between(today, date)
        val day = when {
            timeOnly && n >= 0 -> ""
            n == 0L -> "Hari ini"
            n == 1L -> "Besok"
            n == -1L -> "Kemarin"
            n in 2..6 -> dayName(date.dayOfWeek)
            else -> shortDate(date, today)
        }
        return listOfNotNull(day.ifEmpty { null }, time?.let(::hm)).joinToString(" ")
    }

    /** "Jumat, 27 Nov · Hari ini" */
    fun dayHeader(d: LocalDate, today: LocalDate, withRelative: Boolean = true): String {
        val n = ChronoUnit.DAYS.between(today, d)
        val base = "${dayName(d.dayOfWeek)}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
        if (!withRelative) return base
        return base + when (n) { 0L -> " · Hari ini"; 1L -> " · Besok"; else -> "" }
    }

    fun longDate(d: LocalDate): String = "${dayName(d.dayOfWeek)}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}"

    fun repeatLabel(r: Repeat?): String = when (r) {
        null -> "Tidak berulang"
        Repeat.Daily -> "Setiap hari"
        Repeat.Weekdays -> "Setiap hari kerja"
        is Repeat.Weekly -> "Setiap ${dayName(r.day)}"
        Repeat.Monthly -> "Setiap bulan"
    }

    val REMIND_OPTIONS: List<Int?> = listOf(null, 0, 5, 10, 15, 30, 60, 1440)

    fun remindLabel(m: Int?): String = when (m) {
        null -> "Tanpa pengingat"
        0 -> "Tepat waktu"
        60 -> "1 jam sebelum"
        1440 -> "1 hari sebelum"
        else -> "$m mnt sebelum"
    }

    fun remindShort(m: Int): String = when {
        m == 0 -> "tepat"
        m >= 1440 -> "${m / 1440}h"
        m >= 60 -> "${m / 60}j"
        else -> "${m}m"
    }

    val KEEP_OPTIONS: List<Int?> = listOf(null, 7, 30, 90, 365)

    fun keepLabel(d: Int?): String = when (d) {
        null -> "Selamanya"
        365 -> "1 tahun"
        else -> "$d hari"
    }
}
