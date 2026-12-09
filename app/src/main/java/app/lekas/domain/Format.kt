package app.lekas.domain

import app.lekas.R
import app.lekas.data.Repeat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/** Format tanggal, jam, dan label sesuai bahasa aktif. */
object Format {
    fun dayName(d: DayOfWeek): String =
        d.getDisplayName(TextStyle.FULL, Strings.locale).replaceFirstChar { it.titlecase(Strings.locale) }

    fun shortDayName(d: DayOfWeek): String =
        d.getDisplayName(TextStyle.SHORT, Strings.locale).replace(".", "").replaceFirstChar { it.titlecase(Strings.locale) }

    fun hm(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

    private fun pattern(p: String) = DateTimeFormatter.ofPattern(p, Strings.locale)

    fun shortDate(d: LocalDate, today: LocalDate): String =
        d.format(pattern(if (d.year != today.year) "d MMM yyyy" else "d MMM")).replace(".", "")

    /** "Today 17:30", "Tomorrow", "Wednesday", "12 Dec". [timeOnly] menghilangkan tanggal untuk hari ini/ke depan. */
    fun dateLabel(date: LocalDate?, time: LocalTime?, today: LocalDate, timeOnly: Boolean = false): String {
        if (date == null) return ""
        val n = ChronoUnit.DAYS.between(today, date)
        val day = when {
            timeOnly && n >= 0 -> ""
            n == 0L -> Strings.get(R.string.rel_today)
            n == 1L -> Strings.get(R.string.rel_tomorrow)
            n == -1L -> Strings.get(R.string.rel_yesterday)
            n in 2..6 -> dayName(date.dayOfWeek)
            else -> shortDate(date, today)
        }
        return listOfNotNull(day.ifEmpty { null }, time?.let(::hm)).joinToString(" ")
    }

    /** Label tenggat yang ramah dibaca: "Today 17:00", "Tomorrow", "2d overdue", "Friday", "12 Dec". */
    fun deadlineLabel(date: LocalDate?, time: LocalTime?, today: LocalDate): String {
        if (date == null) return ""
        val n = ChronoUnit.DAYS.between(today, date)
        if (n < -1L) {
            return listOfNotNull(Strings.get(R.string.deadline_overdue_days, (-n).toInt()), time?.let(::hm)).joinToString(" ")
        }
        return dateLabel(date, time, today)
    }

    /** "Friday, 27 Nov · Today" */
    fun dayHeader(d: LocalDate, today: LocalDate, withRelative: Boolean = true): String {
        val base = "${dayName(d.dayOfWeek)}, ${d.format(pattern("d MMM")).replace(".", "")}"
        if (!withRelative) return base
        return when (ChronoUnit.DAYS.between(today, d)) {
            0L -> Strings.get(R.string.day_header_today, base)
            1L -> Strings.get(R.string.day_header_tomorrow, base)
            else -> base
        }
    }

    fun longDate(d: LocalDate): String =
        "${dayName(d.dayOfWeek)}, ${d.format(pattern("d MMMM yyyy"))}"

    fun monthYear(ym: YearMonth): String =
        ym.atDay(1).format(pattern("MMMM yyyy")).replaceFirstChar { it.titlecase(Strings.locale) }

    fun repeatLabel(r: Repeat?): String = when (r) {
        null -> Strings.get(R.string.repeat_none)
        Repeat.Daily -> Strings.get(R.string.repeat_daily)
        Repeat.Weekdays -> Strings.get(R.string.repeat_weekdays)
        is Repeat.Weekly -> {
            val sorted = r.days.sortedBy { it.value }
            val text = if (sorted.size == 1) dayName(sorted.first()) else sorted.joinToString(", ", transform = ::shortDayName)
            Strings.get(R.string.repeat_weekly, text)
        }
        is Repeat.Monthly -> if (r.dayOfMonth != null) Strings.get(R.string.repeat_monthly_day, r.dayOfMonth)
            else Strings.get(R.string.repeat_monthly)
    }

    val REMIND_OPTIONS: List<Int?> = listOf(null, 0, 5, 10, 15, 30, 60, 1440)

    fun remindLabel(m: Int?): String = when (m) {
        null -> Strings.get(R.string.remind_none)
        0 -> Strings.get(R.string.remind_at)
        60 -> Strings.get(R.string.remind_hour)
        1440 -> Strings.get(R.string.remind_day)
        else -> Strings.get(R.string.remind_min, m)
    }

    fun remindShort(m: Int): String = when {
        m == 0 -> Strings.get(R.string.remind_short_at)
        m >= 1440 -> Strings.get(R.string.remind_short_day, m / 1440)
        m >= 60 -> Strings.get(R.string.remind_short_hour, m / 60)
        else -> Strings.get(R.string.remind_short_min, m)
    }

    val KEEP_OPTIONS: List<Int?> = listOf(null, 7, 30, 90, 365)

    fun keepLabel(d: Int?): String = when (d) {
        null -> Strings.get(R.string.keep_forever)
        365 -> Strings.get(R.string.keep_year)
        else -> Strings.get(R.string.keep_days, d)
    }

    private val WHITESPACE = Regex("\\s+")

    /** Ringkasan satu baris untuk pratinjau deskripsi tugas di daftar, widget, dan notifikasi. */
    fun descriptionPreview(description: String): String = description.trim().replace(WHITESPACE, " ")
}
