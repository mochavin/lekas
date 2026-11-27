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
    data class Weekly(val day: DayOfWeek) : Repeat
    data object Monthly : Repeat

    fun encode(): String = when (this) {
        Daily -> "day"
        Weekdays -> "weekday"
        is Weekly -> "week:${day.value}"
        Monthly -> "month"
    }

    companion object {
        fun decode(s: String?): Repeat? = when {
            s == null -> null
            s == "day" -> Daily
            s == "weekday" -> Weekdays
            s == "month" -> Monthly
            s.startsWith("week:") -> s.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 1..7 }?.let { Weekly(DayOfWeek.of(it)) }
            else -> null
        }
    }
}

/**
 * Satu tugas. Tugas yang selesai tetap disimpan ([done] = true) sebagai riwayat.
 * Untuk tugas berulang, setiap penyelesaian membuat entri riwayat baru dengan [fromId]
 * menunjuk ke tugas aslinya, lalu tugas asli pindah ke tanggal berikutnya.
 */
@Entity(tableName = "tasks", indices = [Index("done"), Index("date")])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val repeat: Repeat? = null,
    /** Menit sebelum [time]; null = tanpa pengingat. */
    val remindMinutes: Int? = null,
    val done: Boolean = false,
    val doneAt: Long? = null,
    val fromId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
