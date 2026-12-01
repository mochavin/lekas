package app.lekas.domain

import androidx.annotation.StringRes
import app.lekas.R
import app.lekas.data.Task
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Satu bagian daftar. [label] kosong = tanpa judul bagian. */
data class Section(
    val key: String,
    val label: String,
    val tasks: List<Task>,
    val overdue: Boolean = false,
    val muted: Boolean = false,
    val timeOnly: Boolean = true,
)

enum class ListView(@StringRes val title: Int) {
    Today(R.string.view_today), Upcoming(R.string.view_upcoming), Inbox(R.string.view_inbox), Done(R.string.view_done)
}

/** Pengelompokan tugas yang dipakai bersama oleh aplikasi dan widget. */
object TaskLists {
    private fun priority(t: Task): Int = when {
        t.repeat == null && t.time != null -> 0
        t.repeat == null -> 1
        t.time != null -> 2
        else -> 3
    }

    val order: Comparator<Task> = compareBy(
        { it.date ?: LocalDate.MAX },
        ::priority,
        { it.time ?: LocalTime.MAX },
        { it.createdAt },
    )

    fun isOverdue(t: Task, today: LocalDate, now: LocalTime): Boolean {
        val d = t.date ?: return false
        return d < today || (d == today && t.time != null && t.time < now)
    }

    private fun overdue(open: List<Task>, today: LocalDate): Section? =
        open.filter { it.date != null && it.date < today }.sortedWith(order)
            .takeIf { it.isNotEmpty() }
            ?.let { Section("overdue", Strings.get(R.string.section_overdue), it, overdue = true, timeOnly = false) }

    fun sections(view: ListView, open: List<Task>, done: List<Task>, today: LocalDate, days: Int = 14): List<Section> =
        when (view) {
            ListView.Today -> buildList {
                val over = overdue(open, today)
                over?.let(::add)
                val td = open.filter { it.date == today }.sortedWith(order)
                if (td.isNotEmpty()) add(Section("today", if (over != null) Format.dayHeader(today, today) else "", td))
            }
            ListView.Upcoming -> buildList {
                overdue(open, today)?.let(::add)
                val windowEnd = today.plusDays(days.toLong() - 1)
                val byDay = mutableMapOf<LocalDate, MutableList<Task>>()
                for (t in open) {
                    if (t.date == null) continue
                    for (occ in t.occurrencesUpTo(windowEnd)) {
                        if (!occ.isBefore(today)) {
                            byDay.getOrPut(occ) { mutableListOf() } += if (occ == t.date) t else t.copy(date = occ)
                        }
                    }
                }
                for (i in 0 until days) {
                    val d = today.plusDays(i.toLong())
                    val items = byDay[d].orEmpty().sortedWith(order)
                    add(Section("day-$d", Format.dayHeader(d, today), items, muted = items.isEmpty()))
                }
                val later = open.filter { it.date != null && it.date >= today.plusDays(days.toLong()) }.sortedWith(order)
                if (later.isNotEmpty()) add(Section("later", Strings.get(R.string.section_later), later, timeOnly = false))
            }
            ListView.Inbox -> listOf(
                Section("inbox", "", open.filter { it.date == null }.sortedWith(order), timeOnly = false)
            ).filter { it.tasks.isNotEmpty() }
            ListView.Done -> {
                val zone = ZoneId.systemDefault()
                done.sortedByDescending { it.doneAt ?: 0 }
                    .groupBy { Instant.ofEpochMilli(it.doneAt ?: 0).atZone(zone).toLocalDate() }
                    .map { (d, items) ->
                        val label = when (d) {
                            today -> Strings.get(R.string.rel_today)
                            today.minusDays(1) -> Strings.get(R.string.rel_yesterday)
                            else -> Format.dayHeader(d, today, withRelative = false)
                        }
                        Section("done-$d", label, items, timeOnly = false)
                    }
            }
        }

    fun doneToday(done: List<Task>, today: LocalDate): Int {
        val zone = ZoneId.systemDefault()
        return done.count { it.doneAt != null && Instant.ofEpochMilli(it.doneAt).atZone(zone).toLocalDate() == today }
    }
}
