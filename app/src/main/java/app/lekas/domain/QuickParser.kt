package app.lekas.domain

import app.lekas.data.Repeat
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Hasil parsing input cepat. [ranges] = bagian teks yang dikenali (untuk disorot). */
data class Parsed(
    val title: String,
    val date: LocalDate?,
    val time: LocalTime?,
    val repeat: Repeat?,
    val ranges: List<IntRange>,
    val deadlineDate: LocalDate? = null,
    val deadlineTime: LocalTime? = null,
)

/**
 * Parser bahasa semi-natural (Inggris + Indonesia) untuk menambah tugas.
 * Contoh: "beli susu tom", "rapat besok jam 3 sore", "gym every mon 6:30",
 * "bayar listrik jumat 19.00", "laporan 25 des", "telpon ibu in 2h".
 */
object QuickParser {
    private val DOW: Map<String, DayOfWeek> = buildMap {
        fun put(d: DayOfWeek, vararg names: String) = names.forEach { put(it, d) }
        put(SUNDAY, "sun", "sunday", "minggu", "ahad")
        put(MONDAY, "mon", "monday", "senin")
        put(TUESDAY, "tue", "tues", "tuesday", "selasa")
        put(WEDNESDAY, "wed", "wednesday", "rabu")
        put(THURSDAY, "thu", "thur", "thurs", "thursday", "kamis")
        put(FRIDAY, "fri", "friday", "jumat", "jum'at")
        put(SATURDAY, "sat", "saturday", "sabtu")
    }
    private val MON: Map<String, Int> = buildMap {
        fun put(m: Int, vararg names: String) = names.forEach { put(it, m) }
        put(1, "jan", "january", "januari"); put(2, "feb", "february", "februari")
        put(3, "mar", "march", "maret"); put(4, "apr", "april"); put(5, "may", "mei")
        put(6, "jun", "june", "juni"); put(7, "jul", "july", "juli")
        put(8, "aug", "august", "agu", "agt", "agustus"); put(9, "sep", "sept", "september")
        put(10, "oct", "october", "okt", "oktober"); put(11, "nov", "november")
        put(12, "dec", "december", "des", "desember")
    }

    private fun alt(keys: Collection<String>) = keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private val D = alt(DOW.keys)
    private val M = alt(MON.keys)

    /** Cocokkan sebagai kata utuh (tidak menempel huruf/angka lain), jadi "tomat" tidak dianggap "tom". */
    private fun word(p: String) = Regex("(?<![\\p{L}\\d])(?:$p)(?![\\p{L}\\d])")

    private val DEADLINE_KW = word("dl|deadline|due|by|sebelum|maksimal|maks\\.?|paling\\s+lambat")

    private enum class Kind { DATE, TIME, REPEAT }

    private class State {
        var date: LocalDate? = null
        var time: LocalTime? = null
        var deadlineDate: LocalDate? = null
        var deadlineTime: LocalTime? = null
        var repeat: Repeat? = null
        var repeatDate: LocalDate? = null
        var weeklyFromDate = false
        var monthlyFromDate = false
    }

    /** Fungsi aturan mengembalikan false (tanpa mengubah state) jika kecocokan ternyata tidak valid. */
    private class Rule(val kind: Kind, val re: Regex, val apply: (MatchResult, State, LocalDateTime) -> Boolean)

    private fun MatchResult.g(i: Int) = groupValues.getOrNull(i).orEmpty()

    private fun nextDow(today: LocalDate, d: DayOfWeek, includeToday: Boolean): LocalDate =
        today.with(if (includeToday) TemporalAdjusters.nextOrSame(d) else TemporalAdjusters.next(d))

    private fun partOfDay(h: Int, p: String): Int = when (p) {
        "pagi" -> if (h == 12) 0 else h
        "siang" -> if (h <= 5) h + 12 else h
        "sore" -> if (h < 12) h + 12 else h
        "malam" -> if (h == 12) 0 else if (h in 5..11) h + 12 else h
        else -> h
    } % 24

    private fun setDate(s: State, today: LocalDate, day: Int, month: Int, year: String): Boolean {
        val y = if (year.isEmpty()) today.year else year.toInt().let { if (it < 100) 2000 + it else it }
        var d = runCatching { LocalDate.of(y, month, day) }.getOrNull() ?: return false
        if (year.isEmpty() && d.isBefore(today)) d = d.plusYears(1)
        s.date = d
        return true
    }

    private val rules: List<Rule> = listOf(
        // Pengulangan bulanan tanggal tertentu: tiap tgl 25 / setiap tanggal 5 / every 25th / every month on the 10th
        Rule(
            Kind.REPEAT,
            word("(?:(?:tiap|setiap)\\s+(?:tanggal|tgl\\.?)\\s*(\\d{1,2})|every\\s+(?:(?:month\\s+on\\s+(?:the\\s+)?|the\\s+)?)(\\d{1,2})(?:st|nd|rd|th)(?:\\s+of\\s+(?:the\\s+)?month)?)"),
        ) f@{ m, s, now ->
            val day = m.g(1).ifEmpty { m.g(2) }.toIntOrNull()?.takeIf { it in 1..31 } ?: return@f false
            val r = Repeat.Monthly(day)
            s.repeat = r
            s.repeatDate = r.firstOnOrAfter(now.toLocalDate())
            true
        },
        // Pengulangan mingguan multi-hari: setiap selasa dan kamis / every mon, wed, fri / tiap selasa & kamis
        Rule(
            Kind.REPEAT,
            word("(?:every|tiap|setiap)\\s+((?:$D)(?:(?:\\s*,\\s*(?:and|dan)\\s*|\\s*(?:,|&|and|dan)\\s*)(?:$D))+)"),
        ) f@{ m, s, now ->
            val days = word(D).findAll(m.g(1)).map { DOW.getValue(it.value) }.toSet()
            if (days.isEmpty()) return@f false
            val r = Repeat.Weekly(days)
            s.repeat = r
            s.repeatDate = r.firstOnOrAfter(now.toLocalDate())
            true
        },
        // Pengulangan: every day / setiap senin / weekly / tiap hari kerja
        Rule(Kind.REPEAT, word("(?:every|tiap|setiap)\\s+(day|hari\\s+kerja|hari|weekday|week|minggu|pekan|month|bulan|$D)|daily|harian|weekly|mingguan|monthly|bulanan")) { m, s, now ->
            when (val w = m.g(1).ifEmpty { m.value }.replace(Regex("\\s+"), " ")) {
                "day", "hari", "daily", "harian" -> s.repeat = Repeat.Daily
                "weekday", "hari kerja" -> s.repeat = Repeat.Weekdays
                "week", "minggu", "pekan", "weekly", "mingguan" -> {
                    s.repeat = Repeat.Weekly(now.dayOfWeek); s.weeklyFromDate = true
                }
                "month", "bulan", "monthly", "bulanan" -> {
                    s.repeat = Repeat.Monthly(now.dayOfMonth); s.monthlyFromDate = true
                }
                else -> {
                    val d = DOW.getValue(w)
                    s.repeat = Repeat.Weekly(d)
                    s.repeatDate = nextDow(now.toLocalDate(), d, true)
                }
            }
            true
        },
        // Relatif: in 2d / in 3h / dalam 2 hari / 3 jam lagi
        Rule(Kind.DATE, word("(?:in|dalam)\\s+(\\d+)\\s*(minutes|minute|mins|min|m|menit|hours|hour|hrs|hr|h|jam|days|day|d|hari|weeks|week|wk|w|minggu|pekan)(?:\\s+lagi)?|(\\d+)\\s*(menit|jam|hari|minggu|pekan)\\s+lagi")) f@{ m, s, now ->
            val n = m.g(1).ifEmpty { m.g(3) }.toLongOrNull() ?: return@f false
            when (m.g(2).ifEmpty { m.g(4) }) {
                "m", "min", "mins", "minute", "minutes", "menit" -> now.plusMinutes(n).let { s.date = it.toLocalDate(); s.time = it.toLocalTime().withSecond(0).withNano(0) }
                "h", "hr", "hrs", "hour", "hours", "jam" -> now.plusHours(n).let { s.date = it.toLocalDate(); s.time = it.toLocalTime().withSecond(0).withNano(0) }
                "d", "day", "days", "hari" -> s.date = now.toLocalDate().plusDays(n)
                else -> s.date = now.toLocalDate().plusWeeks(n)
            }
            true
        },
        Rule(Kind.DATE, word("next\\s+week|minggu\\s+depan|pekan\\s+depan")) { _, s, now ->
            s.date = nextDow(now.toLocalDate(), MONDAY, false); true
        },
        Rule(Kind.DATE, word("next\\s+month|bulan\\s+depan")) { _, s, now ->
            s.date = now.toLocalDate().plusMonths(1).withDayOfMonth(1); true
        },
        // next fri / jumat depan = hari itu di minggu depan
        Rule(Kind.DATE, word("next\\s+($D)|($D)\\s+depan")) { m, s, now ->
            val today = now.toLocalDate()
            var d = nextDow(today, DOW.getValue(m.g(1).ifEmpty { m.g(2) }), false)
            val weekStart = { x: LocalDate -> x.with(TemporalAdjusters.previousOrSame(MONDAY)) }
            if (weekStart(d) == weekStart(today)) d = d.plusWeeks(1)
            s.date = d; true
        },
        Rule(Kind.DATE, word("today|tod|hari\\s+ini|hr\\s+ini")) { _, s, now -> s.date = now.toLocalDate(); true },
        Rule(Kind.DATE, word("tomorrow|tmrw|tmr|tom|besok|besuk|bsk|esok")) { _, s, now -> s.date = now.toLocalDate().plusDays(1); true },
        Rule(Kind.DATE, word("lusa")) { _, s, now -> s.date = now.toLocalDate().plusDays(2); true },
        // 25/12, 25-12-2027
        Rule(Kind.DATE, word("(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?")) { m, s, now ->
            setDate(s, now.toLocalDate(), m.g(1).toInt(), m.g(2).toInt(), m.g(3))
        },
        // 25 des, 25 december 2027
        Rule(Kind.DATE, word("(\\d{1,2})\\s+($M)(?:\\s+(\\d{4}))?")) { m, s, now ->
            setDate(s, now.toLocalDate(), m.g(1).toInt(), MON.getValue(m.g(2)), m.g(3))
        },
        // dec 25, dec 25 2027
        Rule(Kind.DATE, word("($M)\\s+(\\d{1,2})(?:,?\\s+(\\d{4}))?")) { m, s, now ->
            setDate(s, now.toLocalDate(), m.g(2).toInt(), MON.getValue(m.g(1)), m.g(3))
        },
        // 3pm, 7:30am
        Rule(Kind.TIME, word("(?:at\\s+|@\\s*)?(1[0-2]|0?[1-9])(?:[:.]([0-5]\\d))?\\s*(am|pm)")) { m, s, _ ->
            var h = m.g(1).toInt() % 12
            if (m.g(3) == "pm") h += 12
            s.time = LocalTime.of(h, m.g(2).ifEmpty { "0" }.toInt()); true
        },
        // 15:00, 19.00, jam 7.30 malam
        Rule(Kind.TIME, word("(?:at\\s+|@\\s*|jam\\s+|pukul\\s+|pk\\.?\\s*)?([01]?\\d|2[0-3])[:.]([0-5]\\d)(?:\\s+(pagi|siang|sore|malam))?")) { m, s, _ ->
            s.time = LocalTime.of(partOfDay(m.g(1).toInt(), m.g(3)), m.g(2).toInt()); true
        },
        // jam 3 sore, pukul 8, @9, 7 malam
        Rule(Kind.TIME, word("(?:jam|pukul|pk\\.?|at|@)\\s*([01]?\\d|2[0-3])(?:\\s+(pagi|siang|sore|malam))?|([01]?\\d)\\s+(pagi|siang|sore|malam)")) { m, s, _ ->
            s.time = LocalTime.of(partOfDay(m.g(1).ifEmpty { m.g(3) }.toInt(), m.g(2).ifEmpty { m.g(4) }), 0); true
        },
        // fri / jumat / on monday = hari itu yang terdekat (termasuk hari ini)
        Rule(Kind.DATE, word("(?:on\\s+|hari\\s+)?($D)")) { m, s, now ->
            s.date = nextDow(now.toLocalDate(), DOW.getValue(m.g(1)), true); true
        },
    )

    private fun parseDeadline(
        lower: String,
        now: LocalDateTime,
        ranges: MutableList<IntRange>,
        ignored: List<IntRange>,
        s: State,
    ) {
        val dateRules = rules.filter { it.kind == Kind.DATE }
        val timeRules = rules.filter { it.kind == Kind.TIME }

        fun matchAt(ruleList: List<Rule>, pos: Int, tmp: State): IntRange? {
            for (rule in ruleList) {
                val m = rule.re.find(lower, pos) ?: continue
                if (m.range.first != pos || m.range.isEmpty()) continue
                val r = m.range
                if (ranges.any { it.first <= r.last && r.first <= it.last } ||
                    ignored.any { it.first <= r.last && r.first <= it.last }) continue
                if (rule.apply(m, tmp, now)) return r
            }
            return null
        }

        fun skipSpaces(from: Int): Int {
            var i = from
            while (i < lower.length && lower[i].isWhitespace()) i++
            return i
        }

        for (kw in DEADLINE_KW.findAll(lower)) {
            val kr = kw.range
            if (kr.isEmpty()) continue
            if (ranges.any { it.first <= kr.last && kr.first <= it.last } ||
                ignored.any { it.first <= kr.last && kr.first <= it.last }) continue
            var pos = skipSpaces(kr.last + 1)
            if (pos >= lower.length) continue
            val tmp = State()
            var end = -1
            val dateRange = matchAt(dateRules, pos, tmp)
            if (dateRange != null) {
                end = dateRange.last
                pos = skipSpaces(end + 1)
            }
            if (pos < lower.length && tmp.time == null) {
                val timeRange = matchAt(timeRules, pos, tmp)
                if (timeRange != null) {
                    end = timeRange.last
                    if (dateRange == null) {
                        pos = skipSpaces(end + 1)
                        if (pos < lower.length) {
                            val afterDate = matchAt(dateRules, pos, tmp)
                            if (afterDate != null) end = afterDate.last
                        }
                    }
                }
            }
            if (tmp.date != null || tmp.time != null) {
                s.deadlineDate = tmp.date ?: now.toLocalDate()
                s.deadlineTime = tmp.time
                ranges += kr.first..end
                return
            }
        }
    }

    fun parse(
        text: String,
        now: LocalDateTime = LocalDateTime.now(),
        ignored: List<IntRange> = emptyList(),
        baseDate: LocalDate? = null,
        inferDate: Boolean = true,
    ): Parsed {
        val lower = text.lowercase(Locale.ROOT)
        val s = State()
        val ranges = mutableListOf<IntRange>()

        fun applyRules(ruleList: List<Rule>) {
            for (rule in ruleList) {
                for (m in rule.re.findAll(lower)) {
                    val r = m.range
                    if (r.isEmpty()) continue
                    val taken = when (rule.kind) {
                        Kind.DATE -> s.date != null
                        Kind.TIME -> s.time != null
                        Kind.REPEAT -> s.repeat != null
                    }
                    if (taken || ranges.any { it.first <= r.last && r.first <= it.last } || ignored.any { it.first <= r.last && r.first <= it.last }) continue
                    if (rule.apply(m, s, now)) ranges += r
                }
            }
        }

        applyRules(rules.filter { it.kind == Kind.REPEAT })
        if (s.repeat == null) parseDeadline(lower, now, ranges, ignored, s)
        applyRules(rules.filter { it.kind != Kind.REPEAT })
        val today = now.toLocalDate()
        if (s.repeat != null && s.date == null) {
            if (s.repeatDate != null) {
                s.date = s.repeatDate
            } else if (inferDate) {
                s.date = if (s.repeat == Repeat.Weekdays) {
                    var d = today
                    while (d.dayOfWeek == SATURDAY || d.dayOfWeek == SUNDAY) d = d.plusDays(1)
                    d
                } else today
            }
        }
        val anchorDate = s.date ?: baseDate ?: today
        if (s.weeklyFromDate) s.repeat = Repeat.Weekly(anchorDate.dayOfWeek)
        if (s.monthlyFromDate) s.repeat = Repeat.Monthly(anchorDate.dayOfMonth)
        if (inferDate && s.time != null && s.date == null) s.date = today

        val sorted = ranges.sortedBy { it.first }
        val title = buildString {
            var p = 0
            for (r in sorted) {
                if (r.first > p) append(text, p, minOf(r.first, text.length))
                p = r.last + 1
            }
            if (p < text.length) append(text, p, text.length)
        }.replace(Regex("\\s+"), " ").trim()
        return Parsed(title, s.date, s.time, s.repeat, sorted, s.deadlineDate, s.deadlineTime)
    }

    /** Menyesuaikan posisi [ignored] saat teks berubah; rentang yang ikut teredit dihapus dari daftar abaikan. */
    fun adjustIgnored(oldText: String, newText: String, ignored: List<IntRange>): List<IntRange> {
        if (ignored.isEmpty() || oldText == newText) return ignored
        val minLen = minOf(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
        var suffix = 0
        while (suffix < minLen - prefix && oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
        val oldEditStart = prefix
        val oldEditEnd = oldText.length - suffix
        val delta = newText.length - oldText.length
        return ignored.mapNotNull { r ->
            when {
                oldEditStart >= r.last + 1 -> r
                oldEditEnd <= r.first -> (r.first + delta)..(r.last + delta)
                else -> null
            }
        }
    }

    /** Mengembalikan rentang sorotan yang baru saja disentuh Backspace di ujung kanannya, jika ada. */
    fun backspaceDismissRange(
        oldText: String,
        oldCursor: Int,
        newText: String,
        newCursor: Int,
        ranges: List<IntRange>,
    ): IntRange? {
        if (newText.length != oldText.length - 1) return null
        if (newCursor != oldCursor - 1 || newCursor !in oldText.indices) return null
        if (oldText.removeRange(newCursor, newCursor + 1) != newText) return null
        return ranges.firstOrNull { it.last == newCursor }
    }
}
