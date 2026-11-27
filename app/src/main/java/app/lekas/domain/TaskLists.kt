package app.lekas.domain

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

enum class ListView(val title: String) { Today("Hari ini"), Upcoming("Akan datang"), Inbox("Inbox"), Done("Selesai") }

/** Pengelompokan tugas yang dipakai bersama oleh aplikasi dan widget. */
object TaskLists {
    val order: Comparator<Task> = compareBy({ it.date ?: LocalDate.MAX }, { it.time ?: LocalTime.MAX }, { it.createdAt })

    fun isOverdue(t: Task, today: LocalDate, now: LocalTime): Boolean {
        val d = t.date ?: return false
        return d < today || (d == today && t.time != null && t.time < now)
    }

    private fun overdue(open: List<Task>, today: LocalDate): Section? =
        open.filter { it.date != null && it.date < today }.sortedWith(order)
            .takeIf { it.isNotEmpty() }
            ?.let { Section("overdue", "Terlambat", it, overdue = true, timeOnly = false) }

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
                for (i in 0 until days) {
                    val d = today.plusDays(i.toLong())
                    val items = open.filter { it.date == d }.sortedWith(order)
                    add(Section("day-$d", Format.dayHeader(d, today), items, muted = items.isEmpty()))
                }
                val later = open.filter { it.date != null && it.date >= today.plusDays(days.toLong()) }.sortedWith(order)
                if (later.isNotEmpty()) add(Section("later", "Nanti", later, timeOnly = false))
            }
            ListView.Inbox -> listOf(
                Section("inbox", "", open.filter { it.date == null }.sortedBy { it.createdAt }, timeOnly = false)
            ).filter { it.tasks.isNotEmpty() }
            ListView.Done -> {
                val zone = ZoneId.systemDefault()
                done.sortedByDescending { it.doneAt ?: 0 }
                    .groupBy { Instant.ofEpochMilli(it.doneAt ?: 0).atZone(zone).toLocalDate() }
                    .map { (d, items) ->
                        val label = when (d) {
                            today -> "Hari ini"
                            today.minusDays(1) -> "Kemarin"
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
