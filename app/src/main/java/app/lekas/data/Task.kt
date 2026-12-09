package app.lekas.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Pola pengulangan tugas. Disimpan di database sebagai string pendek lewat [encode]. */
sealed interface Repeat {
    data object Daily : Repeat
    data object Weekdays : Repeat
    data class Weekly(val days: Set<DayOfWeek>) : Repeat {
        constructor(day: DayOfWeek) : this(setOf(day))
        init { require(days.isNotEmpty()) }
    }
    /** Pengulangan bulanan pada tanggal [dayOfMonth] (1..31). Null = ikuti tanggal tugas (kompatibilitas lama). */
    data class Monthly(val dayOfMonth: Int? = null) : Repeat {
        init { require(dayOfMonth == null || dayOfMonth in 1..31) }
    }

    fun encode(): String = when (this) {
        Daily -> "day"
        Weekdays -> "weekday"
        is Weekly -> "week:" + days.map { it.value }.sorted().joinToString(",")
        is Monthly -> if (dayOfMonth != null) "month:$dayOfMonth" else "month"
    }

    companion object {
        fun decode(s: String?): Repeat? = when {
            s == null -> null
            s == "day" -> Daily
            s == "weekday" -> Weekdays
            s == "month" -> Monthly(null)
            s.startsWith("month:") -> s.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 1..31 }?.let { Monthly(it) }
            s.startsWith("week:") -> s.substringAfter(':').split(',')
                .mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 1..7 }?.let(DayOfWeek::of) }
                .toSet()
                .takeIf { it.isNotEmpty() }
                ?.let { Weekly(it) }
            else -> null
        }
    }
}

/**
 * Satu tugas. Tugas yang selesai tetap disimpan ([done] = true) sebagai riwayat.
 * Untuk tugas berulang, setiap penyelesaian membuat entri riwayat baru dengan [fromId]
 * menunjuk ke tugas aslinya, lalu tugas asli pindah ke tanggal berikutnya.
 * [repeatUntil] membatasi tanggal terakhir pengulangan (inklusif); [skipDates] menyimpan
 * tanggal kejadian yang dilewati/dilepas dari seri.
 */
@Entity(tableName = "tasks", indices = [Index("done"), Index("date")])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val deadlineDate: LocalDate? = null,
    val deadlineTime: LocalTime? = null,
    val repeat: Repeat? = null,
    val repeatUntil: LocalDate? = null,
    val skipDates: Set<LocalDate> = emptySet(),
    /** Menit sebelum [time]; null = tanpa pengingat. */
    val remindMinutes: Int? = null,
    val done: Boolean = false,
    val doneAt: Long? = null,
    val fromId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
