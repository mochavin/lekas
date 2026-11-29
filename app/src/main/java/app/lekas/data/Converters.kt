package app.lekas.data

import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalTime

class Converters {
    @TypeConverter fun dateToString(d: LocalDate?): String? = d?.toString()
    @TypeConverter fun stringToDate(s: String?): LocalDate? = s?.let(LocalDate::parse)
    @TypeConverter fun timeToString(t: LocalTime?): String? = t?.toString()
    @TypeConverter fun stringToTime(s: String?): LocalTime? = s?.let(LocalTime::parse)
    @TypeConverter fun repeatToString(r: Repeat?): String? = r?.encode()
    @TypeConverter fun stringToRepeat(s: String?): Repeat? = Repeat.decode(s)
    @TypeConverter fun datesToString(ds: Set<LocalDate>): String = ds.sorted().joinToString(",") { it.toString() }
    @TypeConverter fun stringToDates(s: String?): Set<LocalDate> =
        if (s.isNullOrBlank()) emptySet()
        else s.split(',').mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
}
