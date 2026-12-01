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

/** Kategori prioritas tugas dalam tanggal yang sama. */
enum class TaskGroup(@StringRes val label: Int) {
    Timed(R.string.order_timed),
    Untimed(R.string.order_untimed),
    RecurringTimed(R.string.order_rec_timed),
    RecurringUntimed(R.string.order_rec_untimed);

    companion object {
        val DEFAULT: List<TaskGroup> = listOf(Timed, Untimed, RecurringTimed, RecurringUntimed)

        fun of(t: Task): TaskGroup = when {
            t.repeat == null && t.time != null -> Timed
            t.repeat == null -> Untimed
            t.time != null -> RecurringTimed
            else -> RecurringUntimed
        }

        fun normalize(order: List<TaskGroup>): List<TaskGroup> {
            val distinct = order.distinct()
            return distinct + DEFAULT.filterNot { it in distinct }
        }

        fun encode(order: List<TaskGroup>): String = normalize(order).joinToString(",") { it.name }

        fun decode(raw: String?): List<TaskGroup> {
            if (raw.isNullOrBlank()) return DEFAULT
            val parsed = raw.split(',').mapNotNull { name -> entries.find { it.name == name } }
            return normalize(parsed)
        }
    }
}

/** Pengelompokan tugas yang dipakai bersama oleh aplikasi dan widget. */
object TaskLists {
    fun comparator(taskOrder: List<TaskGroup> = TaskGroup.DEFAULT): Comparator<Task> {
        val rank = TaskGroup.normalize(taskOrder).withIndex().associate { (i, g) -> g to i }
        return compareBy(
            { it.date ?: LocalDate.MAX },
            { rank[TaskGroup.of(it)] ?: Int.MAX_VALUE },
            { it.time ?: LocalTime.MAX },
            { it.createdAt },
        )
    }

    val order: Comparator<Task> = comparator()

    fun isOverdue(t: Task, today: LocalDate, now: LocalTime): Boolean {
        val d = t.date ?: return false
        return d < today || (d == today && t.time != null && t.time < now)
    }

    private fun overdue(open: List<Task>, today: LocalDate, comp: Comparator<Task>): Section? =
        open.filter { it.date != null && it.date < today }.sortedWith(comp)
            .takeIf { it.isNotEmpty() }
            ?.let { Section("overdue", Strings.get(R.string.section_overdue), it, overdue = true, timeOnly = false) }

    fun sections(
        view: ListView,
        open: List<Task>,
        done: List<Task>,
        today: LocalDate,
        days: Int = 14,
        taskOrder: List<TaskGroup> = TaskGroup.DEFAULT,
    ): List<Section> {
        val comp = comparator(taskOrder)
        return when (view) {
            ListView.Today -> buildList {
                val over = overdue(open, today, comp)
                over?.let(::add)
                val td = open.filter { it.date == today }.sortedWith(comp)
                if (td.isNotEmpty()) add(Section("today", if (over != null) Format.dayHeader(today, today) else "", td))
            }
            ListView.Upcoming -> buildList {
                overdue(open, today, comp)?.let(::add)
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
                    val items = byDay[d].orEmpty().sortedWith(comp)
                    add(Section("day-$d", Format.dayHeader(d, today), items, muted = items.isEmpty()))
                }
                val later = open.filter { it.date != null && it.date >= today.plusDays(days.toLong()) }.sortedWith(comp)
                if (later.isNotEmpty()) add(Section("later", Strings.get(R.string.section_later), later, timeOnly = false))
            }
            ListView.Inbox -> listOf(
                Section("inbox", "", open.filter { it.date == null }.sortedWith(comp), timeOnly = false)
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
    }

    fun doneToday(done: List<Task>, today: LocalDate): Int {
        val zone = ZoneId.systemDefault()
        return done.count { it.doneAt != null && Instant.ofEpochMilli(it.doneAt).atZone(zone).toLocalDate() == today }
    }
}
